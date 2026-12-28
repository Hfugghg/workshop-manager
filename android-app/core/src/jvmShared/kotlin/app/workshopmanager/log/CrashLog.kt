package app.workshopmanager.log

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last crash on disk. An uncaught exception normally only reaches Logcat (Android) or
 * disappears with the process (desktop), so the report screen had nothing to show afterwards.
 */
object CrashLog {
    private const val MAX_FILES = 10

    /** Installs the handler; [recent] supplies the lines shown on the diagnostics screen. */
    fun install(dir: File, version: String, recent: () -> List<String> = { emptyList() }) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(dir, version, thread, throwable, recent()) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** The newest report, if the previous run crashed. */
    fun latest(dir: File): File? {
        val folder = File(dir, FOLDER)
        return folder.listFiles()?.filter { it.isFile }?.maxByOrNull { it.name }
    }

    private fun write(dir: File, version: String, thread: Thread, throwable: Throwable, recent: List<String>) {
        val folder = File(dir, FOLDER).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(folder, "crash-$stamp.txt")
        PrintWriter(file).use { out ->
            out.println("time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            out.println("version: $version")
            out.println("thread: ${thread.name} (${thread.id})")
            out.println()
            val stack = StringWriter()
            throwable.printStackTrace(PrintWriter(stack))
            out.println(stack.toString())
            out.println()
            out.println("--- recent log ---")
            recent.takeLast(100).forEach(out::println)
        }
        folder.listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.dropLast(MAX_FILES)
            ?.forEach { runCatching { it.delete() } }
    }

    private const val FOLDER = "crash"
}
