package com.chifahi.mespas

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// ---------- Couleurs ----------
object C {
    val Bg1 = Color(0xFF070B1A)
    val Bg2 = Color(0xFF12183A)
    val Card = Color(0xFF181F45)
    val Card2 = Color(0xFF1F2858)
    val Text = Color(0xFFF2F4FF)
    val Sub = Color(0xFF9AA3CC)
    val Mint = Color(0xFF00E5A0)
    val Cyan = Color(0xFF00B8FF)
    val Violet = Color(0xFF8B5CFF)
    val Pink = Color(0xFFFF4D8D)
    val Orange = Color(0xFFFF9F1C)
    val Yellow = Color(0xFFFFD23F)
    val Night = Color(0xFF6C63FF)
}

val BgBrush = Brush.verticalGradient(listOf(C.Bg1, C.Bg2, C.Bg1))
val RingBrushColors = listOf(C.Mint, C.Cyan, C.Violet, C.Pink, C.Mint)

fun fmt(n: Number): String = String.format(Locale.FRENCH, "%,d", n.toLong())

// ---------- Carte ----------
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(C.Card2, C.Card)))
            .padding(18.dp)
    ) { content() }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, color = C.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp, start = 4.dp)
    )
}

// ---------- Grand cercle ----------
@Composable
fun StepRing(steps: Int, goal: Int, size: Dp = 260.dp) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val target = if (goal > 0) steps.toFloat() / goal else 0f
    val progress by animateFloatAsState(
        if (started) target else 0f, tween(1400, easing = FastOutSlowInEasing), label = "ring"
    )
    val shown by animateIntAsState(
        if (started) steps else 0, tween(1400, easing = FastOutSlowInEasing), label = "num"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2 + 10.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            // fond du cercle
            drawArc(
                color = Color.White.copy(alpha = 0.07f), startAngle = 0f, sweepAngle = 360f,
                useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke)
            )
            val sweep = 360f * progress.coerceAtMost(1f)
            rotate(-90f) {
                // halo lumineux
                drawArc(
                    brush = Brush.sweepGradient(RingBrushColors.map { it.copy(alpha = 0.25f) }),
                    startAngle = 0f, sweepAngle = sweep, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke * 1.9f, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(RingBrushColors),
                    startAngle = 0f, sweepAngle = sweep, useCenter = false,
                    topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
                )
                // 2e tour si l'objectif est dépassé
                if (progress > 1f) {
                    drawArc(
                        color = C.Yellow, startAngle = 0f, sweepAngle = 360f * (progress - 1f).coerceAtMost(1f),
                        useCenter = false, topLeft = Offset(inset + stroke * 1.2f, inset + stroke * 1.2f),
                        size = Size(arcSize.width - stroke * 2.4f, arcSize.height - stroke * 2.4f),
                        style = Stroke(stroke * 0.35f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("👣", fontSize = 30.sp)
            Text(fmt(shown), color = C.Text, fontSize = 50.sp, fontWeight = FontWeight.ExtraBold)
            Text("pas aujourd'hui", color = C.Sub, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            val pct = if (goal > 0) steps * 100 / goal else 0
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(C.Mint, C.Cyan)))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text(
                    if (steps >= goal) "Objectif atteint 🎉" else "$pct % de ${fmt(goal)}",
                    color = C.Bg1, fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ---------- Petite carte de chiffre ----------
@Composable
fun StatTile(emoji: String, value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Column {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 20.sp) }
            Spacer(Modifier.height(10.dp))
            Text(value, color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = C.Sub, fontSize = 13.sp)
        }
    }
}

// ---------- Graphique en barres ----------
@Composable
fun Bars(
    values: IntArray,
    labels: List<String>,
    highlight: Int = -1,
    goal: Int = 0,
    nightMode: Boolean = false,
    height: Dp = 150.dp
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val grow by animateFloatAsState(if (started) 1f else 0f, tween(1100), label = "bars")
    Column {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            if (values.isEmpty()) return@Canvas
            val max = maxOf(values.maxOrNull() ?: 0, goal, 1).toFloat()
            val slot = size.width / values.size
            val w = slot * 0.62f
            for (i in values.indices) {
                val h = size.height * (values[i] / max) * grow
                val left = i * slot + (slot - w) / 2
                // fond de la barre
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.05f), topLeft = Offset(left, 0f),
                    size = Size(w, size.height), cornerRadius = CornerRadius(w / 2)
                )
                val night = nightMode && (i < 6 || i >= 22)
                val colors = when {
                    i == highlight -> listOf(C.Yellow, C.Orange)
                    night -> listOf(C.Violet, C.Night)
                    else -> listOf(C.Mint, C.Cyan)
                }
                if (h > 0f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(colors, startY = size.height - h, endY = size.height),
                        topLeft = Offset(left, size.height - h), size = Size(w, h),
                        cornerRadius = CornerRadius(w / 2)
                    )
                }
            }
            if (goal > 0) {
                val y = size.height * (1 - goal / max)
                drawLine(
                    color = C.Pink.copy(alpha = 0.8f), start = Offset(0f, y), end = Offset(size.width, y),
                    strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it, color = C.Sub, fontSize = 11.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f), maxLines = 1
                )
            }
        }
    }
}

// ---------- Barre de progression horizontale ----------
@Composable
fun ProgressLine(fraction: Float, colors: List<Color>, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp)
                .clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(colors))
        )
    }
}

@Composable
fun GradientButton(text: String, colors: List<Color> = listOf(C.Mint, C.Cyan), onClick: () -> Unit) {
    androidx.compose.material3.Button(
        onClick = onClick,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp).padding(vertical = 3.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(54.dp).background(Brush.horizontalGradient(colors)),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = C.Bg1, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun RowGap(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun Dot(color: Color) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
}

@Composable
fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color); Spacer(Modifier.width(6.dp))
        Text(text, color = C.Sub, fontSize = 12.sp)
    }
}
