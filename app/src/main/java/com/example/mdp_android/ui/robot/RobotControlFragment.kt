package com.example.mdp_android.ui.robot

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SegmentedButtonDefaults.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mdp_android.ui.theme.AccentBlue

@Composable
fun RobotControlFragment(
    modifier: Modifier = Modifier,
    onMoveForward: () -> Unit,
    onMoveBackward: () -> Unit,
    onTurnLeft: () -> Unit,
    onTurnRight: () -> Unit
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Top row: Forward button centered
        IconButton(
            onClick = onMoveForward,
            modifier = Modifier.size(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = "Move Forward",
                tint = AccentBlue,
                modifier = Modifier.size(40.dp)
            )
        }

        // Middle row: Turn left, Turn right
        Row(
            horizontalArrangement = Arrangement.spacedBy(55.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onTurnLeft,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowLeft,
                    contentDescription = "Turn Left",
                    tint = AccentBlue,
                    modifier = Modifier.size(40.dp)
                )
            }
            IconButton(
                onClick = onTurnRight,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = "Turn Right",
                    tint = AccentBlue,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        // Bottom row: Backward
        IconButton(
            onClick = onMoveBackward,
            modifier = Modifier.size(56.dp)
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Move Backward",
                tint = AccentBlue,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}