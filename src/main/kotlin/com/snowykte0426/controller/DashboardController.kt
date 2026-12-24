package com.snowykte0426.controller

import com.snowykte0426.service.SystemMonitor
import com.snowykte0426.ui.dashboard
import com.snowykte0426.ui.renderReport
import io.vaxcer.web.annotation.Blocking
import io.vaxcer.web.annotation.Controller
import io.vaxcer.web.annotation.GetMapping
import io.vaxcer.web.annotation.Produces
import io.vaxcer.web.http.MediaType
import io.vaxcer.web.http.ResponseEntity
import kotlinx.html.div
import kotlinx.html.html
import kotlinx.html.stream.createHTML

@Controller
@Blocking
@Produces(MediaType.TEXT_HTML)
class DashboardController(private val monitor: SystemMonitor) {
    @GetMapping("/")
    fun page() = htmlResponse("<!DOCTYPE html>\n" + createHTML(prettyPrint = false).html {
        dashboard(monitor.report)
    })

    @GetMapping("/live")
    fun live() = htmlResponse(createHTML(prettyPrint = false).div { renderReport(monitor.report) })

    private fun htmlResponse(html: String) = ResponseEntity.ok(html).header("Cache-Control", "no-store")
}
