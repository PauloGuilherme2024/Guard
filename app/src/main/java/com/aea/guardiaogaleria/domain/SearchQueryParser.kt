package com.aea.guardiaogaleria.domain

import com.aea.guardiaogaleria.data.FileCategory
import com.aea.guardiaogaleria.data.ScannedFileEntity
import java.text.Normalizer

object SearchQueryParser {
    fun filter(files: List<ScannedFileEntity>, query: String): List<ScannedFileEntity> {
        if (query.isBlank()) return files
        val q = normalize(query)
        var result = files
        val category = when {
            "comprovante" in q -> FileCategory.COMPROVANTE
            "darf" in q || "guia" in q -> FileCategory.GUIA
            "screenshot" in q || "captura" in q -> FileCategory.SCREENSHOT
            "borrad" in q || "ruim" in q -> FileCategory.FOTO_RUIM
            "duplicad" in q -> FileCategory.DUPLICADO
            "pessoa" in q || "rosto" in q -> FileCategory.FOTO_PESSOAL
            "documento" in q -> FileCategory.DOCUMENTO_PESSOAL
            "video" in q && ("grande" in q || "500" in q) -> FileCategory.VIDEO_GRANDE
            else -> null
        }
        if (category != null) result = result.filter { it.category == category }
        val months = Regex("(\\d+)\\s*mes").find(q)?.groupValues?.get(1)?.toLongOrNull()
        if (months != null && ("mais de" in q || "antig" in q)) {
            val cutoff = System.currentTimeMillis() - months * 30L * 86_400_000L
            result = result.filter { it.modifiedAt < cutoff }
        }
        val mb = Regex("(\\d+)\\s*mb").find(q)?.groupValues?.get(1)?.toLongOrNull()
        if (mb != null) result = result.filter { it.size > mb * 1024 * 1024 }
        return result
    }

    private fun normalize(value: String) = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
}
