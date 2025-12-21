package com.samnote.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samnote.app.data.local.entity.NoteEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Icons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.ui.graphics.graphicsLayer

// NOTE: strokesToString() and strokesFromString() come from DrawingUtils.kt in same package

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                val notesViewModel: NotesViewModel = viewModel(
                    factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
                )
                SamNoteApp(notesViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamNoteApp(viewModel: NotesViewModel) {
    val notes by viewModel.notes.collectAsState()
    val currentNote by viewModel.currentNote.collectAsState()
    val currentFolder by viewModel.currentFolder.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val folderOptions = viewModel.folderOptions

    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 800

    // Phone-only: are we in full-screen editor?
    var isPhoneInEditor by remember { mutableStateOf(false) }

    // When a note is selected for edit on phone, go into editor
    LaunchedEffect(currentNote) {
        if (!isTablet && currentNote != null) {
            isPhoneInEditor = true
        }
    }

    var isDeleteConfirmOpen by remember { mutableStateOf<NoteEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sam Note") }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.startNewNote()
                    if (!isTablet) {
                        isPhoneInEditor = true
                    }
                }
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "Add note")
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            if (isTablet) {
                // ---------------- TABLET: TWO-PANE ----------------
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                ) {
                    // LEFT: folder + search + list
                    Column(
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                    ) {
                        FolderSelectorRow(
                            folders = folderOptions,
                            currentFolder = currentFolder,
                            onFolderSelected = { viewModel.changeFolder(it) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SearchField(
                            query = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (notes.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No notes in this folder. Tap + to create one.")
                            }
                        } else {
                            NotesList(
                                notes = notes,
                                onNoteClick = { note ->
                                    viewModel.startEditNote(note)
                                },
                                onDeleteClick = { note ->
                                    isDeleteConfirmOpen = note
                                },
                                onPinClick = { note ->
                                    viewModel.togglePin(note)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // RIGHT: Editor (title + unified page canvas)
                    Surface(
                        modifier = Modifier
                            .weight(0.6f)
                            .fillMaxHeight(),
                        tonalElevation = 2.dp
                    ) {
                        NoteEditorPane(
                            note = currentNote,
                            isPhone = false,
                            onBack = { /* no-op on tablet */ },
                            onSave = { title, pageText, drawingData ->
                                viewModel.saveNote(title, pageText, drawingData)
                            }
                        )
                    }
                }
            } else {
                // ---------------- PHONE ----------------
                if (!isPhoneInEditor) {
                    // LIST SCREEN
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    ) {
                        FolderSelectorRow(
                            folders = folderOptions,
                            currentFolder = currentFolder,
                            onFolderSelected = { viewModel.changeFolder(it) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SearchField(
                            query = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (notes.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No notes in this folder. Tap + to create one.")
                            }
                        } else {
                            NotesList(
                                notes = notes,
                                onNoteClick = { note ->
                                    viewModel.startEditNote(note)
                                },
                                onDeleteClick = { note ->
                                    isDeleteConfirmOpen = note
                                },
                                onPinClick = { note ->
                                    viewModel.togglePin(note)
                                }
                            )
                        }
                    }
                } else {
                    // FULL-SCREEN EDITOR (title + unified page canvas)
                    NoteEditorPane(
                        note = currentNote,
                        isPhone = true,
                        onBack = {
                            isPhoneInEditor = false
                            viewModel.clearCurrentNote()
                        },
                        onSave = { title, pageText, drawingData ->
                            viewModel.saveNote(title, pageText, drawingData)
                            isPhoneInEditor = false
                            viewModel.clearCurrentNote()
                        }
                    )
                }
            }

            // Delete confirmation dialog
            isDeleteConfirmOpen?.let { noteToDelete ->
                DeleteConfirmDialog(
                    note = noteToDelete,
                    onConfirm = {
                        viewModel.deleteNote(noteToDelete)
                        isDeleteConfirmOpen = null
                    },
                    onDismiss = {
                        isDeleteConfirmOpen = null
                    }
                )
            }
        }
    }
}

@Composable
fun FolderSelectorRow(
    folders: List<String>,
    currentFolder: String,
    onFolderSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        folders.forEach { folder ->
            val isSelected = folder == currentFolder
            TextButton(
                onClick = { onFolderSelected(folder) }
            ) {
                Text(
                    text = folder,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text("Search") }
    )
}

@Composable
fun NotesList(
    notes: List<NoteEntity>,
    onNoteClick: (NoteEntity) -> Unit,
    onDeleteClick: (NoteEntity) -> Unit,
    onPinClick: (NoteEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(notes) { note ->
            NoteItem(
                note = note,
                onClick = { onNoteClick(note) },
                onDeleteClick = { onDeleteClick(note) },
                onPinClick = { onPinClick(note) }
            )
        }
    }
}

@Composable
fun NoteItem(
    note: NoteEntity,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onPinClick: () -> Unit
) {
    val dateText = remember(note.updatedAt) {
        val format = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        format.format(Date(note.updatedAt))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (note.title.isBlank()) "(Untitled)" else note.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (note.content.isNotBlank()) {
                    Text(
                        text = note.content.trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            // Pin icon
            IconButton(onClick = onPinClick) {
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Unpin"
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = "Pin"
                    )
                }
            }

            // Delete icon
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete note"
                )
            }
        }
    }
}

/**
 * One-page editor: title + page canvas (pen + one text block).
 */
@Composable
fun NoteEditorPane(
    note: NoteEntity?,
    isPhone: Boolean,
    onBack: () -> Unit,
    onSave: (String, String, String?) -> Unit
) {
    // Title text
    var titleText by remember(note?.id) {
        mutableStateOf(note?.title ?: "")
    }

    // Multiple text blocks on page
    var textBlocks by remember(note?.id) {
        val initialText = note?.content ?: ""
        val blocks = if (initialText.isBlank()) {
            emptyList()
        } else {
            // Put all existing content into one block at default position
            listOf(
                TextBlock(
                    id = 1L,
                    x = 80f,
                    y = 120f,
                    rotation = 0f,
                    text = initialText
                )
            )
        }
        mutableStateOf(blocks)
    }

    // Next ID for new blocks
    var nextBlockId by remember(note?.id) {
        val maxId = textBlocks.maxOfOrNull { it.id } ?: 0L
        mutableStateOf(maxId + 1L)
    }

    // Which block is currently selected (shows outline & rotate handle)
    var selectedBlockId by remember(note?.id) {
        mutableStateOf<Long?>(null)
    }

    // Drawing state - strokes from DB
    var strokes by remember(note?.id) {
        val base = strokesFromString(note?.drawingData)
        mutableStateOf(
            base.map { points ->
                ColoredStroke(
                    color = Color.Black,
                    width = 4f,
                    points = points
                )
            }
        )
    }
    var currentStroke by remember { mutableStateOf<ColoredStroke?>(null) }

    // Pen settings
    var currentColor by remember { mutableStateOf(Color.Black) }
    var currentWidth by remember { mutableStateOf(4f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // Header row: back (on phone) + save
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPhone) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Text(
                    text = "Editor",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    // Combine all text block contents when saving
                    val combinedText = textBlocks.joinToString("\n\n") { it.text }
                    val plainStrokes = strokes.map { it.points }
                    val drawingData =
                        if (plainStrokes.isEmpty()) null else strokesToString(plainStrokes)
                    onSave(titleText, combinedText, drawingData)
                }
            ) {
                Text("Save")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = titleText,
            onValueChange = { titleText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Title") }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Row with + Text button and info
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    // Add new text box somewhere in the canvas
                    val newBlock = TextBlock(
                        id = nextBlockId,
                        x = 120f,
                        y = 160f,
                        rotation = 0f,
                        text = ""
                    )
                    textBlocks = textBlocks + newBlock
                    selectedBlockId = newBlock.id
                    nextBlockId += 1L
                }
            ) {
                Text("+ Text")
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Draw with pen. Use text boxes: drag to move, round handle to rotate.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Toolbar for pen (color + thickness)
        DrawingToolbar(
            currentColor = currentColor,
            onColorSelected = { currentColor = it },
            currentWidth = currentWidth,
            onWidthSelected = { currentWidth = it }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Unified page: drawing + multiple text boxes
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 1) Drawing layer (pen always active)
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(currentColor, currentWidth, strokes) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentStroke = ColoredStroke(
                                    color = currentColor,
                                    width = currentWidth,
                                    points = listOf(offset)
                                )
                            },
                            onDrag = { change, _ ->
                                val newPoint = change.position
                                currentStroke = currentStroke?.copy(
                                    points = currentStroke!!.points + newPoint
                                )
                            },
                            onDragEnd = {
                                currentStroke?.let { s ->
                                    if (s.points.size >= 2) {
                                        strokes = strokes + s
                                    }
                                }
                                currentStroke = null
                            },
                            onDragCancel = {
                                currentStroke = null
                            }
                        )
                    }
            ) {
                // Finished strokes
                for (stroke in strokes) {
                    if (stroke.points.size >= 2) {
                        val path = Path().apply {
                            moveTo(stroke.points.first().x, stroke.points.first().y)
                            stroke.points.drop(1).forEach { p ->
                                lineTo(p.x, p.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = stroke.color,
                            style = Stroke(
                                width = stroke.width,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Current stroke
                currentStroke?.let { stroke ->
                    if (stroke.points.size >= 2) {
                        val path = Path().apply {
                            moveTo(stroke.points.first().x, stroke.points.first().y)
                            stroke.points.drop(1).forEach { p ->
                                lineTo(p.x, p.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = stroke.color,
                            style = Stroke(
                                width = stroke.width,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }

            // 2) All text boxes on top
            textBlocks.forEach { block ->
                val isSelected = block.id == selectedBlockId

                Box(
                    modifier = Modifier
                        .offset { IntOffset(block.x.toInt(), block.y.toInt()) }
                        .graphicsLayer(rotationZ = block.rotation)
                        // Click: select this block (so outline & handle appear)
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            selectedBlockId = block.id
                        }
                        // Drag anywhere on the text box to move it
                        .pointerInput(block.id, textBlocks, selectedBlockId) {
                            detectDragGestures(
                                onDragStart = {
                                    selectedBlockId = block.id
                                },
                                onDrag = { change, dragAmount ->
                                    textBlocks = textBlocks.map {
                                        if (it.id == block.id) {
                                            it.copy(
                                                x = it.x + dragAmount.x,
                                                y = it.y + dragAmount.y
                                            )
                                        } else it
                                    }
                                }
                            )
                        }
                ) {
                    // Inner box to group text + optional outline + rotate handle
                    Box(
                        modifier = Modifier
                            .padding(2.dp)
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .padding(4.dp)
                    ) {
                        BasicTextField(
                            value = block.text,
                            onValueChange = { newText ->
                                textBlocks = textBlocks.map {
                                    if (it.id == block.id) it.copy(text = newText) else it
                                }
                            },
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp
                            ),
                            modifier = Modifier
                                .widthIn(min = 40.dp, max = 400.dp) // auto width with reasonable max
                        )

                        // Rotate handle (small round widget at top-right when selected)
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-8).dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape
                                    )
                                    .pointerInput(block.id, textBlocks) {
                                        detectDragGestures(
                                            onDrag = { change, dragAmount ->
                                                // Simple rotation: horizontal drag changes angle
                                                val deltaAngle = dragAmount.x
                                                textBlocks = textBlocks.map {
                                                    if (it.id == block.id) {
                                                        it.copy(rotation = it.rotation + deltaAngle)
                                                    } else it
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "⤾",
                                    style = TextStyle(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

        @Composable
fun DeleteConfirmDialog(
    note: NoteEntity,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { onDismiss() },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text("Delete note?")
        },
        text = {
            Text("Are you sure you want to delete this note?")
        }
    )
}

/* ===== Drawing helpers for unified page editor ===== */

data class ColoredStroke(
    val color: Color,
    val width: Float,
    val points: List<Offset>
)
data class TextBlock(
    val id: Long,
    val x: Float,
    val y: Float,
    val rotation: Float,
    val text: String
)


@Composable
private fun DrawingToolbar(
    currentColor: Color,
    onColorSelected: (Color) -> Unit,
    currentWidth: Float,
    onWidthSelected: (Float) -> Unit
) {
    val colors = listOf(
        Color.Black,
        Color(0xFF1565C0), // blue
        Color(0xFFC62828), // red
        Color(0xFF2E7D32)  // green
    )

    val widths = listOf(2f, 4f, 8f)

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Color row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Color:",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.width(8.dp))

            colors.forEach { color ->
                val isSelected = color == currentColor
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(color, CircleShape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .padding(2.dp)
                        .clickable {
                            onColorSelected(color)
                        }
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Width row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pen:",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.width(8.dp))

            widths.forEach { width ->
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .padding(horizontal = 4.dp)
                        .clickable { onWidthSelected(width) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(
                                when (width) {
                                    2f -> 2.dp
                                    4f -> 4.dp
                                    8f -> 8.dp
                                    else -> 4.dp
                                }
                            )
                            .background(
                                color = MaterialTheme.colorScheme.onSurface,
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}
