package com.aea.guardiaogaleria.domain

import com.aea.guardiaogaleria.data.FileCategory
import com.aea.guardiaogaleria.data.SafetyLevel
import com.aea.guardiaogaleria.data.ScannedFileEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueryParserTest {
    private fun file(category: FileCategory, size: Long = 1) = ScannedFileEntity(
        uri = category.name, name = category.name, mimeType = "image/jpeg", size = size,
        modifiedAt = 0, parentUri = "parent", relativePath = category.name, sha256 = category.name,
        perceptualHash = null, category = category, safetyLevel = SafetyLevel.REVISAR,
        reason = "teste", confidence = 1f
    )

    @Test fun findsTaxGuidesInNaturalLanguage() {
        val files = listOf(file(FileCategory.GUIA), file(FileCategory.COMPROVANTE))
        assertEquals(FileCategory.GUIA, SearchQueryParser.filter(files, "encontrar guias DARF").single().category)
    }

    @Test fun filtersLargeVideosByMegabytes() {
        val files = listOf(file(FileCategory.VIDEO_GRANDE, 600L * 1024 * 1024), file(FileCategory.VIDEO_GRANDE, 20))
        assertEquals(1, SearchQueryParser.filter(files, "vídeos acima de 500 MB").size)
    }
}
