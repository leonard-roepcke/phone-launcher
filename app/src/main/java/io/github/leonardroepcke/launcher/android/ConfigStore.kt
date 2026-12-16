package io.github.leonardroepcke.launcher.android

import android.content.Context
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.decodeConfig
import io.github.leonardroepcke.launcher.core.encodeConfig
import java.io.File

private fun configFile(context: Context): File = File(context.filesDir, "config.tsv")

fun loadConfig(context: Context): Config = readOrNull(configFile(context))?.let(::decodeConfig) ?: Config()

fun saveConfig(context: Context, config: Config) = DiskWriter.writeLater(configFile(context)) { encodeConfig(config) }
