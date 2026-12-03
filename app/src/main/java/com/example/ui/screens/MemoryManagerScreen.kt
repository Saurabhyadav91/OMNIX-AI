package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.UserMemoryEntity
import com.example.data.repository.MemoryConflictResolver
import com.example.ui.components.GlowCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalOmnixPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryManagerScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    memories: List<UserMemoryEntity>,
    personaNote: String,
    cloudSyncEnabled: Boolean,
    isSignedIn: Boolean,
    chatSearchResults: List<ChatMessageEntity>,
    onBack: () -> Unit,
    onSavePersonaNote: (String) -> Unit,
    onAddMemory: (title: String, content: String, category: MemoryCategory, pinned: Boolean) -> Unit,
    onUpdateMemory: (UserMemoryEntity) -> Unit,
    onTogglePin: (UserMemoryEntity) -> Unit,
    onDeleteMemory: (UserMemoryEntity) -> Unit,
    onClearAllMemories: () -> Unit,
    onSyncNow: () -> Unit,
    onSearchChatHistory: (String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current
    val scope = rememberCoroutineScope()
    val isHi = language == AppLanguage.HINDI
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var memorySearchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<UserMemoryEntity?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var editablePersona by remember(personaNote) { mutableStateOf(personaNote) }
    var chatSearchQuery by remember { mutableStateOf("") }

    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val exportMemoriesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payload = MemoryConflictResolver.exportMemoriesToJson(memories)
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            onShowToast(
                if (saved) {
                    if (isHi) "मेमोरी JSON के रूप में एक्सपोर्ट हो गई।" else "Memories exported to JSON."
                } else {
                    if (isHi) "मेमोरी एक्सपोर्ट विफल रहा।" else "Failed to export memories."
                }
            )
        }
    }

    val filteredMemories = remember(memories, selectedCategory, memorySearchQuery) {
        val byCat = if (selectedCategory == null) memories else memories.filter { it.category == selectedCategory!!.name }
        val q = memorySearchQuery.trim().lowercase()
        if (q.isEmpty()) byCat
        else byCat.filter { m ->
            m.title.lowercase().contains(q) ||
                m.content.lowercase().contains(q) ||
                m.category.lowercase().contains(q)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primaryAccent,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.primaryAccent,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.primaryAccent)
                        }
                        Column {
                            Text(strings.memoryManagerTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                            Text(strings.memoryManagerSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                    Button(
                        onClick = {
                            editingMemory = null
                            showEditor = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                        modifier = Modifier.testTag("memory_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addMemoryButton, color = Color.White)
                    }
                }
            }

            // Sync Status, Export JSON & Conflict Policy
            item {
                GlowCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (cloudSyncEnabled && isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = if (cloudSyncEnabled && isSignedIn) EmeraldOnline else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (cloudSyncEnabled && isSignedIn) {
                                        if (isHi) "लोकल + क्लाउड सिंक सक्रिय (नवीनतम संपादन प्राथमिकता)"
                                        else "Local + Cloud Sync Active (Last-Write-Wins)"
                                    } else {
                                        if (isHi) "ऑफ़लाइन लोकल वॉल्ट (इंटरनेट के बिना काम करता है)"
                                        else "Offline Local Vault (Works without internet)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (isHi) {
                                        "संवेदनशील मेमोरी केवल डिवाइस पर रहती हैं; सिंक टकराव होने पर सबसे नया बदलाव सुरक्षित रखा जाता है।"
                                    } else {
                                        "Sensitive memories stay local-only; sync conflicts keep the newest timestamped edit safely."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportMemoriesLauncher.launch("omnix-memories-$todayIso.json") },
                            enabled = memories.isNotEmpty(),
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("memory_export_json_button")
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isHi) "मेमोरी एक्सपोर्ट (JSON)" else "Export Memories", color = palette.primaryAccent, maxLines = 1)
                        }
                        if (cloudSyncEnabled && isSignedIn) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("memory_sync_now_button")
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, tint = EmeraldOnline, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isHi) "अभी सिंक करें" else "Sync Now", color = EmeraldOnline, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Personalization Persona Instruction
            item {
                GlowCard {
                    Text(
                        text = if (isHi) "असिस्टेंट पर्सनलाइज़ेशन निर्देश" else "Personalization Profile Note",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = editablePersona,
                        onValueChange = { editablePersona = it },
                        label = {
                            Text(if (isHi) "जैसे: मेरा नाम सौरभ है, हिंदी और संक्षिप्त उत्तर पसंद हैं" else "e.g., Call me Alex, prefer concise technical steps")
                        },
                        colors = fieldColors,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(
                            onClick = { onSavePersonaNote(editablePersona) },
                            border = BorderStroke(1.dp, palette.primaryAccent)
                        ) {
                            Text(strings.save, color = palette.primaryAccent)
                        }
                    }
                }
            }

            // Search Saved Memories + Category Filters + Clear All
            item {
                OutlinedTextField(
                    value = memorySearchQuery,
                    onValueChange = { memorySearchQuery = it },
                    placeholder = {
                        Text(if (isHi) "मेमोरी खोजें (शीर्षक, विवरण या श्रेणी)..." else "Search saved memories...")
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = palette.primaryAccent) },
                    trailingIcon = {
                        if (memorySearchQuery.isNotEmpty()) {
                            IconButton(onClick = { memorySearchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = palette.textSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_search_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(strings.filterAll) }
                        )
                        MemoryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(if (isHi) cat.labelHi else cat.labelEn) }
                            )
                        }
                    }
                    if (memories.isNotEmpty()) {
                        IconButton(onClick = { confirmClearAll = true }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = strings.clearAllMemoriesButton, tint = CrimsonError)
                        }
                    }
                }
            }

            if (filteredMemories.isEmpty()) {
                item {
                    GlowCard {
                        Text(
                            text = if (memorySearchQuery.isNotBlank()) {
                                if (isHi) "खोज से कोई मेमोरी नहीं मिली।" else "No memories match your search."
                            } else {
                                if (isHi) "अभी कोई पर्सनल मेमोरी सेव नहीं है। 'मेमोरी जोड़ें' दबाएँ।" else "No saved memories yet. Tap Add Memory to personalize OMNIX."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            } else {
                items(filteredMemories, key = { it.id }) { mem ->
                    val cat = MemoryCategory.fromName(mem.category)
                    GlowCard(highlightGlow = mem.isPinned) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = palette.primaryAccent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (isHi) cat.labelHi else cat.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (mem.isSensitive) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = AmberWarning.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "LOCAL SENSITIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberWarning,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                } else if (mem.syncToCloud) {
                                    Icon(Icons.Filled.CloudDone, contentDescription = "Synced", tint = EmeraldOnline, modifier = Modifier.size(16.dp))
                                }
                            }
                            Row {
                                IconButton(onClick = { onTogglePin(mem) }) {
                                    Icon(
                                        imageVector = if (mem.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (mem.isPinned) palette.primaryAccent else palette.textSecondary
                                    )
                                }
                                IconButton(onClick = {
                                    editingMemory = mem
                                    showEditor = true
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = strings.editLabel, tint = palette.primaryAccent)
                                }
                                IconButton(onClick = { onDeleteMemory(mem) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete, tint = CrimsonError)
                                }
                            }
                        }
                        Text(mem.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
            }

            // Search Conversation History Section
            item {
                GlowCard {
                    Text(
                        text = if (isHi) "पिछली बातचीत खोजें" else "Search Previous Conversations",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = chatSearchQuery,
                            onValueChange = {
                                chatSearchQuery = it
                                onSearchChatHistory(it)
                            },
                            placeholder = { Text(strings.searchChatPlaceholder) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = palette.primaryAccent) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (chatSearchResults.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            chatSearchResults.take(8).forEach { msg ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surfaceCard,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (msg.role == "user") "YOU" else "OMNIX",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primaryAccent
                                        )
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            maxLines = 3
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showEditor) {
        var title by remember(editingMemory) { mutableStateOf(editingMemory?.title.orEmpty()) }
        var content by remember(editingMemory) { mutableStateOf(editingMemory?.content.orEmpty()) }
        var category by remember(editingMemory) {
            mutableStateOf(MemoryCategory.fromName(editingMemory?.category))
        }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            containerColor = palette.surfaceCard,
            titleContentColor = palette.textPrimary,
            title = { Text(if (editingMemory == null) strings.addMemoryButton else strings.editLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(if (isHi) cat.labelHi else cat.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(strings.titleLabel) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(strings.contentLabel) },
                        minLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val existing = editingMemory
                        if (existing != null) {
                            onUpdateMemory(
                                existing.copy(
                                    category = category.name,
                                    title = title.trim().ifBlank { content.trim().take(40) },
                                    content = content.trim()
                                )
                            )
                        } else {
                            onAddMemory(title, content, category, false)
                        }
                        showEditor = false
                    },
                    enabled = content.isNotBlank()
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text(strings.cancel) }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = palette.surfaceCard,
            title = { Text(strings.clearAllMemoriesButton, color = palette.textPrimary) },
            text = {
                Text(
                    if (isHi) "क्या आप सभी सहेजी गई पर्सनल मेमोरी मिटाना चाहते हैं?"
                    else "Remove all saved personal memories from OMNIX?",
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearAll = false
                        onClearAllMemories()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                ) {
                    Text(strings.delete, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text(strings.cancel) }
            }
        )
    }
}
