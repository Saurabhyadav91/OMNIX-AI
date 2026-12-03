package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.CurrencyRatesSnapshot
import com.example.core.MathEvaluator
import com.example.core.OmnixStrings
import com.example.core.PhoneControlHelper
import com.example.core.PhoneDiagnosticsAndApps
import com.example.core.UnitAndCurrencyConverter
import com.example.core.UnitCategory
import com.example.data.repository.AiStudioTool
import com.example.ui.AiStudioUiState
import com.example.ui.WeatherUiState
import com.example.ui.components.GlowCard
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalOmnixPalette
import java.util.Locale

private enum class HubSection { LIFE_TOOLS, AI_STUDIO }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifeToolsAndAiStudioScreen(
    strings: OmnixStrings,
    language: AppLanguage,
    isOnline: Boolean,
    weatherState: WeatherUiState,
    currencyRates: CurrencyRatesSnapshot,
    aiStudioState: AiStudioUiState,
    onFetchWeather: (String) -> Unit,
    onRefreshCurrency: () -> Unit,
    onRunAiStudioTool: (
        tool: AiStudioTool,
        inputText: String,
        targetLang: String,
        bitmap: Bitmap?,
        bytes: ByteArray?,
        mimeType: String?
    ) -> Unit,
    onSaveResultAsNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmnixPalette.current
    val context = LocalContext.current
    val isHi = language == AppLanguage.HINDI
    var activeSection by remember { mutableStateOf(HubSection.LIFE_TOOLS) }

    // Calculator state
    var calcExpression by remember { mutableStateOf("sqrt(144) + 18% * 200") }
    val calcResult = remember(calcExpression) {
        MathEvaluator.evaluate(calcExpression).getOrNull()?.let { MathEvaluator.formatResult(it) }
    }

    // Unit converter state
    var unitCategory by remember { mutableStateOf(UnitCategory.LENGTH) }
    val units = remember(unitCategory) { UnitAndCurrencyConverter.unitsFor(unitCategory) }
    var fromUnitId by remember(unitCategory) { mutableStateOf(units.first().id) }
    var toUnitId by remember(unitCategory) { mutableStateOf(units.getOrNull(1)?.id ?: units.first().id) }
    var unitInput by remember { mutableStateOf("10") }
    val convertedUnitText = remember(unitCategory, unitInput, fromUnitId, toUnitId) {
        val v = unitInput.toDoubleOrNull()
        if (v == null) "—"
        else MathEvaluator.formatResult(UnitAndCurrencyConverter.convertUnit(unitCategory, v, fromUnitId, toUnitId))
    }

    // Currency state
    var currencyAmount by remember { mutableStateOf("100") }
    var fromCurrency by remember { mutableStateOf("USD") }
    var toCurrency by remember { mutableStateOf("INR") }
    val convertedCurrencyText = remember(currencyAmount, fromCurrency, toCurrency, currencyRates) {
        val amt = currencyAmount.toDoubleOrNull()
        if (amt == null) "—"
        else String.format(
            Locale.US,
            "%.2f %s",
            UnitAndCurrencyConverter.convertCurrency(amt, fromCurrency, toCurrency, currencyRates.ratesFromUsd),
            toCurrency
        )
    }

    // Weather state
    var weatherCity by remember { mutableStateOf("New Delhi") }

    // AI Studio state
    var selectedTool by remember { mutableStateOf(AiStudioTool.SUMMARIZE) }
    var aiInputText by remember { mutableStateOf("") }
    var targetLangLabel by remember { mutableStateOf("Hindi") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var attachedMime by remember { mutableStateOf<String?>(null) }
    var attachmentLabel by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    attachedBitmap = BitmapFactory.decodeStream(stream)
                    attachedBytes = null
                    attachedMime = null
                    attachmentLabel = "Image"
                }
            } catch (_: Exception) {
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            attachedBitmap = bmp
            attachedBytes = null
            attachedMime = null
            attachmentLabel = "Camera Photo"
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.size <= 4 * 1024 * 1024) {
                    if (mime.startsWith("text/")) {
                        aiInputText = bytes.decodeToString().take(8000)
                        attachedBytes = null
                        attachedMime = null
                    } else {
                        attachedBytes = bytes
                        attachedMime = mime
                    }
                    attachedBitmap = null
                    attachmentLabel = uri.lastPathSegment ?: "Document"
                }
            } catch (_: Exception) {
            }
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(strings.hubTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text(strings.hubSubtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeSection == HubSection.LIFE_TOOLS,
                        onClick = { activeSection = HubSection.LIFE_TOOLS },
                        label = { Text(strings.lifeToolsTab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                            selectedLabelColor = palette.primaryAccent
                        ),
                        modifier = Modifier.testTag("hub_tab_life")
                    )
                    FilterChip(
                        selected = activeSection == HubSection.AI_STUDIO,
                        onClick = { activeSection = HubSection.AI_STUDIO },
                        label = { Text(strings.aiStudioTab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.secondaryAccent.copy(alpha = 0.25f),
                            selectedLabelColor = palette.primaryAccent
                        ),
                        modifier = Modifier.testTag("hub_tab_ai_studio")
                    )
                }
            }

            if (activeSection == HubSection.LIFE_TOOLS) {
                // 1. Scientific Calculator (Offline)
                item {
                    GlowCard(modifier = Modifier.testTag("hub_calculator_card")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Calculate, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.calculatorTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = calcExpression,
                            onValueChange = { calcExpression = it },
                            label = { Text(if (isHi) "गणित लिखें (उदा. sqrt(144) + 25*4)" else "Expression (e.g. sqrt(144) + sin(0.5))") },
                            colors = fieldColors,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("hub_calc_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (calcResult != null) "= $calcResult" else (if (isHi) "अमान्य समीकरण" else "Invalid expression"),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // 2. Unit Converter (Offline)
                item {
                    GlowCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.unitConverterTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UnitCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = unitCategory == cat,
                                    onClick = { unitCategory = cat },
                                    label = { Text(if (isHi) cat.labelHi else cat.labelEn) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = unitInput,
                            onValueChange = { unitInput = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text(if (isHi) "मान" else "Value") },
                            colors = fieldColors,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            units.forEach { u ->
                                FilterChip(
                                    selected = fromUnitId == u.id,
                                    onClick = { fromUnitId = u.id },
                                    label = { Text("From: ${u.id}") }
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            units.forEach { u ->
                                FilterChip(
                                    selected = toUnitId == u.id,
                                    onClick = { toUnitId = u.id },
                                    label = { Text("To: ${u.id}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${unitInput.ifBlank { "0" }} $fromUnitId = $convertedUnitText $toUnitId",
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldOnline
                        )
                    }
                }

                // 3. Currency Converter
                item {
                    GlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CurrencyExchange, contentDescription = null, tint = palette.primaryAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.currencyConverterTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                            }
                            IconButton(onClick = onRefreshCurrency) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh rates", tint = palette.primaryAccent)
                            }
                        }
                        Text(
                            text = if (currencyRates.isLiveNetwork) "Live • ${currencyRates.lastUpdatedLabel}" else currencyRates.lastUpdatedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = currencyAmount,
                            onValueChange = { currencyAmount = it },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            label = { Text(if (isHi) "राशि" else "Amount") },
                            colors = fieldColors,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UnitAndCurrencyConverter.supportedCurrencies.forEach { code ->
                                FilterChip(
                                    selected = fromCurrency == code,
                                    onClick = { fromCurrency = code },
                                    label = { Text("From $code") }
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UnitAndCurrencyConverter.supportedCurrencies.forEach { code ->
                                FilterChip(
                                    selected = toCurrency == code,
                                    onClick = { toCurrency = code },
                                    label = { Text("To $code") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${currencyAmount.ifBlank { "0" }} $fromCurrency = $convertedCurrencyText",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primaryAccent
                        )
                    }
                }

                // 4. Live Weather + Calendar & Alarm Shortcuts
                item {
                    GlowCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.weatherTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = weatherCity,
                                onValueChange = { weatherCity = it },
                                label = { Text(if (isHi) "शहर" else "City") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onFetchWeather(weatherCity) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text(if (isHi) "देखें" else "Check", color = Color.White)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        when (weatherState) {
                            WeatherUiState.Idle -> Unit
                            WeatherUiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp), color = palette.primaryAccent)
                            is WeatherUiState.Success -> {
                                val w = weatherState.snapshot
                                Text(
                                    text = "${w.cityName}, ${w.country} — ${w.temperatureC}°C • ${w.conditionLabel(isHi)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldOnline
                                )
                                Text(
                                    text = "Humidity ${w.humidityPercent}% • Wind ${w.windKmh} km/h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            is WeatherUiState.Error -> {
                                Text(weatherState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { PhoneDiagnosticsAndApps.openCalendarAddEvent(context) },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isHi) "कैलेंडर" else "Calendar", color = palette.textPrimary)
                            }
                            OutlinedButton(
                                onClick = { PhoneControlHelper.openSetAlarm(context) },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Alarm, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.alarmControlLabel, color = palette.textPrimary)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            } else {
                // AI STUDIO TAB (Multimodal Photo / Document / Summarizer / Translator / Study / Business / Research)
                item {
                    GlowCard(highlightGlow = true, modifier = Modifier.testTag("hub_ai_studio_card")) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AiStudioTool.entries.forEach { tool ->
                                FilterChip(
                                    selected = selectedTool == tool,
                                    onClick = { selectedTool = tool },
                                    label = { Text(if (isHi) tool.labelHi else tool.labelEn) }
                                )
                            }
                        }

                        if (selectedTool == AiStudioTool.TRANSLATE) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = targetLangLabel,
                                onValueChange = { targetLangLabel = it },
                                label = { Text(if (isHi) "लक्ष्य भाषा (उदा. Hindi, English, Spanish)" else "Target Language") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                border = BorderStroke(1.dp, palette.primaryAccent),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.attachImageLabel, color = palette.primaryAccent)
                            }
                            OutlinedButton(
                                onClick = { cameraPreviewLauncher.launch(null) },
                                border = BorderStroke(1.dp, palette.primaryAccent),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.cameraCaptureLabel, color = palette.primaryAccent)
                            }
                            OutlinedButton(
                                onClick = { documentPicker.launch(arrayOf("application/pdf", "text/*")) },
                                border = BorderStroke(1.dp, palette.primaryAccent),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Doc/PDF", color = palette.primaryAccent)
                            }
                        }

                        if (attachmentLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.primaryAccent.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(attachmentLabel, style = MaterialTheme.typography.labelMedium, color = palette.primaryAccent)
                                    IconButton(onClick = {
                                        attachedBitmap = null
                                        attachedBytes = null
                                        attachedMime = null
                                        attachmentLabel = ""
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = palette.primaryAccent)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = aiInputText,
                            onValueChange = { aiInputText = it },
                            label = {
                                Text(
                                    if (isHi) "टेक्स्ट, विषय या दस्तावेज़ के बारे में प्रश्न लिखें..."
                                    else "Paste text, topic, or question for attached photo/PDF..."
                                )
                            },
                            minLines = 4,
                            maxLines = 8,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("hub_ai_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onRunAiStudioTool(
                                    selectedTool,
                                    aiInputText,
                                    targetLangLabel,
                                    attachedBitmap,
                                    attachedBytes,
                                    attachedMime
                                )
                            },
                            enabled = isOnline && aiStudioState !is AiStudioUiState.Running &&
                                (aiInputText.isNotBlank() || attachedBitmap != null || attachedBytes != null),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hub_ai_run_button")
                        ) {
                            if (aiStudioState is AiStudioUiState.Running) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isHi) "OMNIX से चलाएँ" else "Run AI Tool", color = Color.White)
                            }
                        }
                    }
                }

                item {
                    when (aiStudioState) {
                        is AiStudioUiState.ResultReady -> {
                            GlowCard {
                                Text(aiStudioState.output, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onSaveResultAsNote(aiStudioState.output) },
                                    border = BorderStroke(1.dp, palette.primaryAccent)
                                ) {
                                    Text(strings.saveAsNote, color = palette.primaryAccent)
                                }
                            }
                        }
                        is AiStudioUiState.Error -> {
                            GlowCard {
                                Text(aiStudioState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        else -> Unit
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
