package com.snowykte0426.service

import com.snowykte0426.model.*
import io.vaxcer.core.ApplicationWorker
import io.vaxcer.core.Configuration
import io.vaxcer.core.Service
import io.vaxcer.core.Vaxel
import io.vaxcer.fixedDelayWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Configuration
class MonitoringJobs {
    @Vaxel
    fun sampling(monitor: SystemMonitor): ApplicationWorker =
        fixedDelayWorker("machine-sampling", interval = SAMPLE_INTERVAL_MS.milliseconds,
            initialDelay = SAMPLE_INTERVAL_MS.milliseconds) {
            withContext(Dispatchers.IO) { monitor.refresh() }
        }
}

@Service
class SystemMonitor {
    private val hostFile = System.getenv("HW_SENCE_HOST_FILE")?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
    private val docker = System.getenv("HW_SENCE_CONTAINER") == "true" || Files.exists(Path.of("/.dockerenv"))
    private val source = when {
        hostFile != null -> Source.HOST
        docker -> Source.DOCKER
        else -> Source.LOCAL
    }
    private val sampler by lazy { SystemSampler() }
    private val logger = LoggerFactory.getLogger(javaClass)

    @Volatile
    var report = Report(source, null, emptyList(), null)
        private set

    init {
        logger.info("Starting metrics sampling with source {} and interval {} ms", source, SAMPLE_INTERVAL_MS)
        refresh()
    }

    fun refresh() {
        val container = if (docker) containerInfo() else null
        try {
            val sample = if (hostFile != null) HostSnapshot.read(hostFile) else sampler.sample()
            val next = nextReport(report, sample, container, System.currentTimeMillis())
            if (next.warning != report.warning) {
                if (next.warning == null) logger.info("Metrics sampling resumed for {}", source)
                else logger.warn("The {} sample timestamp is outside the allowed time window", source)
            }
            report = next
        } catch (e: Exception) {
            val error = if (source == Source.HOST) MonitoringWarning.HOST_UNAVAILABLE else MonitoringWarning.SYSTEM_UNAVAILABLE
            if (report.warning != error) logger.warn("Could not read {} metrics", source, e)
            report = report.copy(container = container, warning = error)
        }
    }
}

internal fun nextReport(previous: Report, sample: SystemStatus, container: ContainerInfo?, now: Long): Report {
    if (now - sample.timestamp !in -MAX_AGE_MS..MAX_AGE_MS) {
        return previous.copy(status = sample, container = container, warning = MonitoringWarning.STALE_SAMPLE)
    }
    val last = previous.history.lastOrNull()
    val history = when {
        last == null || sample.timestamp - last.time !in 0..MAX_AGE_MS -> emptyList()
        else -> previous.history.filter { it.time >= sample.timestamp - 300_000 && it.time < sample.timestamp }
    }
    val point = SamplePoint(
        sample.timestamp, sample.cpuLoad, sample.totalMemory - sample.availableMemory,
        sample.networks.sumAvailable { it.download }, sample.networks.sumAvailable { it.upload },
        sample.disks.sumAvailable { it.read }, sample.disks.sumAvailable { it.write },
        sample.coreLoads.map { it?.roundToInt() }
    )
    return Report(previous.source, sample, history + point, container)
}

private fun <T> List<T>.sumAvailable(value: (T) -> Double?) =
    mapNotNull(value).takeIf { it.isNotEmpty() }?.sum()
