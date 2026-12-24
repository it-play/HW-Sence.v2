package com.snowykte0426.ui.design

import kotlinx.html.*

internal enum class Icon(val symbol: String) {
    REFRESH("refresh"), DOWN("down"), MOON("moon"), SUN("sun"), GITHUB("github"), LOGOUT("logout")
}

// Only allow the fixed names in the local SVG sprite inside this raw SVG fragment.
private fun FlowOrPhrasingContent.icon(icon: Icon) {
    span("icon") {
        attributes["aria-hidden"] = "true"
        unsafe { +"<svg><use href=\"static/image/icons.svg#${icon.symbol}\"></use></svg>" }
    }
}

internal fun FlowContent.iconButton(
    key: String, label: String, icon: Icon, alternate: Icon? = null, type: ButtonType = ButtonType.button
) {
    button(type = type, classes = "icon-button") {
        id = key
        attributes["aria-label"] = label
        title = label
        icon(icon)
        if (alternate != null) icon(alternate)
    }
}

internal fun FlowContent.iconLink(url: String, label: String, icon: Icon) {
    a(href = url, classes = "icon-button", target = "_blank") {
        rel = "noopener noreferrer"
        title = label
        attributes["aria-label"] = label
        icon(icon)
    }
}

internal fun FlowContent.selectControl(key: String, label: String, vararg items: Pair<String, String>) {
    label("select-control") {
        select {
            id = key
            attributes["aria-label"] = label
            items.forEach { (code, text) -> option { value = code; +text } }
        }
        icon(Icon.DOWN)
    }
}

internal fun FlowContent.choiceGroup(key: String, label: String, vararg items: Pair<String, String>) {
    div("choice-group") {
        attributes["role"] = "group"
        attributes["aria-label"] = label
        items.forEachIndexed { index, (value, text) ->
            button(type = ButtonType.button) {
                id = "$key-$value"
                attributes["data-$key"] = value
                attributes["aria-pressed"] = (index == 0).toString()
                +text
            }
        }
    }
}

internal fun FlowContent.navigation(label: String, items: Map<String, String>) {
    nav("navigation") {
        attributes["aria-label"] = label
        items.forEach { (key, name) -> a(href = "#$key") { +name } }
    }
}

internal fun FlowContent.liveStatus() {
    span("state") { id = "state"; attributes["role"] = "status" }
    time { id = "updated"; attributes["aria-label"] = "최근 측정 시각" }
}

internal fun FlowContent.notice(message: String, key: String? = null) {
    p("notice") {
        if (key != null) id = key
        attributes["role"] = "alert"
        hidden = message.isEmpty()
        +message
    }
}
