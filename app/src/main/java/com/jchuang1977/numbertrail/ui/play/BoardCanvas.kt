package com.jchuang1977.numbertrail.ui.play

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import com.jchuang1977.numbertrail.domain.model.Cell
import com.jchuang1977.numbertrail.domain.model.Direction
import com.jchuang1977.numbertrail.domain.model.GamePhase
import com.jchuang1977.numbertrail.domain.model.TrailState
import com.jchuang1977.numbertrail.ui.theme.BoardPalette
import com.jchuang1977.numbertrail.ui.theme.LocalBoardPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun BoardCanvas(
    trailState: TrailState,
    isMaskingBlind: Boolean,
    showStrandedWarning: Boolean,
    shakeTrigger: Int,
    reduceMotion: Boolean,
    onGrab: (Cell) -> Unit,
    onDragTo: (Cell) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    val spec = trailState.spec
    val currentOnGrab by rememberUpdatedState(onGrab)
    val currentOnDragTo by rememberUpdatedState(onDragTo)
    val currentPhase by rememberUpdatedState(trailState.phase)

    // Subtle horizontal shake when hitting a wall / invalid move
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0 && !reduceMotion) {
            val sequence = listOf(-10f, 10f, -6f, 6f, 0f)
            for (target in sequence) {
                shakeOffset.animateTo(target, tween(durationMillis = 36))
            }
        }
    }

    // Completion shimmer wave along the finished trail
    val winWave = remember { Animatable(0f) }
    LaunchedEffect(trailState.phase) {
        if (trailState.phase == GamePhase.WON) {
            if (reduceMotion) {
                winWave.snapTo(1f)
            } else {
                winWave.snapTo(0f)
                winWave.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
            }
        } else {
            winWave.snapTo(0f)
        }
    }

    // Gentle breathing pulse for trail head & portals
    val pulse = if (reduceMotion) {
        0.5f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "board_pulse")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_value"
        )
        anim
    }

    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    val visitedSet = remember(trailState.path) { trailState.path.toSet() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .pointerInput(spec.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (currentPhase != GamePhase.PLAYING) return@awaitEachGesture

                    val boardSizePx = min(size.width, size.height).toFloat()
                    val pad = boardSizePx * 0.035f
                    val inner = boardSizePx - pad * 2f
                    val cellPx = inner / spec.size

                    fun offsetToCell(pos: Offset): Cell? {
                        val x = pos.x - pad
                        val y = pos.y - pad
                        if (x < 0f || y < 0f || x >= inner || y >= inner) return null
                        val col = floor(x / cellPx).toInt()
                        val row = floor(y / cellPx).toInt()
                        if (row !in 0 until spec.size || col !in 0 until spec.size) return null
                        return Cell(row, col)
                    }

                    var lastCell = offsetToCell(down.position)
                    if (lastCell != null) {
                        down.consume()
                        currentOnGrab(lastCell)
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val cell = offsetToCell(change.position)
                        if (cell != null && cell != lastCell) {
                            lastCell = cell
                            currentOnDragTo(cell)
                        }
                    }
                }
            }
    ) {
        val boardSize = min(size.width, size.height)
        val pad = boardSize * 0.035f
        val inner = boardSize - pad * 2f
        val cellPx = inner / spec.size
        val trayRadius = boardSize * 0.055f

        fun cellCenter(cell: Cell): Offset = Offset(
            x = pad + (cell.col + 0.5f) * cellPx,
            y = pad + (cell.row + 0.5f) * cellPx
        )

        // 1. Recessed Board Tray
        drawRoundRect(
            color = palette.trayBackground,
            topLeft = Offset.Zero,
            size = Size(boardSize, boardSize),
            cornerRadius = CornerRadius(trayRadius, trayRadius)
        )
        drawRoundRect(
            color = palette.trayBorder,
            topLeft = Offset(1.5f, 1.5f),
            size = Size(boardSize - 3f, boardSize - 3f),
            cornerRadius = CornerRadius(trayRadius, trayRadius),
            style = Stroke(width = 3f)
        )

        // 2. Individual Tactile Cell Wells
        val cellGap = (cellPx * 0.055f).coerceIn(2f, 5f)
        val cellCorner = cellPx * 0.18f
        for (r in 0 until spec.size) {
            for (c in 0 until spec.size) {
                val cell = Cell(r, c)
                val left = pad + c * cellPx + cellGap
                val top = pad + r * cellPx + cellGap
                val w = cellPx - cellGap * 2f
                val isHint = cell in trailState.hintHighlightCells
                val isStranded = showStrandedWarning && cell in trailState.strandedWarningCells

                drawRoundRect(
                    color = if (isStranded) {
                        lerp(palette.cellFill, palette.rejectFlash, 0.14f + 0.08f * pulse)
                    } else {
                        palette.cellFill
                    },
                    topLeft = Offset(left, top),
                    size = Size(w, w),
                    cornerRadius = CornerRadius(cellCorner, cellCorner)
                )
                drawRoundRect(
                    color = when {
                        isHint -> palette.hintGlow
                        isStranded -> palette.rejectFlash.copy(alpha = 0.65f)
                        else -> palette.cellGridStroke
                    },
                    topLeft = Offset(left, top),
                    size = Size(w, w),
                    cornerRadius = CornerRadius(cellCorner, cellCorner),
                    style = Stroke(width = if (isHint || isStranded) 3.5f else 1.5f)
                )
            }
        }

        // 3. One-Way Arrows (under trail ribbon so trail flows cleanly over, badge stays legible)
        for ((cell, dir) in spec.arrows) {
            val center = cellCenter(cell)
            drawOneWayArrow(
                center = center,
                cellPx = cellPx,
                direction = dir,
                visited = cell in visitedSet,
                palette = palette
            )
        }

        // 4. Portals (under trail endpoints + faint tether between pairs)
        for (portal in spec.portals) {
            val pColor = if (portal.id == 0) palette.portalAColor else palette.portalBColor
            val c1 = cellCenter(portal.first)
            val c2 = cellCenter(portal.second)
            // Subtle pair connection guide
            drawLine(
                color = pColor.copy(alpha = 0.18f + 0.1f * pulse),
                start = c1,
                end = c2,
                strokeWidth = cellPx * 0.06f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cellPx * 0.14f, cellPx * 0.14f))
            )
            drawPortalNode(c1, cellPx, portal.label, pColor, pulse, textPaint)
            drawPortalNode(c2, cellPx, portal.label, pColor, pulse, textPaint)
        }

        // 5. Continuous Gradient Trail Ribbon
        val path = trailState.path
        if (path.isNotEmpty()) {
            val ribbonWidth = cellPx * 0.44f
            val totalPossible = (spec.totalCells - 1).coerceAtLeast(1)

            if (path.size == 1) {
                val c = cellCenter(path[0])
                drawCircle(color = palette.trailStart, radius = ribbonWidth * 0.52f, center = c)
            } else {
                for (i in 0 until path.size - 1) {
                    val from = path[i]
                    val to = path[i + 1]
                    val pFrom = cellCenter(from)
                    val pTo = cellCenter(to)
                    val t = i.toFloat() / totalPossible.toFloat()
                    var segColor = lerp(palette.trailStart, palette.trailEnd, t)

                    // Victory wave highlight
                    if (trailState.phase == GamePhase.WON) {
                        val wavePos = winWave.value * path.size
                        val dist = kotlin.math.abs(i - wavePos)
                        if (dist < 3.5f) {
                            val boost = (1f - dist / 3.5f) * 0.55f
                            segColor = lerp(segColor, Color.White, boost)
                        }
                    }

                    if (from.isOrthogonalTo(to)) {
                        drawLine(
                            color = segColor,
                            start = pFrom,
                            end = pTo,
                            strokeWidth = ribbonWidth,
                            cap = StrokeCap.Round
                        )
                    } else {
                        // Portal warp energy arc!
                        val portal = spec.portalAt(from)
                        val arcColor = if (portal?.id == 1) palette.portalBColor else palette.portalAColor
                        drawLine(
                            color = arcColor.copy(alpha = 0.85f),
                            start = pFrom,
                            end = pTo,
                            strokeWidth = cellPx * 0.12f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(cellPx * 0.22f, cellPx * 0.14f)
                            )
                        )
                    }
                }
            }

            // Re-draw one-way arrow chevrons crisply above the ribbon so direction stays crystal clear
            for ((cell, dir) in spec.arrows) {
                if (cell in visitedSet) {
                    drawArrowChevron(
                        center = cellCenter(cell),
                        radius = cellPx * 0.17f,
                        direction = dir,
                        color = Color.White.copy(alpha = 0.92f),
                        strokeWidth = cellPx * 0.065f
                    )
                }
            }

            // Breathing head glow while playing
            if (trailState.phase == GamePhase.PLAYING) {
                val headCenter = cellCenter(path.last())
                val haloRadius = cellPx * (0.28f + 0.08f * pulse)
                drawCircle(
                    color = palette.trailHeadGlow,
                    radius = haloRadius,
                    center = headCenter
                )
            }
        }

        // 6. Crisp Walls on Shared Grid Seams
        val wallStroke = (cellPx * 0.115f).coerceIn(6f, 13f)
        val wallInset = cellPx * 0.10f
        for (wall in spec.walls) {
            val a = wall.a
            val b = wall.b
            val start: Offset
            val end: Offset
            if (a.row == b.row) {
                // Vertical wall between (row, col) and (row, col+1)
                val x = pad + (min(a.col, b.col) + 1) * cellPx
                val yTop = pad + a.row * cellPx + wallInset
                val yBot = pad + (a.row + 1) * cellPx - wallInset
                start = Offset(x, yTop)
                end = Offset(x, yBot)
            } else {
                // Horizontal wall between (row, col) and (row+1, col)
                val y = pad + (min(a.row, b.row) + 1) * cellPx
                val xLeft = pad + a.col * cellPx + wallInset
                val xRight = pad + (a.col + 1) * cellPx - wallInset
                start = Offset(xLeft, y)
                end = Offset(xRight, y)
            }
            // Subtle contact shadow
            drawLine(
                color = Color.Black.copy(alpha = 0.16f),
                start = start + Offset(0f, 2.5f),
                end = end + Offset(0f, 2.5f),
                strokeWidth = wallStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = palette.wallColor,
                start = start,
                end = end,
                strokeWidth = wallStroke,
                cap = StrokeCap.Round
            )
        }

        // 7. Numbered Checkpoint Nodes (with Blind Mode frost masking)
        val nodeRadius = cellPx * 0.32f
        val fontSizePx = cellPx * 0.34f
        textPaint.textSize = fontSizePx

        for ((cell, number) in spec.checkpoints) {
            val center = cellCenter(cell)
            val isVisited = cell in visitedSet
            val isHiddenByBlind = isMaskingBlind && number != 1 && !isVisited

            val bgColor: Color
            val borderColor: Color
            val fgColor: Color
            val label: String

            when {
                isHiddenByBlind -> {
                    bgColor = palette.blindFrostBg
                    borderColor = palette.nodeUnvisitedBorder.copy(alpha = 0.5f)
                    fgColor = palette.blindFrostText
                    label = "?"
                }
                isVisited -> {
                    bgColor = palette.nodeVisitedBg
                    borderColor = Color.White.copy(alpha = 0.85f)
                    fgColor = palette.nodeVisitedText
                    label = number.toString()
                }
                else -> {
                    bgColor = palette.nodeUnvisitedBg
                    borderColor = palette.nodeUnvisitedBorder
                    fgColor = palette.nodeUnvisitedText
                    label = number.toString()
                }
            }

            // Soft elevation shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.15f),
                radius = nodeRadius,
                center = center + Offset(0f, 2.5f)
            )
            drawCircle(
                color = bgColor,
                radius = nodeRadius,
                center = center
            )
            drawCircle(
                color = borderColor,
                radius = nodeRadius,
                center = center,
                style = Stroke(width = (cellPx * 0.055f).coerceIn(2.5f, 5f))
            )

            // Draw crisp centered number
            textPaint.color = fgColor.toArgb()
            val textOffsetY = -(textPaint.descent() + textPaint.ascent()) / 2f
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(label, center.x, center.y + textOffsetY, textPaint)
            }
        }

        // 8. Rejection Visual Flash on Blocked Target Cell
        val rejectedCell = trailState.lastRejectedCell
        if (rejectedCell != null && trailState.lastRejection != com.jchuang1977.numbertrail.domain.model.MoveRejectionReason.NONE) {
            val c = cellCenter(rejectedCell)
            drawCircle(
                color = palette.rejectFlash.copy(alpha = 0.32f),
                radius = cellPx * 0.36f,
                center = c,
                style = Stroke(width = cellPx * 0.07f)
            )
        }
    }
}

private fun DrawScope.drawOneWayArrow(
    center: Offset,
    cellPx: Float,
    direction: Direction,
    visited: Boolean,
    palette: BoardPalette
) {
    val badgeRadius = cellPx * 0.27f
    if (!visited) {
        drawCircle(
            color = palette.arrowBg,
            radius = badgeRadius,
            center = center
        )
        drawCircle(
            color = palette.arrowStroke.copy(alpha = 0.65f),
            radius = badgeRadius,
            center = center,
            style = Stroke(width = cellPx * 0.045f)
        )
        drawArrowChevron(
            center = center,
            radius = cellPx * 0.15f,
            direction = direction,
            color = palette.arrowStroke,
            strokeWidth = cellPx * 0.06f
        )
    }
}

private fun DrawScope.drawArrowChevron(
    center: Offset,
    radius: Float,
    direction: Direction,
    color: Color,
    strokeWidth: Float
) {
    val angleRad = when (direction) {
        Direction.RIGHT -> 0.0
        Direction.DOWN -> PI / 2.0
        Direction.LEFT -> PI
        Direction.UP -> -PI / 2.0
    }
    fun rot(x: Float, y: Float): Offset {
        val c = cos(angleRad).toFloat()
        val s = sin(angleRad).toFloat()
        return Offset(center.x + x * c - y * s, center.y + x * s + y * c)
    }

    // Stem + Chevron head
    val tail = rot(-radius * 0.75f, 0f)
    val tip = rot(radius * 0.85f, 0f)
    val wingTop = rot(radius * 0.1f, -radius * 0.65f)
    val wingBot = rot(radius * 0.1f, radius * 0.65f)

    drawLine(color = color, start = tail, end = tip, strokeWidth = strokeWidth, cap = StrokeCap.Round)
    val chevron = Path().apply {
        moveTo(wingTop.x, wingTop.y)
        lineTo(tip.x, tip.y)
        lineTo(wingBot.x, wingBot.y)
    }
    drawPath(
        path = chevron,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawPortalNode(
    center: Offset,
    cellPx: Float,
    label: String,
    color: Color,
    pulse: Float,
    textPaint: Paint
) {
    val outer = cellPx * (0.31f + 0.03f * pulse)
    val inner = cellPx * 0.21f
    drawCircle(color = color.copy(alpha = 0.16f), radius = outer, center = center)
    drawCircle(
        color = color,
        radius = outer,
        center = center,
        style = Stroke(width = cellPx * 0.055f)
    )
    drawCircle(
        color = color.copy(alpha = 0.85f),
        radius = inner,
        center = center
    )
    textPaint.textSize = cellPx * 0.24f
    textPaint.color = Color.White.toArgb()
    val dy = -(textPaint.descent() + textPaint.ascent()) / 2f
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawText(label, center.x, center.y + dy, textPaint)
    }
}
