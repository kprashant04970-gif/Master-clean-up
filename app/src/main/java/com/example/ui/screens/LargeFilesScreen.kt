package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.StorageCategory
import com.example.engine.StorageItem
import com.example.ui.StorageViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SortOption(val displayName: String) {
    SIZE_DESC("Largest First"),
    SIZE_ASC("Smallest First"),
    DATE_DESC("Newest First"),
    DATE_ASC("Oldest First"),
    NAME_AZ("Name (A-Z)")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeFilesScreen(
    viewModel: StorageViewModel,
    onBack: () -> Unit
) {
    val items by viewModel.scannedItems.collectAsState()
    val selectedPaths by viewModel.selectedItemPaths.collectAsState()
    val cleaningProgress by viewModel.cleaningProgress.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedSort by remember { mutableStateOf(SortOption.SIZE_DESC) }
    var selectedCategoryFilter by remember { mutableStateOf<StorageCategory?>(null) }
    var isShowSortMenu by remember { mutableStateOf(false) }
    var isShowSimulatorSheet by remember { mutableStateOf(false) }

    // Filter and sort items
    val filteredItems = remember(items, searchQuery, selectedSort, selectedCategoryFilter) {
        var result = items.filter { !it.category.isJunkCategory } // only explorer categories
        
        if (selectedCategoryFilter != null) {
            result = result.filter { it.category == selectedCategoryFilter }
        }

        if (searchQuery.isNotEmpty()) {
            result = result.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }

        when (selectedSort) {
            SortOption.SIZE_DESC -> result.sortedByDescending { it.size }
            SortOption.SIZE_ASC -> result.sortedBy { it.size }
            SortOption.DATE_DESC -> result.sortedByDescending { it.lastModified }
            SortOption.DATE_ASC -> result.sortedBy { it.lastModified }
            SortOption.NAME_AZ -> result.sortedBy { it.name.lowercase() }
        }
    }

    val selectedSizeSum = remember(selectedPaths, items) {
        val itemsMap = items.associateBy { it.path }
        selectedPaths.sumOf { path -> itemsMap[path]?.size ?: 0L }
    }

    Scaffold(
        containerColor = Color(0xFFF7F9FC),
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Large File Explorer", 
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A),
                        fontSize = 20.sp
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A))
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { isShowSortMenu = true }) {
                            Icon(Icons.Default.Sort, contentDescription = "Sort", tint = Color(0xFF0F172A))
                        }
                        DropdownMenu(
                            expanded = isShowSortMenu,
                            onDismissRequest = { isShowSortMenu = false }
                        ) {
                            SortOption.values().forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.displayName) },
                                    onClick = {
                                        selectedSort = option
                                        isShowSortMenu = false
                                    },
                                    leadingIcon = {
                                        if (selectedSort == option) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF4F46E5))
                                        }
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFF7F9FC)
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
        ) {
            // Search Input field (Polished white container minimal textfield)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(16.dp))
                    .testTag("search_input"),
                placeholder = { Text("Search heavy files by name...", color = Color(0xFF94A3B8)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF64748B)) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Color(0xFF4F46E5),
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent
                ),
                singleLine = true
            )

            // Category quick scroll filter row
            ScrollableCategoryFiltersRow(
                selectedFilter = selectedCategoryFilter,
                onFilterSelected = { selectedCategoryFilter = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Summary text
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filteredItems.size} files found",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )

                if (filteredItems.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            if (selectedPaths.size == filteredItems.size) {
                                viewModel.deselectAll()
                            } else {
                                viewModel.selectAll(filteredItems.map { it.path })
                            }
                        }
                    ) {
                        Text(if (selectedPaths.size == filteredItems.size) "Deselect All" else "Select All")
                    }
                }
            }

            // File lists
            if (filteredItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No Heavy Files Match Queries",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filteredItems) { item ->
                        val isSelected = selectedPaths.contains(item.path)
                        LargeFileItemRow(
                            item = item,
                            isSelected = isSelected,
                            onToggleSelect = { viewModel.toggleItemSelection(item.path) }
                        )
                    }
                }
            }
        }

        // Floating selected actions footer
        AnimatedVisibility(
            visible = selectedPaths.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp)
                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0F172A) // Sleek slate-900 bottom bar
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${selectedPaths.size} selected",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Size: ${StorageItem.formatSize(selectedSizeSum)}",
                                fontSize = 11.sp,
                                color = Color(0xFF34D399), // Emerald green
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = { isShowSimulatorSheet = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFEF4444), // Red 500
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("clean_selected_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Safe Clean", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Cleanup Simulator Dialog Sheet
        if (isShowSimulatorSheet) {
            CleanupSimulatorDialog(
                selectedCount = selectedPaths.size,
                selectedSize = selectedSizeSum,
                cleaningProgress = cleaningProgress,
                onConfirmCleanup = { useRecycleBin ->
                    viewModel.moveSelectedToRecycleBin(useRecycleBin) {
                        isShowSimulatorSheet = false
                    }
                },
                onDismiss = { isShowSimulatorSheet = false }
            )
        }
    }
}

@Composable
fun ScrollableCategoryFiltersRow(
    selectedFilter: StorageCategory?,
    onFilterSelected: (StorageCategory?) -> Unit
) {
    val filters = listOf(
        null,
        StorageCategory.DOWNLOADS,
        StorageCategory.PICTURES,
        StorageCategory.VIDEOS,
        StorageCategory.AUDIO,
        StorageCategory.DOCUMENTS,
        StorageCategory.APKS,
        StorageCategory.ARCHIVES
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 2.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEach { cat ->
                    val isSelected = selectedFilter == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { onFilterSelected(cat) },
                        label = { Text(cat?.displayName ?: "All Categories", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF0F172A), // Slate 900
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF64748B)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFF1F5F9),
                            selectedBorderColor = Color(0xFF0F172A)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LargeFileItemRow(
    item: StorageItem,
    isSelected: Boolean,
    onToggleSelect: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val formattedDate = remember(item.lastModified) { dateFormat.format(Date(item.lastModified)) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleSelect() }
            .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(
                    checkedColor = Color(0xFF4F46E5),
                    uncheckedColor = Color(0xFF94A3B8)
                )
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp,
                    color = Color(0xFF0F172A)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.category.displayName} • $formattedDate",
                    fontSize = 11.sp,
                    color = Color(0xFF64748B)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.path,
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = item.formattedSize,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
        }
    }
}

@Composable
fun CleanupSimulatorDialog(
    selectedCount: Int,
    selectedSize: Long,
    cleaningProgress: Float?,
    onConfirmCleanup: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var useRecycleBin by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { if (cleaningProgress == null) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cleanup Simulator", fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (cleaningProgress != null) {
                    Text(
                        "Safely deleting files physically from device storage...",
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = cleaningProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        "${(cleaningProgress * 100).toInt()}% Completed",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelSmall
                    )
                } else {
                    Text(
                        "You are about to delete $selectedCount files.",
                        fontWeight = FontWeight.Bold
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                "Estimated Storage Reclaimed:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                StorageItem.formatSize(selectedSize),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Recycle bin selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { useRecycleBin = !useRecycleBin }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = useRecycleBin,
                            onCheckedChange = { useRecycleBin = it }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Move to Secure Recycle Bin",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "Files can be restored seamlessly within 7 days.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }

                    Text(
                        "Safety Warning: Permanent deletions are irreversible. Moving to the Secure Recycle Bin protects you against accidental data loss.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }
        },
        confirmButton = {
            if (cleaningProgress == null) {
                Button(
                    onClick = { onConfirmCleanup(useRecycleBin) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Execute Safe Clean")
                }
            }
        },
        dismissButton = {
            if (cleaningProgress == null) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
