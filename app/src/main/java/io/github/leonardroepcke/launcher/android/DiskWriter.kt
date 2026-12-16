package io.github.leonardroepcke.launcher.android

import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object DiskWriter {
    private val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "disk-writer").apply { isDaemon = true } }
    private val pending = ConcurrentHashMap<File, () -> String>()

    fun writeLater(file: File, render: () -> String) {
        if (pending.put(file, render) != null) return
        executor.execute { pending.remove(file)?.let { writeAtomically(file, it()) } }
    }
}

fun writeAtomically(file: File, text: String) {
    val temporary = File(file.parentFile, "${file.name}.tmp")
    try {
        temporary.writeText(text)
        temporary.renameTo(file)
    } catch (error: IOException) {
        temporary.delete()
    }
}

fun readOrNull(file: File): String? = try {
    if (file.exists()) file.readText() else null
} catch (error: IOException) {
    null
}
