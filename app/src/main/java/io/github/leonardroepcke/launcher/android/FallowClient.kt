package io.github.leonardroepcke.launcher.android

import android.content.Context
import android.net.Uri
import io.github.leonardroepcke.launcher.core.FallowReply

private const val fallowAuthority = "io.github.leonardroepcke.fallow.commands"

fun askFallow(context: Context, line: String): FallowReply {
    if (context.packageManager.resolveContentProvider(fallowAuthority, 0) == null) return FallowReply.NotInstalled
    return try {
        val lines = context.contentResolver
            .call(Uri.parse("content://$fallowAuthority"), "run", line, null)
            ?.getStringArray("lines")
        if (lines == null) FallowReply.Failed else FallowReply.Answer(lines.toList())
    } catch (failure: SecurityException) {
        FallowReply.Denied
    } catch (failure: RuntimeException) {
        FallowReply.Failed
    }
}
