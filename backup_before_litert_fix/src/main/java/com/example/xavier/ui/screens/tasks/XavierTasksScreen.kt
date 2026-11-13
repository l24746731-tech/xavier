package com.example.xavier.ui.screens.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.data.models.TaskCategory
import com.example.xavier.data.models.TaskItem
import com.example.xavier.data.models.TaskPriority
import com.example.xavier.data.models.TaskStatus
import com.example.xavier.ui.theme.*

@Composable
fun XavierTasksScreen(
    viewModel: TasksViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf(TaskCategory.STUDY) }
    var newDuration by remember { mutableStateOf("30m") }
    var newPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }

    val filteredTasks = remember(uiState.tasks, uiState.selectedCategory) {
        if (uiState.selectedCategory == TaskCategory.ALL) {
            uiState.tasks
        } else {
            uiState.tasks.filter { it.category == uiState.selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "STUDY & TASK PLANNER",
                        style = Typography.titleLarge,
                        color = AccentCyan
                    )
                    Text(
                        text = "${filteredTasks.size} Tasks Listed",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // AI Study Plan Generator Button
                XavierGlowingButton(
                    text = "AI PLAN",
                    onClick = { viewModel.generateAiStudyPlan() },
                    glowColor = NeonYellow,
                    paddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                )

                // Add Task Button
                XavierGlowingButton(
                    text = "+ TASK",
                    onClick = { showCreateDialog = !showCreateDialog },
                    glowColor = AccentCyan,
                    paddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Category Filter Chips (ALL, STUDY, CODING, ROUTINE)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(TaskCategory.entries.toTypedArray()) { category ->
                val isSelected = uiState.selectedCategory == category
                val chipColor = if (isSelected) NeonCyan else SurfaceDark
                val textColor = if (isSelected) OledBlack else TextPrimary

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = chipColor,
                    border = BorderStroke(1.dp, if (isSelected) NeonCyan else SurfaceBorderDark),
                    modifier = Modifier.clickable { viewModel.selectCategory(category) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = when (category) {
                            TaskCategory.ALL -> Icons.AutoMirrored.Rounded.ListAlt
                            TaskCategory.STUDY -> Icons.Rounded.School
                            TaskCategory.CODING -> Icons.Rounded.Code
                            TaskCategory.ROUTINE -> Icons.Rounded.Schedule
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = category.name,
                            style = Typography.labelMedium,
                            color = textColor,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Add Task Form (Expandable)
        if (showCreateDialog) {
            XavierGlowCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = AccentCyan
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("CREATE NEW STUDY / HARDWARE TASK", style = Typography.labelLarge, color = AccentCyan)
                    
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        placeholder = { Text("Task Title (e.g. 8051 Timer 0 Code)", color = TextMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = SurfaceVariantDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = SurfaceDark,
                            unfocusedContainerColor = SurfaceDark
                        )
                    )

                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { newDesc = it },
                        placeholder = { Text("Task Instructions / Details...", color = TextMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentCyan,
                            unfocusedBorderColor = SurfaceVariantDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = SurfaceDark,
                            unfocusedContainerColor = SurfaceDark
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Category selector pills
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(TaskCategory.STUDY, TaskCategory.CODING, TaskCategory.ROUTINE).forEach { cat ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (newCategory == cat) AccentCyan else SurfaceVariantDark,
                                    modifier = Modifier.clickable { newCategory = cat }
                                ) {
                                    Text(
                                        text = cat.name,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = Typography.labelSmall,
                                        color = if (newCategory == cat) OledBlack else TextPrimary
                                    )
                                }
                            }
                        }

                        // Priority selector
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH, TaskPriority.CRITICAL).forEach { prio ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (newPriority == prio) NeonCyan else SurfaceVariantDark,
                                    modifier = Modifier.clickable { newPriority = prio }
                                ) {
                                    Text(
                                        text = prio.name.take(3),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        style = Typography.labelSmall,
                                        color = if (newPriority == prio) OledBlack else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        XavierGlowingButton(
                            text = "SAVE TASK",
                            onClick = {
                                if (newTitle.isNotBlank()) {
                                    viewModel.createNewTask(
                                        title = newTitle,
                                        description = newDesc,
                                        category = newCategory,
                                        durationEstimate = newDuration,
                                        priority = newPriority
                                    )
                                    newTitle = ""
                                    newDesc = ""
                                    showCreateDialog = false
                                }
                            },
                            glowColor = AccentCyan
                        )
                    }
                }
            }
        }

        // Task Stream List
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filteredTasks, key = { it.id }) { task ->
                TaskCard(
                    task = task,
                    onToggleStatus = { viewModel.toggleTaskStatus(task.id) }
                )
            }
        }
    }
}

@Composable
fun TaskCard(
    task: TaskItem,
    onToggleStatus: () -> Unit
) {
    val statusColor = when (task.status) {
        TaskStatus.IN_PROGRESS -> NeonCyan
        TaskStatus.COMPLETED -> NeonGreen
        TaskStatus.PENDING -> NeonYellow
        TaskStatus.FAILED -> NeonRed
    }

    val priorityColor = when (task.priority) {
        TaskPriority.LOW -> NeonGreen
        TaskPriority.MEDIUM -> NeonYellow
        TaskPriority.HIGH -> AccentCyan
        TaskPriority.CRITICAL -> NeonRed
    }

    XavierGlowCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = statusColor,
        onClick = onToggleStatus
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header Row (Title + Status Badge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = task.title.uppercase(),
                    style = Typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                XavierStatusBadge(
                    statusText = task.status.name,
                    badgeColor = statusColor
                )
            }

            // Description
            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = Typography.bodyMedium,
                    color = TextSecondary
                )
            }

            // Tags Row: Category Tag, Duration Tag, Priority Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category Chip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceVariantDark,
                    border = BorderStroke(1.dp, SurfaceBorderDark)
                ) {
                    Text(
                        text = "📁 ${task.category.name}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = Typography.labelSmall,
                        color = NeonCyan
                    )
                }

                // Duration Tag
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceVariantDark,
                    border = BorderStroke(1.dp, SurfaceBorderDark)
                ) {
                    Text(
                        text = "⏱️ ${task.durationEstimate}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = Typography.labelSmall,
                        color = NeonYellow
                    )
                }

                // Priority Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = priorityColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, priorityColor)
                ) {
                    Text(
                        text = "PRIORITY: ${task.priority.name}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = Typography.labelSmall,
                        color = priorityColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Interactive Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LinearProgressIndicator(
                    progress = { task.progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape),
                    color = statusColor,
                    trackColor = SurfaceVariantDark
                )
                Text(
                    text = "${(task.progress * 100).toInt()}%",
                    style = Typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
