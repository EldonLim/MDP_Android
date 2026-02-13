package com.example.mdp_android.controllers

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * BluetoothController handles Bluetooth serial communication (SPP).
 * It manages connection, sending, and receiving text strings over Bluetooth.
 */
class BluetoothController(private val context: Context) {

    companion object {
        // Standard SPP UUID for serial communication
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        // Reconnection backoff settings
        private const val RECONNECT_INITIAL_DELAY_MS = 2_000L   // 2 seconds
        private const val RECONNECT_MAX_DELAY_MS     = 15_000L  // 15 seconds cap
    }

    private val bluetoothManager: BluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter

    private var bluetoothSocket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var listenJob: Job? = null
    private var reconnectJob: Job? = null

    // Remember last device for auto-reconnection
    private var lastDevice: BluetoothDevice? = null
    private var autoReconnect = false

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Connection state
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    // Incoming messages
    private val _incomingMessages = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val incomingMessages: SharedFlow<String> = _incomingMessages

    // Error events
    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val errors: SharedFlow<String> = _errors

    enum class ConnectionState {
        DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING
    }

    /**
     * Check if Bluetooth is supported and enabled.
     */
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    /**
     * Get list of paired devices.
     */
    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
    }

    /**
     * Connect to a Bluetooth device using SPP (Serial Port Profile).
     */
    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        if (_connectionState.value == ConnectionState.CONNECTING ||
            _connectionState.value == ConnectionState.CONNECTED
        ) {
            return
        }

        // Stop any existing reconnect attempts
        reconnectJob?.cancel()
        reconnectJob = null

        // Remember device for auto-reconnection
        lastDevice = device
        autoReconnect = true

        _connectionState.value = ConnectionState.CONNECTING

        scope.launch {
            connectInternal(device)
        }
    }

    /**
     * Internal connect logic, reused by both initial connect and reconnection.
     */
    @SuppressLint("MissingPermission")
    private suspend fun connectInternal(device: BluetoothDevice) {
        try {
            // Cancel discovery to speed up connection
            bluetoothAdapter?.cancelDiscovery()

            // Create socket and connect
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()

            bluetoothSocket = socket
            inputStream = socket.inputStream
            outputStream = socket.outputStream

            _connectionState.value = ConnectionState.CONNECTED
            _errors.tryEmit("Connected")

            // Start listening for incoming messages
            startListening()
        } catch (e: IOException) {
            cleanup()
            if (autoReconnect) {
                // Connection failed but auto-reconnect is enabled — start retry loop
                startReconnectLoop(device)
            } else {
                _connectionState.value = ConnectionState.DISCONNECTED
                _errors.tryEmit("Connection failed: ${e.message}")
            }
        }
    }

    /**
     * Disconnect from the Bluetooth device.
     * This is a manual disconnect — auto-reconnect is disabled.
     */
    fun disconnect() {
        autoReconnect = false
        reconnectJob?.cancel()
        reconnectJob = null
        lastDevice = null
        scope.launch {
            cleanup()
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    /**
     * Send a text string over Bluetooth.
     */
    fun sendMessage(message: String) {
        if (_connectionState.value != ConnectionState.CONNECTED) {
            _errors.tryEmit("Not connected")
            return
        }

        scope.launch {
            try {
                outputStream?.write(message.toByteArray())
                outputStream?.flush()
            } catch (e: IOException) {
                _errors.tryEmit("Send failed: ${e.message}")
                disconnect()
            }
        }
    }

    /**
     * Start listening for incoming messages on a background coroutine.
     */
    private fun startListening() {
        listenJob?.cancel()
        listenJob = scope.launch {
            val buffer = ByteArray(1024)
            val stream = inputStream ?: return@launch

            while (isActive) {
                try {
                    val bytesRead = stream.read(buffer)
                    if (bytesRead > 0) {
                        val message = String(buffer, 0, bytesRead)
                        _incomingMessages.emit(message)
                    }
                } catch (e: IOException) {
                    if (isActive) {
                        _errors.tryEmit("Connection lost: ${e.message}")
                        cleanup()
                        // Trigger auto-reconnect if enabled
                        val device = lastDevice
                        if (autoReconnect && device != null) {
                            startReconnectLoop(device)
                        } else {
                            _connectionState.value = ConnectionState.DISCONNECTED
                        }
                    }
                    break
                }
            }
        }
    }

    /**
     * Clean up resources.
     */
    private fun cleanup() {
        listenJob?.cancel()
        listenJob = null
        try { inputStream?.close() } catch (_: IOException) {}
        try { outputStream?.close() } catch (_: IOException) {}
        try { bluetoothSocket?.close() } catch (_: IOException) {}
        inputStream = null
        outputStream = null
        bluetoothSocket = null
    }

    /**
     * Start a reconnection loop with exponential backoff.
     * Retries indefinitely until connected or auto-reconnect is disabled.
     */
    @SuppressLint("MissingPermission")
    private fun startReconnectLoop(device: BluetoothDevice) {
        reconnectJob?.cancel()
        _connectionState.value = ConnectionState.RECONNECTING

        reconnectJob = scope.launch {
            var delayMs = RECONNECT_INITIAL_DELAY_MS

            while (isActive && autoReconnect) {
                _errors.tryEmit("Reconnecting in ${delayMs / 1000}s...")
                delay(delayMs)

                if (!isActive || !autoReconnect) break

                _errors.tryEmit("Attempting to reconnect...")
                try {
                    bluetoothAdapter?.cancelDiscovery()

                    val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                    socket.connect()

                    bluetoothSocket = socket
                    inputStream = socket.inputStream
                    outputStream = socket.outputStream

                    _connectionState.value = ConnectionState.CONNECTED
                    _errors.tryEmit("Reconnected successfully")

                    startListening()
                    return@launch // Success — exit the loop
                } catch (e: IOException) {
                    cleanup()
                    // Increase delay with exponential backoff, capped at max
                    delayMs = (delayMs * 2).coerceAtMost(RECONNECT_MAX_DELAY_MS)
                }
            }

            // If we exit the loop without connecting
            if (_connectionState.value == ConnectionState.RECONNECTING) {
                _connectionState.value = ConnectionState.DISCONNECTED
            }
        }
    }

    /**
     * Release all resources. Call when the controller is no longer needed.
     */
    fun release() {
        autoReconnect = false
        reconnectJob?.cancel()
        cleanup()
        scope.cancel()
    }
}
