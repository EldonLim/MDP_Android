package com.example.mdp_android.ui.tactical

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun TriggerObstacleDialog(
    onDismiss: () -> Unit,
    onPlace: (x: Int, y: Int, face: Face) -> Unit
) {
    var x by remember { mutableStateOf("") }
    var y by remember { mutableStateOf("") }
    var face by remember { mutableStateOf(Face.TOP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Place Obstacle") },
        text = {
            Column {
                OutlinedTextField(
                    value = x,
                    onValueChange = { x = it.filter { c -> c.isDigit() } },
                    label = { Text("X Coordinate (0-19)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = y,
                    onValueChange = { y = it.filter { c -> c.isDigit() } },
                    label = { Text("Y Coordinate (0-19)") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Text("Face:")
                Row {
                    Face.values().forEach {
                        val selected = it == face
                        FilterChip(
                            selected = selected,
                            onClick = { face = it },
                            label = { Text(it.name) },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val xi = x.toIntOrNull() ?: 0
                    val yi = y.toIntOrNull() ?: 0
                    onPlace(xi, yi, face)
                    onDismiss()
                }
            ) { Text("Place Obstacle") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}