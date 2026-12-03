package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.data.local.ItemPriority
import com.example.data.local.NoteReminderEntity
import com.example.ui.components.GlowCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.MutedSlateBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VaultFilter { ALL, NOTES, REMINDERS }

@Composable
fun NotesScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    items: List<NoteReminderEntity>,
    onToggleCompleted: (NoteReminderEntity) -> Unit,
    onEditItem: (NoteReminderEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onOpenCreateDialog: (isReminder: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    var selectedFilter by remember { mutableStateOf(VaultFilter.ALL) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotifPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    LaunchedEffect(items.size) {
        hasNotifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val filteredItems = remember(items, selectedFilter) {
        when (selectedFilter) {
            VaultFilter.ALL -> items
            VaultFilter.NOTES -> items.filter { !it.isReminder }
            VaultFilter.REMINDERS -> items.filter { it.isReminder }
        }
    }

    val hasReminders = remember(items) { items.any { it.isReminder && !it.isCompleted } }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = strings.notesTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedFilter == VaultFilter.ALL,
                    onClick = { selectedFilter = VaultFilter.ALL },
                    label = { Text(strings.filterAll) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                        selectedLabelColor = palette.primaryAccent
                    ),
                    modifier = Modifier.testTag("notes_filter_all")
                )
                FilterChip(
                    selected = selectedFilter == VaultFilter.NOTES,
                    onClick = { selectedFilter = VaultFilter.NOTES },
                    label = { Text(strings.filterNotes) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                        selectedLabelColor = palette.primaryAccent
                    ),
                    modifier = Modifier.testTag("notes_filter_notes")
                )
                FilterChip(
                    selected = selectedFilter == VaultFilter.REMINDERS,
                    onClick = { selectedFilter = VaultFilter.REMINDERS },
                    label = { Text(strings.filterReminders) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                        selectedLabelColor = palette.primaryAccent
                    ),
                    modifier = Modifier.testTag("notes_filter_reminders")
                )
            }

            if (!hasNotifPermission && (hasReminders || selectedFilter == VaultFilter.REMINDERS)) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = AmberWarning
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.notifPermissionTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberWarning
                            )
                            Text(
                                text = strings.notifPermissionDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            border = BorderStroke(1.dp, palette.primaryAccent)
                        ) {
                            Text(strings.grantPermission, color = palette.primaryAccent)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredItems.isEmpty()) {
                GlowCard(
                    onClick = { onOpenCreateDialog(selectedFilter == VaultFilter.REMINDERS) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (selectedFilter == VaultFilter.REMINDERS) {
                                Icons.Filled.NotificationsActive
                            } else {
                                Icons.Outlined.Description
                            },
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (selectedFilter == VaultFilter.REMINDERS) {
                                strings.noRemindersYet
                            } else {
                                strings.noNotesYet
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        NoteReminderCard(
                            item = item,
                            language = language,
                            editContentDesc = strings.editLabel,
                            onToggleCompleted = { onToggleCompleted(item) },
                            onEdit = { onEditItem(item) },
                            onDelete = { onDeleteItem(item.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onOpenCreateDialog(selectedFilter == VaultFilter.REMINDERS) },
            containerColor = palette.primaryAccent,
            contentColor = if (palette.isDark) DeepSpaceNavy else androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("notes_fab_add")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(id = R.string.cd_add_note)
            )
        }
    }
}

@Composable
private fun NoteReminderCard(
    item: NoteReminderEntity,
    language: AppLanguage,
    editContentDesc: String,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = com.example.ui.theme.LocalOmnixPalette.current
    val priorityEnum = remember(item.priority) {
        ItemPriority.entries.firstOrNull { it.name == item.priority } ?: ItemPriority.NORMAL
    }
    val priorityColor = when (priorityEnum) {
        ItemPriority.URGENT -> CrimsonError
        ItemPriority.HIGH -> AmberWarning
        ItemPriority.NORMAL -> palette.primaryAccent
    }
    val priorityLabel = if (language == AppLanguage.HINDI) priorityEnum.labelHi else priorityEnum.labelEn

    val dateFormatter = remember(language) {
        val locale = if (language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
        SimpleDateFormat("dd MMM • hh:mm a", locale)
    }

    GlowCard(
        highlightGlow = item.isReminder && !item.isCompleted,
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            IconButton(onClick = onToggleCompleted) {
                Icon(
                    imageVector = if (item.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = stringResource(id = R.string.cd_toggle_complete),
                    tint = if (item.isCompleted) EmeraldOnline else palette.primaryAccent
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = priorityColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = priorityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = priorityColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (item.isReminder) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else palette.textPrimary
                )
                if (item.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else palette.textSecondary
                    )
                }
                if (item.reminderAtMillis != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = dateFormatter.format(Date(item.reminderAtMillis)),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryAccent
                    )
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = editContentDesc,
                        tint = palette.primaryAccent
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(id = R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
