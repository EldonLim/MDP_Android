package com.example.mdp_android.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.mdp_android.ui.theme.AccentBlue
import com.example.mdp_android.ui.theme.AccentRed
import com.example.mdp_android.ui.theme.AccentYellow
import com.example.mdp_android.ui.theme.PanelDark
import com.example.mdp_android.viewmodels.ChatMessage
import com.example.mdp_android.viewmodels.MessageType

@Composable
fun MessageHistoryFragment(
    modifier: Modifier = Modifier,
    messages: List<ChatMessage> = emptyList(),
    onSendMessage: (String) -> Unit = {}
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Auto-scroll to latest message
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxHeight()
    ) {
        Text("MESSAGE HISTORY", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        // Message list
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f)
        ) {
            items(messages) { message ->
                MessageItem(message)
                Spacer(Modifier.height(4.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        // Input field + send button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Type a message...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentBlue,
                    unfocusedBorderColor = Color.Gray
                )
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSendMessage(inputText)
                        inputText = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
            ) {
                Text("Send")
            }
        }
    }
}

@Composable
private fun MessageItem(message: ChatMessage) {
    val (bgColor, alignment) = when (message.type) {
        MessageType.SENT -> AccentBlue.copy(alpha = 0.2f) to Alignment.End
        MessageType.RECEIVED -> AccentYellow.copy(alpha = 0.2f) to Alignment.Start
        MessageType.SYSTEM -> PanelDark to Alignment.CenterHorizontally
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = bgColor,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "${message.type.name} • ${message.timestamp}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }
    }
}