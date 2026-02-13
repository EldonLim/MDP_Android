package com.example.mdp_android.viewmodels

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.mdp_android.controllers.BluetoothController
import com.example.mdp_android.controllers.ProtocolMessage
import com.example.mdp_android.controllers.parseMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * ViewModel that exposes Bluetooth state to the UI layer.
 */
class BluetoothViewModel(application: Application) : AndroidViewModel(application) {

    private val bluetoothController = BluetoothController(application)

    // Connection state
    val connectionState = bluetoothController.connectionState

    // Messages (with timestamps and direction)
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    // Paired devices
    private val _pairedDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothDevice>> = _pairedDevices

    // Error messages
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    // Connected device name
    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName

    // Protocol events – parsed incoming messages for UI consumption
    private val _protocolEvents = MutableSharedFlow<ProtocolMessage>(extraBufferCapacity = 64)
    val protocolEvents: SharedFlow<ProtocolMessage> = _protocolEvents

    init {
        // Collect incoming messages, parse them via Protocol, and forward events
        viewModelScope.launch {
            bluetoothController.incomingMessages.collect { message ->
                // addMessage(ChatMessage(
                //     text = message,
                //     type = MessageType.RECEIVED,
                //     timestamp = getCurrentTimestamp()
                // ))

                // Parse and emit protocol event
                val event = parseMessage(message)
                _protocolEvents.emit(event)

                // Only show STATUS messages in the message history
                if (event is ProtocolMessage.Status) {
                    addMessage(ChatMessage(
                        text = event.message,
                        type = MessageType.RECEIVED,
                        timestamp = getCurrentTimestamp()
                    ))
                }
            }
        }

        // Collect errors
        viewModelScope.launch {
            bluetoothController.errors.collect { error ->
                _errorMessage.value = error
                addMessage(ChatMessage(
                    text = error,
                    type = MessageType.SYSTEM,
                    timestamp = getCurrentTimestamp()
                ))
            }
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothController.isBluetoothEnabled()

    @SuppressLint("MissingPermission")
    fun loadPairedDevices() {
        _pairedDevices.value = bluetoothController.getPairedDevices()
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice) {
        _connectedDeviceName.value = device.name ?: device.address
        addMessage(ChatMessage(
            text = "Connecting to ${device.name ?: device.address}...",
            type = MessageType.SYSTEM,
            timestamp = getCurrentTimestamp()
        ))
        bluetoothController.connect(device)
    }

    fun disconnect() {
        addMessage(ChatMessage(
            text = "Disconnected",
            type = MessageType.SYSTEM,
            timestamp = getCurrentTimestamp()
        ))
        bluetoothController.disconnect()
        _connectedDeviceName.value = null
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        bluetoothController.sendMessage(text)
        addMessage(ChatMessage(
            text = text,
            type = MessageType.SENT,
            timestamp = getCurrentTimestamp()
        ))
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun addMessage(message: ChatMessage) {
        _messages.value = _messages.value + message
    }

    private fun getCurrentTimestamp(): String {
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothController.release()
    }
}

data class ChatMessage(
    val text: String,
    val type: MessageType,
    val timestamp: String
)

enum class MessageType {
    SENT, RECEIVED, SYSTEM
}
