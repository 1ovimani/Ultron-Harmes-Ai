package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AutomationTask
import com.example.model.TaskCategory
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.HudCardSurface
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.ReactorContainer
import com.example.ui.theme.ReactorOrange
import com.example.ui.theme.SignalEmerald

@Composable
fun TasksScreen(
    tasks: List<AutomationTask>,
    onAddTask: (title: String, category: TaskCategory, trigger: String) -> Unit,
    onToggleTask: (taskId: String, completed: Boolean) -> Unit,
    onDeleteTask: (taskId: String) -> Unit,
    onRunTaskWithUltron: (AutomationTask) -> Unit,
    onInstallStarterKit: () -> Unit
) {
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredTasks = remember(tasks, selectedCategory) {
        if (selectedCategory == "ALL") tasks
        else tasks.filter { it.category == selectedCategory }
    }

    // Mirrors Step 1 in the reference video: "CLEAR TASKS -> SMART ULTRON | IQ 60..200"
    val iqScore = (60 + tasks.size * 20 + tasks.count { it.completed } * 8).coerceAtMost(200)
    val iqProgress = ((iqScore - 60f) / 140f).coerceIn(0.06f, 1f)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "ultron-tasks.md",
                            style = MaterialTheme.typography.labelMedium,
                            color = ReactorAmber
                        )
                        Text(
                            text = "Ultron Directives & Tasks",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Ultron IQ Calibration Bar (directly inspired by Step 1 of the video)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                        border = BorderStroke(1.dp, HudBorderSubtle),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CLEAR TASKS → SMART ULTRON",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "IQ $iqScore",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = IceCyan
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ObsidianVoid)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(iqProgress)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(ReactorOrange, ReactorAmber, IceCyan)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }

                // Category Filter Chips
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == "ALL",
                                onClick = { selectedCategory = "ALL" },
                                label = { Text("All (${tasks.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ReactorContainer,
                                    selectedLabelColor = ReactorAmber
                                )
                            )
                        }
                        items(TaskCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat.id,
                                onClick = { selectedCategory = cat.id },
                                label = { Text(cat.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = IceCyan
                                )
                            )
                        }
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = HudCardSurface.copy(alpha = 0.75f)),
                            border = BorderStroke(1.dp, HudBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = ReactorAmber,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = stringResource(R.string.empty_tasks_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.empty_tasks_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tasks.isEmpty()) {
                                    OutlinedButton(
                                        onClick = onInstallStarterKit,
                                        border = BorderStroke(1.dp, ReactorOrange)
                                    ) {
                                        Icon(Icons.Filled.RocketLaunch, null, tint = ReactorAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.load_starter_kit), color = ReactorAmber)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        TaskDirectiveCard(
                            task = task,
                            onToggle = { onToggleTask(task.id, !task.completed) },
                            onRun = { onRunTaskWithUltron(task) },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ReactorOrange,
            contentColor = ObsidianVoid,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_task_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.cd_add_item)
            )
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, category, trigger ->
                onAddTask(title, category, trigger)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun TaskDirectiveCard(
    task: AutomationTask,
    onToggle: () -> Unit,
    onRun: () -> Unit,
    onDelete: () -> Unit
) {
    val category = TaskCategory.fromRaw(task.category)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (task.completed) HudCardSurface.copy(alpha = 0.65f) else HudCardElevated
        ),
        border = BorderStroke(
            1.dp,
            if (task.completed) SignalEmerald.copy(alpha = 0.4f) else HudBorderSubtle
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (task.completed) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    contentDescription = "Toggle task completion",
                    tint = if (task.completed) ReactorOrange else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggle),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CyanContainer
                    ) {
                        Text(
                            text = category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = IceCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (task.autoTrigger.isNotBlank()) {
                        Text(
                            text = task.autoTrigger,
                            style = MaterialTheme.typography.labelSmall,
                            color = ReactorAmber
                        )
                    }
                }
            }

            IconButton(
                onClick = onRun,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_run_with_ultron),
                    tint = IceCyan
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, TaskCategory, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TaskCategory.YOUTUBE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCardSurface,
        title = { Text("Add Ultron Directive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What should Ultron handle?") },
                    maxLines = 2
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Schedule or voice trigger (optional)") },
                    singleLine = true
                )
                Text(
                    text = "Domain",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title, category, trigger) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ReactorOrange, contentColor = ObsidianVoid)
            ) {
                Text("Add Directive", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
