package com.snowykte0426

import com.snowykte0426.ui.design.*
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.stream.createHTML
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DesignSystemTest {
    private fun asset(path: String) = requireNotNull(javaClass.getResource("/static/$path")).readText()
    private fun html(content: FlowContent.() -> Unit) = createHTML(prettyPrint = false).div { content() }

    @Test
    fun cssAndCanvasUseDefinedTokens() {
        val tokens = asset("css/tokens.css")
        val consumers = listOf("system", "components", "styles").joinToString("\n") { asset("css/$it.css") }
        val paint = asset("js/chart-kit.js") + asset("js/charts.js")
        val definitions = Regex("""(--[\w-]+)\s*:""").findAll(tokens).map { it.groupValues[1] }.toSet()
        val uses = Regex("""(?:var\(|token\(')(--[\w-]+)""").findAll(tokens + consumers + paint)
            .map { it.groupValues[1] }.toSet()
        assertEquals(emptySet<String>(), uses - definitions)
        assertTrue("--chart-primary" in uses && "--chart-font" in uses)
        assertFalse(Regex("""#[a-fA-F0-9]{3,8}\b|(?:rgb|hsl)a?\(""").containsMatchIn(consumers + paint))
        val rules = consumers.lines().filterNot { it.trimStart().startsWith("@media") }.joinToString("\n")
        assertFalse(Regex("""\d+px\b""").containsMatchIn(rules), "Move fixed dimensions to tokens.css")
    }

    @Test
    fun choiceGroupHasAccessibleLabelAndOneInitialSelection() {
        val buttons = html { choiceGroup("range", "시간 범위", "60" to "1분", "180" to "3분") }
        assertTrue(buttons.contains("aria-label=\"시간 범위\""))
        assertTrue(buttons.contains("data-range=\"180\""))
        assertEquals(1, Regex("aria-pressed=\"true\"").findAll(buttons).count())
        assertEquals(1, Regex("aria-pressed=\"false\"").findAll(buttons).count())
    }

    @Test
    fun bothTableVariantsShareColumnAndEscapingRules() {
        for (style in TableStyle.entries) {
            val table = html {
                dataTable("Name", "Usage", rows = listOf("<unsafe>"), style = style) { listOf(it, "52%") }
            }
            assertEquals(2, Regex("scope=\"col\"").findAll(table).count())
            assertTrue(table.contains("&lt;unsafe&gt;"))
            assertFalse(table.contains("<unsafe>"))
        }
    }

    @Test
    fun oneTraceSpecControlsDevicePreviewAndDetailedChart() {
        val trace = Trace("io", "디스크", Scale.RATE, "read", "write")
        val view = html {
            deviceLink("disk", trace, "60 KiB/s")
            historyChart(trace) { ratePair(trace, "읽기" to "20 KiB/s", "쓰기" to "40 KiB/s") }
        }
        assertEquals(2, Regex("data-fields=\"read write\"").findAll(view).count())
        assertEquals(2, Regex("data-scale=\"rate\"").findAll(view).count())
        assertEquals(2, Regex("data-metric=\"io\"").findAll(view).count())
        assertTrue(view.contains("data-value=\"read\""))
        assertTrue(view.contains("data-value=\"write\""))
    }

    @Test
    fun bothProcessTableSizesIdentifyTheRankedColumnAndItsMetric() {
        for (style in TableStyle.entries) {
            val table = html {
                dataTable("이름", "CPU", "메모리", rows = listOf("sample"), style = style,
                    metrics = mapOf(1 to "cpu", 2 to "memory"), descending = "memory") {
                    listOf(it, "12.5%", "32 MiB")
                }
            }
            assertTrue(table.contains("data-ranking=\"memory\""))
            assertEquals(2, Regex("data-metric=\"memory\"").findAll(table).count())
            assertEquals(1, Regex("aria-sort=\"descending\"").findAll(table).count())
            assertTrue(table.contains("aria-sort=\"descending\">메모리</th>"))
        }
    }

    @Test
    fun meterClampsRangeAndOmitsMissingValues() {
        val result = html {
            meter("available", 110.0)
            meter("unavailable", null)
            meter("invalid", Double.NaN)
        }
        assertTrue(result.contains("value=\"100.0\""))
        assertEquals(1, Regex("<meter ").findAll(result).count())
    }
}
