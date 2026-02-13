package com.example.mdp_android.ui.tactical

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.example.mdp_android.ui.theme.AccentYellow
import com.example.mdp_android.ui.theme.AccentBlue
import com.example.mdp_android.ui.theme.AccentRed
import com.example.mdp_android.ui.theme.AccentGreen

enum class Face {
    TOP, RIGHT, BOTTOM, LEFT
}

data class Obstacle(val face: Face, val label: String = "")

@Composable
fun Grid20x20(
    modifier: Modifier = Modifier,
    obstacles: Map<Pair<Int, Int>, Obstacle>,
    robot: Robot? = null, // <-- Add this parameter
    onCellTap: ((row: Int, col: Int) -> Unit)? = null,
    onMoveObstacle: ((from: Pair<Int, Int>, to: Pair<Int, Int>) -> Unit)? = null,
    onRemoveObstacle: ((cell: Pair<Int, Int>) -> Unit)? = null,
    onCellLongPress: ((row: Int, col: Int) -> Unit)? = null,
    gridColor: Color = AccentBlue.copy(alpha = 0.3F),
    highlightColor: Color = AccentRed.copy(alpha = 0.4F),
    robotColor: Color = Color.Blue.copy(alpha = 0.6F)
) {
    var draggingFrom by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var draggingTo by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    Canvas(
        modifier = modifier.pointerInput(obstacles) {
            detectTapGestures(
                onTap = { offset ->
                    val rows = 20
                    val cols = 20
                    val cellWidth = size.width / cols
                    val cellHeight = size.height / rows
                    val col = (offset.x / cellWidth).toInt().coerceIn(0, cols - 1)
                    val rawRow = (offset.y / cellHeight).toInt()
                    val row = (rows - 1 - rawRow).coerceIn(0, rows - 1)
                    onCellTap?.invoke(row, col)
                },
                onLongPress = { offset ->
                    val rows = 20
                    val cols = 20
                    val cellWidth = size.width / cols
                    val cellHeight = size.height / rows
                    val col = (offset.x / cellWidth).toInt().coerceIn(0, cols - 1)
                    val rawRow = (offset.y / cellHeight).toInt()
                    val row = (rows - 1 - rawRow).coerceIn(0, rows - 1)
                    onCellLongPress?.invoke(row, col)
                }
            )
        }.pointerInput(obstacles) {
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    val rows = 20
                    val cols = 20
                    val cellWidth = size.width / cols
                    val cellHeight = size.height / rows
                    val col = (offset.x / cellWidth).toInt().coerceIn(0, cols - 1)
                    val rawRow = (offset.y / cellHeight).toInt()
                    val row = (rows - 1 - rawRow).coerceIn(0, rows - 1)
                    val cell = row to col
                    if (obstacles.containsKey(cell)) {
                        draggingFrom = cell
                        draggingTo = cell
                    }
                },
                onDrag = { change, _ ->
                    draggingFrom?.let {
                        val rows = 20
                        val cols = 20
                        val cellWidth = size.width / cols
                        val cellHeight = size.height / rows
                        val col = (change.position.x / cellWidth).toInt().coerceIn(0, cols - 1)
                        val rawRow = (change.position.y / cellHeight).toInt()
                        val row = rows - 1 - rawRow
                        val cell = row to col
                        draggingTo = cell
                    }
                },
                onDragEnd = {
                    if (draggingFrom != null && draggingTo != null) {
                        val (toRow, toCol) = draggingTo!!
                        // Check if dropped outside grid bounds
                        if (toRow !in 0..19 || toCol !in 0..19) {
                            // Remove obstacle
                            onRemoveObstacle?.invoke(draggingFrom!!)
                        } else if (draggingFrom != draggingTo) {
                            // Move obstacle
                            onMoveObstacle?.invoke(draggingFrom!!, draggingTo!!)
                        }
                    }
                    draggingFrom = null
                    draggingTo = null
                },
                onDragCancel = {
                    draggingFrom = null
                    draggingTo = null
                }
            )
        }
    ) {
        val rows = 20
        val cols = 20
        val cellWidth = size.width / cols
        val cellHeight = size.height / rows

        // Draw highlighted cells with faces
        val numberedObstacles = obstacles.entries.withIndex()
            for ((index, entry) in numberedObstacles) {
                val cell = entry.key
                val obstacle = entry.value
                val face = obstacle.face
                val label = obstacle.label
                val text = if (label.isNotBlank()) label else (index + 1).toString()
                if (cell == draggingFrom) continue 

                val (row, col) = cell
                val left = col * cellWidth
                val top = (rows - 1 - row) * cellHeight
                val right = left + cellWidth
                val bottom = top + cellHeight

            // Determine if this obstacle has a recognised target ID
            val hasTargetId = label.isNotBlank()

            // Highlight cell
            drawRect(
                color = highlightColor,
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(cellWidth, cellHeight)
            )

            // Draw text in the center: show target ID if available, otherwise the index number
            drawIntoCanvas { canvas ->
                val textMeasurer = android.text.TextPaint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = if (hasTargetId) cellHeight * 0.6f else cellHeight * 0.5f
                    isFakeBoldText = true
                }
                val textWidth = textMeasurer.measureText(text)
                val x = left + (cellWidth - textWidth) / 2
                val y = top + cellHeight / 2 + textMeasurer.textSize / 3
                canvas.nativeCanvas.drawText(text, x, y, textMeasurer)
            }

            // Face line: green when target identified, yellow otherwise
            val faceColor = if (hasTargetId) AccentGreen else AccentYellow
            val stroke = if (hasTargetId) 8f else 6f

            when (face) {
                Face.TOP -> drawLine(
                    color = faceColor,
                    start = androidx.compose.ui.geometry.Offset(left, top),
                    end = androidx.compose.ui.geometry.Offset(right, top),
                    strokeWidth = stroke
                )

                Face.RIGHT -> drawLine(
                    color = faceColor,
                    start = androidx.compose.ui.geometry.Offset(right, top),
                    end = androidx.compose.ui.geometry.Offset(right, bottom),
                    strokeWidth = stroke
                )

                Face.BOTTOM -> drawLine(
                    color = faceColor,
                    start = androidx.compose.ui.geometry.Offset(left, bottom),
                    end = androidx.compose.ui.geometry.Offset(right, bottom),
                    strokeWidth = stroke
                )

                Face.LEFT -> drawLine(
                    color = faceColor,
                    start = androidx.compose.ui.geometry.Offset(left, top),
                    end = androidx.compose.ui.geometry.Offset(left, bottom),
                    strokeWidth = stroke
                )
            }
        }

        // Draw the dragged cell at its new location
        if (draggingFrom != null && draggingTo != null && obstacles.containsKey(draggingFrom)) {
            val obstacle = obstacles[draggingFrom]!!
            val face = obstacle.face
            val label = obstacle.label
            val (row, col) = draggingTo!!
            val left = col * cellWidth
            val top = (rows - 1 - row) * cellHeight
            val right = left + cellWidth
            val bottom = top + cellHeight

            drawRect(
                color = highlightColor,
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(cellWidth, cellHeight)
            )

            // Draw text (use the original index, but show label if available)
            val dragIndex = numberedObstacles.indexOfFirst { it.value.key == draggingFrom }
            val dragLabel = label
            val dragText = if (dragLabel.isNotBlank()) dragLabel else (dragIndex + 1).toString()
            val dragHasTarget = dragLabel.isNotBlank()
            drawIntoCanvas { canvas ->
                val textMeasurer = android.text.TextPaint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = if (dragHasTarget) cellHeight * 0.6f else cellHeight * 0.5f
                    isFakeBoldText = true
                }
                val textWidth = textMeasurer.measureText(dragText)
                val x = left + (cellWidth - textWidth) / 2
                val y = top + cellHeight / 2 + textMeasurer.textSize / 3
                canvas.nativeCanvas.drawText(dragText, x, y, textMeasurer)
            }

            val dragFaceColor = if (dragHasTarget) AccentGreen else AccentYellow
            val stroke = if (dragHasTarget) 8f else 6f
            when (face) {
                Face.TOP -> drawLine(
                    color = dragFaceColor,
                    start = androidx.compose.ui.geometry.Offset(left, top),
                    end = androidx.compose.ui.geometry.Offset(right, top),
                    strokeWidth = stroke
                )
                Face.RIGHT -> drawLine(
                    color = dragFaceColor,
                    start = androidx.compose.ui.geometry.Offset(right, top),
                    end = androidx.compose.ui.geometry.Offset(right, bottom),
                    strokeWidth = stroke
                )
                Face.BOTTOM -> drawLine(
                    color = dragFaceColor,
                    start = androidx.compose.ui.geometry.Offset(left, bottom),
                    end = androidx.compose.ui.geometry.Offset(right, bottom),
                    strokeWidth = stroke
                )
                Face.LEFT -> drawLine(
                    color = dragFaceColor,
                    start = androidx.compose.ui.geometry.Offset(left, top),
                    end = androidx.compose.ui.geometry.Offset(left, bottom),
                    strokeWidth = stroke
                )
            }
        }

        // Draw the robot (3x3 blue cells)
        robot?.let {
            val occupiedCells = it.getOccupiedCells()
            val robotColor = Color.Blue.copy(alpha = 0.6F)
            
            for (cell in occupiedCells) {
                val (row, col) = cell
                if (row in 0..19 && col in 0..19) { // Safety check
                    val left = col * cellWidth
                    val top = (rows - 1 - row) * cellHeight

                    drawRect(
                        color = robotColor,
                        topLeft = androidx.compose.ui.geometry.Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(cellWidth, cellHeight)
                    )
                }
            }

            // Draw direction indicator (yellow dot at the front)
            val frontCell = when (it.direction) {
                Direction.NORTH -> (it.x + 1) to (it.y + 2) // Top-middle cell
                Direction.SOUTH -> (it.x + 1) to it.y // Bottom-middle cell
                Direction.EAST -> (it.x + 2) to (it.y + 1) // Right-middle cell
                Direction.WEST -> it.x to (it.y + 1) // Left-middle cell
            }
            val (frontRow, frontCol) = frontCell
            if (frontRow in 0..19 && frontCol in 0..19) {
                val frontLeft = frontCol * cellWidth
                val frontTop = (rows - 1 - frontRow) * cellHeight

                drawCircle(
                    color = Color.Yellow,
                    radius = cellWidth * 0.25f,
                    center = androidx.compose.ui.geometry.Offset(
                        frontLeft + cellWidth / 2,
                        frontTop + cellHeight / 2
                    )
                )
            }
        }

        // Draw grid lines
        for (i in 1 until cols) {
            val x = i * cellWidth
            drawLine(
                color = gridColor,
                start = androidx.compose.ui.geometry.Offset(x, 0f),
                end = androidx.compose.ui.geometry.Offset(x, size.height),
                strokeWidth = 1f
            )
        }
        for (i in 1 until rows) {
            val y = i * cellHeight
            drawLine(
                color = gridColor,
                start = androidx.compose.ui.geometry.Offset(0f, y),
                end = androidx.compose.ui.geometry.Offset(size.width, y),
                strokeWidth = 1f
            )
        }
    }
}