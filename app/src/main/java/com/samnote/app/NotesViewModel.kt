package com.samnote.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samnote.app.data.local.db.SamNoteDatabase
import com.samnote.app.data.local.entity.NoteEntity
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

    // Fixed folder list for now
    val folderOptions: List<String> = listOf("All", "Personal", "Work", "Study", "Ideas")

    // Currently selected folder
    private val _currentFolder = MutableStateFlow("All")
    val currentFolder: StateFlow<String> = _currentFolder

    // Current search text
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // Underlying flow of all notes from DB (ordered by pin + updatedAt)
    private val allNotesFlow: Flow<List<NoteEntity>> = noteDao.getAllNotes()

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

    fun clearCurrentNote() {
        _currentNote.value = null
    }

    /**
     * Save note text + drawing together.
     *
     * @param title       Text title
     * @param content     Text content
     * @param drawingData Serialized strokes string (or null if no drawing)
     */
    fun saveNote(title: String, content: String, drawingData: String?) {
        viewModelScope.launch {
            val trimmedTitle = title.trim()
            val trimmedContent = content.trim()
            val now = System.currentTimeMillis()

            // If everything is empty including drawing, do not save
            if (trimmedTitle.isEmpty() && trimmedContent.isEmpty() && drawingData.isNullOrBlank()) {
                return@launch
            }

            val existing = _currentNote.value

            if (existing == null) {
                // New note: use currently selected folder
                val folderForNewNote = _currentFolder.value.ifBlank { "All" }

                val newNote = NoteEntity(
                    title = trimmedTitle,
                    content = trimmedContent,
                    folder = folderForNewNote,
                    isPinned = false,
                    createdAt = now,
                    updatedAt = now,
                    hasDrawing = !drawingData.isNullOrBlank(),
                    drawingData = drawingData
                )

                val newId = noteDao.insertNote(newNote)
                val final = newNote.copy(id = newId)
                _currentNote.value = final
            } else {
                // Update existing note
                val updated = existing.copy(
                    title = trimmedTitle,
                    content = trimmedContent,
                    updatedAt = now,
                    hasDrawing = !drawingData.isNullOrBlank(),
                    drawingData = drawingData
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
