package com.snowykte0426.service

import com.snowykte0426.model.*
import oshi.PlatformEnum
import oshi.SystemInfo
import oshi.hardware.HWDiskStore
import oshi.software.os.OSProcess
import oshi.util.ExecutingCommand

private fun Double.percentOrNull() = takeIf { it.isFinite() && it >= 0 }?.let { (it * 100).coerceAtMost(100.0) }

internal fun rate(current: Long, previous: Long?, seconds: Double): Double? =
    if (previous == null || current < previous || seconds <= 0) null else (current - previous) / seconds

internal fun macPhysicalDisks(output: List<String>): Set<String> =
    output.filter { it.startsWith("/dev/disk") }.map { it.substringBefore(' ').removePrefix("/dev/") }.toSet()

// Some Apple Silicon voltage-state tables (M4 and later) report kHz, others report Hz.
internal fun frequencyHz(value: Long, appleSilicon: Boolean): Long =
    if (appleSilicon && value in 100_000L..20_000_000L) value * 1000 else value

/** One sampler per machine. OSHI tick counters must be compared to the same processor's last sample. */
class SystemSampler {
    private val info = SystemInfo()
    private val hw = info.hardware
    private val os = info.operatingSystem
    private val cpu = hw.processor
    private val macOS = SystemInfo.getCurrentPlatform() == PlatformEnum.MACOS
    private val appleSilicon = macOS && cpu.processorIdentifier.name.startsWith("Apple ")
    private var systemTicks: LongArray? = null
    private var coreTicks: Array<LongArray>? = null
    private var previousProcesses = emptyMap<Int, OSProcess>()
    private var previousNetwork = emptyMap<String, NetworkInfo>()
    private var lastNetworkTime = System.nanoTime()
    private val graphics by lazy {
        runCatching { hw.graphicsCards.map { it.name }.distinct() }.getOrDefault(emptyList())
    }
    private var previousDisks = emptyMap<String, Counters>()
    private var knownDevices = emptySet<String>()
    private var physicalDevices = emptySet<String>()
    private data class Counters(val time: Long, val read: Long, val write: Long)

    fun sample(): SystemStatus {
        val load = systemTicks?.let { cpu.getSystemCpuLoadBetweenTicks(it).percentOrNull() }
        val cores = coreTicks?.takeIf { it.size == cpu.logicalProcessorCount }
            ?.let { cpu.getProcessorCpuLoadBetweenTicks(it).map { value -> value.percentOrNull() } }
            ?: List(cpu.logicalProcessorCount) { null }
        systemTicks = cpu.systemCpuLoadTicks
        coreTicks = cpu.processorCpuLoadTicks

        val memory = hw.memory
        val swap = runCatching { memory.virtualMemory.let { it.swapTotal to it.swapUsed } }.getOrNull()
        val tasks = os.processes
        val processes = tasks.map { process ->
            val before = previousProcesses[process.processID]?.takeIf { it.startTime == process.startTime }
            val usage = before?.let { (process.getProcessCpuLoadBetweenTicks(it) / cpu.logicalProcessorCount).percentOrNull() }
            ProcessInfo(process.processID, process.name, usage, process.residentSetSize, process.threadCount)
        }
        previousProcesses = tasks.associateBy { it.processID }
        // Keep the leaders of both rankings without exporting every process on the machine.
        val leaders = (processes.sortedByDescending { it.memory }.take(20) +
            processes.filter { it.cpu != null }.sortedByDescending { it.cpu }.take(20)).distinctBy { it.pid }

        return SystemStatus(
            timestamp = System.currentTimeMillis(),
            os = listOf(os.family, os.versionInfo.version).filter { it.isNotBlank() }.joinToString(" "),
            cpu = cpu.processorIdentifier.name.trim().takeUnless { it.isEmpty() || it == "-" || it.equals("unknown", true) }
                ?: System.getProperty("os.arch"),
            physicalCores = cpu.physicalProcessorCount,
            coreLoads = cores,
            cpuLoad = load,
            frequencies = runCatching { cpu.currentFreq.map { frequencyHz(it, appleSilicon) } }.getOrDefault(emptyList()),
            maxFrequency = runCatching { frequencyHz(cpu.maxFreq, appleSilicon).takeIf { it > 0 } }.getOrNull(),
            temperature = runCatching { hw.sensors.cpuTemperature.takeIf { it in 1.0..150.0 } }.getOrNull(),
            voltage = runCatching { hw.sensors.cpuVoltage.takeIf { it.isFinite() && it > 0 } }.getOrNull(),
            fans = runCatching { hw.sensors.fanSpeeds.filter { it > 0 } }.getOrDefault(emptyList()),
            uptime = os.systemUptime,
            totalMemory = memory.total,
            availableMemory = memory.available.coerceIn(0L, memory.total),
            swapTotal = swap?.first,
            swapUsed = swap?.second,
            processCount = tasks.size,
            threads = os.threadCount,
            processes = leaders,
            volumes = volumes(),
            disks = disks(),
            networks = networks(),
            graphics = graphics,
            battery = runCatching { hw.powerSources.firstOrNull()?.remainingCapacityPercent?.percentOrNull() }.getOrNull()
        )
    }

    private fun volumes(): List<VolumeInfo> = runCatching {
        os.fileSystem.getFileStores(true)
            .filter { it.totalSpace > 0 && !it.mount.startsWith("/System/Volumes/") &&
                !it.mount.startsWith("/etc/") && !(it.type == "apfs" && it.mount == "/Volumes/Recovery") }
            .sortedByDescending { it.totalSpace }
            .map { VolumeInfo(it.mount, it.type, it.totalSpace, it.usableSpace.coerceIn(0L, it.totalSpace)) }
    }.getOrDefault(emptyList())

    private fun physicalStores(): List<HWDiskStore> {
        val stores = hw.diskStores.filter { it.size > 0 && !it.name.substringAfterLast('/').startsWith("loop") }
        if (!macOS) return stores

        // APFS exposes the same counters on a physical disk and its synthesized container.
        val names = stores.map { it.name }.toSet()
        if (knownDevices != names) {
            physicalDevices = macPhysicalDisks(ExecutingCommand.runNative(arrayOf("/usr/sbin/diskutil", "list", "physical")))
            knownDevices = names
        }
        return stores.filter { it.name in physicalDevices }
    }

    private fun disks(): List<DiskInfo> = runCatching {
        val stores = physicalStores()
        val now = System.nanoTime()
        val counters = mutableMapOf<String, Counters>()
        stores.map { disk ->
            val serial = disk.serial?.trim()?.takeUnless { it.isEmpty() || it.equals("unknown", true) }
            val key = "${disk.name}:${disk.size}:$serial"
            val prev = previousDisks[key]
            // OSHI returns zeroes for devices without I/O counters.
            if (disk.readBytes > 0 || disk.writeBytes > 0) {
                counters[key] = Counters(now, disk.readBytes, disk.writeBytes)
            }
            val seconds = if (prev != null) (now - prev.time) / 1e9 else 0.0
            DiskInfo(disk.name, disk.model, serial, disk.size,
                rate(disk.readBytes, prev?.read, seconds), rate(disk.writeBytes, prev?.write, seconds))
        }.also { previousDisks = counters }
    }.getOrDefault(emptyList())

    private fun networks(): List<NetworkInfo> {
        val now = System.nanoTime()
        val seconds = (now - lastNetworkTime) / 1e9
        val result = runCatching {
            hw.networkIFs.filter { it.bytesRecv > 0 || it.bytesSent > 0 || it.getIPv4addr().isNotEmpty() }.map { nic ->
                val prev = previousNetwork[nic.name]
                NetworkInfo(nic.name, nic.speed.takeIf { it > 0 }, nic.bytesRecv, nic.bytesSent,
                    rate(nic.bytesRecv, prev?.received, seconds), rate(nic.bytesSent, prev?.sent, seconds),
                    nic.inErrors + nic.outErrors)
            }.sortedByDescending { it.received + it.sent }
        }.getOrDefault(emptyList())
        lastNetworkTime = now
        previousNetwork = result.associateBy { it.name }
        return result
    }
}
