package io.github.leonardroepcke.launcher.android

import android.content.Context
import io.github.leonardroepcke.launcher.core.Config
import io.github.leonardroepcke.launcher.core.Session
import io.github.leonardroepcke.launcher.core.decodeSession
import io.github.leonardroepcke.launcher.core.encodeSession
import java.io.File

private fun sessionFile(context: Context): File = File(context.filesDir, "session.tsv")

fun loadSession(context: Context, config: Config): Session =
    readOrNull(sessionFile(context))?.let { decodeSession(it, config) } ?: Session(emptyList(), null)

fun saveSession(context: Context, session: Session) = DiskWriter.writeLater(sessionFile(context)) { encodeSession(session) }
