package com.samnote.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Main Note table for Sam Note
 *
 * Supports:
 * - text content
 * - folder/category
 * - pinned notes
 * - drawing data (for handwriting)
 * - PDF attachment path + page count
 */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,

    // Basic text content
    val title: String = "",
    val content: String = "",

    // Organization
    val folder: String = "All",          // e.g. "All", "Work", "Personal"
    val isPinned: Boolean = false,

    // Timestamps (milliseconds since epoch)
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),

    // Drawing / handwriting
    // We will later store strokes as JSON in this string.
    val hasDrawing: Boolean = false,
    val drawingData: String? = null,

    // PDF Attachment (imported file)
    // We will copy PDFs into app storage and store path here.
    val pdfFilePath: String? = null,
    val pdfPageCount: Int? = null,

    // Image Attachment
    val imageFilePath: String? = null
)
