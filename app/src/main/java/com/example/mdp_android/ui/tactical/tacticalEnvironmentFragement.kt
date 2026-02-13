package com.example.mdp_android.ui.tactical

import android.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mdp_android.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun TacticalEnvironmentFragment(
    modifier: Modifier = Modifier,
    robot: Robot,
    onRobotUpdate: (Robot) -> Unit,
    onStartMission: () -> Unit = {},
    onStopMission: () -> Unit = {},
    onObstacleUpdate: (id: Int, x: Int, y: Int, face: Face) -> Unit = { _, _, _, _ -> },
    onObstacleRemove: (id: Int, x: Int, y: Int) -> Unit = { _, _, _ -> },
    targetUpdates: Map<Int, String> = emptyMap()
) {
    var showDialog by remember { mutableStateOf(false) }
    var gridObstacles by remember { mutableStateOf<LinkedHashMap<Pair<Int, Int>, Obstacle>>(LinkedHashMap()) }
    var editingCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editingText by remember { mutableStateOf("") }

    // Apply target ID updates from RPi: when targetUpdates changes, update matching obstacle labels
    LaunchedEffect(targetUpdates) {
        for ((obstacleId, targetId) in targetUpdates) {
            val keys = gridObstacles.keys.toList()
            val idx = obstacleId - 1 // obstacleId is 1-based
            if (idx in keys.indices) {
                val cell = keys[idx]
                gridObstacles = LinkedHashMap(gridObstacles).apply {
                    val obs = get(cell)
                    if (obs != null) put(cell, obs.copy(label = targetId))
                }
            }
        }
    }

    // Timer state
    var timerRunning by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    // Timer tick – increments every second while running
    LaunchedEffect(timerRunning) {
        if (timerRunning) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val minutes = elapsedSeconds / 60
    val seconds = elapsedSeconds % 60
    val timerText = String.format("%02d:%02d", minutes, seconds)

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxHeight()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MDP GROUP 6", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))

            // Timer display
            Text(
                text = timerText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = if (timerRunning) AccentYellow else TextSecondary
            )
            Spacer(Modifier.width(8.dp))

            // Start / Stop button
            if (!timerRunning) {
                Button(
                    onClick = {
                        elapsedSeconds = 0
                        timerRunning = true
                        onStartMission()
                    },
                    shape = RoundedCornerShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Start",
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("START", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Button(
                    onClick = {
                        timerRunning = false
                        onStopMission()
                    },
                    shape = RoundedCornerShape(5.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("STOP", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = { showDialog = true },
                shape = RoundedCornerShape(5.dp),
                border = BorderStroke(1.dp, color = AccentYellow),
                colors = ButtonDefaults.buttonColors(containerColor = AccentYellow.copy(alpha = 0.1f))
            ) {
                Row(horizontalArrangement = Arrangement.SpaceAround) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Trigger Obstacle",
                        modifier = Modifier.height(14.dp),
                        tint = AccentYellow
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("TRIGGER OBSTACLE", color = AccentYellow, style = MaterialTheme.typography.labelSmall)
                }

            }
            Spacer(modifier= Modifier.width(5.dp))
        }
        Spacer(Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .aspectRatio(1.5f)
                .fillMaxWidth()
                .border(width = 1.dp, color = AccentBlue)
                .background(Color.Black)
        ) {
            Grid20x20(
                modifier = Modifier.fillMaxSize(),
                obstacles = gridObstacles,
                robot = robot,
                onCellTap = { row, col ->
                    val key = row to col
                    val currentFace = gridObstacles[key]?.face
                    val nextFace = when (currentFace) {
                        null -> Face.TOP
                        Face.TOP -> Face.RIGHT
                        Face.RIGHT -> Face.BOTTOM
                        Face.BOTTOM -> Face.LEFT
                        Face.LEFT -> null
                    }
                    if (nextFace == null) {
                        // Removing obstacle — get ID before removal
                        val id = gridObstacles.keys.indexOf(key) + 1
                        gridObstacles = LinkedHashMap(gridObstacles).apply { remove(key) }
                        if (id > 0) onObstacleRemove(id, col, row)
                    } else {
                        gridObstacles = LinkedHashMap(gridObstacles).apply {
                            put(key, Obstacle(nextFace, this[key]?.label.orEmpty()))
                        }
                        val id = gridObstacles.keys.indexOf(key) + 1
                        onObstacleUpdate(id, col, row, nextFace)
                    }
                },
                onMoveObstacle = { from, to ->
                    if (from != to && !gridObstacles.containsKey(to)) {
                        gridObstacles = LinkedHashMap(gridObstacles).apply {
                            val obstacle = remove(from)
                            if (obstacle != null) put(to, obstacle)
                        }
                        val moved = gridObstacles[to]
                        if (moved != null) {
                            val id = gridObstacles.keys.indexOf(to) + 1
                            onObstacleUpdate(id, to.second, to.first, moved.face)
                        }
                    }
                },
                onRemoveObstacle = { cell ->
                    val id = gridObstacles.keys.indexOf(cell) + 1
                    gridObstacles = LinkedHashMap(gridObstacles).apply {
                        remove(cell)
                    }
                    if (id > 0) onObstacleRemove(id, cell.second, cell.first)
                },
                onCellLongPress = { row, col ->
                    val cell = row to col
                    editingCell = cell
                    editingText = gridObstacles[cell]?.label ?: ""
                }
            )
            // You can overlay obstacles/robot here later
        }

        if (showDialog) {
            TriggerObstacleDialog(
                onDismiss = { showDialog = false },
                onPlace = { x, y, face ->
                    gridObstacles = LinkedHashMap(gridObstacles).apply {
                        put(y to x, Obstacle(face))
                    }
                    val id = gridObstacles.keys.indexOf(y to x) + 1
                    onObstacleUpdate(id, x, y, face)
                    showDialog = false
                }
            )
        }
    }
}

fun updateObstacleLabel(
    obstacles: LinkedHashMap<Pair<Int, Int>, Obstacle>,
    cell: Pair<Int, Int>,
    newLabel: String
): LinkedHashMap<Pair<Int, Int>, Obstacle> {
    return LinkedHashMap(obstacles).apply {
        val obstacle = get(cell)
        if (obstacle != null) {
            put(cell, obstacle.copy(label = newLabel))
        }
    }
}