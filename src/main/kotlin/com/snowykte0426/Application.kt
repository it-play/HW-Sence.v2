package com.snowykte0426

import com.snowykte0426.service.HostSnapshot
import io.vaxcer.runVaxcer
import org.slf4j.LoggerFactory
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
        LoggerFactory.getLogger(Application::class.java).info("Starting HW-Sence web dashboard")
        runVaxcer<Application>().awaitTermination()
    }
}
