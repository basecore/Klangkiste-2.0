package de.basecore.klangkiste2.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import de.basecore.klangkiste2.core.batteryFillStep
import kotlinx.coroutines.delay

@Composable
internal fun BatteryStatusBadge(percent: Int?, interactive: Boolean) {
    val level = percent?.takeIf { it in 0..100 }
    val description = level?.let { "Akku: $it %" } ?: "Akku unbekannt"
    val background = Color(0xFF2C3E50)
    val tint = when {
        level == null -> Color(0xFFDFE4EA)
        level <= 20 -> Color(0xFFFF4757)
        level <= 40 -> Color(0xFFFFAD5A)
        else -> Color(0xFF55D993)
    }
    var taps by remember { mutableIntStateOf(0) }
    var showDetails by remember { mutableStateOf(false) }
    LaunchedEffect(taps, interactive) {
        if (interactive && taps > 0) delay(3_000)
        showDetails = false
    }
    Box(
        Modifier.size(34.dp)
            .background(background.copy(alpha = .92f), CircleShape)
            .then(if (interactive) Modifier.clickable(
                onClickLabel = "Akkustand einblenden", role = Role.Button
            ) {
                showDetails = true
                taps++
            } else Modifier)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (level == null) {
            Text("?", color = tint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        } else {
            Canvas(Modifier.size(18.dp)) {
                val u = size.width / 18f
                drawRoundRect(tint, Offset(u, 4f * u), Size(14f * u, 10f * u),
                    CornerRadius(1.5f * u), style = Stroke(1.5f * u))
                drawRoundRect(tint, Offset(15f * u, 7f * u), Size(2f * u, 4f * u), CornerRadius(.7f * u))
                if (level > 0) {
                    drawRoundRect(tint, Offset(3f * u, 6f * u), Size(10f * u * batteryFillStep(level) / 7f, 6f * u),
                        CornerRadius(.6f * u))
                }
            }
        }
        if (interactive && showDetails) {
            val offset = with(LocalDensity.current) { 38.dp.roundToPx() }
            Popup(alignment = Alignment.TopStart, offset = IntOffset(0, offset),
                properties = PopupProperties(focusable = false, dismissOnClickOutside = false)) {
                Text(description,
                    Modifier.background(background, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}
