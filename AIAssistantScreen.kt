package com.litex.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litex.pro.ai.AIProvider
import com.litex.pro.ai.AIService
import com.litex.pro.ai.LocalAI
import com.litex.pro.data.PreferencesManager
import com.litex.pro.data.AIChatStore
import java.util.UUID
import com.litex.pro.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ChatMessage(val text: String, val isUser: Boolean)

@Composable
fun AIAssistantBottomSheet(
    pageTitle: String,
    pageUrl: String,
    pageContent: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val chatStore = remember { AIChatStore.getInstance(context) }
    val chatId = remember { UUID.randomUUID().toString() }
    val aiService = remember { AIService(prefs) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val currentProvider = AIProvider.fromId(prefs.selectedAIProvider)
    val hasKey = prefs.getApiKey(currentProvider.id).isNotBlank()

    val contentType = remember(pageContent) { LocalAI.detectContentType(pageTitle, pageContent) }

    var messages by remember {
        mutableStateOf(
            listOf(
                ChatMessage(
                    buildString {
                        append("LiteX AI ready\n\n")
                        append("Mode: ${if (hasKey) currentProvider.displayName else "Local AI (Strong)"}\n")
                        append("Page: $pageTitle\n")
                        append("Type: $contentType\n\n")
                        if (!hasKey) {
                            append("Using advanced local AI. For even smarter answers, add a free API key later in Settings.")
                        } else {
                            append("Connected to ${currentProvider.displayName}")
                        }
                    },
                    false
                )
            )
        )
    }
    var inputText by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }

    fun ask(prompt: String, showUserMessage: Boolean = true) {
        if (showUserMessage) {
            messages = messages + ChatMessage(prompt, true)
        }
        scope.launch {
            isThinking = true

            val answer = if (hasKey) {
                // Real AI
                val system = """${AIService.DEFAULT_SYSTEM}
Current page: $pageTitle
URL: $pageUrl
Content: ${pageContent.take(2200)}
"""
                val result = aiService.chat(prompt, system)
                result.getOrElse { error -> "Error: ${error.message}" }
            } else {
                // Strong Local AI
                delay(500) // small thinking feel
                LocalAI.answer(prompt, pageTitle, pageContent)
            }

            isThinking = false
            messages = messages + ChatMessage(answer, false)
            val saved = AIChatStore.Chat(
                id = chatId,
                title = pageTitle.ifBlank { "LiteX AI Chat" },
                pageUrl = pageUrl,
                createdAt = System.currentTimeMillis(),
                messages = messages.map { AIChatStore.Message(UUID.randomUUID().toString(), it.text, it.isUser, System.currentTimeMillis()) }
            )
            chatStore.save(saved)
            try {
                listState.animateScrollToItem(messages.size)
            } catch (_: Exception) {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f)
            .background(DeepBlack)
            .padding(16.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.AutoAwesome, null, tint = NeonCyan, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("LiteX AI", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (hasKey) currentProvider.displayName else "Local AI • Powerful Mode",
                    color = SoftGray,
                    fontSize = 12.sp
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, "Close", tint = SoftGray)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick Actions
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickChip("Summarize") { ask("Summarize this page") }
            QuickChip("Key Points") { ask("What are the key points?") }
            QuickChip("Explain") { ask("Explain this page simply") }
            QuickChip("Reading Time") { ask("How long to read this page?") }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Chat
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg -> ChatBubble(msg) }
            if (isThinking) {
                item {
                    Text(
                        if (hasKey) "Thinking with ${currentProvider.displayName}..." else "Local AI is analyzing...",
                        color = SoftGray,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }

        // Input
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask anything about this page...", color = SoftGray) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = Color(0xFF333333),
                    focusedTextColor = PureWhite,
                    unfocusedTextColor = PureWhite,
                    cursorColor = NeonCyan
                ),
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (inputText.isNotBlank() && !isThinking) {
                        val q = inputText
                        inputText = ""
                        ask(q)
                    }
                }
            ) {
                Icon(Icons.Default.Send, "Send", tint = NeonCyan)
            }
        }
    }
}

@Composable
fun QuickChip(text: String, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(text, fontSize = 12.sp) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = DarkSurface,
            labelColor = NeonCyan
        )
    )
}

@Composable
fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (message.isUser) ElectricBlue else DarkSurface
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Text(
                text = message.text,
                color = PureWhite,
                fontSize = 14.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
