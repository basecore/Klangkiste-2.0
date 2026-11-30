package de.basecore.klangkiste2.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val swatches = listOf(
    "Weiß" to "#FFFFFF", "Sand" to "#F5DBAE", "Gelb" to "#FFD75E",
    "Orange" to "#FFA257", "Koralle" to "#F4787C", "Rosa" to "#F5A9D0",
    "Lavendel" to "#BAA0F2", "Himmelblau" to "#74B9FF", "Blau" to "#395DAA",
    "Mint" to "#8DE0BD", "Grün" to "#3B8958", "Dunkelblau" to "#2C3E50"
)

private val backgroundHexPattern = Regex("#?(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})")

internal fun normalizeBackgroundHex(input: String): String? {
    val text = input.trim()
    if (!backgroundHexPattern.matches(text)) return null
    return "#" + text.removePrefix("#").uppercase()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackgroundColorPalette(savedColor: String, onColorSelected: (String) -> Unit) {
    val savedArgb = remember(savedColor) { runCatching { AndroidColor.parseColor(savedColor) }.getOrNull() }
    val fallback = Color(0xFF2C3E50)
    val preview = savedArgb?.let { Color(it) } ?: fallback
    val shape = RoundedCornerShape(12.dp)
    var showHex by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val outline = MaterialTheme.colorScheme.outline
    val selectedOutline = MaterialTheme.colorScheme.onSurface

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (savedArgb == null) "Vorschau: Dunkelblau (gespeicherte Farbe ungültig)"
            else "Vorschau: $savedColor",
            style = MaterialTheme.typography.bodyMedium
        )
        Box(Modifier.fillMaxWidth().height(48.dp).clip(shape).background(preview).border(1.dp, outline, shape))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { (name, hex) ->
                val argb = AndroidColor.parseColor(hex)
                val color = Color(argb)
                val selected = argb == savedArgb
                Box(
                    modifier = Modifier.size(48.dp).clip(shape).background(color)
                        .border(if (selected) 3.dp else 1.dp, if (selected) selectedOutline else outline, shape)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onColorSelected(hex) })
                        .semantics { contentDescription = "$name, $hex" },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Icon(Icons.Default.Check, contentDescription = null,
                        tint = if (color.luminance() > 0.18f) Color.Black else Color.White)
                }
            }
        }
        TextButton(onClick = {
            draft = savedColor
            invalid = false
            showHex = true
        }) { Text("Hexwert eingeben") }
    }
    if (showHex) {
        AlertDialog(
            onDismissRequest = { showHex = false },
            title = { Text("Hintergrundfarbe") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it; invalid = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Hexwert") },
                    supportingText = {
                        Text(if (invalid) "Ungültig: Verwende 6 oder 8 Zeichen (0–9, A–F), z. B. #1A7F6E."
                            else "#RRGGBB oder #AARRGGBB (Deckkraft zuerst).")
                    },
                    isError = invalid,
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val hex = normalizeBackgroundHex(draft)
                    if (hex == null) invalid = true
                    else {
                        onColorSelected(hex)
                        showHex = false
                    }
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { showHex = false }) { Text("Abbrechen") } }
        )
    }
}
