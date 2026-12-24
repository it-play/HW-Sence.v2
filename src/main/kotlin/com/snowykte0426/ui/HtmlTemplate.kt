package com.snowykte0426.ui

import com.snowykte0426.config.DASHBOARD_PATH
import com.snowykte0426.model.MonitoringWarning
import com.snowykte0426.model.Report
import com.snowykte0426.model.Source
import com.snowykte0426.ui.design.*
import com.snowykte0426.util.percent
import com.snowykte0426.util.ratio
import com.snowykte0426.util.uptime
import kotlinx.html.*
import tools.jackson.databind.json.JsonMapper

private val pages = mapOf(
    "overview" to "성능", "compare" to "지표 비교", "processes" to "프로세스", "hardware" to "하드웨어"
)

internal fun HTML.dashboard(report: Report, authenticated: Boolean) {
    lang = "ko"
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        title("HW-Sence | 시스템 모니터")
        base { href = "$DASHBOARD_PATH/" }
        link(rel = "icon", type = "image/x-icon", href = "static/image/favicon.ico")
        link(rel = "apple-touch-icon", href = "static/image/hw-sence.png")
        link(rel = "stylesheet", href = "static/css/tokens.css")
        link(rel = "stylesheet", href = "static/css/system.css")
        link(rel = "stylesheet", href = "static/css/components.css")
        link(rel = "stylesheet", href = "static/css/styles.css")
        script(src = "static/js/chart-kit.js") { defer = true }
        script(src = "static/js/charts.js") { defer = true }
        script(src = "static/js/main.js") { defer = true }
    }
    body {
        attributes["data-page"] = "overview"
        header("topbar") {
            div("shell") {
                a(href = "#overview", classes = "brand") {
                    img(src = "static/image/hw-sence.svg", alt = "")
                    +"HW-Sence"
                }
                navigation("시스템 모니터", pages)
                div("actions") {
                    liveStatus()
                    selectControl("interval", "자동 새로고침 간격",
                        "2" to "2초마다", "5" to "5초마다", "10" to "10초마다", "0" to "일시 정지")
                    iconButton("refresh", "지금 새로고침", Icon.REFRESH)
                }
                div("tools") {
                    iconButton("theme", "다크 모드", Icon.MOON, Icon.SUN)
                    iconLink("https://github.com/it-play/HW-Sence.v2", "GitHub 저장소", Icon.GITHUB)
                    if (authenticated) {
                        form(action = "logout", method = FormMethod.post) {
                            iconButton("logout", "로그아웃", Icon.LOGOUT, type = ButtonType.submit)
                        }
                    }
                }
            }
        }
        main("shell") {
            notice("", "connection-error")
            div { renderReport(report) }
        }
    }
}

internal fun DIV.renderReport(report: Report) {
    id = "report"
    attributes["data-time"] = report.status?.timestamp?.toString().orEmpty()
    attributes["data-series"] = JsonMapper.shared().writeValueAsString(report.history)
    report.status?.let {
        attributes["data-cpu-used"] = it.cpuLoad?.toString().orEmpty()
        attributes["data-mem-used"] = ratio(it.totalMemory - it.availableMemory, it.totalMemory)?.toString().orEmpty()
    }
    if (report.warning != null) {
        attributes["data-warning"] = "true"
        val message = when (report.warning) {
            MonitoringWarning.HOST_UNAVAILABLE -> "호스트 수집기와 공유 폴더를 확인하세요."
            MonitoringWarning.SYSTEM_UNAVAILABLE -> "시스템 정보를 읽지 못했습니다."
            MonitoringWarning.STALE_SAMPLE -> "측정값이 오래되었습니다. 수집기와 시스템 시각을 확인하세요."
        }
        notice(if (report.status != null) "$message 마지막으로 받은 값을 표시합니다." else message)
    }
    val s = report.status ?: return
    if (report.source == Source.DOCKER) {
        notice("Docker에서 보이는 Linux 환경의 수치입니다. 실제 호스트를 보려면 호스트 수집기를 연결하세요.")
    }
    div("workspace") {
        aside {
            div("machine") {
                span {
                    +when (report.source) {
                        Source.LOCAL -> "로컬"
                        Source.HOST -> "호스트"
                        Source.DOCKER -> "Docker 환경"
                    }
                }
                strong { +s.os }
            }
            devices(s, report.history.lastOrNull())
            div("system-summary") {
                val rows = listOfNotNull(
                    "프로세스" to s.processCount.toString(),
                    "스레드" to s.threads.toString(),
                    "가동 시간" to uptime(s.uptime),
                    s.battery?.let { "배터리" to percent(it) }
                )
                facts(*rows.toTypedArray())
            }
        }
        div("content") {
            div("content-title") {
                h1 { id = "title"; +"CPU" }
                span("model") { +s.cpu }
                time("cursor-time") { attributes["aria-live"] = "polite" }
                choiceGroup("range", "그래프 표시 구간", "60" to "1분", "180" to "3분", "300" to "5분")
            }
            historyPanel(s, report.history.lastOrNull())
            div("view cpu-detail") {
                corePanel(s)
                topProcesses(s, byCpu = true)
            }
            div("view memory-detail") {
                memoryPanel(s)
                topProcesses(s, byCpu = false)
            }
            div("view io-detail") { diskPanels(s) }
            div("view network") { networkPanel(s.networks) }
            div("view processes") { processPanel(s) }
            div("view hardware") { hardwarePanels(s, report.container) }
        }
    }
}
