package io.github.leonardroepcke.launcher.android

import android.content.Context
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.decodeConfig
import io.github.leonardroepcke.launcher.core.encodeConfig
import java.io.File
import java.io.IOException

private fun configFile(context: Context): File = File(context.filesDir, "config.tsv")

fun loadConfig(context: Context): Config {
    val file = configFile(context)
    if (!file.exists()) return Config()
    return try {
        decodeConfig(file.readText())
    } catch (error: IOException) {
        Config()
    }
}

fun saveConfig(context: Context, config: Config) {
    val file = configFile(context)
    val temporary = File(file.parentFile, "${file.name}.tmp")
    try {
        temporary.writeText(encodeConfig(config))
        temporary.renameTo(file)
    } catch (error: IOException) {
        temporary.delete()
    }
}
