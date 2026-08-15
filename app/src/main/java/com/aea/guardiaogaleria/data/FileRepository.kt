package com.aea.guardiaogaleria.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.aea.guardiaogaleria.domain.LocalClassifier
import com.aea.guardiaogaleria.domain.TransferPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.UUID

sealed interface OperationResult {
    data class Success(val message: String) : OperationResult
    data class Failure(val message: String) : OperationResult
}

class FileRepository(
    private val context: Context,
    private val dao: GuardiaoDao,
    private val errorLogger: ErrorLogger
) {
    private val resolver = context.contentResolver
    private val classifier = LocalClassifier(context)
    val files: Flow<List<ScannedFileEntity>> = dao.observeFiles()
    val quarantine: Flow<List<QuarantineRecordEntity>> = dao.observeQuarantine()
    val history: Flow<List<QuarantineRecordEntity>> = dao.observeHistory()

    suspend fun scan(sourceTreeUri: Uri, trashTreeUri: Uri?, onProgress: (Int, String) -> Unit) = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, sourceTreeUri)
            ?: throw FileNotFoundException("Pasta monitorada não está acessível")
        dao.clearScan()
        val raw = mutableListOf<RawFile>()
        collectFiles(root, root.name.orEmpty(), trashTreeUri, raw)
        val analyzed = mutableListOf<ScannedFileEntity>()
        raw.forEachIndexed { index, file ->
            onProgress(((index + 1) * 100 / raw.size.coerceAtLeast(1)), file.document.name.orEmpty())
            val uri = file.document.uri
            val name = file.document.name ?: "arquivo_sem_nome"
            val mime = file.document.type ?: "application/octet-stream"
            errorLogger.markContext("Analisando $name (${index + 1}/${raw.size})")
            try {
                val hash = sha256(uri)
                val classification = classifier.classify(uri, name, mime, file.document.length(), file.document.lastModified())
                val video = if (mime.startsWith("video/")) videoMetadata(uri) else null
                analyzed += ScannedFileEntity(
                    uri = uri.toString(), name = name, mimeType = mime, size = file.document.length(),
                    modifiedAt = file.document.lastModified(), parentUri = file.parentUri.toString(),
                    relativePath = file.relativePath, sha256 = hash,
                    perceptualHash = classification.perceptualHash,
                    category = classification.category, safetyLevel = classification.level,
                    reason = classification.reason, confidence = classification.confidence,
                    ocrText = classification.ocrText,
                    videoDurationMs = video?.durationMs,
                    videoWidth = video?.width,
                    videoHeight = video?.height
                )
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                errorLogger.write(
                    operation = "ANALISE_DE_ARQUIVO",
                    error = error,
                    fileName = name,
                    fileUri = uri.toString(),
                    extra = "Caminho: ${file.relativePath}; tamanho: ${file.document.length()}; MIME: $mime"
                )
                analyzed += ScannedFileEntity(
                    uri = uri.toString(), name = name, mimeType = mime, size = file.document.length(),
                    modifiedAt = file.document.lastModified(), parentUri = file.parentUri.toString(),
                    relativePath = file.relativePath,
                    sha256 = runCatching { sha256(uri) }.getOrDefault("erro-na-leitura"),
                    perceptualHash = null,
                    category = FileCategory.NAO_CLASSIFICADO,
                    safetyLevel = SafetyLevel.REVISAR,
                    reason = "Falha técnica isolada durante a análise; consulte o log de erros",
                    confidence = 0f
                )
            }
        }
        errorLogger.markContext("Finalizando análise e agrupando resultados")
        val enriched = markDuplicatesAndCorrelations(analyzed)
        enriched.chunked(100).forEach { dao.upsertFiles(it) }
    }

    suspend fun setSelected(uri: String, selected: Boolean) = dao.setSelected(uri, selected)

    suspend fun setSelectedMany(uris: List<String>, selected: Boolean) {
        if (uris.isNotEmpty()) dao.setSelectedMany(uris, selected)
    }

    suspend fun setSafetyLevel(uri: String, level: SafetyLevel) = dao.setSafetyLevel(
        uri, level, "Decisão manual do usuário: ${level.name.lowercase()}"
    )

    suspend fun moveSelectedToTrash(trashTreeUri: Uri, simulation: Boolean): OperationResult = withContext(Dispatchers.IO) {
        val selected = dao.selectedFiles()
        if (selected.isEmpty()) return@withContext OperationResult.Failure("Nenhum arquivo foi selecionado")
        if (simulation) {
            val bytes = selected.sumOf { it.size }
            return@withContext OperationResult.Success(
                "Simulação: ${selected.size} arquivo(s), ${formatBytes(bytes)}, seriam enviados ao Lixo. Nada foi movimentado."
            )
        }
        val trash = DocumentFile.fromTreeUri(context, trashTreeUri)
            ?: return@withContext loggedFailure("ACESSAR_LIXO", "A pasta Lixo não está acessível")
        var moved = 0
        for (file in selected) {
            if (file.safetyLevel == SafetyLevel.PROTEGIDO) continue
            val sourceUri = Uri.parse(file.uri)
            val destinationName = uniqueName(trash, file.name)
            val destination = trash.createFile(file.mimeType, destinationName)
                ?: return@withContext loggedFailure("CRIAR_ARQUIVO_NO_LIXO", "Não foi possível criar $destinationName no Lixo", file)
            try {
                copy(sourceUri, destination.uri)
                val destinationHash = sha256(destination.uri)
                if (!TransferPolicy.canMove(file.safetyLevel, file.size, destination.length(), file.sha256, destinationHash)) {
                    destination.delete()
                    return@withContext loggedFailure("VERIFICAR_COPIA_NO_LIXO", "Verificação falhou para ${file.name}; o original foi preservado", file)
                }
                val source = DocumentFile.fromSingleUri(context, sourceUri)
                if (source?.delete() != true) {
                    destination.delete()
                    return@withContext loggedFailure("FINALIZAR_MOVIMENTACAO", "Não foi possível concluir a movimentação de ${file.name}; o original foi preservado", file)
                }
                dao.insertQuarantine(
                    QuarantineRecordEntity(
                        originalUri = file.uri, originalParentUri = file.parentUri,
                        originalName = file.name, originalRelativePath = file.relativePath,
                        currentUri = destination.uri.toString(), movedAt = System.currentTimeMillis(),
                        size = file.size, sha256 = file.sha256, category = file.category,
                        reason = file.reason, confidence = file.confidence
                    )
                )
                dao.removeScannedFile(file.uri)
                moved++
            } catch (error: Exception) {
                runCatching { destination.delete() }
                errorLogger.write("MOVER_PARA_LIXO", error, file.name, file.uri, file.relativePath)
                return@withContext OperationResult.Failure("Falha segura em ${file.name}: ${error.message}. O original foi preservado")
            }
        }
        OperationResult.Success("$moved arquivo(s) enviado(s) ao Lixo com verificação de integridade")
    }

    suspend fun recover(record: QuarantineRecordEntity, sourceTreeUri: Uri): OperationResult = withContext(Dispatchers.IO) {
        if (record.status != "NO_LIXO") return@withContext OperationResult.Failure("Este item já foi recuperado")
        val root = DocumentFile.fromTreeUri(context, sourceTreeUri)
            ?: return@withContext loggedFailure("ACESSAR_PASTA_ORIGINAL", "A pasta original não está acessível", record)
        val parentPath = record.originalRelativePath.substringBeforeLast('/', "")
        val parent = ensureDirectory(root, parentPath)
            ?: return@withContext loggedFailure("RECRIAR_PASTA_ORIGINAL", "Não foi possível recriar a pasta original", record)
        val sourceUri = Uri.parse(record.currentUri)
        val destinationName = uniqueName(parent, record.originalName)
        val mime = resolver.getType(sourceUri) ?: "application/octet-stream"
        val destination = parent.createFile(mime, destinationName)
            ?: return@withContext loggedFailure("CRIAR_ARQUIVO_RECUPERADO", "Não foi possível criar o arquivo recuperado", record)
        try {
            copy(sourceUri, destination.uri)
            val verified = TransferPolicy.canRecover(record.size, destination.length(), record.sha256, sha256(destination.uri))
            if (!verified) {
                destination.delete()
                return@withContext loggedFailure("VERIFICAR_RECUPERACAO", "A verificação da recuperação falhou; o arquivo no Lixo foi preservado", record)
            }
            val trashCopy = DocumentFile.fromSingleUri(context, sourceUri)
            if (trashCopy?.delete() != true) {
                destination.delete()
                return@withContext loggedFailure("FINALIZAR_RECUPERACAO", "A recuperação não pôde ser finalizada; o arquivo no Lixo foi preservado", record)
            }
            dao.updateQuarantine(
                record.copy(
                    recoveredAt = System.currentTimeMillis(), recoveredUri = destination.uri.toString(),
                    status = "RECUPERADO"
                )
            )
            OperationResult.Success("${record.originalName} foi recuperado com integridade verificada")
        } catch (error: Exception) {
            runCatching { destination.delete() }
            errorLogger.write("RECUPERAR_ARQUIVO", error, record.originalName, record.currentUri, record.originalRelativePath)
            OperationResult.Failure("Falha segura na recuperação: ${error.message}")
        }
    }

    private fun loggedFailure(operation: String, message: String, file: ScannedFileEntity? = null): OperationResult.Failure {
        errorLogger.write(operation, IllegalStateException(message), file?.name, file?.uri, file?.relativePath)
        return OperationResult.Failure(message)
    }

    private fun loggedFailure(operation: String, message: String, record: QuarantineRecordEntity): OperationResult.Failure {
        errorLogger.write(operation, IllegalStateException(message), record.originalName, record.currentUri, record.originalRelativePath)
        return OperationResult.Failure(message)
    }

    private data class RawFile(val document: DocumentFile, val parentUri: Uri, val relativePath: String)

    private fun collectFiles(
        directory: DocumentFile,
        path: String,
        trashTreeUri: Uri?,
        output: MutableList<RawFile>
    ) {
        directory.listFiles().forEach { child ->
            if (isTrashOrDescendant(child.uri, trashTreeUri)) return@forEach
            val childPath = if (path.isBlank()) child.name.orEmpty() else "$path/${child.name.orEmpty()}"
            if (child.isDirectory) collectFiles(child, childPath, trashTreeUri, output)
            else if (child.isFile) output += RawFile(child, directory.uri, childPath)
        }
    }

    private fun isTrashOrDescendant(uri: Uri, trashTreeUri: Uri?): Boolean {
        if (trashTreeUri == null || uri.authority != trashTreeUri.authority) return false
        return runCatching {
            val trashId = DocumentsContract.getTreeDocumentId(trashTreeUri)
            val currentId = DocumentsContract.getDocumentId(uri)
            currentId == trashId || currentId.startsWith("$trashId/")
        }.getOrDefault(false)
    }

    private fun markDuplicatesAndCorrelations(files: List<ScannedFileEntity>): List<ScannedFileEntity> {
        val exactHashes = files.groupBy { it.sha256 }.filterValues { it.size > 1 }.keys
        val similarUris = findVisuallySimilar(files.filter { it.mimeType.startsWith("image/") && it.perceptualHash != null })
        val amountsInReceipts = files.filter { it.category == FileCategory.COMPROVANTE }
            .flatMap { amountTokens(it.ocrText).map { amount -> amount to it } }
            .groupBy({ it.first }, { it.second })
        return files.map { file ->
            if (file.sha256 in exactHashes && file.safetyLevel != SafetyLevel.PROTEGIDO) {
                file.copy(category = FileCategory.DUPLICADO, safetyLevel = SafetyLevel.CANDIDATO, reason = "Duplicado exato confirmado por SHA-256", confidence = 1f)
            } else if (file.uri in similarUris && file.safetyLevel != SafetyLevel.PROTEGIDO) {
                file.copy(category = FileCategory.FOTO_SEMELHANTE, safetyLevel = SafetyLevel.CANDIDATO, reason = "Imagem visualmente semelhante detectada por hash perceptual", confidence = .88f)
            } else if (file.category == FileCategory.GUIA) {
                val match = amountTokens(file.ocrText).firstNotNullOfOrNull { amountsInReceipts[it]?.firstOrNull() }
                if (match != null) file.copy(
                    reason = "Provável guia paga: valor correspondente encontrado em comprovante",
                    confidence = .97f
                ) else file
            } else file
        }
    }

    private fun findVisuallySimilar(files: List<ScannedFileEntity>): Set<String> {
        val buckets = mutableMapOf<Pair<Int, Int>, MutableList<ScannedFileEntity>>()
        val similar = mutableSetOf<String>()
        for (file in files) {
            val hash = file.perceptualHash ?: continue
            for (band in 0 until 4) {
                val value = ((hash ushr (band * 16)) and 0xffff).toInt()
                val key = band to value
                for (other in buckets[key].orEmpty()) {
                    if (other.sha256 != file.sha256 && java.lang.Long.bitCount(hash xor (other.perceptualHash ?: 0L)) <= 8) {
                        similar += file.uri
                        similar += other.uri
                    }
                }
                buckets.getOrPut(key) { mutableListOf() } += file
            }
        }
        return similar
    }

    private fun amountTokens(text: String): Set<String> = Regex("(?:R\\$\\s*)?([0-9]{1,3}(?:\\.[0-9]{3})*,[0-9]{2})")
        .findAll(text).map { it.groupValues[1].replace(".", "") }.toSet()

    private data class VideoMetadata(val durationMs: Long?, val width: Int?, val height: Int?)

    private fun videoMetadata(uri: Uri): VideoMetadata = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            VideoMetadata(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull(),
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            )
        } finally { retriever.release() }
    }.getOrDefault(VideoMetadata(null, null, null))

    private fun sha256(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Não foi possível ler $uri" }
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun copy(source: Uri, destination: Uri) {
        resolver.openInputStream(source).use { input ->
            resolver.openOutputStream(destination, "w").use { output ->
                requireNotNull(input) { "Origem não pôde ser aberta" }
                requireNotNull(output) { "Destino não pôde ser aberto" }
                input.copyTo(output)
                output.flush()
            }
        }
    }

    private fun uniqueName(directory: DocumentFile, requested: String): String {
        if (directory.findFile(requested) == null) return requested
        val dot = requested.lastIndexOf('.')
        val stem = if (dot > 0) requested.substring(0, dot) else requested
        val extension = if (dot > 0) requested.substring(dot) else ""
        var index = 1
        while (directory.findFile("$stem-recuperado-$index$extension") != null) index++
        return "$stem-recuperado-$index$extension"
    }

    private fun ensureDirectory(root: DocumentFile, relativeParent: String): DocumentFile? {
        var current = root
        val parts = relativeParent.split('/').filter { it.isNotBlank() }.drop(1)
        for (part in parts) {
            current = current.findFile(part)?.takeIf { it.isDirectory }
                ?: current.createDirectory(part)
                ?: return null
        }
        return current
    }

    private fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024 * 1024)
        return if (gb >= 1) "%.2f GB".format(gb) else "%.1f MB".format(bytes / (1024.0 * 1024))
    }
}
