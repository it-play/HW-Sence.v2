package com.snowykte0426

import io.vaxcer.test.TestClient
import io.vaxcer.test.VaxcerTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

@VaxcerTest(Application::class, properties = ["hw-sence.password=t &+한글!"])
class LoginTest(private val client: TestClient) {
    private val path = "/hw-sence/status"

    @Test
    fun `anonymous requests cannot read the initial report or live samples`() {
        for (url in listOf("/", path, "$path/")) {
            val html = client.get(url).expectStatus(200).expectHeader("Cache-Control", "no-store").body
            assertTrue(html.contains("type=\"password\""))
            assertEquals(1, Regex("<input ").findAll(html).count())
            assertFalse(html.contains("data-series") || html.contains("id=\"report\""))
        }
        for (url in listOf("/live", "$path/live")) {
            assertEquals("", client.get(url).expectStatus(401).expectHeader("Cache-Control", "no-store").body)
            client.get(url) { cookie("hw_sence_session", "made-up") }.expectStatus(401)
        }
        client.get("$path/static/css/styles.css").expectStatus(200)
    }

    @Test
    fun `failed and cross-origin logins do not issue a session`() {
        val failed = client.post("$path/login") { form("password" to "not-the-password") }.expectStatus(401)
        assertTrue(failed.cookies.isEmpty())
        assertTrue(failed.body.contains("비밀번호가 올바르지 않습니다"))
        assertFalse(failed.body.contains("not-the-password"))
        client.post("/login") {
            header("Origin", "https://other.example")
            form("password" to "t &+한글!")
        }.expectStatus(403)
        client.get("$path/login?password=test").expectStatus(405)
    }

    @Test
    fun `login rotates a scoped cookie and logout invalidates it on the server`() {
        val login = client.post("$path/login") {
            form("password" to "t &+한글!")
            header("X-Forwarded-Proto", "https")
            header("Sec-Fetch-Site", "same-origin")
        }.expectStatus(303).expectHeader("Location", "$path/")
        val setCookie = requireNotNull(login.header("Set-Cookie"))
        for (flag in listOf("Path=$path/", "HttpOnly", "SameSite=Strict", "Secure")) {
            assertTrue(setCookie.contains(flag))
        }
        val key = "hw_sence_session"
        val token = login.cookies.getValue(key)
        val page = client.get("$path/") { cookie(key, token) }.expectStatus(200).body
        assertTrue(page.contains("id=\"report\"") && page.contains("로그아웃"))
        client.get("/live") { cookie(key, token) }.expectStatus(200)
        val next = client.post("/login") {
            cookie(key, token)
            form("password" to "t &+한글!")
        }.expectStatus(303).cookies.getValue(key)
        assertNotEquals(token, next)
        client.get("/live") { cookie(key, token) }.expectStatus(401)
        client.post("$path/logout") {
            cookie(key, next)
            header("Sec-Fetch-Site", "cross-site")
        }.expectStatus(403)
        client.get("$path/live") { cookie(key, next) }.expectStatus(200)
        client.post("$path/logout") { cookie(key, next) }.expectStatus(303).expectCookie(key, "")
        client.get("$path/live") { cookie(key, next) }.expectStatus(401)
    }

    @Test
    fun `password arguments keep literal spaces and reject missing values`(@TempDir directory: Path) {
        assertNull(dashboardPassword(emptyArray()))
        assertEquals(" a=b ", dashboardPassword(arrayOf("--password", " a=b ")))
        assertEquals("a=b", dashboardPassword(arrayOf("--password=a=b")))
        val file = directory.resolve("secret")
        file.writeText(" a=b \r\n")
        assertEquals(" a=b ", dashboardPassword(arrayOf("--password-file", file.toString())))
        file.writeText("\n")
        for (args in listOf(arrayOf("--password-file", file.toString()), arrayOf("--password"),
            arrayOf("--password", " "), arrayOf("--password="), arrayOf("--passwrod", "value"))) {
            assertThrows(RuntimeException::class.java) { dashboardPassword(args) }
        }
    }
}
