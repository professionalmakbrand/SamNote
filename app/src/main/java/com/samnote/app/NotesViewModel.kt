package com.samnote.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samnote.app.data.local.db.SamNoteDatabase
import com.samnote.app.data.local.entity.NoteEntity
import android.content.Context
import com.samnote.app.ui.theme.SamNoteOrange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


/**
 * Main ViewModel for Sam Note.
 *
 * Supports:
 * - folders (All, Personal, Work, Study, Ideas)
 * - pin/unpin notes
 * - search by title/content
 * - saving text + drawing together in one note
 */
class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val noteDao = SamNoteDatabase.getInstance(application).noteDao()

    private val prefs = application.getSharedPreferences("samnote_folders_prefs", Context.MODE_PRIVATE)

    private val _foldersList = MutableStateFlow<List<CustomFolder>>(emptyList())
    val foldersList: StateFlow<List<CustomFolder>> = _foldersList

    private val _folderOptions = MutableStateFlow<List<String>>(listOf("All"))
    val folderOptions: StateFlow<List<String>> = _folderOptions

    // Currently selected folder
    private val _currentFolder = MutableStateFlow("All")
    val currentFolder: StateFlow<String> = _currentFolder

    init {
        loadFolders()
    }

    private fun loadFolders() {
        val serialized = prefs.getString("custom_folders", "Personal::#9C27B0||Work::#2196F3||Study::#4CAF50||Ideas::#FF9800") ?: ""
        val list = if (serialized.isBlank()) {
            emptyList()
        } else {
            serialized.split("||").mapNotNull { part ->
                val subParts = part.split("::")
                if (subParts.size == 2) {
                    CustomFolder(subParts[0], subParts[1])
                } else null
            }
        }
        _foldersList.value = list
        _folderOptions.value = listOf("All") + list.map { it.name }
    }

    private fun saveFolders(list: List<CustomFolder>) {
        val serialized = list.joinToString("||") { "${it.name}::${it.colorHex}" }
        prefs.edit().putString("custom_folders", serialized).apply()
        _foldersList.value = list
        _folderOptions.value = listOf("All") + list.map { it.name }
    }

    fun addFolder(name: String, colorHex: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.equals("All", ignoreCase = true)) return false
        val current = _foldersList.value.toMutableList()
        if (current.any { it.name.equals(trimmed, ignoreCase = true) }) return false
        
        current.add(CustomFolder(trimmed, colorHex))
        saveFolders(current)
        return true
    }

    fun renameFolder(oldName: String, newName: String, newColorHex: String): Boolean {
        val trimmedNew = newName.trim()
        if (trimmedNew.isEmpty() || trimmedNew.equals("All", ignoreCase = true)) return false
        
        val current = _foldersList.value.toMutableList()
        val index = current.indexOfFirst { it.name.equals(oldName, ignoreCase = true) }
        if (index == -1) return false
        
        if (!oldName.equals(trimmedNew, ignoreCase = true) && 
            current.any { it.name.equals(trimmedNew, ignoreCase = true) }) {
            return false
        }

        current[index] = CustomFolder(trimmedNew, newColorHex)
        saveFolders(current)

        viewModelScope.launch {
            noteDao.updateNotesFolder(oldName, trimmedNew)
        }
        return true
    }

    fun deleteFolder(name: String) {
        val current = _foldersList.value.toMutableList()
        val index = current.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (index != -1) {
            current.removeAt(index)
            saveFolders(current)

            viewModelScope.launch {
                noteDao.updateNotesFolder(name, "Personal")
            }
        }
    }

    fun getFolderColor(folderName: String): androidx.compose.ui.graphics.Color {
        val match = _foldersList.value.find { it.name.equals(folderName, ignoreCase = true) }
        return if (match != null) {
            try {
                androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(match.colorHex))
            } catch (e: Exception) {
                SamNoteOrange
            }
        } else {
            when (folderName) {
                "Personal" -> androidx.compose.ui.graphics.Color(0xFF9C27B0)
                "Work" -> androidx.compose.ui.graphics.Color(0xFF2196F3)
                "Study" -> androidx.compose.ui.graphics.Color(0xFF4CAF50)
                "Ideas" -> androidx.compose.ui.graphics.Color(0xFFFF9800)
                else -> SamNoteOrange
            }
        }
    }


    // Current search text
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // Underlying flow of all notes from DB (ordered by pin + updatedAt)
    private val allNotesFlow: Flow<List<NoteEntity>> = noteDao.getAllNotes()

    val allNotes: StateFlow<List<NoteEntity>> = allNotesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    // Notes exposed to UI, filtered by folder + search
    val notes: StateFlow<List<NoteEntity>> =
        combine(allNotesFlow, _currentFolder, _searchQuery) { allNotes, folder, query ->
            var list = allNotes

            // Filter by folder (except "All")
            if (folder != "All") {
                list = list.filter { it.folder == folder }
            }

            // Filter by search query
            if (query.isNotBlank()) {
                val q = query.lowercase()
                list = list.filter { note ->
                    note.title.lowercase().contains(q) ||
                            note.content.lowercase().contains(q)
                }
            }

            list
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // Currently selected note for editing (null = new note)
    private val _currentNote = MutableStateFlow<NoteEntity?>(null)
    val currentNote: StateFlow<NoteEntity?> = _currentNote

    fun changeFolder(folder: String) {
        _currentFolder.value = folder
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun startNewNote() {
        _currentNote.value = null
    }

    fun startEditNote(note: NoteEntity) {
        _currentNote.value = note
    }

    suspend fun importPdf(
        title: String,
        folder: String,
        pdfFilePath: String,
        pdfPageCount: Int
    ): NoteEntity {
        val now = System.currentTimeMillis()
        val newNote = NoteEntity(
            title = title,
            content = "",
            folder = folder,
            isPinned = false,
            createdAt = now,
            updatedAt = now,
            hasDrawing = false,
            drawingData = null,
            pdfFilePath = pdfFilePath,
            pdfPageCount = pdfPageCount,
            imageFilePath = null
        )
        val newId = noteDao.insertNote(newNote)
        val finalNote = newNote.copy(id = newId)
        _currentNote.value = finalNote
        return finalNote
    }

    fun clearCurrentNote() {
        _currentNote.value = null
    }

    /**
     * Save note text + drawing together.
     *
     * @param title        Text title
     * @param content      Text content
     * @param drawingData  Serialized strokes string (or null if no drawing)
     * @param folder       Target folder name (optional)
     * @param pdfFilePath  Attached PDF path (optional)
     * @param pdfPageCount Page count of PDF (optional)
     */
    fun saveNote(
        title: String,
        content: String,
        drawingData: String?,
        folder: String? = null,
        pdfFilePath: String? = null,
        pdfPageCount: Int? = null,
        imageFilePath: String? = null
    ) {
        viewModelScope.launch {
            val trimmedTitle = title.trim()
            val trimmedContent = content.trim()
            val now = System.currentTimeMillis()

            // If everything is empty including drawing, pdf, and image, do not save
            if (trimmedTitle.isEmpty() && trimmedContent.isEmpty() && drawingData.isNullOrBlank() && pdfFilePath.isNullOrBlank() && imageFilePath.isNullOrBlank()) {
                return@launch
            }

            val existing = _currentNote.value

            if (existing == null) {
                // New note: use the passed folder, or currently selected folder
                val folderForNewNote = folder ?: _currentFolder.value.ifBlank { "All" }

                val newNote = NoteEntity(
                    title = trimmedTitle,
                    content = trimmedContent,
                    folder = folderForNewNote,
                    isPinned = false,
                    createdAt = now,
                    updatedAt = now,
                    hasDrawing = !drawingData.isNullOrBlank(),
                    drawingData = drawingData,
                    pdfFilePath = pdfFilePath,
                    pdfPageCount = pdfPageCount,
                    imageFilePath = imageFilePath
                )

                val newId = noteDao.insertNote(newNote)
                val final = newNote.copy(id = newId)
                _currentNote.value = final
            } else {
                // Update existing note
                val updated = existing.copy(
                    title = trimmedTitle,
                    content = trimmedContent,
                    folder = folder ?: existing.folder,
                    updatedAt = now,
                    hasDrawing = !drawingData.isNullOrBlank(),
                    drawingData = drawingData,
                    pdfFilePath = pdfFilePath ?: existing.pdfFilePath,
                    pdfPageCount = pdfPageCount ?: existing.pdfPageCount,
                    imageFilePath = imageFilePath ?: existing.imageFilePath
                )
                noteDao.updateNote(updated)
                _currentNote.value = updated
            }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            if (_currentNote.value?.id == note.id) {
                _currentNote.value = null
            }
            noteDao.deleteNote(note)
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            val updated = note.copy(
                isPinned = !note.isPinned,
                updatedAt = System.currentTimeMillis()
            )
            noteDao.updateNote(updated)

            if (_currentNote.value?.id == note.id) {
                _currentNote.value = updated
            }
        }
    }
}

data class CustomFolder(
    val name: String,
    val colorHex: String
)

