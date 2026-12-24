package com.snowykte0426

import com.snowykte0426.model.*
import com.snowykte0426.service.*
import com.snowykte0426.ui.renderReport
import com.snowykte0426.util.frequency
import kotlinx.html.div
import kotlinx.html.stream.createHTML
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlin.io.path.createDirectory
import kotlin.io.path.writeText

class MonitoringTest {
    private val empty = Report(Source.HOST, null, emptyList(), null)
    private val sample = SystemStatus(
        timestamp = 1_000_000L, os = "macOS", cpu = "Apple M4", physicalCores = 2,
        coreLoads = listOf(10.0, 20.0), cpuLoad = 15.0, frequencies = emptyList(),
        maxFrequency = null, temperature = null, voltage = null, fans = emptyList(), uptime = 42,
        totalMemory = 8_192, availableMemory = 6_144, swapTotal = 0, swapUsed = 0,
        processCount = 1, threads = 3,
        processes = listOf(ProcessInfo(42, "<script>alert(1)</script>", null, 1024, 3)),
        volumes = emptyList(), disks = listOf(DiskInfo("disk0", "SSD", null, 1024, 64.0, 0.0)),
        networks = listOf(
            NetworkInfo("eth0", null, 100, 50, 7.0, 3.0, 0),
            NetworkInfo("eth1", null, 100, 50, 2.0, 1.0, 0)
        ),
        graphics = emptyList(), battery = null
    )

    @Test
    fun `the host collector replaces one complete JSON snapshot at a time`(@TempDir dir: Path) {
        val file = dir.resolve("status.json")
        assertThrows(NoSuchFileException::class.java) { HostSnapshot.read(file) }
        file.writeText(" ".repeat(2_097_153))
        assertThrows(IllegalArgumentException::class.java) { HostSnapshot.read(file) }
        file.writeText("{")
        assertThrows(Exception::class.java) { HostSnapshot.read(file) }
        HostSnapshot.write(dir, sample)
        assertEquals(sample, HostSnapshot.read(file))
        val updated = sample.copy(timestamp = sample.timestamp + 2000, cpuLoad = null)
        HostSnapshot.write(dir, updated)
        assertEquals(updated, HostSnapshot.read(file))
        assertEquals(listOf("status.json"), dir.toFile().list()?.toList())
    }

    @Test
    fun `history retains five minutes and uses the measurement clock`() {
        var report = empty
        for (i in 0..155) {
            val s = sample.copy(timestamp = sample.timestamp + i * 2_000L)
            report = nextReport(report, s, null, s.timestamp + 50)
            report = nextReport(report, s, null, s.timestamp + 75)
        }
        assertEquals(151, report.history.size)
        assertEquals(300_000L, report.history.last().time - report.history.first().time)
        val point = report.history.last()
        assertEquals(2048L, point.memory)
        assertEquals(listOf(10, 20), point.cores)
        assertEquals(9.0, point.download)
        assertEquals(4.0, point.upload)
        assertEquals(64.0, point.read)
        assertEquals(0.0, point.write)
    }

    @Test
    fun `stale or future timestamps warn and a long gap starts a fresh graph`() {
        val time = sample.timestamp
        val first = nextReport(empty, sample, null, time)
        val stale = nextReport(first, sample, null, time + MAX_AGE_MS + 1)
        assertNotNull(stale.warning)
        assertNotNull(nextReport(first, sample, null, time - MAX_AGE_MS - 1).warning)
        assertEquals(first.history, stale.history)
        assertEquals(Source.HOST, stale.source)
        assertTrue(render(stale).contains("마지막으로 받은 값"))
        val now = time + 30_000
        val restored = nextReport(stale, sample.copy(timestamp = now, networks = emptyList()), null, now)
        assertNull(restored.warning)
        assertEquals(now, restored.history.single().time)
        assertNull(restored.history.single().download)
    }

    @Test
    fun `unavailable host is not presented as a healthy local machine and names are escaped`() {
        val unavailable = render(empty.copy(warning = MonitoringWarning.HOST_UNAVAILABLE))
        assertTrue(unavailable.contains("호스트 수집기"))
        assertFalse(unavailable.contains("사용량 추이"))
        val html = render(nextReport(empty, sample, null, sample.timestamp))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("기준 주파수"))
        assertEquals(2, Regex("data-core=").findAll(html).count())
        assertEquals(4, Regex("data-preview=").findAll(html).count())
        assertTrue(html.contains("href=\"#processes-cpu\""))
    }

    @Test
    fun `rates distinguish zero traffic from startup counter resets and invalid intervals`() {
        assertNull(rate(42, null, 2.0))
        assertNull(rate(1, 42, 2.0))
        assertNull(rate(42, 12, 0.0))
        assertEquals(0.0, rate(42, 42, 2.0))
        assertEquals(12.0, rate(42, 12, 2.5))
    }

    @Test
    fun `mac physical disk headers exclude partitions and frequency units are normalized once`() {
        val names = macPhysicalDisks(listOf("/dev/disk0 (internal, physical):", "  1: Apple_APFS disk0s1",
            "/dev/disk4 (external, physical):"))
        assertEquals(setOf("disk0", "disk4"), names)
        assertEquals("4.51 GHz", frequency(frequencyHz(4_512_000, true)))
        assertEquals(3_228_000_000, frequencyHz(3_228_000_000, true))
        assertEquals(4_512_000L, frequencyHz(4_512_000, false))
        assertEquals("—", frequency(frequencyHz(-1, true)))
    }

    @Test
    fun `cgroup v2 and v1 limits handle both finite and unlimited containers`(@TempDir root: Path) {
        assertNull(containerInfo(root).memory)
        val memory = root.resolve("memory").createDirectory()
        memory.resolve("memory.usage_in_bytes").writeText("512")
        memory.resolve("memory.limit_in_bytes").writeText("9223372036854771712")
        assertNull(containerInfo(root).limit)
        assertEquals(512L, containerInfo(root).memory)
        memory.resolve("memory.limit_in_bytes").writeText("2048")
        assertEquals(2048L, containerInfo(root).limit)
        root.resolve("memory.current").writeText("1024\n")
        root.resolve("memory.max").writeText("max")
        assertEquals(1024L, containerInfo(root).memory)
        assertNull(containerInfo(root).limit)
        root.resolve("memory.max").writeText("4096")
        assertEquals(4096L, containerInfo(root).limit)
    }

    private fun render(report: Report) = createHTML().div { renderReport(report) }
}
