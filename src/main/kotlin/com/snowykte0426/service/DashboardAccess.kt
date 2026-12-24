package com.snowykte0426.service

import com.snowykte0426.config.DASHBOARD_PATH
import io.vaxcer.core.Service
import io.vaxcer.core.env.Environment
import io.vaxcer.web.http.Cookie
import io.vaxcer.web.http.HttpRequest
import io.vaxcer.web.http.SameSite
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

private const val SESSION = "hw_sence_session"
private val lifetime = 12.hours

@Service
class DashboardAccess(environment: Environment) {
    private val password = environment["hw-sence.password"]?.let {
        require(it.isNotBlank()) { "Dashboard password must not be blank" }
        it.toByteArray()
    }
    val enabled = password != null
    private val random = SecureRandom()
    private val sessions = linkedMapOf<String, Long>()

    @Synchronized
    fun allowed(request: HttpRequest): Boolean {
        if (!enabled) return true
        val token = request.cookies[SESSION] ?: return false
        val expires = sessions[token] ?: return false
        return expires > System.currentTimeMillis()
    }

    @Synchronized
    fun login(request: HttpRequest, supplied: String): Cookie? {
        if (password == null || !MessageDigest.isEqual(password, supplied.toByteArray())) return null
        val now = System.currentTimeMillis()
        sessions.values.removeIf { it <= now }
        sessions.remove(request.cookies[SESSION])
        if (sessions.size >= 32) sessions.remove(sessions.keys.first())
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        sessions[token] = now + lifetime.inWholeMilliseconds
        return cookie(request, token, lifetime)
    }

    @Synchronized
    fun logout(request: HttpRequest): Cookie {
        sessions.remove(request.cookies[SESSION])
        return cookie(request, "", Duration.ZERO)
    }

    private fun cookie(request: HttpRequest, token: String, age: Duration) = Cookie(
        SESSION, token, maxAge = age, path = "$DASHBOARD_PATH/", sameSite = SameSite.STRICT,
        secure = request.scheme == "https" || request.headers["X-Forwarded-Proto"] == "https"
    )
}
