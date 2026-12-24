package com.snowykte0426.ui.design

import kotlinx.html.*

internal enum class Scale(val key: String) { PERCENT("percent"), BYTES("bytes"), RATE("rate") }

internal data class Trace(
    val key: String, val label: String, val scale: Scale, val first: String, val second: String? = null
)

private fun CANVAS.series(trace: Trace) {
    attributes["data-fields"] = listOfNotNull(trace.first, trace.second).joinToString(" ")
    attributes["data-scale"] = trace.scale.key
}

internal fun FlowContent.deviceLink(page: String, trace: Trace, reading: String) {
    a(href = "#$page", classes = "device") {
        attributes["data-metric"] = trace.key
        if (trace.second != null) {
            title = "${trace.label} 양방향 합계"
            attributes["aria-label"] = "$title $reading"
        }
        canvas {
            series(trace)
            attributes["data-preview"] = trace.key
            attributes["aria-hidden"] = "true"
        }
        span { b { +trace.label }; small { +reading } }
    }
}

internal fun FlowContent.historyChart(trace: Trace, readings: FlowContent.() -> Unit) {
    div("trace ${trace.key}") {
        attributes["data-metric"] = trace.key
        div("readings") {
            h3 { +trace.label }
            readings()
        }
        div("plot") {
            canvas {
                id = "trace-${trace.key}"
                series(trace)
                attributes["tabindex"] = "0"
                attributes["data-trace"] = trace.key
                attributes["role"] = "img"
                attributes["aria-label"] = "${trace.label} 추이. 좌우 방향키로 측정 시각 이동"
            }
        }
    }
}

internal fun FlowContent.reading(label: String, value: String, field: String? = null, elementId: String? = null) {
    div("stat") {
        span { +label }
        strong {
            if (field != null) attributes["data-value"] = field
            if (elementId != null) id = elementId
            +value
        }
    }
}

internal fun FlowContent.ratePair(trace: Trace, first: Pair<String, String>, second: Pair<String, String>) {
    val keys = listOf(trace.first, requireNotNull(trace.second))
    listOf(first, second).forEachIndexed { i, (label, value) ->
        div("stat rate") {
            span { +label }
            strong { attributes["data-value"] = keys[i]; +value }
        }
    }
}

internal fun FlowContent.coreChart(index: Int, reading: String, description: String) {
    div("core") {
        attributes["data-metric"] = "cpu"
        title = description
        div {
            span { +"코어 $index" }
            b { +reading }
        }
        canvas {
            attributes["data-core"] = index.toString()
            attributes["aria-label"] = "코어 $index 사용률 추이"
            attributes["role"] = "img"
        }
    }
}
