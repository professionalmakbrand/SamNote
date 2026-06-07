package com.samnote.app

import android.os.Bundle
import android.content.Context
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.samnote.app.data.local.entity.NoteEntity
import com.samnote.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.toArgb


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SamNoteTheme {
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
    val allNotes by viewModel.allNotes.collectAsState()
    val currentNote by viewModel.currentNote.collectAsState()
    val currentFolder by viewModel.currentFolder.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val folderOptions by viewModel.folderOptions.collectAsState()
    val foldersList by viewModel.foldersList.collectAsState()

    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 800

    var isEditingNote by remember { mutableStateOf(false) }

    var isDeleteConfirmOpen by remember { mutableStateOf<NoteEntity?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var isTabletSidebarVisible by remember { mutableStateOf(true) }

    // Folder management states
    var isManageFoldersOpen by remember { mutableStateOf(false) }
    var isAddFolderOpen by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<CustomFolder?>(null) }

    // PDF document selection launcher
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val fileName = "pdf_${System.currentTimeMillis()}.pdf"
                    context.openFileOutput(fileName, Context.MODE_PRIVATE).use { outputStream ->
                        inputStream?.copyTo(outputStream)
                    }
                    val localPath = context.getFileStreamPath(fileName).absolutePath

                    var pageCount = 1
                    try {
                        val parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                        if (parcelFileDescriptor != null) {
                            val pdfRenderer = android.graphics.pdf.PdfRenderer(parcelFileDescriptor)
                            pageCount = pdfRenderer.pageCount
                            pdfRenderer.close()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }

                    viewModel.saveNote(
                        title = "Imported PDF",
                        content = "This note has an attached PDF document.",
                        drawingData = null,
                        folder = if (currentFolder == "All") "Personal" else currentFolder,
                        pdfFilePath = localPath,
                        pdfPageCount = pageCount
                    )
                    isEditingNote = true
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    if (isEditingNote) {
        NoteEditorPane(
            note = currentNote,
            isPhone = !isTablet,
            getFolderColor = viewModel::getFolderColor,
            folderOptions = folderOptions,
            onBack = {
                isEditingNote = false
                viewModel.clearCurrentNote()
            },
            onSave = { title, content, drawingData, folder, pdfPath, pdfPages, imgPath ->
                viewModel.saveNote(title, content, drawingData, folder, pdfPath, pdfPages, imgPath)
                isEditingNote = false
                viewModel.clearCurrentNote()
                android.widget.Toast.makeText(context, "Note saved successfully", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    } else {
        if (isTablet) {
            // TABLET layout
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isTabletSidebarVisible) {
                        FolderSidebarContent(
                            folders = folderOptions,
                            currentFolder = currentFolder,
                            onFolderSelected = { viewModel.changeFolder(it) },
                            allNotes = allNotes,
                            getFolderColor = viewModel::getFolderColor,
                            onManageFoldersClick = { isManageFoldersOpen = true }
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        NotesListSection(
                            notes = notes,
                            currentFolder = currentFolder,
                            searchQuery = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) },
                            onNoteClick = { note ->
                                viewModel.startEditNote(note)
                                isEditingNote = true
                            },
                            onDeleteClick = { note -> isDeleteConfirmOpen = note },
                            onPinClick = { note -> viewModel.togglePin(note) },
                            onMenuClick = { isTabletSidebarVisible = !isTabletSidebarVisible },
                            isTablet = true,
                            onAddNoteClick = {
                                viewModel.startNewNote()
                                isEditingNote = true
                            },
                            onImportPdfClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                        )
                    }
                }
            }
        } else {
            // PHONE layout
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier.width(280.dp)
                    ) {
                        FolderSidebarContent(
                            folders = folderOptions,
                            currentFolder = currentFolder,
                            onFolderSelected = { viewModel.changeFolder(it) },
                            allNotes = allNotes,
                            getFolderColor = viewModel::getFolderColor,
                            onManageFoldersClick = { isManageFoldersOpen = true },
                            onCloseDrawer = {
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            ) {
                Scaffold { innerPadding ->
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize()
                    ) {
                        NotesListSection(
                            notes = notes,
                            currentFolder = currentFolder,
                            searchQuery = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) },
                            onNoteClick = { note ->
                                viewModel.startEditNote(note)
                                isEditingNote = true
                            },
                            onDeleteClick = { note -> isDeleteConfirmOpen = note },
                            onPinClick = { note -> viewModel.togglePin(note) },
                            onMenuClick = {
                                scope.launch { drawerState.open() }
                            },
                            isTablet = false,
                            onAddNoteClick = {
                                viewModel.startNewNote()
                                isEditingNote = true
                            },
                            onImportPdfClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }
                        )
                    }
                }
            }
        }
    }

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

    if (isManageFoldersOpen) {
        ManageFoldersDialog(
            foldersList = foldersList,
            onDismiss = { isManageFoldersOpen = false },
            onAddFolderClick = { isAddFolderOpen = true },
            onEditFolderClick = { editingFolder = it },
            onDeleteFolderClick = { viewModel.deleteFolder(it.name) }
        )
    }

    if (isAddFolderOpen || editingFolder != null) {
        AddEditFolderDialog(
            folder = editingFolder,
            onDismiss = {
                isAddFolderOpen = false
                editingFolder = null
            },
            onConfirm = { name, colorHex ->
                val success = if (editingFolder == null) {
                    viewModel.addFolder(name, colorHex)
                } else {
                    viewModel.renameFolder(editingFolder!!.name, name, colorHex)
                }
                if (success) {
                    isAddFolderOpen = false
                    editingFolder = null
                } else {
                    android.widget.Toast.makeText(context, "Folder name already exists!", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}


@Composable
fun FolderSidebarContent(
    folders: List<String>,
    currentFolder: String,
    onFolderSelected: (String) -> Unit,
    allNotes: List<NoteEntity>,
    getFolderColor: (String) -> Color,
    onManageFoldersClick: () -> Unit,
    onCloseDrawer: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(280.dp)
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 24.dp, top = 16.dp, start = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Logo Icon",
                tint = SamNoteOrange,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Sam",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = SamNoteOrange
            )
            Text(
                text = "Note",
                fontWeight = FontWeight.Light,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FOLDERS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onManageFoldersClick,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Manage folders",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            items(folders) { folder ->
                val isSelected = folder == currentFolder
                val noteCount = remember(allNotes, folder) {
                    if (folder == "All") {
                        allNotes.size
                    } else {
                        allNotes.count { it.folder == folder }
                    }
                }

                val folderColor = getFolderColor(folder)

                Surface(
                    onClick = {
                        onFolderSelected(folder)
                        onCloseDrawer()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) SamNoteOrangeLight else Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (folder == "All") {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = if (isSelected) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(folderColor, CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = folder,
                            color = if (isSelected) SamNoteOrange else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                            fontSize = 15.sp
                        )
                        Text(
                            text = noteCount.toString(),
                            color = if (isSelected) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    onClick = {},
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Trash",
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            fontSize = 15.sp
                        )
                        Text(
                            text = "0",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {}
                .padding(vertical = 12.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Settings",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
fun NotesListSection(
    notes: List<NoteEntity>,
    currentFolder: String,
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    onNoteClick: (NoteEntity) -> Unit,
    onDeleteClick: (NoteEntity) -> Unit,
    onPinClick: (NoteEntity) -> Unit,
    onMenuClick: () -> Unit,
    isTablet: Boolean,
    onAddNoteClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    val listState = rememberLazyListState()
    val showCollapsedHeader by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 100
        }
    }

    var sortOrder by remember { mutableStateOf("Date modified") } // "Date modified", "Date created", "Title"
    var isGridView by remember { mutableStateOf(true) }
    var isSortMenuExpanded by remember { mutableStateOf(false) }

    val sortedNotes = remember(notes, sortOrder) {
        when (sortOrder) {
            "Date modified" -> notes.sortedByDescending { it.updatedAt }
            "Date created" -> notes.sortedByDescending { it.createdAt }
            "Title" -> notes.sortedBy { it.title.lowercase() }
            else -> notes
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopSectionAppBar(
            title = currentFolder,
            notesCount = sortedNotes.size,
            showCollapsed = showCollapsedHeader,
            onMenuClick = onMenuClick,
            searchQuery = searchQuery,
            onQueryChange = onQueryChange,
            isTablet = isTablet,
            onAddNoteClick = onAddNoteClick,
            onImportPdfClick = onImportPdfClick
        )

        // Subheader sorting & grid/list layout switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                TextButton(
                    onClick = { isSortMenuExpanded = true },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = sortOrder,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Sort Options",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = isSortMenuExpanded,
                    onDismissRequest = { isSortMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Date modified", fontSize = 14.sp) },
                        onClick = {
                            sortOrder = "Date modified"
                            isSortMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Date created", fontSize = 14.sp) },
                        onClick = {
                            sortOrder = "Date created"
                            isSortMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Title", fontSize = 14.sp) },
                        onClick = {
                            sortOrder = "Title"
                            isSortMenuExpanded = false
                        }
                    )
                }
            }

            IconButton(
                onClick = { isGridView = !isGridView },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Filled.List else Icons.Default.GridView,
                    contentDescription = if (isGridView) "List View" else "Grid View",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (sortedNotes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No notes match your search" else "No notes here. Create one!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                if (isGridView) {
                    val columnsCount = if (isTablet) 3 else 2
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnsCount),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (currentFolder == "All") "All notes" else currentFolder,
                                    style = TextStyle(
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        letterSpacing = (-0.5).sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (sortedNotes.size == 1) "1 note" else "${sortedNotes.size} notes",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        val pinnedNotes = sortedNotes.filter { it.isPinned }
                        val regularNotes = sortedNotes.filter { !it.isPinned }

                        if (pinnedNotes.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = "PINNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SamNoteOrange,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            items(pinnedNotes) { note ->
                                NoteCardItem(
                                    note = note,
                                    onClick = { onNoteClick(note) },
                                    onDeleteClick = { onDeleteClick(note) },
                                    onPinClick = { onPinClick(note) }
                                )
                            }
                            if (regularNotes.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }

                        if (regularNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = "NOTES",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                            }
                            items(regularNotes) { note ->
                                NoteCardItem(
                                    note = note,
                                    onClick = { onNoteClick(note) },
                                    onDeleteClick = { onDeleteClick(note) },
                                    onPinClick = { onPinClick(note) }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (currentFolder == "All") "All notes" else currentFolder,
                                    style = TextStyle(
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        letterSpacing = (-0.5).sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (sortedNotes.size == 1) "1 note" else "${sortedNotes.size} notes",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        val pinnedNotes = sortedNotes.filter { it.isPinned }
                        val regularNotes = sortedNotes.filter { !it.isPinned }

                        if (pinnedNotes.isNotEmpty()) {
                            item {
                                Text(
                                    text = "PINNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SamNoteOrange,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            items(pinnedNotes) { note ->
                                NoteCardItem(
                                    note = note,
                                    onClick = { onNoteClick(note) },
                                    onDeleteClick = { onDeleteClick(note) },
                                    onPinClick = { onPinClick(note) }
                                )
                            }
                            if (regularNotes.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }

                        if (regularNotes.isNotEmpty()) {
                            if (pinnedNotes.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "NOTES",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }
                            }
                            items(regularNotes) { note ->
                                NoteCardItem(
                                    note = note,
                                    onClick = { onNoteClick(note) },
                                    onDeleteClick = { onDeleteClick(note) },
                                    onPinClick = { onPinClick(note) }
                                )
                            }
                        }
                    }
                }
            }

            if (!isTablet) {
                FloatingActionButton(
                    onClick = onAddNoteClick,
                    containerColor = SamNoteOrange,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(24.dp)
                        .shadow(4.dp, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add note",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TopSectionAppBar(
    title: String,
    notesCount: Int,
    showCollapsed: Boolean,
    onMenuClick: () -> Unit,
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    isTablet: Boolean,
    onAddNoteClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    var isSearchActive by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenuClick) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Toggle Panel",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            if (showCollapsed && !isSearchActive) {
                Text(
                    text = if (title == "All") "All notes" else title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (isSearchActive) {
                SearchField(
                    query = searchQuery,
                    onQueryChange = onQueryChange,
                    onCloseSearch = {
                        isSearchActive = false
                        onQueryChange("")
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .padding(horizontal = 4.dp)
                )
            } else {
                IconButton(onClick = { isSearchActive = true }) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Custom styled PDF import button
            Surface(
                onClick = onImportPdfClick,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)),
                color = Color.Transparent,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .clickable { onImportPdfClick() }
            ) {
                Text(
                    text = "PDF+",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            if (isTablet) {
                IconButton(onClick = onAddNoteClick) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New Note",
                        tint = SamNoteOrange
                    )
                }
            }

            IconButton(onClick = {}) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Options",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        if (!isSearchActive && !showCollapsed) {
            SearchField(
                query = searchQuery,
                onQueryChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onCloseSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search Icon",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp
                ),
                decorationBox = { innerTextField ->
                    if (query.isEmpty()) {
                        Text(
                            text = "Search notes",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            fontSize = 15.sp
                        )
                    }
                    innerTextField()
                }
            )
            if (query.isNotEmpty() || onCloseSearch != null) {
                IconButton(
                    onClick = {
                        if (query.isNotEmpty()) {
                            onQueryChange("")
                        } else {
                            onCloseSearch?.invoke()
                        }
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NoteCardItem(
    note: NoteEntity,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onPinClick: () -> Unit
) {
    val dateText = remember(note.updatedAt) {
        val format = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        format.format(Date(note.updatedAt))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .shadow(1.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (note.title.isBlank()) "(Untitled)" else note.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (note.title.isBlank()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (note.hasDrawing) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Has Stylus Drawing",
                            tint = SamNoteOrange,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (note.content.isNotBlank()) {
                    Text(
                        text = note.content.trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(onClick = onPinClick) {
                Icon(
                    imageVector = if (note.isPinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (note.isPinned) "Unpin" else "Pin",
                    tint = if (note.isPinned) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                )
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete note",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                )
            }
        }
    }
}

@Composable
fun PdfPageImage(pdfPath: String, pageIndex: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(pdfPath, pageIndex) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pdfPath, pageIndex) {
        kotlinx.coroutines.Dispatchers.IO.run {
            try {
                val file = java.io.File(pdfPath)
                if (file.exists()) {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    if (pageIndex < renderer.pageCount) {
                        val page = renderer.openPage(pageIndex)
                        val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        bitmap = bmp
                    }
                    renderer.close()
                    pfd.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    bitmap?.let {
        androidx.compose.foundation.Image(
            bitmap = it.asImageBitmap(),
            contentDescription = "PDF Page $pageIndex",
            modifier = modifier,
            alpha = 0.9f
        )
    }
}

@Composable
fun PenToTextDialog(
    initialText: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pen to Text", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Enter the recognized text:")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Type text here...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SamNoteOrange,
                        focusedLabelColor = SamNoteOrange
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                colors = ButtonDefaults.textButtonColors(contentColor = SamNoteOrange)
            ) {
                Text("Insert", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun NoteEditorPane(
    note: NoteEntity?,
    isPhone: Boolean,
    getFolderColor: (String) -> Color,
    folderOptions: List<String>,
    onBack: () -> Unit,
    onSave: (String, String, String?, String?, String?, Int?, String?) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("samnote_prefs", Context.MODE_PRIVATE) }
    val coroutineScope = rememberCoroutineScope()
    val verticalScrollState = rememberScrollState()

    var titleText by remember(note?.id) {
        mutableStateOf(note?.title ?: "")
    }

    val density = androidx.compose.ui.platform.LocalDensity.current.density

    // Image layout states
    var imageX by remember(note?.id) {
        mutableStateOf(prefs.getFloat("image_x_${note?.id ?: 0L}", 100f))
    }
    var imageY by remember(note?.id) {
        mutableStateOf(prefs.getFloat("image_y_${note?.id ?: 0L}", 200f))
    }
    var imageWidth by remember(note?.id) {
        mutableStateOf(prefs.getFloat("image_w_${note?.id ?: 0L}", 300f))
    }
    var imageHeight by remember(note?.id) {
        mutableStateOf(prefs.getFloat("image_h_${note?.id ?: 0L}", 300f))
    }
    var isImageSelected by remember { mutableStateOf(false) }

    // Palm Rejection state
    var isPalmRejectionEnabled by remember { mutableStateOf(true) }

    var textBlocks by remember(note?.id) {
        val initialText = note?.content ?: ""
        val blocks = if (initialText.isBlank()) {
            emptyList()
        } else {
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

    var nextBlockId by remember(note?.id) {
        val maxId = textBlocks.maxOfOrNull { it.id } ?: 0L
        mutableStateOf(maxId + 1L)
    }

    var selectedBlockId by remember(note?.id) {
        mutableStateOf<Long?>(null)
    }

    var strokes by remember(note?.id) {
        val base = strokesFromString(note?.drawingData)
        mutableStateOf(base)
    }

    var currentStroke by remember { mutableStateOf<ColoredStroke?>(null) }

    // Pen to text dialog states
    var isPenToTextDialogOpen by remember { mutableStateOf(false) }
    var penToTextInsertPosition by remember { mutableStateOf(Offset(120f, 160f)) }

    // S-Pen toolbar settings
    var activeTool by remember { mutableStateOf("pen") } // "keyboard", "pen", "highlighter", "eraser", "lasso", "style_brush", "laser_pointer"
    var currentColor by remember { mutableStateOf(Color.Black) }
    var currentWidth by remember { mutableStateOf(4f) }

    // Highlighter settings
    var currentHighlighterColor by remember { mutableStateOf(Color(0xFFFFF176)) }
    var currentHighlighterWidth by remember { mutableStateOf(16f) }
    val eraserWidth = 32f

    // OnePlus Pen undo/redo history
    val undoHistory = remember(note?.id) { mutableStateListOf<List<ColoredStroke>>() }
    val redoHistory = remember(note?.id) { mutableStateListOf<List<ColoredStroke>>() }

    // Mode presentations
    var isEditMode by remember { mutableStateOf(true) }
    var currentNoteFolder by remember(note?.id) {
        mutableStateOf(note?.folder ?: "Personal")
    }
    var isFolderMenuExpanded by remember { mutableStateOf(false) }

    // Page styling
    var pageTemplate by remember(note?.id) {
        val default = prefs.getString("note_template_${note?.id ?: 0L}", "Blank") ?: "Blank"
        mutableStateOf(default)
    }
    var pageColorName by remember(note?.id) {
        val default = prefs.getString("note_color_${note?.id ?: 0L}", "White") ?: "White"
        mutableStateOf(default)
    }

    // Toggle states for advanced S-Pen tools
    var isAutoShapeEnabled by remember { mutableStateOf(false) }
    var isCanvasLocked by remember { mutableStateOf(false) }
    var isEasyWritingPadOpen by remember { mutableStateOf(false) }

    // Lasso selection states
    var lassoPath by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedStrokes by remember { mutableStateOf<List<ColoredStroke>>(emptyList()) }
    var lassoBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var isDraggingSelectedStrokes by remember { mutableStateOf(false) }

    // Laser pointer fading strokes list
    var laserStrokes by remember { mutableStateOf<List<LaserStroke>>(emptyList()) }

    // Easy Writing Pad Viewport
    var easyWritingViewportOffset by remember { mutableStateOf(Offset(80f, 150f)) }
    val easyWritingViewportSize = Size(360f, 180f)
    val easyWritingScale = 0.25f

    // Laser fading effect coroutine
    LaunchedEffect(laserStrokes) {
        if (laserStrokes.isNotEmpty()) {
            kotlinx.coroutines.delay(50)
            val now = System.currentTimeMillis()
            laserStrokes = laserStrokes.filter { now - it.timestamp < 1500 }
        }
    }

    // Image background attachment path
    var noteImagePath by remember(note?.id) {
        mutableStateOf(note?.imageFilePath)
    }

    // PDF background attachment path
    var notePdfPath by remember(note?.id) {
        mutableStateOf(note?.pdfFilePath)
    }

    var notePdfPageCount by remember(note?.id) {
        mutableStateOf(note?.pdfPageCount ?: 1)
    }

    var zoomScale by remember { mutableStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val saveImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        val bitmap = ShareUtils.generateNoteBitmap(
                            context = context,
                            title = titleText,
                            textBlocks = textBlocks,
                            strokes = strokes,
                            pageColorName = pageColorName,
                            pageTemplate = pageTemplate,
                            imagePath = noteImagePath,
                            pdfPath = notePdfPath,
                            pageCount = notePdfPageCount
                        )
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                    }
                    coroutineScope.launch {
                        android.widget.Toast.makeText(context, "Saved image successfully", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    coroutineScope.launch {
                        android.widget.Toast.makeText(context, "Failed to save image", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        ShareUtils.writeNoteToPdf(
                            context = context,
                            title = titleText,
                            textBlocks = textBlocks,
                            strokes = strokes,
                            pageColorName = pageColorName,
                            pageTemplate = pageTemplate,
                            imagePath = noteImagePath,
                            pdfPath = notePdfPath,
                            pageCount = notePdfPageCount,
                            outputStream = outputStream
                        )
                    }
                    coroutineScope.launch {
                        android.widget.Toast.makeText(context, "Saved PDF successfully", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    coroutineScope.launch {
                        android.widget.Toast.makeText(context, "Failed to save PDF", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    androidx.activity.compose.BackHandler {
        val combinedText = textBlocks.joinToString("\n\n") { it.text }
        val drawingData = if (strokes.isEmpty()) null else strokesToString(strokes)
        prefs.edit().apply {
            putFloat("image_x_${note?.id ?: 0L}", imageX)
            putFloat("image_y_${note?.id ?: 0L}", imageY)
            putFloat("image_w_${note?.id ?: 0L}", imageWidth)
            putFloat("image_h_${note?.id ?: 0L}", imageHeight)
        }.apply()
        onSave(titleText, combinedText, drawingData, currentNoteFolder, notePdfPath, notePdfPageCount, noteImagePath)
    }

    // Picker launch configurations
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val fileName = "img_${System.currentTimeMillis()}.jpg"
                context.openFileOutput(fileName, Context.MODE_PRIVATE).use { outputStream ->
                    inputStream?.copyTo(outputStream)
                }
                val localPath = context.getFileStreamPath(fileName).absolutePath
                noteImagePath = localPath
                // Reset image coordinates and select it
                imageX = 100f
                imageY = 200f
                imageWidth = 300f
                imageHeight = 300f
                isImageSelected = true
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val fileName = "pdf_${System.currentTimeMillis()}.pdf"
                context.openFileOutput(fileName, Context.MODE_PRIVATE).use { outputStream ->
                    inputStream?.copyTo(outputStream)
                }
                val localPath = context.getFileStreamPath(fileName).absolutePath

                var pageCount = 1
                try {
                    val parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    if (parcelFileDescriptor != null) {
                        val pdfRenderer = android.graphics.pdf.PdfRenderer(parcelFileDescriptor)
                        pageCount = pdfRenderer.pageCount
                        pdfRenderer.close()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                notePdfPath = localPath
                notePdfPageCount = pageCount
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val dateFormatted = remember(note?.updatedAt) {
        val format = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        format.format(Date(note?.updatedAt ?: System.currentTimeMillis()))
    }

    // Background Image bitmap
    val bgImageBitmap = remember(noteImagePath) {
        if (noteImagePath != null) {
            try {
                BitmapFactory.decodeFile(noteImagePath)
            } catch (e: Exception) {
                null
            }
        } else null
    }

    // Background PDF page bitmap
    val bgPdfBitmap = remember(notePdfPath) {
        if (notePdfPath != null) {
            try {
                val file = java.io.File(notePdfPath!!)
                if (file.exists()) {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        renderer.close()
                        pfd.close()
                        bitmap
                    } else {
                        renderer.close()
                        pfd.close()
                        null
                    }
                } else null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        } else null
    }

    var isAttachmentMenuExpanded by remember { mutableStateOf(false) }
    var isMoreMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeskBackground)
    ) {
        // TOP HEADER: Title area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                val combinedText = textBlocks.joinToString("\n\n") { it.text }
                val drawingData = if (strokes.isEmpty()) null else strokesToString(strokes)
                prefs.edit().apply {
                    putFloat("image_x_${note?.id ?: 0L}", imageX)
                    putFloat("image_y_${note?.id ?: 0L}", imageY)
                    putFloat("image_w_${note?.id ?: 0L}", imageWidth)
                    putFloat("image_h_${note?.id ?: 0L}", imageHeight)
                }.apply()
                onSave(titleText, combinedText, drawingData, currentNoteFolder, notePdfPath, notePdfPageCount, noteImagePath)
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = if (note == null) "New Note" else "Edit Note",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            // Attachment trigger
            Box {
                IconButton(onClick = { isAttachmentMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Add Attachment",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(
                    expanded = isAttachmentMenuExpanded,
                    onDismissRequest = { isAttachmentMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Image") },
                        onClick = {
                            isAttachmentMenuExpanded = false
                            imagePickerLauncher.launch("image/*")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("PDF document") },
                        onClick = {
                            isAttachmentMenuExpanded = false
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("+ Add text block") },
                        onClick = {
                            isAttachmentMenuExpanded = false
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
                    )
                }
            }

            // Read/Edit switch
            IconButton(onClick = { isEditMode = !isEditMode }) {
                Icon(
                    imageVector = if (isEditMode) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                    contentDescription = if (isEditMode) "Switch to View Mode" else "Switch to Edit Mode",
                    tint = if (isEditMode) SamNoteOrange else MaterialTheme.colorScheme.onBackground
                )
            }

            // More Options (Templates, Color, Sharing)
            Box {
                IconButton(onClick = { isMoreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(
                    expanded = isMoreMenuExpanded,
                    onDismissRequest = { isMoreMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Share as Image") },
                        onClick = {
                            isMoreMenuExpanded = false
                            ShareUtils.shareNoteAsImage(
                                context = context,
                                title = titleText,
                                textBlocks = textBlocks,
                                strokes = strokes,
                                pageColorName = pageColorName,
                                pageTemplate = pageTemplate,
                                imagePath = noteImagePath,
                                pdfPath = notePdfPath,
                                pageCount = notePdfPageCount
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share as PDF") },
                        onClick = {
                            isMoreMenuExpanded = false
                            ShareUtils.shareNoteAsPdf(
                                context = context,
                                title = titleText,
                                textBlocks = textBlocks,
                                strokes = strokes,
                                pageColorName = pageColorName,
                                pageTemplate = pageTemplate,
                                imagePath = noteImagePath,
                                pdfPath = notePdfPath,
                                pageCount = notePdfPageCount
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Save as Image (to Files)") },
                        onClick = {
                            isMoreMenuExpanded = false
                            saveImageLauncher.launch("${titleText.ifBlank { "Untitled" }.replace(" ", "_")}_note.png")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Save as PDF (to Files)") },
                        onClick = {
                            isMoreMenuExpanded = false
                            savePdfLauncher.launch("${titleText.ifBlank { "Untitled" }.replace(" ", "_")}_note.pdf")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Template: $pageTemplate") },
                        onClick = {
                            val next = when (pageTemplate) {
                                "Blank" -> "Ruled"
                                "Ruled" -> "Grid"
                                "Grid" -> "Dotted"
                                else -> "Blank"
                            }
                            pageTemplate = next
                            prefs.edit().putString("note_template_${note?.id ?: 0L}", next).apply()
                            isMoreMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add Page") },
                        onClick = {
                            isMoreMenuExpanded = false
                            coroutineScope.launch {
                                notePdfPageCount += 1
                                kotlinx.coroutines.delay(100)
                                verticalScrollState.animateScrollTo(verticalScrollState.maxValue)
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Color: $pageColorName") },
                        onClick = {
                            val nextColor = when (pageColorName) {
                                "White" -> "Ivory"
                                "Ivory" -> "Soft Yellow"
                                "Soft Yellow" -> "Soft Blue"
                                "Soft Blue" -> "Soft Pink"
                                "Soft Pink" -> "Charcoal"
                                else -> "White"
                            }
                            pageColorName = nextColor
                            prefs.edit().putString("note_color_${note?.id ?: 0L}", nextColor).apply()
                            isMoreMenuExpanded = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    val combinedText = textBlocks.joinToString("\n\n") { it.text }
                    val drawingData = if (strokes.isEmpty()) null else strokesToString(strokes)
                    prefs.edit().apply {
                        putFloat("image_x_${note?.id ?: 0L}", imageX)
                        putFloat("image_y_${note?.id ?: 0L}", imageY)
                        putFloat("image_w_${note?.id ?: 0L}", imageWidth)
                        putFloat("image_h_${note?.id ?: 0L}", imageHeight)
                    }.apply()
                    onSave(titleText, combinedText, drawingData, currentNoteFolder, notePdfPath, notePdfPageCount, noteImagePath)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SamNoteOrange)
            ) {
                Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        // S-Pen Docked Horizontal Toolbar (Directly below the title bar)
        if (isEditMode) {
            DockedDrawingToolbar(
                activeTool = activeTool,
                onToolSelected = { tool ->
                    activeTool = tool
                    if (tool != "keyboard") {
                        selectedBlockId = null
                    }
                },
                currentColor = currentColor,
                onColorSelected = { currentColor = it },
                currentWidth = currentWidth,
                onWidthSelected = { currentWidth = it },
                currentHighlighterColor = currentHighlighterColor,
                onHighlighterColorSelected = { currentHighlighterColor = it },
                currentHighlighterWidth = currentHighlighterWidth,
                onHighlighterWidthSelected = { currentHighlighterWidth = it },
                onUndo = {
                    if (strokes.isNotEmpty()) {
                        redoHistory.add(strokes.toList())
                        strokes = if (undoHistory.isNotEmpty()) {
                            undoHistory.removeAt(undoHistory.size - 1)
                        } else {
                            emptyList()
                        }
                    }
                },
                onRedo = {
                    if (redoHistory.isNotEmpty()) {
                        undoHistory.add(strokes.toList())
                        strokes = redoHistory.removeAt(redoHistory.size - 1)
                    }
                },
                canUndo = strokes.isNotEmpty(),
                canRedo = redoHistory.isNotEmpty(),
                isAutoShapeEnabled = isAutoShapeEnabled,
                onAutoShapeToggled = { isAutoShapeEnabled = it },
                isCanvasLocked = isCanvasLocked,
                onCanvasLockedToggled = { isCanvasLocked = it },
                isPalmRejectionEnabled = isPalmRejectionEnabled,
                onPalmRejectionToggled = { isPalmRejectionEnabled = it },
                isGridViewEnabled = pageTemplate == "Grid",
                onGridViewToggled = { enabled ->
                    pageTemplate = if (enabled) "Grid" else "Blank"
                    prefs.edit().putString("note_template_${note?.id ?: 0L}", pageTemplate).apply()
                },
                isEasyWritingPadOpen = isEasyWritingPadOpen,
                onEasyWritingPadToggled = { isEasyWritingPadOpen = it },
                onCleanUpHandwriting = {
                    if (strokes.isNotEmpty()) {
                        undoHistory.add(strokes.toList())
                        redoHistory.clear()
                        strokes = smoothStrokes(strokes)
                    }
                },
                onOcrClick = {
                    if (strokes.isNotEmpty()) {
                        val lastStroke = strokes.last()
                        penToTextInsertPosition = lastStroke.points.firstOrNull() ?: Offset(120f, 160f)
                        isPenToTextDialogOpen = true
                    } else {
                        android.widget.Toast.makeText(context, "No handwriting strokes to convert", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        // DESK CANVAS: Sheet of Paper
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (isPhone) 8.dp else 16.dp, vertical = if (isPhone) 4.dp else 12.dp)
        ) {
            val paperColor = when (pageColorName) {
                "Ivory" -> Color(0xFFFCF9F2)
                "Soft Yellow" -> Color(0xFFFFFDE7)
                "Soft Blue" -> Color(0xFFE3F2FD)
                "Soft Pink" -> Color(0xFFFCE4EC)
                "Charcoal" -> Color(0xFF212121)
                else -> Color.White
            }

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(3.dp, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = paperColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Borderless Title Input on Page
                    BasicTextField(
                        value = titleText,
                        onValueChange = { if (isEditMode) titleText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (pageColorName == "Charcoal") Color.White else TextPrimary
                        ),
                        decorationBox = { innerTextField ->
                            if (titleText.isEmpty()) {
                                Text(
                                    text = "Title",
                                    color = if (pageColorName == "Charcoal") Color.White.copy(alpha = 0.3f) else TextSecondary.copy(alpha = 0.4f),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            innerTextField()
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Date & Folder indicator pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pageColorName == "Charcoal") Color.White.copy(alpha = 0.6f) else TextSecondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))

                        // Folder selection pill
                        val folderColor = getFolderColor(currentNoteFolder)
                        Box {
                            Surface(
                                onClick = { if (isEditMode) isFolderMenuExpanded = true },
                                shape = RoundedCornerShape(8.dp),
                                color = folderColor.copy(alpha = 0.15f),
                                border = BorderStroke(0.5.dp, folderColor.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = currentNoteFolder,
                                        color = folderColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isEditMode) {
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = "Select Folder",
                                            tint = folderColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = isFolderMenuExpanded,
                                onDismissRequest = { isFolderMenuExpanded = false }
                            ) {
                                folderOptions.filter { it != "All" }.forEach { folder ->
                                    DropdownMenuItem(
                                        text = { Text(folder) },
                                        onClick = {
                                            currentNoteFolder = folder
                                            isFolderMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = if (pageColorName == "Charcoal") Color.White.copy(alpha = 0.15f) else BorderLight.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(10.dp))

                    // Unified Page Layer: Pen writing + Text boxes + Background Templates

                    // Auto-Add Page on Force Scroll at bottom
                    LaunchedEffect(verticalScrollState.value, verticalScrollState.maxValue) {
                        if (verticalScrollState.maxValue > 0 && verticalScrollState.value >= verticalScrollState.maxValue - 15) {
                            notePdfPageCount += 1
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(verticalScrollState, enabled = !isCanvasLocked)
                            .pointerInput(note?.id) {
                                awaitEachGesture {
                                    var zoomStarted = false
                                    var initialDistance = 0f
                                    var initialZoomScale = zoomScale
                                    
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pointers = event.changes
                                        if (pointers.size >= 2) {
                                            val p1 = pointers[0].position
                                            val p2 = pointers[1].position
                                            val distance = kotlin.math.hypot(p1.x - p2.x, p1.y - p2.y)
                                            
                                            val centroid = (p1 + p2) / 2f
                                            val prevP1 = pointers[0].previousPosition
                                            val prevP2 = pointers[1].previousPosition
                                            val prevCentroid = (prevP1 + prevP2) / 2f
                                            val pan = centroid - prevCentroid
                                            
                                            if (!zoomStarted) {
                                                zoomStarted = true
                                                initialDistance = distance
                                                initialZoomScale = zoomScale
                                            } else {
                                                if (initialDistance > 0f) {
                                                    val scaleChange = distance / initialDistance
                                                    zoomScale = (initialZoomScale * scaleChange).coerceIn(1.0f, 4.0f)
                                                }
                                                panOffset = panOffset + pan
                                            }
                                            pointers.forEach { it.consume() }
                                        } else {
                                            zoomStarted = false
                                        }
                                    } while (pointers.any { it.pressed })
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(paperColor),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (zoomScale == 1.0f && panOffset != Offset.Zero) {
                                panOffset = Offset.Zero
                            }

                            val configuration = LocalConfiguration.current
                            val screenWidthDp = configuration.screenWidthDp
                            val availableWidthDp = screenWidthDp - (if (isPhone) 16 else 32)
                            val fitScale = availableWidthDp.toFloat() / 792f
                            val currentScale = fitScale * zoomScale

                            Box(
                                modifier = Modifier
                                    .width((792 * currentScale).dp)
                                    .height((1120 * notePdfPageCount * currentScale).dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(792.dp)
                                        .height((1120 * notePdfPageCount).dp)
                                        .graphicsLayer {
                                            scaleX = currentScale
                                            scaleY = currentScale
                                            translationX = panOffset.x
                                            translationY = panOffset.y
                                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                                        }
                                ) {
                                    // Underlay: Pages (drawn inside a Column)
                                    Column(
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        for (pageIndex in 0 until notePdfPageCount) {
                                            Box(
                                                modifier = Modifier
                                                    .width(792.dp)
                                                    .height(1120.dp)
                                            ) {
                                            // 1. Template drawings (lines / grids / dotted)
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val step = 32.dp.toPx()
                                                val lineColor = if (pageColorName == "Charcoal") Color.White.copy(alpha = 0.15f) else Color.Blue.copy(alpha = 0.08f)
                                                val width = 1.dp.toPx()

                                                if (pageTemplate == "Ruled") {
                                                    val lineCount = (size.height / step).toInt()
                                                    for (i in 1..lineCount) {
                                                        val y = i * step
                                                        drawLine(
                                                            color = lineColor,
                                                            start = Offset(0f, y),
                                                            end = Offset(size.width, y),
                                                            strokeWidth = width
                                                        )
                                                    }
                                                } else if (pageTemplate == "Grid") {
                                                    val xCount = (size.width / step).toInt()
                                                    val yCount = (size.height / step).toInt()
                                                    for (i in 1..xCount) {
                                                        val x = i * step
                                                        drawLine(
                                                            color = lineColor,
                                                            start = Offset(x, 0f),
                                                            end = Offset(x, size.height),
                                                            strokeWidth = width
                                                        )
                                                    }
                                                    for (i in 1..yCount) {
                                                        val y = i * step
                                                        drawLine(
                                                            color = lineColor,
                                                            start = Offset(0f, y),
                                                            end = Offset(size.width, y),
                                                            strokeWidth = width
                                                        )
                                                    }
                                                } else if (pageTemplate == "Dotted") {
                                                    val xCount = (size.width / step).toInt()
                                                    val yCount = (size.height / step).toInt()
                                                    for (i in 1..xCount) {
                                                        val x = i * step
                                                        for (j in 1..yCount) {
                                                            val y = j * step
                                                            drawCircle(
                                                                color = lineColor.copy(alpha = 0.3f),
                                                                radius = 1.5.dp.toPx(),
                                                                center = Offset(x, y)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // 2. Render background PDF page if attached
                                            notePdfPath?.let { path ->
                                                PdfPageImage(
                                                    pdfPath = path,
                                                    pageIndex = pageIndex,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            // 3. Render background Image (on the first page)
                                            if (pageIndex == 0) {
                                                bgImageBitmap?.let {
                                                    androidx.compose.foundation.Image(
                                                        bitmap = it.asImageBitmap(),
                                                        contentDescription = "Note background image",
                                                        modifier = Modifier.fillMaxSize(),
                                                        alpha = 0.85f
                                                    )
                                                }
                                            }

                                            // Draw a subtle divider between pages
                                            if (pageIndex < notePdfPageCount - 1) {
                                                HorizontalDivider(
                                                    color = if (pageColorName == "Charcoal") Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.1f),
                                                    thickness = 1.dp,
                                                    modifier = Modifier.align(Alignment.BottomCenter)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Interactive Image Card (rendered above pages, below drawing canvas)
                                if (noteImagePath != null) {
                                    bgImageBitmap?.let { bmp ->
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(imageX.toInt(), imageY.toInt()) }
                                                .size(imageWidth.dp, imageHeight.dp)
                                                .then(
                                                    if (isImageSelected) {
                                                        Modifier.border(BorderStroke(1.5.dp, SamNoteOrange), RoundedCornerShape(4.dp))
                                                    } else Modifier
                                                )
                                                .pointerInput(note?.id) {
                                                    awaitEachGesture {
                                                        val down = awaitFirstDown(requireUnconsumed = false)
                                                        if (down.type == androidx.compose.ui.input.pointer.PointerType.Touch) {
                                                            isImageSelected = true
                                                            down.consume()
                                                            drag(down.id) { change ->
                                                                val dragAmount = change.position - change.previousPosition
                                                                imageX += dragAmount.x
                                                                imageY += dragAmount.y
                                                                change.consume()
                                                            }
                                                        }
                                                    }
                                                }
                                        ) {
                                            androidx.compose.foundation.Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Imported image overlay",
                                                modifier = Modifier.fillMaxSize(),
                                                alpha = 0.85f
                                            )

                                            if (isImageSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .background(SamNoteOrange, CircleShape)
                                                        .align(Alignment.BottomEnd)
                                                        .offset(x = 8.dp, y = 8.dp)
                                                        .pointerInput(note?.id) {
                                                            awaitEachGesture {
                                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                                if (down.type == androidx.compose.ui.input.pointer.PointerType.Touch) {
                                                                    down.consume()
                                                                    drag(down.id) { change ->
                                                                        val dragAmount = change.position - change.previousPosition
                                                                        imageWidth = (imageWidth + dragAmount.x / density).coerceAtLeast(80f)
                                                                        imageHeight = (imageHeight + dragAmount.y / density).coerceAtLeast(80f)
                                                                        change.consume()
                                                                    }
                                                                }
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "↘",
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Overlay: Drawing Canvas
                                val activeCanvasModifier = if (isEditMode && activeTool != "keyboard") {
                                    Modifier
                                        .fillMaxSize()
                                        .pointerInput(activeTool, note?.id) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val imageBounds = if (noteImagePath != null) {
                                                    val wPx = imageWidth * density
                                                    val hPx = imageHeight * density
                                                    androidx.compose.ui.geometry.Rect(imageX, imageY, imageX + wPx, imageY + hPx)
                                                } else null
                                                
                                                val isTouchOnImage = imageBounds != null && imageBounds.contains(down.position)
                                                val isTouchOnResizeHandle = imageBounds != null && 
                                                    androidx.compose.ui.geometry.Rect(
                                                        imageBounds.right - 40f,
                                                        imageBounds.bottom - 40f,
                                                        imageBounds.right + 40f,
                                                        imageBounds.bottom + 40f
                                                    ).contains(down.position)
                                                    
                                                val isFinger = down.type == androidx.compose.ui.input.pointer.PointerType.Touch
                                                val shouldDraw = if (isFinger) {
                                                    !isPalmRejectionEnabled && !isTouchOnImage && !isTouchOnResizeHandle
                                                } else {
                                                    true
                                                }
                                                
                                                if (shouldDraw) {
                                                    var currentOffset = down.position
                                                    if (activeTool == "pen") {
                                                        undoHistory.add(strokes.toList())
                                                        redoHistory.clear()
                                                        currentStroke = ColoredStroke(
                                                            color = currentColor,
                                                            width = currentWidth,
                                                            points = listOf(currentOffset)
                                                        )
                                                    } else if (activeTool == "highlighter") {
                                                        undoHistory.add(strokes.toList())
                                                        redoHistory.clear()
                                                        currentStroke = ColoredStroke(
                                                            color = currentHighlighterColor.copy(alpha = 0.35f),
                                                            width = currentHighlighterWidth,
                                                            points = listOf(currentOffset)
                                                        )
                                                    } else if (activeTool == "eraser") {
                                                        undoHistory.add(strokes.toList())
                                                        redoHistory.clear()
                                                        strokes = strokes.filter { stroke ->
                                                            stroke.points.none { p ->
                                                                kotlin.math.sqrt((p.x - currentOffset.x) * (p.x - currentOffset.x) + (p.y - currentOffset.y) * (p.y - currentOffset.y)) < 25f
                                                            }
                                                        }
                                                    } else if (activeTool == "lasso") {
                                                        val bounds = lassoBounds
                                                        if (bounds != null && bounds.contains(currentOffset)) {
                                                            isDraggingSelectedStrokes = true
                                                        } else {
                                                            selectedStrokes = emptyList()
                                                            lassoBounds = null
                                                            isDraggingSelectedStrokes = false
                                                            lassoPath = listOf(currentOffset)
                                                        }
                                                    } else if (activeTool == "style_brush") {
                                                        undoHistory.add(strokes.toList())
                                                        redoHistory.clear()
                                                        strokes = strokes.map { stroke ->
                                                            val isNear = stroke.points.any { p ->
                                                                kotlin.math.sqrt((p.x - currentOffset.x) * (p.x - currentOffset.x) + (p.y - currentOffset.y) * (p.y - currentOffset.y)) < 25f
                                                            }
                                                            if (isNear) {
                                                                if (stroke.color.alpha < 1.0f) {
                                                                    stroke.copy(color = currentHighlighterColor.copy(alpha = 0.35f), width = currentHighlighterWidth)
                                                                } else {
                                                                    stroke.copy(color = currentColor, width = currentWidth)
                                                                }
                                                            } else stroke
                                                        }
                                                    } else if (activeTool == "laser_pointer") {
                                                        lassoPath = listOf(currentOffset)
                                                    }
                                                    
                                                    down.consume()
                                                    var dragSuccess = false
                                                    var holdTriggered = false
                                                    try {
                                                        if (activeTool == "pen" || activeTool == "highlighter") {
                                                            val currentPointerId = down.id
                                                            var lastPosition = down.position
                                                            var stationaryTimeStart = System.currentTimeMillis()
                                                            
                                                            while (true) {
                                                                val change = withTimeoutOrNull(50) {
                                                                    val event = awaitPointerEvent()
                                                                    event.changes.firstOrNull { it.id == currentPointerId }
                                                                }
                                                                val now = System.currentTimeMillis()
                                                                if (change != null) {
                                                                    if (!change.pressed) {
                                                                        break
                                                                    }
                                                                    val newPos = change.position
                                                                    val dist = kotlin.math.hypot(newPos.x - lastPosition.x, newPos.y - lastPosition.y)
                                                                    if (dist > 5f) {
                                                                        stationaryTimeStart = now
                                                                        lastPosition = newPos
                                                                    }
                                                                    currentOffset = newPos
                                                                    
                                                                    if (!holdTriggered) {
                                                                        currentStroke = currentStroke?.copy(
                                                                            points = currentStroke!!.points + currentOffset
                                                                        )
                                                                    }
                                                                    change.consume()
                                                                } else {
                                                                    if (!holdTriggered && (now - stationaryTimeStart) >= 600) {
                                                                        holdTriggered = true
                                                                        currentStroke?.let { s ->
                                                                            if (s.points.size >= 5) {
                                                                                val fittedPoints = tryFitShape(s.points)
                                                                                currentStroke = s.copy(points = fittedPoints)
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            dragSuccess = true
                                                        } else {
                                                            drag(down.id) { change ->
                                                                val dragAmount = change.position - change.previousPosition
                                                                currentOffset = change.position
                                                                
                                                                if (activeTool == "eraser") {
                                                                    strokes = strokes.filter { stroke ->
                                                                        stroke.points.none { p ->
                                                                            kotlin.math.sqrt((p.x - currentOffset.x) * (p.x - currentOffset.x) + (p.y - currentOffset.y) * (p.y - currentOffset.y)) < 25f
                                                                        }
                                                                    }
                                                                } else if (activeTool == "lasso") {
                                                                    if (isDraggingSelectedStrokes) {
                                                                        strokes = strokes.map { stroke ->
                                                                            if (stroke in selectedStrokes) {
                                                                                stroke.copy(points = stroke.points.map { it + dragAmount })
                                                                            } else stroke
                                                                        }
                                                                        selectedStrokes = selectedStrokes.map { stroke ->
                                                                            stroke.copy(points = stroke.points.map { it + dragAmount })
                                                                        }
                                                                        lassoBounds = lassoBounds?.translate(dragAmount)
                                                                    } else {
                                                                        lassoPath = lassoPath + currentOffset
                                                                    }
                                                                } else if (activeTool == "style_brush") {
                                                                    strokes = strokes.map { stroke ->
                                                                        val isNear = stroke.points.any { p ->
                                                                            kotlin.math.sqrt((p.x - currentOffset.x) * (p.x - currentOffset.x) + (p.y - currentOffset.y) * (p.y - currentOffset.y)) < 25f
                                                                        }
                                                                        if (isNear) {
                                                                            if (stroke.color.alpha < 1.0f) {
                                                                                stroke.copy(color = currentHighlighterColor.copy(alpha = 0.35f), width = currentHighlighterWidth)
                                                                            } else {
                                                                                stroke.copy(color = currentColor, width = currentWidth)
                                                                            }
                                                                        } else stroke
                                                                    }
                                                                } else if (activeTool == "laser_pointer") {
                                                                    lassoPath = lassoPath + currentOffset
                                                                }
                                                                
                                                                change.consume()
                                                                dragSuccess = true
                                                            }
                                                        }
                                                    } finally {
                                                        if (dragSuccess) {
                                                            if (activeTool == "pen" || activeTool == "highlighter") {
                                                                currentStroke?.let { s ->
                                                                    if (s.points.size >= 2) {
                                                                        val finalPoints = if (isAutoShapeEnabled || holdTriggered) tryFitShape(s.points) else s.points
                                                                        strokes = strokes + s.copy(points = finalPoints)
                                                                    }
                                                                }
                                                            } else if (activeTool == "lasso") {
                                                                if (isDraggingSelectedStrokes) {
                                                                    isDraggingSelectedStrokes = false
                                                                } else {
                                                                    if (lassoPath.size >= 3) {
                                                                        val minX = lassoPath.minOfOrNull { it.x } ?: 0f
                                                                        val maxX = lassoPath.maxOfOrNull { it.x } ?: 0f
                                                                        val minY = lassoPath.minOfOrNull { it.y } ?: 0f
                                                                        val maxY = lassoPath.maxOfOrNull { it.y } ?: 0f

                                                                        val selected = strokes.filter { stroke ->
                                                                            stroke.points.any { p -> p.x in minX..maxX && p.y in minY..maxY }
                                                                        }

                                                                        selectedStrokes = selected
                                                                        if (selected.isNotEmpty()) {
                                                                            val allPoints = selected.flatMap { it.points }
                                                                            val sMinX = allPoints.minOf { it.x }
                                                                            val sMaxX = allPoints.maxOf { it.x }
                                                                            val sMinY = allPoints.minOf { it.y }
                                                                            val sMaxY = allPoints.maxOf { it.y }
                                                                            lassoBounds = androidx.compose.ui.geometry.Rect(sMinX, sMinY, sMaxX, sMaxY)
                                                                        } else {
                                                                            lassoBounds = null
                                                                        }
                                                                    } else {
                                                                        selectedStrokes = emptyList()
                                                                        lassoBounds = null
                                                                    }
                                                                    lassoPath = emptyList()
                                                                }
                                                            } else if (activeTool == "laser_pointer") {
                                                                if (lassoPath.size >= 2) {
                                                                    laserStrokes = laserStrokes + LaserStroke(points = lassoPath, timestamp = System.currentTimeMillis())
                                                                }
                                                                lassoPath = emptyList()
                                                            }
                                                        } else {
                                                            isDraggingSelectedStrokes = false
                                                            lassoPath = emptyList()
                                                        }
                                                        currentStroke = null
                                                    }
                                                }
                                            }
                                        }
                                } else {
                                    Modifier.fillMaxSize()
                                }

                                val tapCanvasModifier = if (isEditMode) {
                                    Modifier.pointerInput(activeTool, lassoBounds, note?.id) {
                                        detectTapGestures { offset ->
                                            isImageSelected = false
                                            if (activeTool == "keyboard") {
                                                val newBlock = TextBlock(
                                                    id = nextBlockId,
                                                    x = offset.x,
                                                    y = offset.y,
                                                    rotation = 0f,
                                                    text = ""
                                                )
                                                textBlocks = textBlocks + newBlock
                                                selectedBlockId = newBlock.id
                                                nextBlockId += 1L
                                            } else if (activeTool == "lasso") {
                                                val bounds = lassoBounds
                                                if (bounds != null) {
                                                    if (!bounds.contains(offset)) {
                                                        selectedStrokes = emptyList()
                                                        lassoBounds = null
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                }

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(activeCanvasModifier)
                                        .then(tapCanvasModifier)
                                ) {
                                    // Separator logic: Render Highlighter strokes first
                                    val highlighterStrokes = strokes.filter { it.color.alpha < 1.0f }
                                    val penStrokes = strokes.filter { it.color.alpha >= 1.0f }

                                    // Draw highlighter strokes
                                    for (stroke in highlighterStrokes) {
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

                                    // Draw pen strokes
                                    for (stroke in penStrokes) {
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

                                    // Current active stroke drawing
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

                                    // Draw lasso temporary path
                                    if (activeTool == "lasso" && lassoPath.size >= 2) {
                                        val path = Path().apply {
                                            moveTo(lassoPath.first().x, lassoPath.first().y)
                                            lassoPath.drop(1).forEach { p ->
                                                lineTo(p.x, p.y)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = SamNoteOrange.copy(alpha = 0.6f),
                                            style = Stroke(
                                                width = 2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                            )
                                        )
                                    }

                                    // Draw lasso bounding box
                                    if (activeTool == "lasso") {
                                        lassoBounds?.let { bounds ->
                                            drawRect(
                                                color = SamNoteOrange,
                                                topLeft = bounds.topLeft,
                                                size = bounds.size,
                                                style = Stroke(
                                                    width = 2.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                                )
                                            )
                                        }
                                    }

                                    // Draw laser pointer fading strokes
                                    val laserNow = System.currentTimeMillis()
                                    for (laser in laserStrokes) {
                                        val elapsed = laserNow - laser.timestamp
                                        val alpha = 1f - (elapsed / 1500f)
                                        if (alpha > 0f && laser.points.size >= 2) {
                                            val path = Path().apply {
                                                moveTo(laser.points.first().x, laser.points.first().y)
                                                laser.points.drop(1).forEach { p ->
                                                    lineTo(p.x, p.y)
                                                }
                                            }
                                            drawPath(
                                                path = path,
                                                color = Color.Red.copy(alpha = alpha),
                                                style = Stroke(
                                                    width = 6f,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                    }

                                    // Draw Easy Writing Pad Viewport Rectangle
                                    if (isEasyWritingPadOpen) {
                                        drawRect(
                                            color = SamNoteOrange,
                                            topLeft = easyWritingViewportOffset,
                                            size = easyWritingViewportSize,
                                            style = Stroke(
                                                width = 2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                                            )
                                        )
                                    }
                                }

                                // Overlay: Text blocks
                                textBlocks.forEach { block ->
                                    val isSelected = block.id == selectedBlockId && isEditMode && activeTool == "keyboard"

                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(block.x.toInt(), block.y.toInt()) }
                                            .graphicsLayer(rotationZ = block.rotation)
                                            .clickable(
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() }
                                            ) {
                                                if (isEditMode && activeTool == "keyboard") selectedBlockId = block.id
                                            }
                                            .then(
                                                if (isEditMode && activeTool == "keyboard") {
                                                    Modifier.pointerInput(block.id) {
                                                        detectDragGestures(
                                                            onDragStart = { selectedBlockId = block.id },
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
                                                } else Modifier
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(
                                                            BorderStroke(1.dp, SamNoteOrange.copy(alpha = 0.5f)),
                                                            shape = RoundedCornerShape(4.dp)
                                                        )
                                                    } else Modifier
                                                )
                                                .padding(6.dp)
                                        ) {
                                            BasicTextField(
                                                value = block.text,
                                                onValueChange = { newText ->
                                                    textBlocks = textBlocks.map {
                                                        if (it.id == block.id) it.copy(text = newText) else it
                                                    }
                                                },
                                                enabled = isEditMode && activeTool == "keyboard",
                                                textStyle = TextStyle(
                                                    color = if (pageColorName == "Charcoal") Color.White else TextPrimary,
                                                    fontSize = 16.sp,
                                                    fontWeight = if (block.isBold) FontWeight.Bold else FontWeight.Normal,
                                                    fontStyle = if (block.isItalic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                                                    textDecoration = if (block.isUnderline) androidx.compose.ui.text.style.TextDecoration.Underline else androidx.compose.ui.text.style.TextDecoration.None,
                                                    textAlign = when (block.alignment) {
                                                        "Center" -> androidx.compose.ui.text.style.TextAlign.Center
                                                        "Right" -> androidx.compose.ui.text.style.TextAlign.Right
                                                        else -> androidx.compose.ui.text.style.TextAlign.Left
                                                    }
                                                ),
                                                modifier = Modifier.widthIn(min = 40.dp, max = 360.dp),
                                                decorationBox = { innerTextField ->
                                                    if (block.text.isEmpty() && isSelected) {
                                                        Text(
                                                            text = "Enter text...",
                                                            color = if (pageColorName == "Charcoal") Color.White.copy(alpha = 0.3f) else TextSecondary.copy(alpha = 0.3f),
                                                            fontSize = 16.sp
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                            )

                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .align(Alignment.TopEnd)
                                                        .offset(x = 10.dp, y = (-10).dp)
                                                        .background(SamNoteOrange, CircleShape)
                                                        .pointerInput(block.id) {
                                                            detectDragGestures(
                                                                onDrag = { change, dragAmount ->
                                                                    textBlocks = textBlocks.map {
                                                                        if (it.id == block.id) {
                                                                            it.copy(rotation = it.rotation + dragAmount.x * 0.5f)
                                                                        } else it
                                                                    }
                                                                }
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "⤾",
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                            // Add Page Button at the bottom
                            if (isEditMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                notePdfPageCount += 1
                                                kotlinx.coroutines.delay(100)
                                                verticalScrollState.animateScrollTo(verticalScrollState.maxValue)
                                            }
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SamNoteOrange),
                                        border = BorderStroke(1.dp, SamNoteOrange)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Add Page", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Easy Writing Pad Window
        if (isEasyWritingPadOpen && isEditMode) {
            EasyWritingPadWindow(
                currentColor = currentColor,
                currentWidth = currentWidth,
                activeTool = activeTool,
                currentHighlighterColor = currentHighlighterColor,
                currentHighlighterWidth = currentHighlighterWidth,
                onZoomStrokeDrawn = { zoomStroke ->
                    undoHistory.add(strokes.toList())
                    redoHistory.clear()
                    
                    val mappedPoints = zoomStroke.points.map { p ->
                        easyWritingViewportOffset + Offset(p.x * easyWritingScale, p.y * easyWritingScale)
                    }
                    val newStroke = zoomStroke.copy(points = mappedPoints)
                    strokes = strokes + newStroke
                }
            )
        }

        // Rich text formatting toolbar (docked at the bottom, above soft keyboard)
        if (isEditMode && activeTool == "keyboard" && selectedBlockId != null) {
            val selectedBlock = textBlocks.find { it.id == selectedBlockId }
            if (selectedBlock != null) {
                FormattingToolbar(
                    block = selectedBlock,
                    onBlockChanged = { updatedBlock ->
                        textBlocks = textBlocks.map { if (it.id == updatedBlock.id) updatedBlock else it }
                    },
                    onDeleteBlock = {
                        textBlocks = textBlocks.filter { it.id != selectedBlockId }
                        selectedBlockId = null
                    }
                )
            }
        }
    }
}

@Composable
fun DockedDrawingToolbar(
    activeTool: String,
    onToolSelected: (String) -> Unit,
    currentColor: Color,
    onColorSelected: (Color) -> Unit,
    currentWidth: Float,
    onWidthSelected: (Float) -> Unit,
    currentHighlighterColor: Color,
    onHighlighterColorSelected: (Color) -> Unit,
    currentHighlighterWidth: Float,
    onHighlighterWidthSelected: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    isAutoShapeEnabled: Boolean,
    onAutoShapeToggled: (Boolean) -> Unit,
    isCanvasLocked: Boolean,
    onCanvasLockedToggled: (Boolean) -> Unit,
    isPalmRejectionEnabled: Boolean,
    onPalmRejectionToggled: (Boolean) -> Unit,
    isGridViewEnabled: Boolean,
    onGridViewToggled: (Boolean) -> Unit,
    isEasyWritingPadOpen: Boolean,
    onEasyWritingPadToggled: (Boolean) -> Unit,
    onCleanUpHandwriting: () -> Unit,
    onOcrClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val penColors = listOf(Color.Black, Color(0xFF2196F3), Color(0xFFF44336), Color(0xFF4CAF50), Color(0xFFFFA726))
    val highlighterColors = listOf(Color(0xFFFFF176), Color(0xFF81C784), Color(0xFFF06292), Color(0xFF64B5F6), Color(0xFFFFB74D))
    val penWidths = listOf(2f, 4f, 8f, 12f)
    val highlighterWidths = listOf(12f, 20f, 32f, 48f)

    val activeColors = if (activeTool == "highlighter") highlighterColors else penColors
    val activeColor = if (activeTool == "highlighter") currentHighlighterColor else currentColor
    val activeWidths = if (activeTool == "highlighter") highlighterWidths else penWidths
    val activeWidth = if (activeTool == "highlighter") currentHighlighterWidth else currentWidth

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(2.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Keyboard Mode
            IconButton(
                onClick = { onToolSelected("keyboard") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "keyboard") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Keyboard,
                    contentDescription = "Keyboard Mode",
                    tint = if (activeTool == "keyboard") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pen Mode
            IconButton(
                onClick = { onToolSelected("pen") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "pen") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Brush,
                    contentDescription = "Pen Mode",
                    tint = if (activeTool == "pen") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Highlighter Mode
            IconButton(
                onClick = { onToolSelected("highlighter") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "highlighter") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.BorderColor,
                    contentDescription = "Highlighter Mode",
                    tint = if (activeTool == "highlighter") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Eraser Mode
            IconButton(
                onClick = { onToolSelected("eraser") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "eraser") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.AutoFixHigh,
                    contentDescription = "Eraser Mode",
                    tint = if (activeTool == "eraser") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Lasso Mode
            IconButton(
                onClick = { onToolSelected("lasso") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "lasso") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Gesture,
                    contentDescription = "Lasso Selection",
                    tint = if (activeTool == "lasso") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Style Brush (Change Style)
            IconButton(
                onClick = { onToolSelected("style_brush") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "style_brush") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.ColorLens,
                    contentDescription = "Style Brush",
                    tint = if (activeTool == "style_brush") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Laser Pointer
            IconButton(
                onClick = { onToolSelected("laser_pointer") },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (activeTool == "laser_pointer") SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Adjust,
                    contentDescription = "Laser Pointer",
                    tint = if (activeTool == "laser_pointer") SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Color preset circles
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeColors.forEach { color ->
                    val isSelected = color.toArgb() == activeColor.toArgb()
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(color, CircleShape)
                            .border(
                                width = if (isSelected) 2.dp else 0.dp,
                                color = if (isSelected) SamNoteOrange else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                if (activeTool == "highlighter") {
                                    onHighlighterColorSelected(color)
                                } else {
                                    onColorSelected(color)
                                }
                            }
                    )
                }
            }

            VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Thickness Selector
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeWidths.forEach { width ->
                    val isSelected = width == activeWidth
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clickable {
                                if (activeTool == "highlighter") {
                                    onHighlighterWidthSelected(width)
                                } else {
                                    onWidthSelected(width)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(
                                    when (width) {
                                        2f -> 6.dp
                                        4f -> 10.dp
                                        8f -> 14.dp
                                        12f -> 16.dp
                                        20f -> 18.dp
                                        32f -> 22.dp
                                        48f -> 26.dp
                                        else -> 10.dp
                                    }
                                )
                                .background(
                                    color = if (isSelected) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }

            VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Undo / Redo
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                )
            }

            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                )
            }

            VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // Magic Clean Squiggles
            IconButton(onClick = onCleanUpHandwriting) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Clean Up Handwriting",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // OCR (S-Pen to text mock)
            IconButton(onClick = onOcrClick) {
                Icon(
                    imageVector = Icons.Default.TextFields,
                    contentDescription = "OCR S-Pen to Text",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Auto-shape correction
            IconButton(
                onClick = { onAutoShapeToggled(!isAutoShapeEnabled) },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isAutoShapeEnabled) SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = "Auto-fix Shapes",
                    tint = if (isAutoShapeEnabled) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Lock Canvas scrolling
            IconButton(
                onClick = { onCanvasLockedToggled(!isCanvasLocked) },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isCanvasLocked) SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = if (isCanvasLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = "Lock Canvas",
                    tint = if (isCanvasLocked) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Palm Rejection Button
            IconButton(
                onClick = { onPalmRejectionToggled(!isPalmRejectionEnabled) },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isPalmRejectionEnabled) SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.PanTool,
                    contentDescription = "Palm Rejection Mode",
                    tint = if (isPalmRejectionEnabled) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Easy Writing Pad (Zoom Pad)
            IconButton(
                onClick = { onEasyWritingPadToggled(!isEasyWritingPadOpen) },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isEasyWritingPadOpen) SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = Icons.Default.PictureInPicture,
                    contentDescription = "Easy Writing Pad",
                    tint = if (isEasyWritingPadOpen) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Grid View Toggle
            IconButton(
                onClick = { onGridViewToggled(!isGridViewEnabled) },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isGridViewEnabled) SamNoteOrangeLight else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = if (isGridViewEnabled) Icons.Default.GridOn else Icons.Default.GridOff,
                    contentDescription = "Grid View Toggle",
                    tint = if (isGridViewEnabled) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FormattingToolbar(
    block: TextBlock,
    onBlockChanged: (TextBlock) -> Unit,
    onDeleteBlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Bold Button
                IconButton(
                    onClick = { onBlockChanged(block.copy(isBold = !block.isBold)) },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (block.isBold) SamNoteOrangeLight else Color.Transparent
                    )
                ) {
                    Text(
                        text = "B",
                        fontWeight = FontWeight.Bold,
                        color = if (block.isBold) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Italic Button
                IconButton(
                    onClick = { onBlockChanged(block.copy(isItalic = !block.isItalic)) },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (block.isItalic) SamNoteOrangeLight else Color.Transparent
                    )
                ) {
                    Text(
                        text = "I",
                        fontWeight = FontWeight.Bold,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        color = if (block.isItalic) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Underline Button
                IconButton(
                    onClick = { onBlockChanged(block.copy(isUnderline = !block.isUnderline)) },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (block.isUnderline) SamNoteOrangeLight else Color.Transparent
                    )
                ) {
                    Text(
                        text = "U",
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                        color = if (block.isUnderline) SamNoteOrange else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Checklist Button
                IconButton(
                    onClick = { onBlockChanged(block.copy(text = block.text + "\n[ ] ")) }
                ) {
                    Icon(
                        imageVector = Icons.Default.Checklist,
                        contentDescription = "Insert Checklist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Bullet Button
                IconButton(
                    onClick = { onBlockChanged(block.copy(text = block.text + "\n• ")) }
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatListBulleted,
                        contentDescription = "Insert Bullet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Text Alignment Button
                IconButton(
                    onClick = {
                        val nextAlign = when (block.alignment) {
                            "Left" -> "Center"
                            "Center" -> "Right"
                            else -> "Left"
                        }
                        onBlockChanged(block.copy(alignment = nextAlign))
                    }
                ) {
                    Icon(
                        imageVector = when (block.alignment) {
                            "Center" -> Icons.Default.FormatAlignCenter
                            "Right" -> Icons.Default.FormatAlignRight
                            else -> Icons.Default.FormatAlignLeft
                        },
                        contentDescription = "Toggle Alignment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Delete Block Button
            IconButton(onClick = onDeleteBlock) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete text block",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun EasyWritingPadWindow(
    currentColor: Color,
    currentWidth: Float,
    activeTool: String,
    currentHighlighterColor: Color,
    currentHighlighterWidth: Float,
    onZoomStrokeDrawn: (ColoredStroke) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeZoomStroke by remember { mutableStateOf<ColoredStroke?>(null) }
    val zoomColors = if (activeTool == "highlighter") currentHighlighterColor.copy(alpha = 0.35f) else currentColor
    val zoomWidths = if (activeTool == "highlighter") currentHighlighterWidth else currentWidth

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)))
    ) {
        // Label header for zoom box
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Easy Writing Pad (Enlarged Box)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = SamNoteOrange
            )
            Text(
                text = "Writes scaled down inside viewport",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Draw area for Zoom Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.White)
                .pointerInput(activeTool) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            activeZoomStroke = ColoredStroke(
                                color = zoomColors,
                                width = zoomWidths,
                                points = listOf(offset)
                            )
                        },
                        onDrag = { change, _ ->
                            activeZoomStroke?.let { stroke ->
                                activeZoomStroke = stroke.copy(points = stroke.points + change.position)
                            }
                        },
                        onDragEnd = {
                            activeZoomStroke?.let { stroke ->
                                if (stroke.points.size >= 2) {
                                    onZoomStrokeDrawn(stroke)
                                }
                            }
                            activeZoomStroke = null
                        },
                        onDragCancel = {
                            activeZoomStroke = null
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                activeZoomStroke?.let { stroke ->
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
        }
    }
}

fun smoothStrokes(strokesList: List<ColoredStroke>): List<ColoredStroke> {
    return strokesList.map { stroke ->
        if (stroke.points.size < 3) return@map stroke
        val smoothed = mutableListOf<Offset>()
        smoothed.add(stroke.points.first())
        for (i in 1 until stroke.points.size - 1) {
            val pPrev = stroke.points[i - 1]
            val pCurr = stroke.points[i]
            val pNext = stroke.points[i + 1]
            smoothed.add(Offset(
                (pPrev.x + pCurr.x + pNext.x) / 3f,
                (pPrev.y + pCurr.y + pNext.y) / 3f
            ))
        }
        smoothed.add(stroke.points.last())
        stroke.copy(points = smoothed)
    }
}

fun ramerDouglasPeucker(points: List<Offset>, epsilon: Float): List<Offset> {
    if (points.size < 3) return points

    var maxDist = 0f
    var index = -1
    val start = points.first()
    val end = points.last()

    val lineLen = kotlin.math.hypot(end.x - start.x, end.y - start.y)

    for (i in 1 until points.size - 1) {
        val p = points[i]
        val dist = if (lineLen == 0f) {
            kotlin.math.hypot(p.x - start.x, p.y - start.y)
        } else {
            kotlin.math.abs((end.y - start.y) * p.x - (end.x - start.x) * p.y + end.x * start.y - end.y * start.x) / lineLen
        }
        if (dist > maxDist) {
            maxDist = dist
            index = i
        }
    }

    return if (maxDist > epsilon) {
        val left = ramerDouglasPeucker(points.subList(0, index + 1), epsilon)
        val right = ramerDouglasPeucker(points.subList(index, points.size), epsilon)
        left.dropLast(1) + right
    } else {
        listOf(start, end)
    }
}

fun calculatePolygonArea(points: List<Offset>): Float {
    var area = 0f
    val n = points.size
    for (i in 0 until n) {
        val p1 = points[i]
        val p2 = points[(i + 1) % n]
        area += p1.x * p2.y - p2.x * p1.y
    }
    return kotlin.math.abs(area) * 0.5f
}

fun tryFitShape(points: List<Offset>): List<Offset> {
    if (points.size < 5) return points

    val start = points.first()
    val end = points.last()

    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val width = maxX - minX
    val height = maxY - minY
    val diag = kotlin.math.max(width, height)

    if (diag < 15f) return points

    // Closure check: if start and end are far apart, it's a straight line
    val dse = kotlin.math.hypot(end.x - start.x, end.y - start.y)
    val isClosed = dse < 0.28f * diag

    if (!isClosed) {
        // Line fit check
        val simplified = ramerDouglasPeucker(points, 0.05f * diag)
        if (simplified.size <= 3) {
            return listOf(start, end)
        }
        return points
    }

    // Ensure shape is closed polygon for area calculation
    val closedPoints = if (dse > 0.05f * diag) points + start else points

    val simplified = ramerDouglasPeucker(closedPoints, 0.05f * diag)
    val vCount = simplified.size // includes start and closing point (so vCount = corners + 1)

    val aPoly = calculatePolygonArea(closedPoints)
    val aBbox = width * height
    val ratio = if (aBbox > 0f) aPoly / aBbox else 0f

    // Classification based on corners and area ratio
    if (vCount == 4) {
        // Triangle (3 corners + 1 closing point)
        return listOf(simplified[0], simplified[1], simplified[2], simplified[0])
    } else if (vCount == 5) {
        // Rectangle (4 corners + 1 closing point)
        return listOf(
            Offset(minX, minY),
            Offset(maxX, minY),
            Offset(maxX, maxY),
            Offset(minX, maxY),
            Offset(minX, minY)
        )
    } else {
        // Fallback checks using area ratio
        if (ratio < 0.65f) {
            // Triangle fallback
            if (vCount >= 4) {
                val step = (simplified.size - 1) / 3
                val c0 = simplified[0]
                val c1 = simplified[step.coerceAtLeast(1)]
                val c2 = simplified[(2 * step).coerceAtLeast(2)]
                return listOf(c0, c1, c2, c0)
            }
            return listOf(start, Offset(minX, maxY), end, start)
        } else if (ratio >= 0.85f) {
            // Rectangle fallback
            return listOf(
                Offset(minX, minY),
                Offset(maxX, minY),
                Offset(maxX, maxY),
                Offset(minX, maxY),
                Offset(minX, minY)
            )
        } else {
            // Circle/Oval fitting
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val rx = width / 2f
            val ry = height / 2f
            val circlePoints = mutableListOf<Offset>()
            val segments = 40
            for (i in 0..segments) {
                val angle = (i * 2 * kotlin.math.PI / segments)
                circlePoints.add(Offset(
                    cx + rx * kotlin.math.cos(angle).toFloat(),
                    cy + ry * kotlin.math.sin(angle).toFloat()
                ))
            }
            return circlePoints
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
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = SamNoteOrange)
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
        title = {
            Text("Delete note?", fontWeight = FontWeight.Bold)
        },
        text = {
            Text("Are you sure you want to delete this note?")
        }
    )
}

@Composable
fun ManageFoldersDialog(
    foldersList: List<CustomFolder>,
    onDismiss: () -> Unit,
    onAddFolderClick: () -> Unit,
    onEditFolderClick: (CustomFolder) -> Unit,
    onDeleteFolderClick: (CustomFolder) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Manage folders", fontWeight = FontWeight.Bold)
                IconButton(onClick = onAddFolderClick) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Folder",
                        tint = SamNoteOrange
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (foldersList.isEmpty()) {
                    Text(
                        text = "No custom folders yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                    ) {
                        items(foldersList) { folder ->
                            val color = try {
                                Color(android.graphics.Color.parseColor(folder.colorHex))
                            } catch (e: Exception) {
                                SamNoteOrange
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(color, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = folder.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                IconButton(onClick = { onEditFolderClick(folder) }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Rename folder",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                // Disable delete button for default "Personal" folder
                                val isPersonal = folder.name.equals("Personal", ignoreCase = true)
                                IconButton(
                                    onClick = { onDeleteFolderClick(folder) },
                                    enabled = !isPersonal
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete folder",
                                        tint = if (isPersonal) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f) else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = SamNoteOrange)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun AddEditFolderDialog(
    folder: CustomFolder?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorHex: String) -> Unit
) {
    var folderName by remember { mutableStateOf(folder?.name ?: "") }
    val presetColors = listOf(
        "#9C27B0", // Purple
        "#2196F3", // Blue
        "#4CAF50", // Green
        "#FF9800", // Orange
        "#F44336", // Red
        "#009688", // Teal
        "#E91E63", // Pink
        "#795548"  // Brown
    )
    var selectedColorHex by remember { mutableStateOf(folder?.colorHex ?: presetColors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (folder == null) "Add folder" else "Rename folder",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SamNoteOrange,
                        focusedLabelColor = SamNoteOrange
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Select folder color",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                // Color grid: 8 premium colors
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                ) {
                    items(presetColors) { colorHex ->
                        val color = Color(android.graphics.Color.parseColor(colorHex))
                        val isSelected = colorHex.equals(selectedColorHex, ignoreCase = true)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { selectedColorHex = colorHex }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(color, CircleShape)
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (folderName.trim().isNotEmpty()) {
                        onConfirm(folderName, selectedColorHex)
                    }
                },
                enabled = folderName.trim().isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = SamNoteOrange)
            ) {
                Text(
                    text = if (folder == null) "Add" else "Rename",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

/* ===== Drawing helper classes ===== */



data class LaserStroke(
    val points: List<Offset>,
    val timestamp: Long = System.currentTimeMillis()
)


data class TextBlock(
    val id: Long,
    val x: Float,
    val y: Float,
    val rotation: Float,
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: String = "Left" // "Left", "Center", "Right"
)

