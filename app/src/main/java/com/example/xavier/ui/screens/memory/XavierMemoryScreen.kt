package com.example.xavier.ui.screens.memory

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.data.DependencyProvider
import com.example.xavier.data.models.MemoryItem
import com.example.xavier.domain.engine.MemoryStore
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.NeonPurple
import com.example.xavier.ui.theme.NeonRed
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.SurfaceVariantDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextPrimary
import com.example.xavier.ui.theme.TextSecondary
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierGlowCard
import com.example.xavier.ui.theme.XavierGlowingButton
import com.example.xavier.ui.theme.XavierStatusBadge
import com.example.xavier.ui.theme.glowingBorder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ViewModel Factory for MemoryViewModel, providing Room-backed memory store
 * via DependencyProvider. Used by XavierMemoryScreen to display persistent
 * user memories instead of hardcoded fake data.
 */
class MemoryViewModelFactory(
    private val memoryStore: MemoryStore
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MemoryViewModel::class.java)) {
            return MemoryViewModel(memoryStore) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

/**
 * Composable for the Memory screen, displaying persistent Room-backed memories.
 * Uses RoomMemoryStore via DependencyProvider for production data,
 * with fallback to DefaultMemoryStore for test compatibility.
 */
@Composable
fun XavierMemoryScreen(
    context: Context = LocalContext.current,
    viewModel: MemoryViewModel = viewModel(
        factory = MemoryViewModelFactory(DependencyProvider.getMemoryStore(context))
    )
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = "Memory Store",
                    tint = NeonPurple,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "MEMORY STORE",
                        style = Typography.titleLarge,
                        color = NeonPurple
                    )
                    Text(
                        text = "TOTAL EMBEDDINGS: ${uiState.memories.size}",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XavierGlowingButton(
                    text = "CLEAR ALL",
                    onClick = { viewModel.setClearConfirmDialogVisible(true) },
                    glowColor = NeonRed,
                    paddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                )
                XavierGlowingButton(
                    text = "+ ADD MEMORY",
                    onClick = { viewModel.setAddDialogVisible(true) },
                    glowColor = NeonPurple,
                    paddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Local On-Device Privacy Banner
        LocalPrivacyBanner()

        // Search Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = { viewModel.onSearchQueryChanged(it) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = NeonPurple
                )
            },
            placeholder = { Text("Search memory keys, content & categories...", color = TextMuted) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeonPurple,
                unfocusedBorderColor = SurfaceVariantDark,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedContainerColor = SurfaceDark,
                unfocusedContainerColor = SurfaceDark
            )
        )

        // Category Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MemoryViewModel.CATEGORIES) { cat ->
                val isSelected = uiState.selectedCategory == cat
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.onCategorySelected(cat) },
                    label = {
                        Text(
                            text = cat,
                            style = Typography.labelSmall,
                            color = if (isSelected) TextPrimary else TextSecondary
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonPurple.copy(alpha = 0.35f),
                        selectedLabelColor = TextPrimary,
                        containerColor = SurfaceVariantDark,
                        labelColor = TextSecondary
                    ),
                    modifier = if (isSelected) {
                        Modifier.glowingBorder(NeonPurple, 1.dp, 4.dp, RoundedCornerShape(8.dp))
                    } else Modifier
                )
            }
        }

        // Memory List
        if (uiState.filteredMemories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "NO MEMORY ITEMS FOUND",
                        style = Typography.titleMedium,
                        color = TextMuted
                    )
                    Text(
                        text = "Try adding a memory or clearing search query.",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.filteredMemories, key = { it.id }) { item ->
                    MemoryItemCard(
                        item = item,
                        onDelete = { viewModel.deleteMemory(item.id) }
                    )
                }
            }
        }
    }

    // Add Memory Dialog
    if (uiState.showAddDialog) {
        AddMemoryDialog(
            onDismiss = { viewModel.setAddDialogVisible(false) },
            onConfirm = { key, value, cat ->
                viewModel.addMemory(key, value, cat)
            }
        )
    }

    // Clear All Confirmation Dialog
    if (uiState.showClearConfirmDialog) {
        ClearMemoriesConfirmationDialog(
            onDismiss = { viewModel.setClearConfirmDialogVisible(false) },
            onConfirm = { viewModel.clearAllMemories() }
        )
    }
}

@Composable
fun LocalPrivacyBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Encrypted",
                tint = NeonCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "100% Local Encrypted Memory - Never Sent to Cloud",
                style = Typography.labelSmall,
                color = NeonCyan
            )
        }
    }
}

@Composable
fun MemoryItemCard(
    item: MemoryItem,
    onDelete: () -> Unit
) {
    val formattedTime = remember(item.timestamp) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(item.timestamp))
    }

    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = NeonPurple
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.key.uppercase(),
                        style = Typography.titleMedium,
                        color = TextPrimary
                    )
                    XavierStatusBadge(
                        statusText = item.category,
                        badgeColor = when (item.category.uppercase()) {
                            "USER_PROFILE" -> NeonCyan
                            "PREFERENCES" -> NeonPurple
                            "HARDWARE" -> CyberpunkBlue
                            else -> TextSecondary
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.value,
                    style = Typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SCORE: ${(item.relevanceScore * 100).toInt()}%",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "STORED: $formattedTime",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete Memory",
                    tint = NeonRed
                )
            }
        }
    }
}

@Composable
fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (key: String, value: String, category: String) -> Unit
) {
    var key by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("KNOWLEDGE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = NeonPurple)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ADD LOCAL MEMORY", style = Typography.titleLarge, color = NeonPurple)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("Memory Key / Title", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPurple,
                        unfocusedBorderColor = SurfaceVariantDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Content / Knowledge Description", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPurple,
                        unfocusedBorderColor = SurfaceVariantDark,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Text("Category Tag:", style = Typography.labelSmall, color = TextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("USER_PROFILE", "PREFERENCES", "KNOWLEDGE", "HARDWARE")) { cat ->
                        FilterChip(
                            selected = selectedCat == cat,
                            onClick = { selectedCat = cat },
                            label = { Text(cat, style = Typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonPurple.copy(alpha = 0.4f),
                                selectedLabelColor = TextPrimary,
                                containerColor = SurfaceVariantDark,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            XavierGlowingButton(
                text = "SAVE MEMORY",
                onClick = {
                    if (key.isNotBlank()) {
                        onConfirm(key, value, selectedCat)
                    }
                },
                glowColor = NeonPurple
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextMuted)
            }
        }
    )
}

@Composable
fun ClearMemoriesConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = NeonRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text("CLEAR ALL MEMORIES?", style = Typography.titleLarge, color = NeonRed)
            }
        },
        text = {
            Text(
                text = "Are you sure you want to permanently clear all locally stored memory embeddings? This action cannot be undone.",
                style = Typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            XavierGlowingButton(
                text = "CLEAR ALL",
                onClick = onConfirm,
                glowColor = NeonRed
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = TextMuted)
            }
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun XavierMemoryScreenPreview() {
    XavierMemoryScreen()
}
