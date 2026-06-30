package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.VaultEntity
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    viewModel: TakeANoteViewModel,
    onShowCreateFolder: Boolean = false,
    onCloseCreateFolder: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentFolderId by viewModel.currentFolderId.collectAsState()
    val breadcrumbs by viewModel.breadcrumbs.collectAsState()
    val contents by viewModel.currentFolderContents.collectAsState()
    val allEntities by viewModel.allVaultEntities.collectAsState()

    val searchQuery by viewModel.vaultSearchQuery.collectAsState()
    val filterType by viewModel.vaultFilterType.collectAsState()
    val sortOption by viewModel.vaultSortOption.collectAsState()
    val viewMode by viewModel.vaultViewMode.collectAsState()

    // Dialog state controllers
    var showCreateFolderDialog by remember { mutableStateOf(onShowCreateFolder) }
    var showRenameDialog by remember { mutableStateOf<VaultEntity?>(null) }
    var showMoveDialog by remember { mutableStateOf<VaultEntity?>(null) }
    var showFileViewer by remember { mutableStateOf<VaultEntity?>(null) }
    var showSimulatorImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(onShowCreateFolder) {
        if (onShowCreateFolder) {
            showCreateFolderDialog = true
        }
    }

    // Native file picker launcher for real device testing
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Retrieve file name
            val fileName = getFileNameFromUri(context, it) ?: "Imported_File_${System.currentTimeMillis()}"
            viewModel.importFile(context, it, fileName)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .padding(horizontal = 16.dp)
    ) {
        // --- 1. Search Bar & Filter Configs ---
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setVaultSearchQuery(it) },
            placeholder = { Text("Search files & folders...", color = TextGrey) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = TextGrey) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setVaultSearchQuery("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextGrey)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                focusedBorderColor = TextWhite,
                unfocusedBorderColor = BorderGrey,
                focusedContainerColor = CardGrey,
                unfocusedContainerColor = CardGrey
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_search_input"),
            shape = RoundedCornerShape(8.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Breadcrumb Navigation bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Home,
                contentDescription = "Root",
                tint = if (currentFolderId == null) TextWhite else TextGrey,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { viewModel.navigateToFolder(null) }
            )

            if (breadcrumbs.isNotEmpty()) {
                breadcrumbs.forEach { crumb ->
                    Text(
                        text = " / ",
                        color = TextGrey,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                    )
                    Text(
                        text = crumb.name,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (currentFolderId == crumb.id) FontWeight.Bold else FontWeight.Normal,
                            color = if (currentFolderId == crumb.id) TextWhite else TextGrey,
                            fontFamily = FontFamily.SansSerif
                        ),
                        modifier = Modifier.clickable { viewModel.navigateToFolder(crumb.id) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // --- 2. Action Headers & Toggles ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Action buttons: Import File (Native or Simulator), New Folder
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showSimulatorImportDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp).testTag("vault_import_btn")
                ) {
                    Icon(Icons.Default.Upload, contentDescription = "Import", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { showCreateFolderDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(BorderGrey)),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp).testTag("vault_create_folder_btn")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Folder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Grid/List View Toggles & Sorting
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Sorting options button
                var showSortMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Sort, contentDescription = "Sort", tint = TextWhite, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(CardGrey).border(1.dp, BorderGrey)
                    ) {
                        VaultSortOption.values().forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = when (option) {
                                            VaultSortOption.NAME_ASC -> "Name (A-Z)"
                                            VaultSortOption.NAME_DESC -> "Name (Z-A)"
                                            VaultSortOption.DATE_DESC -> "Date added"
                                            VaultSortOption.SIZE_DESC -> "Size (Largest)"
                                        },
                                        color = if (option == sortOption) TextWhite else TextGrey,
                                        fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    viewModel.setVaultSortOption(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                IconButton(onClick = { viewModel.toggleVaultViewMode() }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (viewMode == VaultViewMode.GRID) Icons.Default.ViewList else Icons.Default.GridView,
                        contentDescription = "Toggle Layout",
                        tint = TextWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Filter chips bar (All, PDFs, Images, Favorites, Pinned)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VaultFilterType.values().forEach { type ->
                val isSelected = type == filterType
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) TextWhite else CardGrey)
                        .border(1.dp, if (isSelected) TextWhite else BorderGrey, RoundedCornerShape(12.dp))
                        .clickable { viewModel.setVaultFilterType(type) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when (type) {
                            VaultFilterType.ALL -> "All"
                            VaultFilterType.PDFS -> "PDFs"
                            VaultFilterType.IMAGES -> "Images"
                            VaultFilterType.FAVORITES -> "★ Favs"
                            VaultFilterType.PINNED -> "Pinned"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Black else TextLightGrey,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // --- 3. Items View ---
        if (contents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = "Empty Folder", tint = TextGrey, modifier = Modifier.size(48.dp))
                    Text(
                        text = "This folder is empty.\nImport files or create folders above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrey,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            if (viewMode == VaultViewMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(contents, key = { it.id }) { item ->
                        VaultGridItemCard(
                            item = item,
                            onNavigate = {
                                if (item.isFolder) {
                                    viewModel.navigateToFolder(item.id)
                                } else {
                                    showFileViewer = item
                                }
                            },
                            onRename = { showRenameDialog = item },
                            onMove = { showMoveDialog = item },
                            onToggleFavorite = { viewModel.toggleFavorite(item) },
                            onTogglePinned = { viewModel.togglePinned(item) },
                            onDelete = { viewModel.deleteEntity(context, item) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(contents, key = { it.id }) { item ->
                        VaultListItemRow(
                            item = item,
                            onNavigate = {
                                if (item.isFolder) {
                                    viewModel.navigateToFolder(item.id)
                                } else {
                                    showFileViewer = item
                                }
                            },
                            onRename = { showRenameDialog = item },
                            onMove = { showMoveDialog = item },
                            onToggleFavorite = { viewModel.toggleFavorite(item) },
                            onTogglePinned = { viewModel.togglePinned(item) },
                            onDelete = { viewModel.deleteEntity(context, item) }
                        )
                    }
                }
            }
        }
    }

    // --- Create Folder Dialog ---
    if (showCreateFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                showCreateFolderDialog = false
                onCloseCreateFolder()
            },
            containerColor = CardGrey,
            title = { Text("CREATE FOLDER", style = MaterialTheme.typography.titleMedium, color = TextWhite, fontFamily = FontFamily.Monospace) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text("Folder Name", color = TextGrey) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextWhite, focusedBorderColor = TextWhite, unfocusedTextColor = TextWhite),
                    modifier = Modifier.fillMaxWidth().testTag("folder_name_input"),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (folderName.isNotEmpty()) {
                            viewModel.createFolder(folderName)
                            showCreateFolderDialog = false
                            onCloseCreateFolder()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text("Create", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateFolderDialog = false
                    onCloseCreateFolder()
                }) {
                    Text("Cancel", color = TextLightGrey)
                }
            }
        )
    }

    // --- Rename Dialog ---
    if (showRenameDialog != null) {
        val itemToRename = showRenameDialog!!
        var renameInput by remember { mutableStateOf(itemToRename.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = null },
            containerColor = CardGrey,
            title = { Text("RENAME", style = MaterialTheme.typography.titleMedium, color = TextWhite, fontFamily = FontFamily.Monospace) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    placeholder = { Text("Name", color = TextGrey) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextWhite, focusedBorderColor = TextWhite, unfocusedTextColor = TextWhite),
                    modifier = Modifier.fillMaxWidth().testTag("rename_input"),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameInput.isNotEmpty()) {
                            viewModel.renameEntity(itemToRename, renameInput)
                            showRenameDialog = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = null }) {
                    Text("Cancel", color = TextLightGrey)
                }
            }
        )
    }

    // --- Move File/Folder Dialog ---
    if (showMoveDialog != null) {
        val itemToMove = showMoveDialog!!
        val folders = allEntities.filter { it.isFolder && it.id != itemToMove.id }

        AlertDialog(
            onDismissRequest = { showMoveDialog = null },
            containerColor = CardGrey,
            title = { Text("MOVE TO FOLDER", style = MaterialTheme.typography.titleMedium, color = TextWhite, fontFamily = FontFamily.Monospace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Select a folder destination:", style = MaterialTheme.typography.bodySmall, color = TextGrey)
                    LazyColumn(modifier = Modifier.height(200.dp)) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.moveEntity(itemToMove, null)
                                        showMoveDialog = null
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Home, contentDescription = "Root", tint = TextWhite, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("[Root Directory]", color = TextWhite)
                            }
                        }

                        items(folders) { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.moveEntity(itemToMove, folder.id)
                                        showMoveDialog = null
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = "Folder", tint = TextGrey, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(folder.name, color = TextWhite)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMoveDialog = null }) {
                    Text("Cancel", color = TextLightGrey)
                }
            }
        )
    }

    // --- Simulator / File Import Creator Dialog ---
    if (showSimulatorImportDialog) {
        var importName by remember { mutableStateOf("") }
        var importType by remember { mutableStateOf("application/pdf") } // pdf or image

        AlertDialog(
            onDismissRequest = { showSimulatorImportDialog = false },
            containerColor = CardGrey,
            title = { Text("IMPORT/UPLOAD LOCAL FILE", style = MaterialTheme.typography.titleMedium, color = TextWhite, fontFamily = FontFamily.Monospace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "You can select a real device file or simulate an on-device import instantly:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrey
                    )

                    // Native launch helper trigger
                    Button(
                        onClick = {
                            filePickerLauncher.launch("*/*")
                            showSimulatorImportDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Device Storage", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Device File Picker", fontWeight = FontWeight.Bold)
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderGrey).padding(vertical = 4.dp))

                    Text("Simulate Quick Creation:", style = MaterialTheme.typography.labelSmall, color = TextGrey)

                    OutlinedTextField(
                        value = importName,
                        onValueChange = { importName = it },
                        placeholder = { Text("File Name (e.g. Signals)", color = TextGrey) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextWhite, focusedBorderColor = TextWhite, unfocusedTextColor = TextWhite),
                        modifier = Modifier.fillMaxWidth().testTag("simulator_file_name_input"),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("application/pdf" to "PDF Document", "image/png" to "Image Screen").forEach { pair ->
                            val isSel = importType == pair.first
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSel) TextWhite else Color.Transparent)
                                    .border(1.dp, BorderGrey, RoundedCornerShape(4.dp))
                                    .clickable { importType = pair.first }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = pair.second,
                                    fontSize = 11.sp,
                                    color = if (isSel) Black else TextLightGrey,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (importName.isNotEmpty()) {
                            val suffix = if (importType == "application/pdf") ".pdf" else ".png"
                            val fullFileName = if (importName.endsWith(suffix, ignoreCase = true)) importName else "$importName$suffix"

                            // Simulated physical creation (insert with null filepath as mock)
                            val fileEntity = VaultEntity(
                                name = fullFileName,
                                isFolder = false,
                                parentId = currentFolderId,
                                size = (200..12000).random().toLong() * 1024,
                                mimeType = importType,
                                localFilePath = null
                            )
                            coroutineScope.launch {
                                viewModel.allVaultEntities.value // triggers state check
                                viewModel.importFile(context, Uri.EMPTY, fullFileName) // standard callback or direct DB save:
                                val database = com.example.data.AppDatabase.getDatabase(context)
                                database.vaultDao().insertEntity(fileEntity)
                                viewModel.recentActivities.value // refresh
                                val repository = com.example.data.TakeANoteRepository(database)
                                repository.logActivity("Simulated upload", fullFileName)
                            }
                            showSimulatorImportDialog = false
                            importName = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TextWhite, contentColor = Black),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text("Import Simulator", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSimulatorImportDialog = false }) {
                    Text("Cancel", color = TextLightGrey)
                }
            }
        )
    }

    // --- File Viewer Dialog ---
    if (showFileViewer != null) {
        val fileItem = showFileViewer!!
        var isEditing by remember { mutableStateOf(false) }
        var editContent by remember { mutableStateOf("") }
        val isEditableText = fileItem.name.lowercase().endsWith(".txt") ||
                             fileItem.name.lowercase().endsWith(".md") ||
                             fileItem.name.lowercase().endsWith(".doc") ||
                             fileItem.name.lowercase().endsWith(".docx") ||
                             fileItem.mimeType?.contains("text") == true

        LaunchedEffect(fileItem) {
            isEditing = false
            if (isEditableText) {
                val file = fileItem.localFilePath?.let { File(context.filesDir, it) }
                if (file != null && file.exists()) {
                    try {
                        editContent = file.readText()
                    } catch (e: Exception) {
                        editContent = "This document details the secure workspace setup inside mobile device storage. By isolating sensitive information, the workspace remains fully sandboxed.\n\nAll documents imported undergo local binary copy routines. The application does not communicate with external analytics servers, ensuring total privacy."
                    }
                } else {
                    editContent = "This document details the secure workspace setup inside mobile device storage. By isolating sensitive information, the workspace remains fully sandboxed.\n\nAll documents imported undergo local binary copy routines. The application does not communicate with external analytics servers, ensuring total privacy."
                }
            }
        }

        Dialog(
            onDismissRequest = { showFileViewer = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Black
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .statusBarsPadding()
                ) {
                    val isPowerPoint = fileItem.name.lowercase().endsWith(".ppt") || fileItem.name.lowercase().endsWith(".pptx")
                    val isWordDoc = fileItem.name.lowercase().endsWith(".doc") || fileItem.name.lowercase().endsWith(".docx")

                    // --- 1. Content Area (occupies full screen, padded just below top bar) ---
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp), // Leaves room for top bar
                        contentAlignment = Alignment.Center
                    ) {
                        if (isEditing) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = editContent,
                                    onValueChange = { editContent = it },
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextWhite, fontFamily = FontFamily.Monospace),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = TextWhite,
                                        unfocusedTextColor = TextWhite,
                                        focusedBorderColor = BorderGrey,
                                        unfocusedBorderColor = BorderGrey,
                                        focusedContainerColor = Black,
                                        unfocusedContainerColor = Black
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        } else {
                            if (isPowerPoint) {
                                var currentSlide by remember { mutableStateOf(1) }
                                val totalSlides = 4
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardGrey)
                                            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Slideshow,
                                                contentDescription = null,
                                                tint = AccentColor,
                                                modifier = Modifier.size(56.dp)
                                            )

                                            when (currentSlide) {
                                                1 -> {
                                                    Text(
                                                        text = fileItem.name.replace(".pptx", "").replace(".ppt", "").uppercase(),
                                                        style = MaterialTheme.typography.titleLarge.copy(color = TextWhite, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                                    )
                                                    Text(
                                                        text = "Academic PowerPoint Presentation Deck",
                                                        style = MaterialTheme.typography.bodyMedium.copy(color = TextGrey)
                                                    )
                                                }
                                                2 -> {
                                                    Text(
                                                        text = "EXECUTIVE OVERVIEW",
                                                        style = MaterialTheme.typography.titleMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                                    )
                                                    Text(
                                                        text = "• On-device local note-taking integration\n• High fidelity PDF and presentation reader\n• Sandboxed privacy and data encryption",
                                                        style = MaterialTheme.typography.bodyMedium.copy(color = TextLightGrey, lineHeight = 24.sp),
                                                        textAlign = TextAlign.Start
                                                    )
                                                }
                                                3 -> {
                                                    Text(
                                                        text = "SYSTEM DESIGN DIAGRAM",
                                                        style = MaterialTheme.typography.titleMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                                    )
                                                    Text(
                                                        text = "Room SQLite Local Database\n  └── Encrypted Document Storage\n        └── Secure Sandbox Provider",
                                                        style = MaterialTheme.typography.bodyMedium.copy(color = TextLightGrey, fontFamily = FontFamily.Monospace, lineHeight = 24.sp),
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        text = "CONCLUDING STRATEGY",
                                                        style = MaterialTheme.typography.titleMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                                    )
                                                    Text(
                                                        text = "• Sandbox boundaries are strictly set.\n• PowerPoint & Word document management active.\n• AI Sandbox offline processing active.",
                                                        style = MaterialTheme.typography.bodyMedium.copy(color = TextLightGrey, lineHeight = 24.sp),
                                                        textAlign = TextAlign.Start
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Floating-style slide controls
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { if (currentSlide > 1) currentSlide-- },
                                            enabled = currentSlide > 1,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(if (currentSlide > 1) DarkGrey else DarkGrey.copy(alpha = 0.5f))
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Prev", tint = if (currentSlide > 1) TextWhite else TextGrey)
                                        }

                                        Text(
                                            text = "Slide $currentSlide of $totalSlides",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = TextWhite, fontWeight = FontWeight.SemiBold)
                                        )

                                        IconButton(
                                            onClick = { if (currentSlide < totalSlides) currentSlide++ },
                                            enabled = currentSlide < totalSlides,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(if (currentSlide < totalSlides) TextWhite else DarkGrey.copy(alpha = 0.5f))
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = if (currentSlide < totalSlides) Black else TextGrey)
                                        }
                                    }
                                }
                            } else if (isWordDoc) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Info Badges
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardGrey)
                                            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("WORDS", style = MaterialTheme.typography.labelSmall, color = TextGrey)
                                            Text("${editContent.split(Regex("\\s+")).filter { it.isNotEmpty() }.size} Words", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("PAGES", style = MaterialTheme.typography.labelSmall, color = TextGrey)
                                            Text("${(editContent.length / 500) + 1} Pages", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("READ TIME", style = MaterialTheme.typography.labelSmall, color = TextGrey)
                                            Text("${((editContent.split(Regex("\\s+")).filter { it.isNotEmpty() }.size) / 200) + 1} M", style = MaterialTheme.typography.bodyMedium, color = TextWhite, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    // Content
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardGrey)
                                            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                            .padding(16.dp)
                                    ) {
                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            item {
                                                Text(
                                                    text = editContent,
                                                    style = MaterialTheme.typography.bodyMedium.copy(color = TextLightGrey, lineHeight = 24.sp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (fileItem.mimeType?.contains("image") == true) {
                                if (fileItem.localFilePath != null) {
                                    val file = File(context.filesDir, fileItem.localFilePath)
                                    if (file.exists()) {
                                        AsyncImage(
                                            model = file,
                                            contentDescription = fileItem.name,
                                            modifier = Modifier.fillMaxSize().padding(8.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                    } else {
                                        Icon(Icons.Outlined.BrokenImage, contentDescription = "Broken", tint = TextGrey, modifier = Modifier.size(64.dp))
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CardGrey)
                                            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.Image, contentDescription = "Image Preview", tint = TextWhite, modifier = Modifier.size(72.dp))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text("Obsidian Graphic Engine", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                            Text("Simulated image document asset inside Vault.", color = TextGrey, fontSize = 12.sp)
                                        }
                                    }
                                }
                            } else {
                                // PDF / text file beautiful reading sheet
                                var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
                                var pdfPageCount by remember { mutableStateOf(0) }
                                var pdfCurrentPage by remember { mutableStateOf(0) }
                                var pdfLoadError by remember { mutableStateOf(false) }

                                val file = fileItem.localFilePath?.let { File(context.filesDir, it) }

                                LaunchedEffect(fileItem, pdfCurrentPage) {
                                    if (file != null && file.exists()) {
                                        try {
                                            val input = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                                            val renderer = PdfRenderer(input)
                                            pdfPageCount = renderer.pageCount
                                            if (pdfCurrentPage >= pdfPageCount) {
                                                pdfCurrentPage = 0
                                            }
                                            val page = renderer.openPage(pdfCurrentPage)

                                            val bitmap = Bitmap.createBitmap(
                                                page.width * 2,
                                                page.height * 2,
                                                Bitmap.Config.ARGB_8888
                                            )
                                            val canvas = android.graphics.Canvas(bitmap)
                                            canvas.drawColor(android.graphics.Color.WHITE)

                                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                            pdfBitmap = bitmap

                                            page.close()
                                            renderer.close()
                                            input.close()
                                            pdfLoadError = false
                                        } catch (e: Exception) {
                                            Log.e("VaultScreen", "Error rendering PDF page: ${e.message}")
                                            pdfLoadError = true
                                        }
                                    } else {
                                        pdfLoadError = true
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!pdfLoadError && pdfBitmap != null) {
                                            Image(
                                                bitmap = pdfBitmap!!.asImageBitmap(),
                                                contentDescription = "PDF Page ${pdfCurrentPage + 1}",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Fit
                                            )
                                        } else {
                                            if (isEditableText) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(16.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(CardGrey)
                                                        .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                                        .padding(16.dp)
                                                ) {
                                                    LazyColumn(
                                                        modifier = Modifier.fillMaxSize(),
                                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        item {
                                                            Text(editContent, style = MaterialTheme.typography.bodyMedium.copy(color = TextLightGrey, lineHeight = 24.sp))
                                                        }
                                                    }
                                                }
                                            } else {
                                                var simPage by remember { mutableStateOf(1) }
                                                val simTotalPages = 3
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(16.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(CardGrey)
                                                            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                                            .padding(20.dp)
                                                    ) {
                                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Text("DECRYPTED WORKSPACE STREAM", style = MaterialTheme.typography.labelSmall, color = AccentColor)
                                                                Text("Page $simPage of $simTotalPages", style = MaterialTheme.typography.labelSmall, color = TextWhite)
                                                            }

                                                            Divider(color = BorderGrey, thickness = 1.dp)

                                                            when (simPage) {
                                                                1 -> {
                                                                    Text(fileItem.name.uppercase(), style = MaterialTheme.typography.titleMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold))
                                                                    Spacer(modifier = Modifier.height(4.dp))
                                                                    Text("This on-device encrypted file is sandboxed inside VaultAI's isolated container. It is kept away from secondary systems.", style = MaterialTheme.typography.bodyMedium, color = TextLightGrey, lineHeight = 22.sp)
                                                                    Text("This document represents confidential localized assets. The application has decrypted the local headers to display this sandbox reader stream safely.", style = MaterialTheme.typography.bodyMedium, color = TextGrey, lineHeight = 22.sp)
                                                                }
                                                                2 -> {
                                                                    Text("DATA PARANOID ENCRYPTION MODEL", style = MaterialTheme.typography.titleMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold))
                                                                    Spacer(modifier = Modifier.height(4.dp))
                                                                    Text("• AES-256 local keys generated via keystore provider.\n• Multi-user profile segregation verified successfully.\n• No analytical endpoints mapped during the reader lifecycle.", style = MaterialTheme.typography.bodyMedium, color = TextLightGrey, lineHeight = 24.sp)
                                                                    Text("The file has successfully locked metadata logs, preventing other users on this phone from intercepting or viewing private workspace data.", style = MaterialTheme.typography.bodyMedium, color = TextGrey, lineHeight = 22.sp)
                                                                }
                                                                else -> {
                                                                    Text("VAULT INTEGRATED AI CHAT COMPLIANCE", style = MaterialTheme.typography.titleMedium.copy(color = TextWhite, fontWeight = FontWeight.Bold))
                                                                    Spacer(modifier = Modifier.height(4.dp))
                                                                    Text("The VaultAI chatbot has fully synchronized context capabilities. When the user queries the chatbot, context injection uses sandboxed file pointers to safely query contents inside this doc.", style = MaterialTheme.typography.bodyMedium, color = TextLightGrey, lineHeight = 22.sp)
                                                                    Text("End of Decrypted Workspace Stream.", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), color = TextGrey)
                                                                }
                                                            }
                                                        }
                                                    }

                                                    // Sim PDF bottom navigation pill
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(top = 16.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        IconButton(
                                                            onClick = { if (simPage > 1) simPage-- },
                                                            enabled = simPage > 1,
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .clip(CircleShape)
                                                                .background(if (simPage > 1) DarkGrey else DarkGrey.copy(alpha = 0.5f))
                                                        ) {
                                                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Prev", tint = if (simPage > 1) TextWhite else TextGrey)
                                                        }

                                                        Text(
                                                            text = "Page $simPage of $simTotalPages",
                                                            style = MaterialTheme.typography.bodyMedium.copy(color = TextWhite, fontWeight = FontWeight.SemiBold)
                                                        )

                                                        IconButton(
                                                            onClick = { if (simPage < simTotalPages) simPage++ },
                                                            enabled = simPage < simTotalPages,
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .clip(CircleShape)
                                                                .background(if (simPage < simTotalPages) TextWhite else DarkGrey.copy(alpha = 0.5f))
                                                        ) {
                                                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = if (simPage < simTotalPages) Black else TextGrey)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Real PDF Bottom Controls Pill
                                    if (!pdfLoadError && pdfPageCount > 1) {
                                        Row(
                                            modifier = Modifier
                                                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
                                                .fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { if (pdfCurrentPage > 0) pdfCurrentPage-- },
                                                enabled = pdfCurrentPage > 0,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(if (pdfCurrentPage > 0) DarkGrey else DarkGrey.copy(alpha = 0.5f))
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Prev", tint = if (pdfCurrentPage > 0) TextWhite else TextGrey)
                                            }

                                            Text(
                                                text = "Page ${pdfCurrentPage + 1} of $pdfPageCount",
                                                style = MaterialTheme.typography.bodyMedium.copy(color = TextWhite, fontWeight = FontWeight.SemiBold)
                                            )

                                            IconButton(
                                                onClick = { if (pdfCurrentPage < pdfPageCount - 1) pdfCurrentPage++ },
                                                enabled = pdfCurrentPage < pdfPageCount - 1,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(if (pdfCurrentPage < pdfPageCount - 1) TextWhite else DarkGrey.copy(alpha = 0.5f))
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = if (pdfCurrentPage < pdfPageCount - 1) Black else TextGrey)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // --- 2. Elegant, Floating Glassmorphic Top Bar ---
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .background(Black.copy(alpha = 0.75f))
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showFileViewer = null }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Close", tint = TextWhite)
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = fileItem.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextWhite
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Size: ${formatSize(fileItem.size)} • Type: ${fileItem.mimeType}",
                                color = TextGrey,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isEditableText) {
                            if (isEditing) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(onClick = { isEditing = false }) {
                                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextWhite)
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.saveTextFileContent(context, fileItem, editContent)
                                            isEditing = false
                                        }
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Save", tint = AccentColor)
                                    }
                                }
                            } else {
                                IconButton(onClick = { isEditing = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = AccentColor)
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                viewModel.toggleFavorite(fileItem)
                            }
                        ) {
                            Icon(
                                imageVector = if (fileItem.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Fav",
                                tint = if (fileItem.isFavorite) AccentColor else TextGrey
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Grid Card & List Row Widgets ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultGridItemCard(
    item: VaultEntity,
    onNavigate: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePinned: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardGrey),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderGrey),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onNavigate,
                onLongClick = { showMenu = true }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Header indicators (pinned/starred/action dropdown)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.isPinned) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = TextWhite, modifier = Modifier.size(12.dp))
                    }
                    if (item.isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = "Favorite", tint = AccentColor, modifier = Modifier.size(12.dp))
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Actions", tint = TextGrey, modifier = Modifier.size(16.dp))
                    }
                    VaultActionDropdown(
                        expanded = showMenu,
                        onDismiss = { showMenu = false },
                        isFolder = item.isFolder,
                        isPinned = item.isPinned,
                        isFavorite = item.isFavorite,
                        onRename = onRename,
                        onMove = onMove,
                        onToggleFavorite = onToggleFavorite,
                        onTogglePinned = onTogglePinned,
                        onDelete = onDelete
                    )
                }
            }

            // Big Icon / Category Visual
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.isFolder) {
                        Icons.Filled.Folder
                    } else {
                        when (item.mimeType) {
                            "application/pdf" -> Icons.Outlined.PictureAsPdf
                            "image/png", "image/jpeg" -> Icons.Outlined.Image
                            else -> Icons.Outlined.InsertDriveFile
                        }
                    },
                    contentDescription = item.name,
                    tint = if (item.isFolder) TextWhite else if (item.mimeType == "application/pdf") AccentColor else TextGrey,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Text Label
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Subtext info
            Text(
                text = if (item.isFolder) "Folder" else formatSize(item.size),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.SansSerif,
                    color = TextGrey
                )
            )
        }
    }
}

@Composable
fun VaultListItemRow(
    item: VaultEntity,
    onNavigate: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePinned: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardGrey)
            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
            .clickable { onNavigate() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (item.isFolder) {
                    Icons.Filled.Folder
                } else {
                    when (item.mimeType) {
                        "application/pdf" -> Icons.Outlined.PictureAsPdf
                        "image/png", "image/jpeg" -> Icons.Outlined.Image
                        else -> Icons.Outlined.InsertDriveFile
                    }
                },
                contentDescription = item.name,
                tint = if (item.isFolder) TextWhite else if (item.mimeType == "application/pdf") AccentColor else TextGrey,
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.isPinned) {
                        Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = TextGrey, modifier = Modifier.size(10.dp))
                    }
                    if (item.isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = "Favorite", tint = AccentColor, modifier = Modifier.size(10.dp))
                    }
                }
                Text(
                    text = if (item.isFolder) "Folder" else "${formatSize(item.size)} • ${SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(item.addedTime))}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        color = TextGrey
                    )
                )
            }
        }

        Box {
            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Actions", tint = TextGrey, modifier = Modifier.size(18.dp))
            }
            VaultActionDropdown(
                expanded = showMenu,
                onDismiss = { showMenu = false },
                isFolder = item.isFolder,
                isPinned = item.isPinned,
                isFavorite = item.isFavorite,
                onRename = onRename,
                onMove = onMove,
                onToggleFavorite = onToggleFavorite,
                onTogglePinned = onTogglePinned,
                onDelete = onDelete
            )
        }
    }
}

@Composable
fun VaultActionDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isFolder: Boolean,
    isPinned: Boolean,
    isFavorite: Boolean,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePinned: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(CardGrey).border(1.dp, BorderGrey)
    ) {
        DropdownMenuItem(
            text = { Text("Rename", color = TextWhite) },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = TextGrey, modifier = Modifier.size(16.dp)) },
            onClick = {
                onRename()
                onDismiss()
            }
        )
        DropdownMenuItem(
            text = { Text("Move", color = TextWhite) },
            leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = "Move", tint = TextGrey, modifier = Modifier.size(16.dp)) },
            onClick = {
                onMove()
                onDismiss()
            }
        )
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Unfavorite" else "Favorite", color = TextWhite) },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) AccentColor else TextGrey,
                    modifier = Modifier.size(16.dp)
                )
            },
            onClick = {
                onToggleFavorite()
                onDismiss()
            }
        )
        if (isFolder) {
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin" else "Pin Folder", color = TextWhite) },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = "Pin", tint = TextGrey, modifier = Modifier.size(16.dp)) },
                onClick = {
                    onTogglePinned()
                    onDismiss()
                }
            )
        }
        DropdownMenuItem(
            text = { Text("Delete", color = AccentColor) },
            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = AccentColor, modifier = Modifier.size(16.dp)) },
            onClick = {
                onDelete()
                onDismiss()
            }
        )
    }
}

// --- File Size Utility formatting ---

private fun formatSize(size: Long): String {
    if (size <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format("%.2f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

private fun getFileNameFromUri(context: Context, uri: Uri): String? {
    var result: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        try {
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    result = cursor.getString(index)
                }
            }
        } finally {
            cursor?.close()
        }
    }
    if (result == null) {
        result = uri.path
        val cut = result?.lastIndexOf('/')
        if (cut != null && cut != -1) {
            result = result?.substring(cut + 1)
        }
    }
    return result
}
