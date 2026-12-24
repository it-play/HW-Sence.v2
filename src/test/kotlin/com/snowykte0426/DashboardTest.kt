package com.snowykte0426

import io.vaxcer.test.TestClient
import io.vaxcer.test.VaxcerTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@VaxcerTest(Application::class)
class DashboardTest(private val client: TestClient) {
    @Test
    fun `dashboard renders with and without a trailing slash or proxy prefix`() {
        for (path in listOf("/", "/hw-sence/status", "/hw-sence/status/")) {
            val page = client.get(path)
                .expectStatus(200)
                .expectHeader("Cache-Control", "no-store")
                .expectHeader("Content-Type", "text/html; charset=UTF-8")
                .body

            assertTrue(page.startsWith("<!DOCTYPE html>"))
            assertTrue(page.contains("data-cpu-used="))
            assertTrue(page.contains("data-mem-used="))
            assertTrue(page.contains("물리 디스크"))
            assertTrue(page.contains("네트워크 인터페이스"))
            assertTrue(page.contains("data-trace=\"io\""))
            assertTrue(page.contains("data-trace=\"memory\""))
            assertTrue(page.contains("<base href=\"/hw-sence/status/\""))
            assertTrue(page.contains("href=\"static/css/styles.css\""))
            assertTrue(page.contains("src=\"static/js/main.js\""))
        }
    }

    @Test
    fun `live fragments work both behind a prefix-stripping proxy and on the direct route`() {
        for (path in listOf("/live", "/hw-sence/status/live")) {
            val body = client.get(path)
                .expectStatus(200)
                .expectHeader("Cache-Control", "no-store")
                .expectHeader("Content-Type", "text/html; charset=UTF-8")
                .body
            assertTrue(body.startsWith("<div id=\"report\""))
            assertTrue(body.contains("data-series="))
            assertFalse(body.contains("<script"))
            assertFalse(body.contains("<html"))
        }
    }

    @Test
    fun `static assets are served from the classpath`() {
        for (assets in listOf("/static", "/hw-sence/status/static")) {
            client.get("$assets/css/styles.css").expectStatus(200)
                .expectHeader("Content-Type", "text/css; charset=UTF-8")
            client.get("$assets/css/system.css").expectStatus(200)
            client.get("$assets/css/tokens.css").expectStatus(200)
            client.get("$assets/css/components.css").expectStatus(200)
            client.get("$assets/js/main.js").expectStatus(200)
                .expectHeader("Content-Type", "text/javascript; charset=UTF-8")
            client.get("$assets/js/charts.js").expectStatus(200)
            client.get("$assets/js/chart-kit.js").expectStatus(200)
            client.get("$assets/fonts/SUIT-Variable.woff2").expectStatus(200)
                .expectHeader("Content-Type", "font/woff2")
            client.get("$assets/image/favicon.ico").expectStatus(200)
            client.get("$assets/image/hw-sence.svg").expectStatus(200)
            client.get("$assets/image/hw-sence.png").expectStatus(200)
            client.get("$assets/image/icons.svg").expectStatus(200)
            client.get("$assets/image/repo_qr.png").expectStatus(200)
        }
    }

    @Test
    fun `non-public resources and missing files return 404`() {
        client.get("/application.toml").expectStatus(404)
        client.get("/static/application.toml").expectStatus(404)
        client.get("/static/missing.js").expectStatus(404)
        client.get("/hw-sence/status-extra").expectStatus(404)
        client.get("/hw-sence/status/application.toml").expectStatus(404)
        client.get("/hw-sence/status/.hw-sence/status.json").expectStatus(404)
    }
}
