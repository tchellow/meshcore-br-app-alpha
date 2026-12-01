package io.github.thatsfguy.meshcore.android.storage

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class CrashLogEntry(
    val fileName: String,
    val modifiedAtMillis: Long,
    val text: String,
)

/** On-device-only crash and process-exit logs; never uploaded automatically. */
object CrashLogs {
    private const val PREFS = "crash_log_preferences"
    private const val ENABLED = "enabled"
    private const val LAST_EXIT_TIMESTAMP = "last_exit_timestamp"
    private const val MAX_FILES = 10
    private const val MAX_TRACE_BYTES = 128 * 1024
    private val installed = AtomicBoolean(false)

    fun initialize(application: Application) {
        if (!installed.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            if (isEnabled(application)) {
                runCatching {
                    append(
                        application,
                        title = "Falha não tratada",
                        reason = error.javaClass.name,
                        details = safeStackTrace(error),
                    )
                }
            }
            if (previous != null) previous.uncaughtException(thread, error)
            else throw error
        }
        Thread(
            { runCatching { collectPreviousProcessExits(application) } },
            "MeshCoreCrashLogImport",
        ).apply {
            isDaemon = true
            start()
        }
    }

    fun isEnabled(application: Application): Boolean =
        application.getSharedPreferences(PREFS, Application.MODE_PRIVATE).getBoolean(ENABLED, true)

    fun setEnabled(application: Application, enabled: Boolean) {
        application.getSharedPreferences(PREFS, Application.MODE_PRIVATE)
            .edit().putBoolean(ENABLED, enabled).apply()
    }

    fun list(application: Application): List<CrashLogEntry> =
        logDirectory(application).listFiles { file -> file.isFile && file.name.endsWith(".txt") }
            .orEmpty()
            .sortedByDescending(File::lastModified)
            .map { file ->
                CrashLogEntry(
                    fileName = file.name,
                    modifiedAtMillis = file.lastModified(),
                    text = runCatching {
                        file.inputStream().bufferedReader().use { it.readText() }
                    }.getOrDefault("Não foi possível ler este registro."),
                )
            }

    fun clear(application: Application) {
        logDirectory(application).listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".txt")) file.delete()
        }
    }

    private fun collectPreviousProcessExits(application: Application) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val manager = application.getSystemService(ActivityManager::class.java) ?: return
        val preferences = application.getSharedPreferences(PREFS, Application.MODE_PRIVATE)
        val lastRecorded = preferences.getLong(LAST_EXIT_TIMESTAMP, 0L)
        val exits = manager.getHistoricalProcessExitReasons(application.packageName, 0, 10)
            .orEmpty()
            .sortedBy(ApplicationExitInfo::getTimestamp)

        for (exit in exits) {
            val at = exit.timestamp
            if (at <= lastRecorded) continue
            if (isEnabled(application)) {
                val trace = runCatching { exit.traceInputStream?.use(::readBounded) }.getOrNull().orEmpty()
                if (isUnexpectedExit(exit.reason) || trace.isNotBlank()) {
                    val details = buildString {
                        appendLine("Descrição do sistema: ${exit.description ?: "não informada"}")
                        appendLine("Código de saída: ${exit.status}")
                        appendLine("Importância do processo: ${exit.importance}")
                        if (trace.isNotBlank()) {
                            appendLine()
                            appendLine("Rastro fornecido pelo Android:")
                            append(trace)
                        }
                    }
                    append(
                        application = application,
                        title = "Encerramento registrado pelo Android",
                        reason = reasonLabel(exit.reason, exit.status),
                        details = details,
                        timestampMillis = at,
                    )
                }
            }
            preferences.edit().putLong(LAST_EXIT_TIMESTAMP, at).apply()
        }
    }

    private fun isUnexpectedExit(reason: Int): Boolean = when (reason) {
        ApplicationExitInfo.REASON_USER_REQUESTED,
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE,
        ApplicationExitInfo.REASON_PERMISSION_CHANGE,
        ApplicationExitInfo.REASON_USER_STOPPED,
        -> false
        else -> true
    }

    private fun reasonLabel(reason: Int, status: Int): String = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "O Android encerrou o processo após falta de resposta (ANR)."
        ApplicationExitInfo.REASON_CRASH -> "Falha Java/Kotlin não tratada."
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Falha nativa."
        ApplicationExitInfo.REASON_LOW_MEMORY -> "O processo foi encerrado por pressão de memória."
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "O sistema encerrou o processo por uso excessivo de recursos."
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "Falha durante a inicialização do processo."
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "Uma dependência do processo encerrou inesperadamente."
        ApplicationExitInfo.REASON_SIGNALED -> "O processo recebeu um sinal do sistema (número $status)."
        ApplicationExitInfo.REASON_EXIT_SELF -> "O processo encerrou a si mesmo."
        else -> "Encerramento inesperado (código $reason)."
    }

    private fun append(
        application: Application,
        title: String,
        reason: String,
        details: String,
        timestampMillis: Long = System.currentTimeMillis(),
    ) {
        val directory = logDirectory(application)
        if (!directory.exists() && !directory.mkdirs()) return
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date(timestampMillis))
        val file = File(directory, "crash-$stamp.txt")
        val text = buildString {
            appendLine("CAIRN / MeshCore — registro local")
            appendLine("Data no aparelho: ${Date(timestampMillis)}")
            appendLine("Tipo: $title")
            appendLine("Motivo: $reason")
            appendLine("Android API: ${Build.VERSION.SDK_INT}")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Versão do app: ${runCatching {
                application.packageManager.getPackageInfo(application.packageName, 0).versionName
            }.getOrNull() ?: "desconhecida"}")
            appendLine()
            append(details.take(MAX_TRACE_BYTES))
        }
        FileOutputStream(file).use { output ->
            output.write(text.toByteArray(Charsets.UTF_8))
            output.fd.sync()
        }
        directory.listFiles { candidate -> candidate.isFile && candidate.name.endsWith(".txt") }
            .orEmpty()
            .sortedByDescending(File::lastModified)
            .drop(MAX_FILES)
            .forEach(File::delete)
    }

    private fun logDirectory(application: Application): File =
        File(application.filesDir, "diagnostics/crash-logs")

    /** Keep class/frames for diagnosis but omit exception messages that may contain payload data. */
    private fun safeStackTrace(error: Throwable): String = buildString {
        var current: Throwable? = error
        var causes = 0
        while (current != null && causes < 8) {
            appendLine(current.javaClass.name + " (mensagem omitida por privacidade)")
            current.stackTrace.take(80).forEach { appendLine("    at $it") }
            current = current.cause
            causes++
        }
    }

    private fun readBounded(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var total = 0
        while (total < MAX_TRACE_BYTES) {
            val read = input.read(buffer, 0, minOf(buffer.size, MAX_TRACE_BYTES - total))
            if (read <= 0) break
            output.write(buffer, 0, read)
            total += read
        }
        return output.toString(Charsets.UTF_8.name())
    }
}
