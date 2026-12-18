package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.ByteArrayOutputStream

data class DoodleStroke(
    val points: List<Offset>,
    val colorArgb: Int,
    val strokeWidthPx: Float
)

private val DoodlePalette = listOf(
    Color(0xFF38BDF8),
    Color(0xFF1D4ED8),
    Color(0xFFFFFFFF),
    Color(0xFF060D1E),
    Color(0xFF10B981),
    Color(0xFFF43F5E),
    Color(0xFFF59E0B)
)

fun renderDoodleToBase64(
    strokes: List<DoodleStroke>,
    canvasWidth: Float,
    canvasHeight: Float,
    darkBoard: Boolean,
    outputSize: Int = 480
): String {
    val safeW = canvasWidth.coerceAtLeast(1f)
    val safeH = canvasHeight.coerceAtLeast(1f)
    val scaleX = outputSize / safeW
    val scaleY = outputSize / safeH
    val avgScale = (scaleX + scaleY) / 2f

    val bitmap = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(if (darkBoard) 0xFF08142E.toInt() else 0xFFFFFFFF.toInt())

    strokes.forEach { stroke ->
        if (stroke.points.isEmpty()) return@forEach
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (stroke.strokeWidthPx * avgScale).coerceAtLeast(3f)
        }
        if (stroke.points.size == 1) {
            val pt = stroke.points.first()
            paint.style = Paint.Style.FILL
            canvas.drawCircle(pt.x * scaleX, pt.y * scaleY, paint.strokeWidth / 2f, paint)
        } else {
            val path = AndroidPath()
            val first = stroke.points.first()
            path.moveTo(first.x * scaleX, first.y * scaleY)
            for (i in 1 until stroke.points.size) {
                val pt = stroke.points[i]
                path.lineTo(pt.x * scaleX, pt.y * scaleY)
            }
            canvas.drawPath(path, paint)
        }
    }

    var quality = 88
    val stream = ByteArrayOutputStream()
    do {
        stream.reset()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        quality -= 12
    } while (stream.size() > 92_000 && quality >= 35)
    return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
}

@Composable
fun DoodleCanvasDialog(
    confirmLabel: String = "إرسال اللوحة",
    onDismiss: () -> Unit,
    onExportImageBase64: (String) -> Unit
) {
    val strokes = remember { mutableStateListOf<DoodleStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableStateOf(DoodlePalette.first()) }
    var strokeWidth by remember { mutableFloatStateOf(12f) }
    var darkBoard by remember { mutableStateOf(true) }
    var boardSize by remember { mutableStateOf(IntSize(480, 480)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("doodle_canvas_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Brush,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "لوحة الرسم الفوري",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "ارسم فكرتك وأرسلها كصورة فورية",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق اللوحة")
                    }
                }

                val boardBg = if (darkBoard) Color(0xFF08142E) else Color(0xFFFFFFFF)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(boardBg)
                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                        .onSizeChanged { boardSize = it }
                        .pointerInput(selectedColor, strokeWidth) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    activePoints = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activePoints = activePoints + change.position
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        strokes.add(
                                            DoodleStroke(
                                                points = activePoints,
                                                colorArgb = selectedColor.toArgb(),
                                                strokeWidthPx = strokeWidth
                                            )
                                        )
                                        activePoints = emptyList()
                                    }
                                },
                                onDragCancel = {
                                    activePoints = emptyList()
                                }
                            )
                        }
                        .testTag("doodle_drawing_board")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        strokes.forEach { st ->
                            drawStrokePath(st.points, Color(st.colorArgb), st.strokeWidthPx)
                        }
                        if (activePoints.isNotEmpty()) {
                            drawStrokePath(activePoints, selectedColor, strokeWidth)
                        }
                    }
                    if (strokes.isEmpty() && activePoints.isEmpty()) {
                        Text(
                            text = "اسحب بإصبعك هنا للرسم…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (darkBoard) Color(0xFF93C5FD).copy(alpha = 0.7f) else Color(0xFF64748B),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                // Color & Board Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DoodlePalette.forEach { swatch ->
                        val isSelected = selectedColor == swatch
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFF94A3B8),
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = swatch }
                        )
                    }
                }

                // Brush Size & Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("رفيع" to 6f, "متوسط" to 12f, "عريض" to 22f).forEach { (label, widthVal) ->
                        FilterChip(
                            selected = strokeWidth == widthVal,
                            onClick = { strokeWidth = widthVal },
                            label = { Text(label) }
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            darkBoard = !darkBoard
                            if (!darkBoard && selectedColor == Color(0xFFFFFFFF)) {
                                selectedColor = Color(0xFF060D1E)
                            } else if (darkBoard && selectedColor == Color(0xFF060D1E)) {
                                selectedColor = Color(0xFF38BDF8)
                            }
                        },
                        modifier = Modifier.testTag("doodle_toggle_board_theme")
                    ) {
                        Icon(
                            imageVector = if (darkBoard) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "تبديل لون اللوحة"
                        )
                    }
                    IconButton(
                        onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.testTag("doodle_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "تراجع")
                    }
                    IconButton(
                        onClick = { strokes.clear() },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier.testTag("doodle_clear_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "مسح اللوحة")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("إلغاء")
                    }
                    Button(
                        onClick = {
                            val encoded = renderDoodleToBase64(
                                strokes = strokes.toList(),
                                canvasWidth = boardSize.width.toFloat(),
                                canvasHeight = boardSize.height.toFloat(),
                                darkBoard = darkBoard
                            )
                            onExportImageBase64(encoded)
                        },
                        enabled = strokes.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("doodle_export_button")
                    ) {
                        Text(confirmLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokePath(
    points: List<Offset>,
    color: Color,
    strokeWidth: Float
) {
    if (points.size == 1) {
        drawCircle(color = color, radius = strokeWidth / 2f, center = points.first())
    } else {
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
