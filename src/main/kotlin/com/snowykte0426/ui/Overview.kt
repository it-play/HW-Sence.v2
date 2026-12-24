package com.snowykte0426.ui

import com.snowykte0426.model.SamplePoint
import com.snowykte0426.model.SystemStatus
import com.snowykte0426.ui.design.*
import com.snowykte0426.util.*
import kotlinx.html.*

// Each specification drives the sidebar preview, detail plot and comparison view.
private val cpu = Trace("cpu", "CPU", Scale.PERCENT, "cpu")
private val memory = Trace("memory", "메모리", Scale.BYTES, "memory")
private val traffic = Trace("traffic", "네트워크", Scale.RATE, "download", "upload")
private val disk = Trace("io", "디스크", Scale.RATE, "read", "write")

private fun totalRate(inbound: Double?, outbound: Double?): String =
    speed(listOfNotNull(inbound, outbound).takeIf { it.isNotEmpty() }?.sum())

internal fun FlowContent.devices(s: SystemStatus, point: SamplePoint?) {
    nav("devices") {
        attributes["aria-label"] = "장치 선택"
        deviceLink("overview", cpu, percent(s.cpuLoad))
        deviceLink("memory", memory, percent(ratio(s.totalMemory - s.availableMemory, s.totalMemory)))
        deviceLink("disk", disk, totalRate(point?.read, point?.write))
        deviceLink("network", traffic, totalRate(point?.download, point?.upload))
    }
}

internal fun FlowContent.historyPanel(s: SystemStatus, point: SamplePoint?) {
    section("history") {
        attributes["data-memory-total"] = s.totalMemory.toString()
        historyChart(cpu) {
            reading("사용률", percent(s.cpuLoad), cpu.first)
            reading("구간 평균", UNKNOWN, elementId = "average")
            reading("구간 최대", UNKNOWN, elementId = "peak")
        }
        historyChart(memory) {
            val used = s.totalMemory - s.availableMemory
            reading("사용 중", size(used), memory.first)
            reading("전체 용량", size(s.totalMemory))
            reading("사용률", percent(ratio(used, s.totalMemory)), "memoryPercent")
        }
        historyChart(disk) {
            ratePair(disk, "읽기" to speed(point?.read), "쓰기" to speed(point?.write))
        }
        historyChart(traffic) {
            ratePair(traffic, "수신" to speed(point?.download), "송신" to speed(point?.upload))
        }
    }
}

internal fun FlowContent.corePanel(s: SystemStatus) {
    panel("코어별 사용률", action = {
        span("muted") { +"물리 ${s.physicalCores}개 / 논리 ${s.coreLoads.size}개" }
    }) {
        div("core-grid") {
            s.coreLoads.forEachIndexed { i, load ->
                coreChart(i, percent(load), "코어 $i · ${frequency(s.frequencies.getOrNull(i))}")
            }
        }
    }
}

internal fun FlowContent.memoryPanel(s: SystemStatus) {
    div("memory-detail-panel") {
        panel("물리 메모리") {
            val used = s.totalMemory - s.availableMemory
            facts("사용 중" to size(used), "사용 가능" to size(s.availableMemory), "전체" to size(s.totalMemory))
            meter("메모리 사용률", ratio(used, s.totalMemory))
        }
        panel("스왑 메모리") {
            if (s.swapTotal == 0L) p("muted") { +"할당 없음" }
            else {
                facts("사용 중" to size(s.swapUsed), "전체" to size(s.swapTotal))
                if (s.swapTotal != null && s.swapUsed != null) meter("스왑 사용률", ratio(s.swapUsed, s.swapTotal))
            }
        }
    }
}

internal fun FlowContent.topProcesses(s: SystemStatus, byCpu: Boolean) {
    val leaders = if (byCpu) s.processes.filter { it.cpu != null }.sortedByDescending { it.cpu }
        else s.processes.sortedByDescending { it.memory }
    val sortKey = if (byCpu) "#processes-cpu" else "#processes"
    panel(if (byCpu) "CPU 상위 프로세스" else "메모리 상위 프로세스", action = {
        a(href = sortKey, classes = "more") { +"프로세스 보기" }
    }) {
        val empty = if (byCpu && s.cpuLoad == null) "프로세스별 CPU 사용률을 측정하고 있습니다." else "조회 가능한 프로세스가 없습니다."
        dataTable("프로세스", "CPU", "메모리", rows = leaders.take(6), style = TableStyle.COMPACT, emptyMessage = empty,
            metrics = mapOf(1 to cpu.key, 2 to memory.key), descending = if (byCpu) cpu.key else memory.key) {
            listOf(it.name, percent(it.cpu), size(it.memory))
        }
    }
}
