package com.snowykte0426.ui.design

import kotlinx.html.*

internal fun FlowContent.panel(
    title: String,
    classes: String = "",
    action: FlowContent.() -> Unit = {},
    content: FlowContent.() -> Unit
) {
    section("panel $classes".trimEnd()) {
        div("panel-title") {
            h2 { +title }
            action()
        }
        content()
    }
}

internal fun FlowContent.facts(vararg entries: Pair<String, String>) {
    dl("facts") {
        entries.forEach { (label, value) ->
            dt { +label }
            dd { +value }
        }
    }
}

internal fun FlowContent.meter(label: String, value: Double?) {
    if (value == null || !value.isFinite()) return
    meter(classes = "meter") {
        attributes["aria-label"] = label
        attributes["min"] = "0"
        attributes["max"] = "100"
        attributes["value"] = value.coerceIn(0.0, 100.0).toString()
    }
}

internal enum class TableStyle(val css: String) { STANDARD("data-table"), COMPACT("data-table compact") }

internal fun <T> FlowContent.dataTable(
    vararg columns: String,
    rows: List<T>,
    key: String? = null,
    style: TableStyle = TableStyle.STANDARD,
    emptyMessage: String = "조회 가능한 장치가 없습니다.",
    metrics: Map<Int, String> = emptyMap(),
    descending: String? = null,
    rowAttributes: TR.(T) -> Unit = {},
    cells: (T) -> List<String>
) {
    if (rows.isEmpty()) {
        p("muted") { +emptyMessage }
        return
    }
    div("table-wrap") {
        table(classes = style.css) {
            if (key != null) id = key
            if (descending != null) attributes["data-ranking"] = descending
            thead {
                tr {
                    columns.forEachIndexed { i, label ->
                        th {
                            attributes["scope"] = "col"
                            metrics[i]?.let { metric ->
                                attributes["data-metric"] = metric
                                if (metric == descending) attributes["aria-sort"] = "descending"
                            }
                            +label
                        }
                    }
                }
            }
            tbody {
                rows.forEach { item ->
                    tr {
                        rowAttributes(item)
                        cells(item).forEachIndexed { i, value ->
                            td {
                                metrics[i]?.let { attributes["data-metric"] = it }
                                if (i == 0 && style == TableStyle.COMPACT) title = value
                                +value
                            }
                        }
                    }
                }
            }
        }
    }
}
