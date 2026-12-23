package io.github.leonardroepcke.launcher.android

import android.content.Context
import io.github.leonardroepcke.launcher.core.Line
import io.github.leonardroepcke.launcher.core.decodeSession
import io.github.leonardroepcke.launcher.core.encodeSession
import java.io.File

private fun sessionFile(context: Context): File = File(context.filesDir, "session.tsv")

fun loadSession(context: Context): List<Line> = readOrNull(sessionFile(context))?.let(::decodeSession).orEmpty()

fun saveSession(context: Context, history: List<Line>) = DiskWriter.writeLater(sessionFile(context)) { encodeSession(history) }
