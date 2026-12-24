package com.snowykte0426.ui

import com.snowykte0426.config.DASHBOARD_PATH
import kotlinx.html.*
import kotlinx.html.stream.createHTML

internal fun loginPage(failed: Boolean = false) = "<!DOCTYPE html>\n" + createHTML(prettyPrint = false).html {
    lang = "ko"
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        title("로그인 | HW-Sence")
        base { href = "$DASHBOARD_PATH/" }
        link(rel = "icon", type = "image/svg+xml", href = "static/image/hw-sence.svg")
        for (sheet in listOf("tokens", "system", "styles")) {
            link(rel = "stylesheet", href = "static/css/$sheet.css")
        }
    }
    body("login") {
        main {
            h1 {
                img(src = "static/image/hw-sence.svg", alt = "")
                +"HW-Sence"
            }
            form(action = "login", method = FormMethod.post) {
                label { htmlFor = "password"; +"비밀번호" }
                input(type = InputType.password, name = "password") {
                    id = "password"
                    required = true
                    autoFocus = true
                    attributes["autocomplete"] = "current-password"
                    if (failed) {
                        attributes["aria-invalid"] = "true"
                        attributes["aria-describedby"] = "login-error"
                    }
                }
                if (failed) p {
                    id = "login-error"
                    attributes["role"] = "alert"
                    +"비밀번호가 올바르지 않습니다."
                }
                button(type = ButtonType.submit) { +"로그인" }
            }
        }
    }
}
