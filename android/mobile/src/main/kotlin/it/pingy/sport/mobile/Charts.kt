package it.pingy.sport.mobile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Grafico a linea essenziale: valori in ordine di tempo, i null sono saltati. */
@Composable
fun LineChart(values: List<Float?>, color: Color, modifier: Modifier = Modifier, zeroLine: Boolean = false, unit: String = "") {
    val pts = values.withIndex().filter { it.value != null }.map { it.index to it.value!! }
    if (pts.size < 2) { Text("Servono almeno due sessioni", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); return }
    val min = minOf(pts.minOf { it.second }, if (zeroLine) 0f else Float.MAX_VALUE)
    val max = maxOf(pts.maxOf { it.second }, if (zeroLine) 0f else -Float.MAX_VALUE)
    val span = (max - min).takeIf { it > 0f } ?: 1f
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Text("${max.toInt()}$unit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(vertical = 4.dp)) {
            val n = (values.size - 1).coerceAtLeast(1)
            fun x(i: Int) = size.width * i / n
            fun y(v: Float) = size.height - (v - min) / span * size.height
            if (zeroLine && min < 0f && max > 0f) drawLine(grid, Offset(0f, y(0f)), Offset(size.width, y(0f)), strokeWidth = 2f)
            val path = Path()
            pts.forEachIndexed { k, (i, v) -> if (k == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
            drawPath(path, color, style = Stroke(width = 5f))
            pts.forEach { (i, v) -> drawCircle(color, 7f, Offset(x(i), y(v))) }
        }
        Text("${min.toInt()}$unit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Barra orizzontale con etichetta e valore, per percentuali e confronti. */
@Composable
fun BarRow(label: String, value: Float, max: Float, text: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(110.dp), fontSize = 13.sp)
        Box(Modifier.weight(1f).height(14.dp)) {
            val track = MaterialTheme.colorScheme.surfaceVariant
            Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                drawRoundRect(track, size = size, cornerRadius = CornerRadius(14f, 14f))
                val w = if (max > 0f) (value / max).coerceIn(0f, 1f) * size.width else 0f
                drawRoundRect(color, size = Size(w, size.height), cornerRadius = CornerRadius(14f, 14f))
            }
        }
        Text(text, Modifier.width(72.dp).padding(start = 8.dp), fontSize = 13.sp)
    }
}

/** Andamento del punteggio: sopra la linea sei avanti, sotto sei indietro. */
@Composable
fun MomentumChart(diff: List<Int>, me: Color, opp: Color) {
    if (diff.size < 2) return
    val maxAbs = diff.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(vertical = 4.dp)) {
        val mid = size.height / 2
        val n = (diff.size - 1).coerceAtLeast(1)
        drawLine(Color.Gray.copy(alpha = 0.4f), Offset(0f, mid), Offset(size.width, mid), strokeWidth = 2f)
        for (i in 1 until diff.size) {
            val x0 = size.width * (i - 1) / n; val x1 = size.width * i / n
            val y0 = mid - diff[i - 1].toFloat() / maxAbs * mid; val y1 = mid - diff[i].toFloat() / maxAbs * mid
            drawLine(if (diff[i] >= diff[i - 1]) me else opp, Offset(x0, y0), Offset(x1, y1), strokeWidth = 5f)
        }
    }
}
