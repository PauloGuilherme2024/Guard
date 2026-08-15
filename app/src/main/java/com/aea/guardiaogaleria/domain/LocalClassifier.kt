package com.aea.guardiaogaleria.domain

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import com.aea.guardiaogaleria.data.FileCategory
import com.aea.guardiaogaleria.data.SafetyLevel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import kotlin.math.abs

data class Classification(
    val category: FileCategory,
    val level: SafetyLevel,
    val reason: String,
    val confidence: Float,
    val ocrText: String = "",
    val perceptualHash: Long? = null
)

class LocalClassifier(private val context: Context) {
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val faceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
    )

    suspend fun classify(uri: Uri, name: String, mime: String, size: Long, modifiedAt: Long): Classification {
        val normalizedName = normalize(name)
        if (mime.startsWith("video/")) {
            return if (size >= 500L * 1024 * 1024) {
                Classification(FileCategory.VIDEO_GRANDE, SafetyLevel.REVISAR, "Vídeo acima de 500 MB", .94f)
            } else Classification(FileCategory.VIDEO, SafetyLevel.REVISAR, "Arquivo de vídeo", .75f)
        }
        if (!mime.startsWith("image/")) {
            return Classification(FileCategory.DOCUMENTO, SafetyLevel.REVISAR, "Documento ou arquivo não visual", .70f)
        }

        val isScreenshot = listOf("screenshot", "captura de tela", "captura_de_tela").any(normalizedName::contains)
        val ageDays = (System.currentTimeMillis() - modifiedAt).coerceAtLeast(0) / 86_400_000L
        val bitmap = decodeSampledBitmap(uri, 1600)
        try {
            val image = bitmap?.let { InputImage.fromBitmap(it, 0) }
            val faces = image?.let { runCatching { faceDetector.process(it).await().size }.getOrDefault(0) } ?: 0
            val visualHash = bitmap?.let(::calculateDHash)
            if (faces > 0) {
                return Classification(
                    FileCategory.FOTO_PESSOAL, SafetyLevel.PROTEGIDO,
                    "$faces rosto(s) detectado(s) localmente", .99f,
                    perceptualHash = visualHash
                )
            }

            val ocr = image?.let { runCatching { textRecognizer.process(it).await().text }.getOrDefault("") }.orEmpty()
            val text = normalize("$normalizedName $ocr")
            val personal = keywords(text, "cpf", "rg", "cnh", "passaporte", "certidao", "laudo", "receita medica", "contrato")
            if (personal != null) return Classification(
                FileCategory.DOCUMENTO_PESSOAL, SafetyLevel.PROTEGIDO,
                "Possível documento pessoal: $personal", .94f, ocr, visualHash
            )
            val guide = keywords(text, "darf", "das", "gnre", "gps", "dae", "iss", "icms", "irrf", "inss", "arrecadacao", "tributo")
            if (guide != null) return Classification(
                FileCategory.GUIA, SafetyLevel.REVISAR, "Possível guia fiscal: $guide", .91f, ocr, visualHash
            )
            val receipt = keywords(text, "pix", "transferencia", "pagamento", "comprovante", "valor pago", "transacao", "ted")
            if (receipt != null) return Classification(
                FileCategory.COMPROVANTE, SafetyLevel.REVISAR, "Possível comprovante: $receipt", .90f, ocr, visualHash
            )
            if (isScreenshot) return Classification(
                FileCategory.SCREENSHOT,
                if (ageDays > 180) SafetyLevel.CANDIDATO else SafetyLevel.REVISAR,
                "Screenshot com aproximadamente $ageDays dias", if (ageDays > 180) .90f else .76f,
                ocr, visualHash
            )

            val quality = bitmap?.let(::estimateQuality)
            if (quality != null && quality < 7.0) return Classification(
                FileCategory.FOTO_RUIM, SafetyLevel.CANDIDATO,
                "Baixa variação visual; possível foto borrada, escura ou acidental", .72f,
                ocr, visualHash
            )
            return Classification(
                FileCategory.NAO_CLASSIFICADO, SafetyLevel.REVISAR,
                "Sem classificação segura", .45f, ocr, visualHash
            )
        } finally {
            bitmap?.recycle()
        }
    }

    private fun keywords(text: String, vararg words: String): String? = words.firstOrNull(text::contains)

    private fun normalize(value: String): String = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

    private fun calculateDHash(original: Bitmap): Long? = runCatching {
            val bitmap = Bitmap.createScaledBitmap(original, 9, 8, true)
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) for (x in 0 until 8) {
                val left = luminance(bitmap.getPixel(x, y))
                val right = luminance(bitmap.getPixel(x + 1, y))
                if (left > right) hash = hash or (1L shl bit)
                bit++
            }
            if (bitmap !== original) bitmap.recycle()
            hash
    }.getOrNull()

    private fun estimateQuality(original: Bitmap): Double? = runCatching {
            val bitmap = Bitmap.createScaledBitmap(original, 96, 96, true)
            var total = 0.0
            var count = 0
            for (y in 1 until 95 step 2) for (x in 1 until 95 step 2) {
                val center = luminance(bitmap.getPixel(x, y))
                val dx = abs(center - luminance(bitmap.getPixel(x + 1, y)))
                val dy = abs(center - luminance(bitmap.getPixel(x, y + 1)))
                total += dx + dy
                count += 2
            }
            if (bitmap !== original) bitmap.recycle()
            total / count
    }.getOrNull()

    private fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > maxDimension * 2 || bounds.outHeight / sample > maxDimension * 2) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        context.contentResolver.openInputStream(uri).use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
    }.getOrNull()

    private fun luminance(color: Int): Int {
        val r = (color shr 16) and 0xff
        val g = (color shr 8) and 0xff
        val b = color and 0xff
        return (299 * r + 587 * g + 114 * b) / 1000
    }
}
