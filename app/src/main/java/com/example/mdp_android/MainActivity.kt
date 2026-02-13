package com.example.mdp_android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mdp_android.controllers.BluetoothController.ConnectionState
import com.example.mdp_android.controllers.ProtocolMessage
import com.example.mdp_android.controllers.buildMoveForward
import com.example.mdp_android.controllers.buildMoveBackward
import com.example.mdp_android.controllers.buildTurnLeft
import com.example.mdp_android.controllers.buildTurnRight
import com.example.mdp_android.controllers.directionFromProtocol
import com.example.mdp_android.controllers.directionToProtocol
import com.example.mdp_android.controllers.buildRobotPose
import com.example.mdp_android.ui.bluetooth.BluetoothDeviceDialog
import com.example.mdp_android.ui.home.DisconnectFragment
import com.example.mdp_android.ui.messages.MessageHistoryFragment
import com.example.mdp_android.ui.robot.RobotControlFragment
import com.example.mdp_android.ui.tactical.Direction
import com.example.mdp_android.ui.tactical.Robot
import com.example.mdp_android.ui.tactical.TacticalEnvironmentFragment
import com.example.mdp_android.ui.theme.MDP_AndroidTheme
import com.example.mdp_android.viewmodels.BluetoothViewModel

class MainActivity : ComponentActivity() {

    private val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val allGranted = permissions.values.all { it }
            if (!allGranted) {
                Toast.makeText(this, "Bluetooth permissions are required", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestBluetoothPermissions()
        enableEdgeToEdge()
        setContent {
            MDP_AndroidTheme {
                val btViewModel: BluetoothViewModel = viewModel()
                var robot by remember { mutableStateOf(Robot(x = 0, y = 0, direction = Direction.NORTH)) }
                var showDeviceDialog by remember { mutableStateOf(false) }
                // Map of obstacleId → targetId, populated when RPi sends TARGET messages
                var targetUpdates by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }

                val connectionState by btViewModel.connectionState.collectAsState()
                val messages by btViewModel.messages.collectAsState()
                val pairedDevices by btViewModel.pairedDevices.collectAsState()
                val connectedDeviceName by btViewModel.connectedDeviceName.collectAsState()

                // Collect protocol events from RPi and update local state
                LaunchedEffect(Unit) {
                    btViewModel.protocolEvents.collect { event ->
                        when (event) {
                            is ProtocolMessage.RobotPose -> {
                                robot = Robot(
                                    x = event.x.coerceIn(0, 17),
                                    y = event.y.coerceIn(0, 17),
                                    direction = directionFromProtocol(event.direction)
                                )
                            }
                            is ProtocolMessage.Target -> {
                                // Update obstacle label with the recognised target ID
                                targetUpdates = targetUpdates + (event.obstacleId to event.targetId)
                            }
                            is ProtocolMessage.Status -> {
                                // Status messages are already shown in message history
                            }
                            is ProtocolMessage.Unknown -> { /* no-op */ }
                        }
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        TacticalEnvironmentFragment(
                            modifier = Modifier.weight(2f),
                            robot = robot,
                            onRobotUpdate = { robot = it },
                            targetUpdates = targetUpdates,
                            onStartMission = {
                                btViewModel.sendMessage(com.example.mdp_android.controllers.buildStartMission())
                            },
                            onStopMission = {
                                btViewModel.sendMessage(com.example.mdp_android.controllers.buildStop())
                            },
                            onObstacleUpdate = { id, x, y, face ->
                                btViewModel.sendMessage(
                                    com.example.mdp_android.controllers.buildObstacle(
                                        id, x, y,
                                        com.example.mdp_android.controllers.faceToProtocol(face)
                                    )
                                )
                            },
                            onObstacleRemove = { id, x, y ->
                                btViewModel.sendMessage(
                                    com.example.mdp_android.controllers.buildRemoveObstacle(id, x, y)
                                )
                            }
                        )
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            DisconnectFragment(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 15.dp),
                                connectionState = connectionState,
                                connectedDeviceName = connectedDeviceName,
                                onConnectClick = {
                                    btViewModel.loadPairedDevices()
                                    showDeviceDialog = true
                                },
                                onDisconnectClick = {
                                    btViewModel.disconnect()
                                }
                            )
                            MessageHistoryFragment(
                                modifier = Modifier.weight(1f),
                                messages = messages,
                                onSendMessage = { btViewModel.sendMessage(it) }
                            )
                            RobotControlFragment(
                                modifier = Modifier.fillMaxWidth(),
                                onMoveForward = {
                                    robot = robot.moveForward()
                                    btViewModel.sendMessage(buildMoveForward())
                                },
                                onMoveBackward = {
                                    robot = robot.moveBackward()
                                    btViewModel.sendMessage(buildMoveBackward())
                                },
                                onTurnLeft = {
                                    robot = robot.turnLeft()
                                    btViewModel.sendMessage(buildTurnLeft())
                                },
                                onTurnRight = {
                                    robot = robot.turnRight()
                                    btViewModel.sendMessage(buildTurnRight())
                                }
                            )
                        }
                    }
                }

                // Bluetooth device selection dialog
                if (showDeviceDialog) {
                    BluetoothDeviceDialog(
                        pairedDevices = pairedDevices,
                        onDeviceSelected = { device ->
                            btViewModel.connectToDevice(device)
                            showDeviceDialog = false
                        },
                        onDismiss = { showDeviceDialog = false }
                    )
                }
            }
        }
    }

    private fun requestBluetoothPermissions() {
        val notGranted = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (notGranted.isNotEmpty()) {
            permissionLauncher.launch(notGranted.toTypedArray())
        }
    }
}