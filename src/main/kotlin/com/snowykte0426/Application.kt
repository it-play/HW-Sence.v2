package com.snowykte0426

import com.snowykte0426.service.HostSnapshot
import io.vaxcer.runVaxcer
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

class Application

fun main(args: Array<String>) {
    // JVM diagnostics use English even when the host runs a Korean desktop.
    Locale.setDefault(Locale.ENGLISH)
    if (args.firstOrNull() == "--collect") {
        require(args.size == 2) { "Usage: java -jar hw-sence.jar --collect <directory>" }
        HostSnapshot.collect(Path.of(args[1]))
    } else {
        val password = dashboardPassword(args)
        LoggerFactory.getLogger(Application::class.java).info("Starting HW-Sence web dashboard")
        runVaxcer<Application> {
            if (password != null) literalProperties("hw-sence.password" to password)
        }.awaitTermination()
    }
}

internal fun dashboardPassword(args: Array<String>): String? {
    if (args.isEmpty()) return null
    val usage = "Usage: java -jar hw-sence.jar [--password <value> | --password-file <path>]"
    val password = when {
        args.size == 2 && args[0] == "--password" -> args[1]
        args.size == 1 && args[0].startsWith("--password=") -> args[0].substringAfter('=')
        args.size == 2 && args[0] == "--password-file" ->
            Files.readString(Path.of(args[1])).removeSuffix("\n").removeSuffix("\r")
        else -> error(usage)
    }
    require(password.isNotBlank() && '\n' !in password && '\r' !in password) {
        "Expected one non-blank password line"
    }
    return password
}
