package com.aea.guardiaogaleria.data

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile
import com.aea.guardiaogaleria.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ErrorLogger(private val context: Context, private val preferences: AppPreferences) {
    @Volatile private var activeContext: String = "Aplicativo iniciado"

    fun markContext(value: String) { activeContext = value }

    fun write(
        operation: String,
        error: Throwable,
        fileName: String? = null,
        fileUri: String? = null,
        extra: String? = null
    ): Uri? = runCatching {
        val treeUri = preferences.logTree ?: return null
        val folder = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val now = Date()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(now)
        val display = SimpleDateFormat("dd/MM/yyyy HH:mm:ss.SSS", Locale("pt", "BR")).format(now)
        val log = buildString {
            appendLine("GUARDIÃO DA GALERIA — LOG DE ERRO")
            appendLine("Data/hora: $display")
            appendLine("Operação: $operation")
            appendLine("Contexto ativo: $activeContext")
            appendLine("Aplicativo: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android: ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}")
            appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
            fileName?.let { appendLine("Arquivo: $it") }
            fileUri?.let { appendLine("URI: $it") }
            extra?.let { appendLine("Detalhes: $it") }
            appendLine("Erro: ${error::class.java.name}: ${error.message}")
            appendLine()
            appendLine("STACK TRACE")
            appendLine(error.stackTraceToString())
        }
        val document = folder.createFile("text/plain", "GuardiaoGaleria-erro-$stamp.log")
            ?: return null
        context.contentResolver.openOutputStream(document.uri, "w")?.bufferedWriter().use { writer ->
            requireNotNull(writer) { "Não foi possível abrir o arquivo de log" }
            writer.write(log)
            writer.flush()
        }
        document.uri
    }.getOrNull()

    fun writeDiagnostic(): Uri? = write(
        operation = "TESTE_DE_LOG",
        error = IllegalStateException("Registro de diagnóstico solicitado pelo usuário"),
        extra = "Este arquivo confirma que a pasta de logs está acessível."
    )
}
