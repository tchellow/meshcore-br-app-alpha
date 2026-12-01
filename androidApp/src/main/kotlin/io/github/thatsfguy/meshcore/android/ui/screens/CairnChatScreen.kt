package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.storage.MessageEntity
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChatBgTop = Color(0xFF102436)
private val ChatBgMid = Color(0xFF131A29)
private val ChatBgBottom = Color(0xFF070A12)
private val ChatCardBg = Color(0xFF182234).copy(alpha = 0.88f)
private val ChatCardBorder = Color(0xFF4BA3C7).copy(alpha = 0.32f)
private val ChatOutgoingBg = Color(0xFF134E4A)
private val ChatIncomingBg = Color(0xFF1E293B)
private val ChatTeal = Color(0xFF2DD4BF)

@Composable
fun CairnChatScreen(
    vm: MeshCoreViewModel,
    nav: NavController,
    kind: String,
    peerKey: String,
) {
    val isChannel = kind.equals("channel", ignoreCase = true) || kind.equals("ch", ignoreCase = true)
    val normalizedKind = if (isChannel) "ch" else "dm"

    val messages by remember(normalizedKind, peerKey) {
        vm.thread(normalizedKind, peerKey)
    }.collectAsStateWithLifecycle()
    val dbContacts by vm.dbContacts.collectAsStateWithLifecycle()

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val title = remember(isChannel, peerKey, dbContacts) {
        if (isChannel) {
            "Canal #${peerKey.toIntOrNull() ?: 0}"
        } else {
            val found = dbContacts.firstOrNull { it.keyHex.equals(peerKey, ignoreCase = true) }
            found?.name?.takeIf { it.isNotBlank() }
                ?: if (peerKey.length >= 8) "Nó ${peerKey.take(8).uppercase()}" else "Conversa Direta"
        }
    }

    val subtitle = if (isChannel) "Difusão em canal LoRa" else "Mensagem direta ponto a ponto"

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun sendCurrentDraft() {
        val text = draft.trim()
        if (text.isEmpty()) return
        if (isChannel) {
            val idx = peerKey.toIntOrNull() ?: 0
            vm.sendChannelMessage(idx, text)
        } else {
            vm.sendDirectMessage(peerKey, text)
        }
        draft = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ChatBgTop, ChatBgMid, ChatBgBottom)))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = { nav.popBackStack() },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ChatCardBg),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = ChatTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!isChannel && peerKey.isNotBlank()) {
                IconButton(
                    onClick = { nav.navigate("node_detail/$peerKey") },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ChatCardBg),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Detalhes do nó",
                        tint = Color.White,
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ChatCardBg,
                        border = BorderStroke(1.dp, ChatCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Nenhuma mensagem ainda",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Envie o primeiro pacote pela rede MeshCore para iniciar a conversa.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    MessageBubbleCard(message = msg)
                }
            }
        }

        Surface(
            color = ChatCardBg,
            border = BorderStroke(1.dp, ChatCardBorder),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "Digite uma mensagem...",
                            color = Color.White.copy(alpha = 0.52f),
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ChatTeal,
                        unfocusedBorderColor = ChatCardBorder,
                        focusedContainerColor = Color(0xFF0E1624),
                        unfocusedContainerColor = Color(0xFF0E1624),
                    ),
                )

                IconButton(
                    onClick = { sendCurrentDraft() },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (draft.isNotBlank()) ChatTeal else Color.White.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar mensagem",
                        tint = if (draft.isNotBlank()) Color(0xFF061316) else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleCard(message: MessageEntity) {
    val isOutgoing = message.outgoing
    val alignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleColor = if (isOutgoing) ChatOutgoingBg else ChatIncomingBg
    val rawTs = if (message.receivedAt > 0L) {
        message.receivedAt
    } else if (message.timestamp > 0L) {
        if (message.timestamp < 10_000_000_000L) message.timestamp * 1000L else message.timestamp
    } else {
        System.currentTimeMillis()
    }
    val timeText = remember(rawTs) {
        SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date(rawTs))
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = alignment,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bubbleColor,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                if (!isOutgoing && !message.senderName.isNullOrBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChatTeal,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }
}
