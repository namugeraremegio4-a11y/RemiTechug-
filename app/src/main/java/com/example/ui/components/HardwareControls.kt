package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.HardwareSubtle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.MeterClipRed
import com.example.ui.theme.MeterEmerald
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tactile vertical-drag rotary knob with luminous arc, center detent, and double-tap reset.
 */
@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..2f,
    defaultValue: Float = 1f,
    accentColor: Color,
    isBipolar: Boolean = true,
    isKilled: Boolean = false,
    size: Dp = 44.dp,
    onValueChange: (Float) -> Unit,
    onKillClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val currentValue by rememberUpdatedState(value)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val defaultNorm = ((defaultValue - valueRange.start) / span).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .pointerInput(valueRange) {
                    detectTapGestures(
                        onDoubleTap = { onValueChange(defaultValue) }
                    )
                }
                .pointerInput(valueRange) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaNorm = -dragAmount.y / 140f
                        val curNorm = ((currentValue - valueRange.start) / span).coerceIn(0f, 1f)
                        val nextNorm = (curNorm + deltaNorm).coerceIn(0f, 1f)
                        val nextVal = valueRange.start + nextNorm * span
                        // Subtle center snap near default
                        val snapped = if (kotlin.math.abs(nextVal - defaultValue) < span * 0.025f) {
                            defaultValue
                        } else nextVal
                        onValueChange(snapped)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                val pad = stroke + 2.dp.toPx()
                val arcSize = Size(this.size.width - pad * 2, this.size.height - pad * 2)
                val startAngle = 135f
                val totalSweep = 270f

                // Track arc
                drawArc(
                    color = HardwareSubtle,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Active arc
                val activeColor = if (isKilled) MeterClipRed else accentColor
                if (isBipolar) {
                    val centerAngle = startAngle + defaultNorm * totalSweep
                    val valSweep = (normalized - defaultNorm) * totalSweep
                    drawArc(
                        color = activeColor,
                        startAngle = centerAngle,
                        sweepAngle = valSweep,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = activeColor,
                        startAngle = startAngle,
                        sweepAngle = normalized * totalSweep,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                // Knob cap
                val r = (this.size.minDimension - pad * 2) * 0.34f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                drawCircle(
                    color = ObsidianElevated,
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (isKilled) MeterClipRed else HardwareBezel,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Pointer notch
                val angleDeg = startAngle + normalized * totalSweep
                val rad = angleDeg * (PI / 180.0)
                val pStart = Offset(cx + cos(rad).toFloat() * (r * 0.35f), cy + sin(rad).toFloat() * (r * 0.35f))
                val pEnd = Offset(cx + cos(rad).toFloat() * (r * 0.92f), cy + sin(rad).toFloat() * (r * 0.92f))
                drawLine(
                    color = if (isKilled) MeterClipRed else InkPrimary,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        if (onKillClick != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isKilled) MeterClipRed.copy(alpha = 0.25f) else Color.Transparent)
                    .clickable(onClick = onKillClick)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isKilled) "KILL" else label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (isKilled) MeterClipRed else InkSecondary
                )
            }
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = InkSecondary
            )
        }
    }
}

/**
 * Recessed vertical hardware fader (Channel Volume, Tempo, or Stem).
 */
@Composable
fun VerticalHardwareFader(
    value: Float,
    accentColor: Color,
    inverted: Boolean = false,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var heightPx by remember { mutableFloatStateOf(1f) }
    val normalized = value.coerceIn(0f, 1f)
    val thumbPosFraction = if (inverted) normalized else (1f - normalized)

    Box(
        modifier = modifier
            .width(34.dp)
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(inverted) {
                detectTapGestures { offset ->
                    val frac = (offset.y / heightPx).coerceIn(0f, 1f)
                    onValueChange(if (inverted) frac else 1f - frac)
                }
            }
            .pointerInput(inverted) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.y / heightPx).coerceIn(0f, 1f)
                    onValueChange(if (inverted) frac else 1f - frac)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val railW = 4.dp.toPx()
            val railX = (size.width - railW) / 2f
            // Tick marks
            for (i in 0..8) {
                val ty = size.height * (0.08f + i * 0.105f)
                val tickW = if (i == 4) 18.dp.toPx() else 10.dp.toPx()
                drawLine(
                    color = if (i == 4) accentColor.copy(alpha = 0.6f) else HardwareSubtle,
                    start = Offset((size.width - tickW) / 2f, ty),
                    end = Offset((size.width + tickW) / 2f, ty),
                    strokeWidth = 1.dp.toPx()
                )
            }
            // Slot groove
            drawRoundRect(
                color = ObsidianVoid,
                topLeft = Offset(railX, 6.dp.toPx()),
                size = Size(railW, size.height - 12.dp.toPx()),
                cornerRadius = CornerRadius(railW / 2f)
            )
            // Active fill
            val thumbY = 10.dp.toPx() + thumbPosFraction * (size.height - 20.dp.toPx())
            if (!inverted) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.75f),
                    topLeft = Offset(railX, thumbY),
                    size = Size(railW, (size.height - 6.dp.toPx() - thumbY).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(railW / 2f)
                )
            }
            // Fader cap
            val capW = 28.dp.toPx()
            val capH = 14.dp.toPx()
            drawRoundRect(
                color = ObsidianElevated,
                topLeft = Offset((size.width - capW) / 2f, thumbY - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            drawRoundRect(
                color = HardwareBezel,
                topLeft = Offset((size.width - capW) / 2f, thumbY - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
            // Center indicator line on cap
            drawLine(
                color = accentColor,
                start = Offset((size.width - capW) / 2f + 3.dp.toPx(), thumbY),
                end = Offset((size.width + capW) / 2f - 3.dp.toPx(), thumbY),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

/**
 * Wide hardware DJ Crossfader with left/right deck glow and double-tap center reset.
 */
@Composable
fun HorizontalCrossfader(
    value: Float,
    leftColor: Color,
    rightColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val pos = value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(44.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onValueChange(0.5f) },
                    onTap = { offset ->
                        onValueChange((offset.x / widthPx).coerceIn(0f, 1f))
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val v = (change.position.x / widthPx).coerceIn(0f, 1f)
                    val snapped = if (kotlin.math.abs(v - 0.5f) < 0.025f) 0.5f else v
                    onValueChange(snapped)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = 14.dp.toPx()
            val trackW = (size.width - padX * 2).coerceAtLeast(1f)
            val cy = size.height / 2f

            // Scale ticks
            for (i in 0..10) {
                val tx = padX + (i / 10f) * trackW
                val tickH = if (i == 5) 26.dp.toPx() else 14.dp.toPx()
                drawLine(
                    color = if (i == 5) InkPrimary.copy(alpha = 0.6f) else HardwareSubtle,
                    start = Offset(tx, cy - tickH / 2f),
                    end = Offset(tx, cy + tickH / 2f),
                    strokeWidth = if (i == 5) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }

            // Recessed slot
            val slotH = 5.dp.toPx()
            drawRoundRect(
                color = ObsidianVoid,
                topLeft = Offset(padX, cy - slotH / 2f),
                size = Size(trackW, slotH),
                cornerRadius = CornerRadius(slotH / 2f)
            )

            // Left / Right side accents
            val thumbX = padX + pos * trackW
            drawRoundRect(
                color = leftColor.copy(alpha = (1f - pos) * 0.75f + 0.15f),
                topLeft = Offset(padX, cy - slotH / 2f),
                size = Size((thumbX - padX).coerceAtLeast(0f), slotH),
                cornerRadius = CornerRadius(slotH / 2f)
            )
            drawRoundRect(
                color = rightColor.copy(alpha = pos * 0.75f + 0.15f),
                topLeft = Offset(thumbX, cy - slotH / 2f),
                size = Size((padX + trackW - thumbX).coerceAtLeast(0f), slotH),
                cornerRadius = CornerRadius(slotH / 2f)
            )

            // Crossfader metallic cap
            val capW = 20.dp.toPx()
            val capH = 34.dp.toPx()
            drawRoundRect(
                color = ObsidianElevated,
                topLeft = Offset(thumbX - capW / 2f, cy - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = HardwareBezel,
                topLeft = Offset(thumbX - capW / 2f, cy - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawLine(
                color = InkPrimary,
                start = Offset(thumbX, cy - capH / 2f + 4.dp.toPx()),
                end = Offset(thumbX, cy + capH / 2f - 4.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

/**
 * Segmented club LED VU Meter (Vertical or Horizontal).
 */
@Composable
fun SegmentedVuMeter(
    level: Float,
    segments: Int = 10,
    isHorizontal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clamped = level.coerceIn(0f, 1f)
    val litCount = (clamped * segments).toInt()
    if (isHorizontal) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
        ) {
            for (i in 0 until segments) {
                val color = when {
                    i >= segments - 2 -> MeterClipRed
                    i >= segments - 4 -> MeterAmber
                    else -> MeterEmerald
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(if (i < litCount) color else ObsidianVoid)
                )
            }
        }
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
        ) {
            for (i in (segments - 1) downTo 0) {
                val color = when {
                    i >= segments - 2 -> MeterClipRed
                    i >= segments - 4 -> MeterAmber
                    else -> MeterEmerald
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(if (i < litCount) color else ObsidianVoid)
                )
            }
        }
    }
}

@Composable
fun HardwarePillButton(
    text: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accentColor.copy(alpha = 0.2f) else ObsidianPanel)
            .border(1.dp, if (active) accentColor else HardwareBezel, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (active) accentColor else InkMuted
        )
    }
}

/**
 * Dedicated Automatic Looping Module with quick-access buttons for
 * 1/4, 1/2, 1, 2, 4, and 8 beats, plus active loop indicator and toggle.
 */
@Composable
fun AutoLoopBar(
    loopActive: Boolean,
    loopBeats: Double,
    accentColor: Color,
    onToggleAutoLoop: (Double) -> Unit,
    modifier: Modifier = Modifier,
    deckIndex: Int? = null
) {
    val loopSizes = listOf(
        0.25 to "1/4",
        0.5 to "1/2",
        1.0 to "1",
        2.0 to "2",
        4.0 to "4",
        8.0 to "8"
    )

    val tagPrefix = if (deckIndex != null) "deck_${deckIndex}_" else ""

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianVoid)
            .border(
                width = 1.dp,
                color = if (loopActive) LoopGold.copy(alpha = 0.55f) else HardwareBezel,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Loop status badge / master toggle
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (loopActive) LoopGold.copy(alpha = 0.28f) else ObsidianElevated)
                .clickable {
                    onToggleAutoLoop(if (loopActive) loopBeats else 4.0)
                }
                .padding(horizontal = 5.dp, vertical = 3.dp)
                .testTag("${tagPrefix}loop_status_btn"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (loopActive) "LOOP" else "AUTO",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                color = if (loopActive) LoopGold else InkMuted
            )
        }

        loopSizes.forEach { (beats, label) ->
            val isCurrent = loopActive && kotlin.math.abs(loopBeats - beats) < 0.01
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isCurrent) LoopGold.copy(alpha = 0.35f) else ObsidianElevated)
                    .border(
                        width = if (isCurrent) 1.dp else 0.5.dp,
                        color = if (isCurrent) LoopGold else HardwareSubtle,
                        shape = RoundedCornerShape(4.dp)
                    )
                    .clickable { onToggleAutoLoop(beats) }
                    .testTag("${tagPrefix}loop_btn_$label"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isCurrent) LoopGold else InkSecondary
                )
            }
        }
    }
}

