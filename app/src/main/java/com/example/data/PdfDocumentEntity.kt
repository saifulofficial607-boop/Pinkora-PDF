package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pdf_documents")
data class PdfDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val filePath: String,
    val contentUri: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pageCount: Int,
    val fileSizeBytes: Long,
    val thumbnailPath: String? = null,
    val folderName: String = "All Documents",
    val isFavorite: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val bookmarksCsv: String = "",
    val isLocked: Boolean = false
) {
    fun bookmarkPages(): List<Int> = bookmarksCsv
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .distinct()
        .sorted()
}
