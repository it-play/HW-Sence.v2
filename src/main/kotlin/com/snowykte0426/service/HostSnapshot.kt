package com.snowykte0426.service

import com.snowykte0426.model.ContainerInfo
import com.snowykte0426.model.SystemStatus
import io.vaxcer.web.json.defaultJsonMapper
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.io.path.readText

internal const val SAMPLE_INTERVAL_MS = 2_000L
internal const val MAX_AGE_MS = 15_000L

object HostSnapshot {
    private val logger = LoggerFactory.getLogger(HostSnapshot::class.java)
    private val json = defaultJsonMapper()
    private const val MAX_BYTES = 2 * 1024 * 1024

    fun collect(directory: Path) {
        Files.createDirectories(directory)
        val sampler = SystemSampler()
        logger.info("Starting HW-Sence host collector, writing to {} every {} ms",
            directory.toAbsolutePath().resolve("status.json"), SAMPLE_INTERVAL_MS)
        while (true) {
            try {
                write(directory, sampler.sample())
            } catch (e: Exception) {
                logger.warn("Could not update host metrics, retrying", e)
            }
            Thread.sleep(SAMPLE_INTERVAL_MS)
        }
    }

    // Replace atomically inside the mounted directory so readers never see partial JSON.
    internal fun write(directory: Path, sample: SystemStatus) {
        val temp = Files.createTempFile(directory, "status-", ".tmp")
        try {
            Files.write(temp, json.writeValueAsBytes(sample))
            Files.move(temp, directory.resolve("status.json"), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    internal fun read(path: Path): SystemStatus {
        // Docker Desktop may briefly invalidate the old directory entry during a host rename.
        // Read from one open handle, including the size check, and retry a missed rename once.
        val input = try {
            Files.newInputStream(path)
        } catch (_: NoSuchFileException) {
            Thread.sleep(50)
            Files.newInputStream(path)
        }
        val bytes = input.use { it.readNBytes(MAX_BYTES + 1) }
        require(bytes.size in 1..MAX_BYTES)
        return json.readValue(bytes, SystemStatus::class.java)
    }
}

internal fun containerInfo(root: Path = Path.of("/sys/fs/cgroup")): ContainerInfo {
    fun value(v2: String, v1: String): Long? {
        val file = root.resolve(v2).takeIf { Files.exists(it) } ?: root.resolve("memory/$v1")
        return runCatching { file.readText().trim().toLongOrNull() }.getOrNull()
    }
    return ContainerInfo(
        System.getenv("HOSTNAME"),
        value("memory.current", "memory.usage_in_bytes"),
        value("memory.max", "memory.limit_in_bytes")?.takeIf { it in 1 until Long.MAX_VALUE / 2 }
    )
}
