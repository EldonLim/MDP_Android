package com.example.mdp_android.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.mdp_android.controllers.BluetoothController.ConnectionState
import com.example.mdp_android.ui.theme.AccentBlue
import com.example.mdp_android.ui.theme.AccentRed
import com.example.mdp_android.ui.theme.AccentYellow
import com.example.mdp_android.ui.theme.TextPrimary


@Composable
fun DisconnectFragment(
    modifier: Modifier = Modifier,
    connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    connectedDeviceName: String? = null,
    onConnectClick: () -> Unit = {},
    onDisconnectClick: () -> Unit = {}
) {
    val isConnected = connectionState == ConnectionState.CONNECTED
    val isConnecting = connectionState == ConnectionState.CONNECTING
    val isReconnecting = connectionState == ConnectionState.RECONNECTING

    Button(
        modifier = modifier,
        onClick = {
            if (isConnected || isReconnecting) onDisconnectClick() else onConnectClick()
        },
        shape = RoundedCornerShape(5.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                isConnected -> AccentRed
                isReconnecting -> AccentYellow
                else -> AccentBlue
            }
        ),
        enabled = !isConnecting
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isConnected) Icons.Outlined.BluetoothDisabled else Icons.Outlined.Bluetooth,
                contentDescription = if (isConnected) "Disconnect" else "Connect",
                modifier = Modifier.height(16.dp),
                tint = Color.White
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = when {
                    isConnecting -> "CONNECTING..."
                    isReconnecting -> "RECONNECTING... (TAP TO STOP)"
                    isConnected -> "DISCONNECT ${connectedDeviceName ?: ""}"
                    else -> "CONNECT"
                },
                color = TextPrimary,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}