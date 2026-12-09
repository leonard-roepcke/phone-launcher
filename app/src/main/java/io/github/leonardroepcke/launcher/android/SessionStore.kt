package io.github.leonardroepcke.launcher.android

import android.content.Context
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.Session
import io.github.leonardroepcke.launcher.core.decodeSession
import io.github.leonardroepcke.launcher.core.encodeSession
import java.io.File
import java.io.IOException

private fun sessionFile(context: Context): File = File(context.filesDir, "session.tsv")

fun loadSession(context: Context, config: Config): Session {
    val file = sessionFile(context)
    if (!file.exists()) return Session(emptyList(), null)
    return try {
        decodeSession(file.readText(), config)
    } catch (error: IOException) {
        Session(emptyList(), null)
    }
}

fun saveSession(context: Context, session: Session) {
    val file = sessionFile(context)
    val temporary = File(file.parentFile, "${file.name}.tmp")
    try {
        temporary.writeText(encodeSession(session))
        temporary.renameTo(file)
    } catch (error: IOException) {
        temporary.delete()
    }
}
