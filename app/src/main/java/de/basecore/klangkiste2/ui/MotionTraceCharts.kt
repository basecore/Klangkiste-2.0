package de.basecore.klangkiste2.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import de.basecore.klangkiste2.core.MOTION_TRACE_NS
import de.basecore.klangkiste2.core.MotionDebugView
import de.basecore.klangkiste2.core.MotionTracePoint
import kotlin.math.abs

@Composable
internal fun MotionTraceCharts(view: MotionDebugView) {
    Text("Sensorverlauf · letzte 8 Sekunden", style = MaterialTheme.typography.titleSmall)
    TraceChart("Seitlich kippen: − links / + rechts", "°", view.sample.enterDeg, view.trace) { it.roll }
    TraceChart("Vor/zurück kippen: − hinten / + vorn", "°", view.sample.enterDeg, view.trace) { it.pitch }
    TraceChart("Seitlich klopfen: − rechte / + linke Kante", "m/s²", view.sample.knockThreshold, view.trace) { it.knockX }
    TraceChart("An den Enden klopfen: − Unterkante / + Oberkante", "m/s²", view.sample.knockThreshold, view.trace) { it.knockY }
}

@Composable
private fun TraceChart(
    title: String,
    unit: String,
    threshold: Float,
    points: List<MotionTracePoint>,
    value: (MotionTracePoint) -> Float
) {
    if (threshold <= 0f || points.isEmpty()) return
    val curve = MaterialTheme.colorScheme.primary
    val axis = MaterialTheme.colorScheme.onSurfaceVariant
    val limit = MaterialTheme.colorScheme.tertiary
    val scale = maxOf(threshold * 1.35f, (points.maxOfOrNull { abs(value(it)) } ?: 0f) * 1.08f)
    val endNs = points.last().timeNs
    val thresholdText = "%.1f".format(threshold)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall)
        Text("Gestrichelt: ±$thresholdText $unit", style = MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            fun y(v: Float) = size.height * (0.5f - 0.5f * v / scale)
            drawLine(axis.copy(alpha = 0.55f), Offset(0f, y(0f)), Offset(size.width, y(0f)))
            val dashed = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            for (bound in listOf(threshold, -threshold)) {
                drawLine(limit, Offset(0f, y(bound)), Offset(size.width, y(bound)),
                    strokeWidth = 1.dp.toPx(), pathEffect = dashed)
            }
            val path = Path()
            points.forEachIndexed { index, point ->
                val x = size.width * (1f - (endNs - point.timeNs).toFloat() / MOTION_TRACE_NS.toFloat())
                if (index == 0) path.moveTo(x, y(value(point))) else path.lineTo(x, y(value(point)))
            }
            drawPath(path, curve, style = Stroke(width = 1.5.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("−8 s", style = MaterialTheme.typography.labelSmall)
            Text("jetzt", style = MaterialTheme.typography.labelSmall)
        }
    }
}
