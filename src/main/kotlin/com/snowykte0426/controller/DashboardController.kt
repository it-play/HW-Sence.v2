package com.snowykte0426.controller

import com.snowykte0426.config.DASHBOARD_PATH
import com.snowykte0426.service.DashboardAccess
import com.snowykte0426.service.SystemMonitor
import com.snowykte0426.ui.dashboard
import com.snowykte0426.ui.loginPage
import com.snowykte0426.ui.renderReport
import io.vaxcer.web.annotation.*
import io.vaxcer.web.http.*
import kotlinx.html.div
import kotlinx.html.html
import kotlinx.html.stream.createHTML

@Controller
@Blocking
@Produces(MediaType.TEXT_HTML)
class DashboardController(private val monitor: SystemMonitor, private val access: DashboardAccess) {
    @GetMapping("/")
    fun page(request: HttpRequest): ResponseEntity<String> {
        if (!access.allowed(request)) return htmlResponse(loginPage())
        return htmlResponse("<!DOCTYPE html>\n" + createHTML(prettyPrint = false).html {
            dashboard(monitor.report, access.enabled)
        })
    }

    @GetMapping("/live")
    fun live(request: HttpRequest): ResponseEntity<String> {
        if (!access.allowed(request)) return htmlResponse("", HttpStatus.UNAUTHORIZED)
        return htmlResponse(createHTML(prettyPrint = false).div { renderReport(monitor.report) })
    }

    @PostMapping("/login")
    @Consumes("application/x-www-form-urlencoded")
    @RateLimit(requests = 10, windowSeconds = 60)
    fun login(request: HttpRequest, @FormField("password") password: String): ResponseEntity<String> {
        if (!access.enabled || !sameOrigin(request)) return htmlResponse("", HttpStatus.FORBIDDEN)
        val cookie = access.login(request, password)
            ?: return htmlResponse(loginPage(failed = true), HttpStatus.UNAUTHORIZED)
        return redirect(cookie)
    }

    @PostMapping("/logout")
    fun logout(request: HttpRequest): ResponseEntity<String> {
        if (!access.enabled || !sameOrigin(request)) return htmlResponse("", HttpStatus.FORBIDDEN)
        return redirect(access.logout(request))
    }

    private fun sameOrigin(request: HttpRequest): Boolean {
        val site = request.headers["Sec-Fetch-Site"]
        if (site != null && site != "same-origin") return false
        val origin = request.headers["Origin"] ?: return true
        val scheme = if (request.headers["X-Forwarded-Proto"] == "https") "https" else request.scheme
        return origin == "$scheme://${request.host}"
    }

    private fun redirect(cookie: Cookie) = htmlResponse("", HttpStatus.valueOf(303))
        .header("Location", "$DASHBOARD_PATH/").cookie(cookie)

    private fun htmlResponse(html: String, status: HttpStatus = HttpStatus.OK) =
        ResponseEntity.status(status, html).header("Cache-Control", "no-store")
            .header("Content-Security-Policy", "frame-ancestors 'none'; base-uri 'self'; form-action 'self'")
}
