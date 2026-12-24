package com.snowykte0426.config

import io.vaxcer.core.Component
import io.vaxcer.web.filter.FilterChain
import io.vaxcer.web.filter.WebFilter
import io.vaxcer.web.http.HttpRequest
import io.vaxcer.web.http.HttpResponse

internal const val DASHBOARD_PATH = "/hw-sence/status"

@Component
class DashboardPathFilter : WebFilter {
    override suspend fun filter(request: HttpRequest, chain: FilterChain): HttpResponse {
        val localPath = when {
            request.path == DASHBOARD_PATH || request.path == "$DASHBOARD_PATH/" -> "/"
            request.path == "$DASHBOARD_PATH/live" ||
                request.path == "$DASHBOARD_PATH/login" ||
                request.path == "$DASHBOARD_PATH/logout" -> request.path.removePrefix(DASHBOARD_PATH)
            request.path.startsWith("$DASHBOARD_PATH/static/") -> request.path.removePrefix(DASHBOARD_PATH)
            else -> return chain.proceed(request)
        }
        return chain.proceed(object : HttpRequest by request {
            override val path = localPath
        })
    }
}
