package com.snowykte0426.ui

import com.snowykte0426.model.*
import com.snowykte0426.util.*
import com.snowykte0426.ui.design.*
import kotlinx.html.*

internal fun FlowContent.hardwarePanels(s: SystemStatus, container: ContainerInfo?) {
    panel("프로세서") {
        facts(
            "모델" to s.cpu,
            "코어" to "물리 ${s.physicalCores}개 · 논리 ${s.coreLoads.size}개",
            "최대 주파수" to frequency(s.maxFrequency),
            "CPU 온도" to (s.temperature?.let { "${number(it)} °C" } ?: UNKNOWN),
            "전압" to (s.voltage?.let { "${number(it)} V" } ?: UNKNOWN),
            "팬 속도" to (s.fans.joinToString { "$it RPM" }.ifEmpty { UNKNOWN })
        )
    }
    panel("시스템 정보") {
        facts(
            "운영체제" to s.os,
            "가동 시간" to uptime(s.uptime),
            "메모리 사용 가능 / 전체" to "${size(s.availableMemory)} / ${size(s.totalMemory)}",
            "스왑 사용 중 / 전체" to (if (s.swapTotal == 0L) "할당 없음" else "${size(s.swapUsed)} / ${size(s.swapTotal)}"),
            "그래픽" to s.graphics.joinToString().ifEmpty { UNKNOWN },
            "배터리" to percent(s.battery),
            "프로세스 / 스레드" to "${s.processCount} / ${s.threads}"
        )
    }
    if (container != null) panel("Docker 컨테이너", "wide") {
        facts(
            "컨테이너 호스트명" to (container.name ?: UNKNOWN),
            "메모리 사용량" to size(container.memory),
            "메모리 제한" to (container.limit?.let(::size) ?: "제한 없음 또는 미지원")
        )
    }
    panel("논리 코어", "wide") {
        val frequencyLabel = if (s.cpu.startsWith("Apple ")) "기준 주파수" else "주파수"
        dataTable("코어", "사용률", frequencyLabel, rows = s.coreLoads.indices.toList()) { i ->
            listOf("코어 $i", percent(s.coreLoads[i]), frequency(s.frequencies.getOrNull(i)))
        }
    }
    p("muted wide") { +"— 표시는 운영체제나 장치에서 값을 제공하지 않는 항목입니다." }
}

internal fun FlowContent.diskPanels(s: SystemStatus) {
    panel("파일 시스템", "wide") {
        dataTable("마운트 경로", "유형", "사용 중", "사용 가능", "전체", "사용률", rows = s.volumes) {
            val used = it.total - it.available
            listOf(it.mount, it.type, size(used), size(it.available), size(it.total), percent(ratio(used, it.total)))
        }
    }
    panel("물리 디스크", "wide") {
        dataTable("장치", "모델", "일련번호", "용량", "읽기", "쓰기", rows = s.disks) {
            listOf(it.name, it.model, it.serial ?: UNKNOWN, size(it.size), speed(it.read), speed(it.write))
        }
    }
}

internal fun FlowContent.networkPanel(networks: List<NetworkInfo>) {
    panel("네트워크 인터페이스") {
        dataTable("이름", "수신 속도", "송신 속도", "누적 수신", "누적 송신", "링크 속도", "오류",
            rows = networks) {
            listOf(it.name, speed(it.download), speed(it.upload), size(it.received), size(it.sent),
                it.speed?.let { bits -> "${number(bits / 1e6)} Mbps" } ?: UNKNOWN, it.errors.toString())
        }
        p("muted") { +"트래픽은 표시된 인터페이스의 합계입니다. VPN 사용 시 같은 통신이 중복 집계될 수 있습니다." }
    }
}

internal fun FlowContent.processPanel(s: SystemStatus) {
    panel("프로세스 사용량", action = {
        span("muted") { +"전체 ${s.processCount}개 · 스레드 ${s.threads}개" }
    }) {
        p("muted") { +"CPU와 메모리 사용량 상위 20개씩을 중복 없이 표시합니다. CPU는 전체 논리 코어 기준입니다." }
        choiceGroup("sort", "프로세스 정렬", "memory" to "메모리순", "cpu" to "CPU순")
        dataTable("프로세스", "PID", "CPU", "메모리", "스레드", rows = s.processes, key = "tasks",
            metrics = mapOf(2 to "cpu", 3 to "memory"), descending = "memory",
            emptyMessage = "조회 가능한 프로세스가 없습니다.", rowAttributes = {
                attributes["data-cpu"] = (it.cpu ?: -1.0).toString()
                attributes["data-memory"] = it.memory.toString()
            }) {
            listOf(it.name, it.pid.toString(), percent(it.cpu), size(it.memory), it.threads.toString())
        }
    }
}
