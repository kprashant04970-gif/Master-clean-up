package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterNone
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
import com.example.engine.StorageItem
import com.example.ui.StorageViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    viewModel: StorageViewModel,
    onBack: () -> Unit
) {
    val duplicateGroups by viewModel.duplicateGroups.collectAsState()
    val selectedPaths by viewModel.selectedItemPaths.collectAsState()
    val cleaningProgress by viewModel.cleaningProgress.collectAsState()

    var isShowSimulatorSheet by remember { mutableStateOf(false) }

    val selectedSizeSum = remember(selectedPaths, duplicateGroups) {
        val allDupItems = duplicateGroups.values.flatten()
        val itemsMap = allDupItems.associateBy { it.path }
        selectedPaths.sumOf { path -> itemsMap[path]?.size ?: 0L }
    }

    Scaffold(
        containerColor = Color(0xFFF7F9FC),
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Duplicate Finder", 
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
                    if (duplicateGroups.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.selectSecondaryDuplicates() },
                            modifier = Modifier.testTag("auto_select_button")
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Smart Auto Select Redundancies",
                                tint = Color(0xFF4F46E5) // Indigo 600
                            )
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
            // Header card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEEF2FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CopyAll,
                            contentDescription = null,
                            tint = Color(0xFF4F46E5),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            "Smart Hash De-duplication",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color(0xFF0F172A)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            "We use advanced bitwise cryptographic hashing to discover exact duplicate copies. Keeping only 1 original is 100% safe.",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Subtitle
            if (duplicateGroups.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Discovered ${duplicateGroups.size} identical groups",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B)
                    )

                    TextButton(
                        onClick = { viewModel.selectSecondaryDuplicates() }
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome, 
                            contentDescription = null, 
                            modifier = Modifier.size(14.dp),
                            tint = Color(0xFF4F46E5)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Smart Auto-Select",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF4F46E5)
                        )
                    }
                }
            }

            // List of duplicate groups
            if (duplicateGroups.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.FilterNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No Duplicate Files Found",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Run a scan to search. You can also generate safe duplicate test environment files in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    duplicateGroups.forEach { (hash, groupItems) ->
                        item {
                            DuplicateGroupCard(
                                hash = hash,
                                groupItems = groupItems,
                                selectedPaths = selectedPaths,
                                onToggleSelect = { viewModel.toggleItemSelection(it) }
                            )
                        }
                    }
                }
            }
        }

        // Action panel footer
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
                                text = "${selectedPaths.size} duplicates selected",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Savings: ${StorageItem.formatSize(selectedSizeSum)}",
                                fontSize = 11.sp,
                                color = Color(0xFF34D399), // Emerald 400 green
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
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Safe Purge", fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
fun DuplicateGroupCard(
    hash: String,
    groupItems: List<StorageItem>,
    selectedPaths: Set<String>,
    onToggleSelect: (String) -> Unit
) {
    val totalSize = groupItems.firstOrNull()?.size ?: 0L
    val formattedSize = StorageItem.formatSize(totalSize)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Group Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Color(0xFFEFF6FF), // blue-50
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "Hash Prefix: ${hash.take(8).uppercase()}",
                        fontSize = 10.sp,
                        color = Color(0xFF3B82F6), // blue-500
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "$formattedSize each",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color(0xFF0F172A)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Group files list
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Sort by creation so the oldest stays safe at top
                val sortedItems = groupItems.sortedBy { it.lastModified }
                
                sortedItems.forEachIndexed { index, item ->
                    val isChecked = selectedPaths.contains(item.path)
                    val isOriginal = index == 0

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isOriginal) Color(0xFFF0FDF4) // emerald-50
                                else Color.Transparent
                            )
                            .clickable { onToggleSelect(item.path) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { onToggleSelect(item.path) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFF4F46E5),
                                uncheckedColor = Color(0xFF94A3B8)
                            )
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 13.sp,
                                    color = Color(0xFF0F172A),
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isOriginal) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                Color(0xFF10B981), // emerald-500
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "ORIGINAL (KEEP)",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.path,
                                fontSize = 10.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
