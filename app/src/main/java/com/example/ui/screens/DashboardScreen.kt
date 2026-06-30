package com.example.ui.screens

import android.os.StatFs
import android.os.Environment
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiRecommendation
import com.example.engine.ScanProgressState
import com.example.engine.StorageCategory
import com.example.engine.StorageItem
import com.example.ui.StorageViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: StorageViewModel,
    onNavigateToScan: () -> Unit,
    onNavigateToCategory: (StorageCategory) -> Unit,
    onNavigateToLargeFiles: () -> Unit,
    onNavigateToDuplicates: () -> Unit,
    onNavigateToRecycleBin: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val context = LocalContext.current
    val scanState by viewModel.scanState.collectAsState()
    val items by viewModel.scannedItems.collectAsState()
    val aiRecs by viewModel.aiRecommendations.collectAsState()
    val isAnalyzingAi by viewModel.isAnalyzingAi.collectAsState()
    val isTestEnvActive by viewModel.isTestEnvironmentActive.collectAsState()

    // Query physical disk storage
    val (usedBytes, totalBytes, availableBytes) = remember(items) {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.blockSizeLong * stat.blockCountLong
            val free = stat.blockSizeLong * stat.availableBlocksLong
            val used = total - free
            Triple(used, total, free)
        } catch (e: Exception) {
            Triple(0L, 1L, 0L)
        }
    }

    val usedPercentage = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    Scaffold(
        containerColor = Color(0xFFF7F9FC)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App Bar / Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Master Clean AI",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A),
                            letterSpacing = (-0.5).sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "STORAGE INTELLIGENCE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF64748B),
                            letterSpacing = 1.5.sp
                        )
                    }
                    
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { onNavigateToSettings() }
                            .border(1.dp, Color(0xFFF1F5F9), CircleShape)
                            .testTag("settings_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // 1. Storage Segmented Hero Card
            item {
                StorageHeroWidget(
                    usedPercentage = usedPercentage,
                    usedText = StorageItem.formatSize(usedBytes),
                    totalText = StorageItem.formatSize(totalBytes),
                    availableText = StorageItem.formatSize(availableBytes),
                    onScanClick = onNavigateToScan,
                    scanState = scanState
                )
            }

            // 2. Play Test Sandbox File warning (if empty or no test files)
            if (!isTestEnvActive && items.isEmpty()) {
                item {
                    SandboxTipCard(
                        onGenerateSandbox = {
                            viewModel.generateTestEnvironment(context) { count ->
                                // Callback handled by viewmodel trigger
                            }
                        }
                    )
                }
            }

            // 3. Smart Insights Carousel Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI Storage Intelligence",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isAnalyzingAi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }

            // AI recommendations section
            if (aiRecs.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Run a scanner audit to unlock AI recommendations.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            } else {
                items(aiRecs.take(3)) { rec ->
                    AiInsightCard(
                        recommendation = rec,
                        onAction = {
                            when (rec.targetCategory) {
                                StorageCategory.EMPTY_FILES -> onNavigateToDuplicates()
                                StorageCategory.LARGE_DIRECTORIES -> onNavigateToLargeFiles()
                                else -> onNavigateToCategory(rec.targetCategory)
                            }
                        }
                    )
                }
            }

            // 4. Quick Access Shortcuts Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShortcutCard(
                        title = "Large Files",
                        subtitle = "Find Heavy Content",
                        icon = Icons.Default.Folder,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLargeFiles
                    )
                    ShortcutCard(
                        title = "Duplicates",
                        subtitle = "Hash Redundancies",
                        icon = Icons.Default.CopyAll,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToDuplicates
                    )
                }
            }

            // 5. Category List Grid Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "File Categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total Files: ${items.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }

            // 6. Category Grid
            item {
                CategoryGridSection(
                    items = items,
                    onCategoryClick = onNavigateToCategory
                )
            }

            // 7. Recycle Bin Shortcut
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                        .clickable { onNavigateToRecycleBin() }
                        .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(24.dp)),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFEEF2FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Recycle Bin",
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Secure Recycle Bin",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Restore files deleted by this app safely",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        Icon(
                            Icons.Default.ArrowForwardIos,
                            contentDescription = "Navigate",
                            modifier = Modifier.size(14.dp),
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StorageHeroWidget(
    usedPercentage: Float,
    usedText: String,
    totalText: String,
    availableText: String,
    onScanClick: () -> Unit,
    scanState: ScanProgressState
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            // Header Row: Internal Storage & Used badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Internal Storage",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF64748B) // Slate 500
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = usedText,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A) // Slate 900
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "of $totalText",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF94A3B8) // Slate 400
                        )
                    }
                }
                
                // Used badge
                Box(
                    modifier = Modifier
                        .background(Color(0xFFEEF2FF), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${(usedPercentage * 100).toInt()}% USED",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4F46E5) // Indigo 600
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Storage Progress Bar: Horizontal, multi-segmented
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFF1F5F9))
            ) {
                // Calculate portions based on used bytes
                val systemWeight = (usedPercentage * 0.45f).coerceAtLeast(0.02f)
                val mediaWeight = (usedPercentage * 0.35f).coerceAtLeast(0.02f)
                val appsWeight = (usedPercentage * 0.20f).coerceAtLeast(0.02f)
                val freeWeight = 1f - usedPercentage

                if (systemWeight > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(systemWeight)
                            .background(Color(0xFF6366F1)) // Indigo 500
                    )
                }
                if (mediaWeight > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(mediaWeight)
                            .background(Color(0xFF38BDF8)) // Sky 400
                    )
                }
                if (appsWeight > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(appsWeight)
                            .background(Color(0xFF34D399)) // Emerald 400
                    )
                }
                if (freeWeight > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(freeWeight)
                            .background(Color(0xFFF1F5F9)) // Track bg
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legends row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendIndicator(color = Color(0xFF6366F1), label = "System")
                Spacer(modifier = Modifier.width(16.dp))
                LegendIndicator(color = Color(0xFF38BDF8), label = "Media")
                Spacer(modifier = Modifier.width(16.dp))
                LegendIndicator(color = Color(0xFF34D399), label = "Apps")
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Smart system scanner action button (Styled professionally)
            Button(
                onClick = onScanClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("scan_now_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0F172A), // Sleek slate-900 minimal button
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (scanState is ScanProgressState.Completed) "Analyze Device Again" else "Smart System Scanner",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
fun LegendIndicator(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color(0xFF64748B),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun SandboxTipCard(onGenerateSandbox: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.DeveloperMode,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Developer Test Sandbox",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Your storage appears to be clean or is sandbox restricted. To test the high-speed hashing duplicate scanner, old screenshots analyzer, and large files explorer, populate the device with safe mock testing files.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onGenerateSandbox,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Generate Test Files in Storage")
            }
        }
    }
}

@Composable
fun AiInsightCard(
    recommendation: AiRecommendation,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1E1B4B) // Deep Indigo (indigo-950)
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp)
        ) {
            // Header Row: AI Badge & "Intelligence Insight"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(Color(0xFF818CF8), CircleShape), // Indigo 400
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "AI",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1B4B)
                        )
                    }
                    Text(
                        text = "INTELLIGENCE INSIGHT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC7D2FE), // Indigo 200
                        letterSpacing = 1.sp
                    )
                }

                Text(
                    text = "Save ~${StorageItem.formatSize(recommendation.estimatedSavings)}",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF34D399), // Emerald 400
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = recommendation.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = recommendation.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC7D2FE).copy(alpha = 0.8f),
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Impact: ${recommendation.potentialImpact}",
                    fontSize = 11.sp,
                    color = Color(0xFFFDA4AF), // Light rose
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "• Confidence ${(recommendation.confidence * 100).toInt()}%",
                    fontSize = 11.sp,
                    color = Color(0xFFC7D2FE).copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF1E1B4B)
                )
            ) {
                Text(
                    text = recommendation.actionLabel,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

fun getCategoryThemeColors(cat: StorageCategory): Pair<Color, Color> {
    return when (cat) {
        StorageCategory.DOWNLOADS -> Pair(Color(0xFFEFF6FF), Color(0xFF3B82F6))
        StorageCategory.PICTURES -> Pair(Color(0xFFECFDF5), Color(0xFF059669))
        StorageCategory.VIDEOS -> Pair(Color(0xFFFDF2F8), Color(0xFFDB2777))
        StorageCategory.AUDIO -> Pair(Color(0xFFEEF2FF), Color(0xFF4F46E5))
        StorageCategory.DOCUMENTS -> Pair(Color(0xFFFFFBEB), Color(0xFFD97706))
        StorageCategory.APKS -> Pair(Color(0xFFF0FDF4), Color(0xFF16A34A))
        StorageCategory.ARCHIVES -> Pair(Color(0xFFF3F4F6), Color(0xFF4B5563))
        StorageCategory.EMPTY_FOLDERS -> Pair(Color(0xFFECFDF5), Color(0xFF10B981))
        StorageCategory.EMPTY_FILES -> Pair(Color(0xFFECFDF5), Color(0xFF10B981))
        StorageCategory.TEMP_FILES -> Pair(Color(0xFFFFF1F2), Color(0xFFF43F5E))
        StorageCategory.CRASH_LOGS -> Pair(Color(0xFFFEF2F2), Color(0xFFEF4444))
        StorageCategory.THUMBNAILS -> Pair(Color(0xFFEFF6FF), Color(0xFF2563EB))
        StorageCategory.CACHE -> Pair(Color(0xFFFAF5FF), Color(0xFFA855F7))
        StorageCategory.RESIDUAL -> Pair(Color(0xFFFEF3C7), Color(0xFFD97706))
        StorageCategory.LARGE_DIRECTORIES -> Pair(Color(0xFFFFF7ED), Color(0xFFEA580C))
    }
}

@Composable
fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // Determine custom colors for the Clean Minimal design
    val (iconBgColor, iconTint) = when (title) {
        "Large Files" -> Pair(Color(0xFFEFF6FF), Color(0xFF3B82F6)) // blue-50 and blue-500
        else -> Pair(Color(0xFFFFF7ED), Color(0xFFF97316)) // orange-50 and orange-500
    }

    Card(
        modifier = modifier
            .height(130.dp)
            .clickable { onClick() }
            .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF0F172A) // slate-900
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = Color(0xFF64748B) // slate-500
                )
            }
        }
    }
}

@Composable
fun CategoryGridSection(
    items: List<StorageItem>,
    onCategoryClick: (StorageCategory) -> Unit
) {
    val categories = StorageCategory.values()
    
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val pairs = categories.toList().chunked(2)
        for (pair in pairs) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (cat in pair) {
                    val catItems = items.filter { it.category == cat }
                    val totalSize = catItems.sumOf { it.size }
                    val (badgeBg, badgeTint) = getCategoryThemeColors(cat)
                    
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onCategoryClick(cat) }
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
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = getCategoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = badgeTint
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = cat.displayName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF0F172A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${catItems.size} files • ${StorageItem.formatSize(totalSize)}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

fun getCategoryIcon(category: StorageCategory): ImageVector {
    return when (category) {
        StorageCategory.DOWNLOADS -> Icons.Filled.Download
        StorageCategory.PICTURES -> Icons.Filled.Image
        StorageCategory.VIDEOS -> Icons.Filled.VideoLibrary
        StorageCategory.AUDIO -> Icons.Filled.Audiotrack
        StorageCategory.DOCUMENTS -> Icons.Filled.Description
        StorageCategory.APKS -> Icons.Filled.Android
        StorageCategory.ARCHIVES -> Icons.Filled.FolderZip
        StorageCategory.EMPTY_FOLDERS -> Icons.Filled.FolderOpen
        StorageCategory.EMPTY_FILES -> Icons.Filled.InsertDriveFile
        StorageCategory.TEMP_FILES -> Icons.Filled.DeleteSweep
        StorageCategory.CRASH_LOGS -> Icons.Filled.BugReport
        StorageCategory.THUMBNAILS -> Icons.Filled.PhotoLibrary
        StorageCategory.CACHE -> Icons.Filled.Cached
        StorageCategory.RESIDUAL -> Icons.Filled.FolderZip
        StorageCategory.LARGE_DIRECTORIES -> Icons.Filled.GridOn
    }
}
