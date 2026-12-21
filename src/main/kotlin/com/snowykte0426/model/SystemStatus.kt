package com.snowykte0426.model

// JSON contract shared by the native collector and the web server. Sizes are bytes, rates bytes/s.
data class SystemStatus(
    val timestamp: Long,
    val os: String,
    val cpu: String,
    val physicalCores: Int,
    val coreLoads: List<Double?>,
    val cpuLoad: Double?,
    val frequencies: List<Long>,
    val maxFrequency: Long?,
    val temperature: Double?,
    val voltage: Double?,
    val fans: List<Int>,
    val uptime: Long,
    val totalMemory: Long,
    val availableMemory: Long,
    val swapTotal: Long?,
    val swapUsed: Long?,
    val processCount: Int,
    val threads: Int,
    val processes: List<ProcessInfo>,
    val volumes: List<VolumeInfo>,
    val disks: List<DiskInfo>,
    val networks: List<NetworkInfo>,
    val graphics: List<String>,
    val battery: Double?
)

data class ProcessInfo(val pid: Int, val name: String, val cpu: Double?, val memory: Long, val threads: Int)
data class VolumeInfo(val mount: String, val type: String, val total: Long, val available: Long)
data class DiskInfo(
    val name: String, val model: String, val serial: String?, val size: Long,
    val read: Double?, val write: Double?
)
data class NetworkInfo(
    val name: String, val speed: Long?, val received: Long, val sent: Long,
    val download: Double?, val upload: Double?, val errors: Long
)

data class SamplePoint(
    val time: Long, val cpu: Double?, val memory: Long,
    val download: Double?, val upload: Double?, val read: Double?, val write: Double?,
    val cores: List<Int?>
)
data class ContainerInfo(val name: String?, val memory: Long?, val limit: Long?)
enum class Source { LOCAL, DOCKER, HOST }
enum class MonitoringWarning { HOST_UNAVAILABLE, SYSTEM_UNAVAILABLE, STALE_SAMPLE }

data class Report(
    val source: Source,
    val status: SystemStatus?,
    val history: List<SamplePoint>,
    val container: ContainerInfo?,
    val warning: MonitoringWarning? = null
)
