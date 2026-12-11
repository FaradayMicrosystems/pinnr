package com.pinnr.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pinnr.app.data.Category
import com.pinnr.app.data.CategoryWithCount
import com.pinnr.app.data.PinRepository
import com.pinnr.app.export.Exporter
import com.pinnr.app.export.Importer
import kotlinx.coroutines.launch

/** View tag lists, export them, and import pins from CSV. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagManagementScreen(
    repo: PinRepository,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cats by repo.dao.categoriesWithCounts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var exportAllMenu by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<CategoryWithCount?>(null) }
    var importing by remember { mutableStateOf(false) }
    var mapTag by remember { mutableStateOf<Long?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val r = Importer.importCsv(ctx, uri, repo.dao)
            importing = false
            snackbar.showSnackbar(
                r.error ?: buildString {
                    append("Imported ${r.added} pin${if (r.added == 1) "" else "s"}")
                    if (r.newTags > 0) append(" · ${r.newTags} new tag${if (r.newTags == 1) "" else "s"}")
                    if (r.skipped > 0) append(" · ${r.skipped} skipped")
                },
                withDismissAction = true,
            )
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = { BackupButton(repo) },
                title = { Text("Tag Management") },
                actions = {
                    IconButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, enabled = !importing) {
                        if (importing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.FileUpload, "Import CSV")
                    }
                    IconButton(onClick = { exportAllMenu = true }) { Icon(Icons.Default.Download, "Export all") }
                    DropdownMenu(expanded = exportAllMenu, onDismissRequest = { exportAllMenu = false }) {
                        ExportMenuItems(prefix = "all as ") { f, dl ->
                            exportAllMenu = false
                            scope.launch {
                                Exporter.export(ctx, "all", f, repo.dao.allPins(), repo.dao.allCategories(), dl)
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New tag") },
            )
        },
    ) { pad ->
        // Same grid as Tag Now (columns, order, tile sizes), but grey tiles with a coloured pin.
        LazyVerticalGrid(
            columns = GridCells.Fixed(TILE_COLUMNS),
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Tap a tag to view and edit its pins. Import: CSV from Pinnr, a backup, or Google My Maps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(cats, key = { it.category.id }, span = { GridItemSpan(tileSpan(it.category.tileSize).coerceAtMost(maxLineSpan)) }) { cw ->
                TagRow(
                    cw = cw,
                    onOpen = { onOpen(cw.category.id) },
                    onMap = { mapTag = cw.category.id },
                    onEdit = { editing = cw.category },
                    onDelete = { deleting = cw },
                    onToggleCar = { on -> scope.launch { repo.dao.updateCategory(cw.category.copy(showInCar = on)) } },
                    onExport = { f, dl ->
                        scope.launch {
                            Exporter.export(ctx, cw.category.name, f, repo.dao.pinsForExport(cw.category.id), listOf(cw.category), dl)
                        }
                    },
                )
            }
        }
    }

    if (showAdd) {
        CategoryDialog(
            title = "New tag",
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { name, color, size ->
                showAdd = false
                scope.launch {
                    repo.dao.insertCategory(Category(name = name, color = color, tileSize = size, sortOrder = cats.size))
                }
            },
        )
    }
    editing?.let { c ->
        CategoryDialog(
            title = "Edit tag",
            initial = c,
            onDismiss = { editing = null },
            onSave = { name, color, size ->
                editing = null
                scope.launch { repo.dao.updateCategory(c.copy(name = name, color = color, tileSize = size)) }
            },
        )
    }
    mapTag?.let { id ->
        PinsMapDialog(repo, initialTags = setOf(id)) { mapTag = null }
    }
    deleting?.let { cw ->
        DeleteCategoryDialogs(
            category = cw.category,
            pinCount = cw.pinCount,
            onDismiss = { deleting = null },
            onConfirmed = {
                deleting = null
                scope.launch { repo.dao.deleteCategory(cw.category) }
            },
        )
    }
}

@Composable
private fun TagRow(
    cw: CategoryWithCount,
    onOpen: () -> Unit,
    onMap: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleCar: (Boolean) -> Unit,
    onExport: (com.pinnr.app.export.ExportFormat, Boolean) -> Unit,
) {
    val c = cw.category
    val size = c.tileSize.coerceIn(1, 3)
    var menu by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(tileHeight(size))
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpen)
            .padding(if (size == 1) 10.dp else 14.dp)
    ) {
            Icon(
                Icons.Default.Place, null, tint = Color(c.color),
                modifier = Modifier.align(Alignment.TopStart).size(if (size == 1) 24.dp else 36.dp),
            )
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(
                    c.name, maxLines = if (size == 1) 2 else 1, overflow = TextOverflow.Ellipsis,
                    style = when (size) {
                        1 -> MaterialTheme.typography.titleSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.headlineSmall
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${cw.pinCount} pin${if (cw.pinCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (c.showInCar) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Default.DirectionsCar, "Shown in Android Auto",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp)) {
                IconButton(onClick = { menu = true }, Modifier.size(36.dp)) { Icon(Icons.Default.MoreVert, "Options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    // Tapping the row already opens the pin list, so the menu offers the map instead.
                    DropdownMenuItem(
                        text = { Text("View pins on map") },
                        leadingIcon = { Icon(Icons.Default.Map, null) },
                        onClick = { menu = false; onMap() },
                    )
                    ExportMenuItems { f, dl -> menu = false; onExport(f, dl) }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Edit tag") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = { menu = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (c.showInCar) "Hide in Android Auto" else "Show in Android Auto") },
                        leadingIcon = { Icon(Icons.Default.DirectionsCar, null) },
                        onClick = { menu = false; onToggleCar(!c.showInCar) },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

