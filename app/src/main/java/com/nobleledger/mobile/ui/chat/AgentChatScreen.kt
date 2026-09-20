package com.nobleledger.mobile.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.R
import com.nobleledger.mobile.data.model.ChatMessage
import com.nobleledger.mobile.ui.common.SectionLabel
import com.nobleledger.mobile.ui.main.MoreDestination
import com.nobleledger.mobile.ui.theme.NobleEmerald
import com.nobleledger.mobile.ui.theme.NobleEmeraldOnDark
import com.nobleledger.mobile.ui.theme.NobleSlate
import com.nobleledger.mobile.ui.theme.NobleSlateInk

/**
 * The assistant sheet. Answers come from the live ledger over SSE.
 *
 * Bulk operations are deliberately NOT executed here: they route to their
 * reviewed, biometric-gated screens, so the ledger is never mutated from a
 * one-tap chat suggestion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentChatScreen(
    onDismiss: () -> Unit,
    onOpenDestination: ((MoreDestination) -> Unit)? = null,
    vm: AgentChatViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(ui.messages.size, ui.messages.lastOrNull()?.content?.length) {
        if (ui.messages.isNotEmpty()) listState.animateScrollToItem(ui.messages.lastIndex)
    }

    Column(
        Modifier
            .fillMaxHeight(0.92f)
            .imePadding()
    ) {
        TopAppBar(
            title = { Text("AI Assistant") },
            navigationIcon = {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            },
            actions = {
                IconButton(onClick = vm::clear, enabled = ui.messages.isNotEmpty()) {
                    Icon(Icons.Filled.Delete, contentDescription = "Clear conversation")
                }
            },
        )

        if (ui.messages.isEmpty()) {
            EmptyState(
                ui = ui,
                onSuggestion = vm::send,
                onOpenDestination = onOpenDestination,
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ui.messages, key = { it.clientId }) { message ->
                    ChatBubble(message)
                }
                if (ui.isSending) {
                    item {
                        Row(
                            Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                "Thinking…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = ui.input,
                onValueChange = vm::onInput,
                placeholder = { Text("Ask a question…") },
                maxLines = 5,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.send() }, enabled = ui.canSend) {
                Icon(
                    Icons.Filled.ArrowUpward,
                    contentDescription = "Send",
                    tint = if (ui.canSend) NobleEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    ui: AgentChatUiState,
    onSuggestion: (String) -> Unit,
    onOpenDestination: ((MoreDestination) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NobleSlateInk,
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_noble_crown),
                            contentDescription = null,
                            tint = NobleEmeraldOnDark,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                Text("Ask about your books", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (ui.companyName.isEmpty()) "Answers come from your live ledger."
                    else "Answers come from ${ui.companyName}'s live ledger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        items(AgentChatViewModel.SUGGESTIONS) { suggestion ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clickable(enabled = !ui.isSending) { onSuggestion(suggestion) },
            ) {
                Text(
                    suggestion,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = NobleEmerald,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }

        if (onOpenDestination != null) {
            item {
                SectionLabel(
                    "Bulk actions · confirmation required",
                    Modifier.padding(top = 24.dp, bottom = 8.dp),
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        BulkActionRow(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Book open journals",
                            subtitle = bookSubtitle(ui.openJournalCount),
                            onClick = { onOpenDestination(MoreDestination.JournalBooking) },
                        )
                        HorizontalDivider(Modifier.padding(start = 43.dp))
                        BulkActionRow(
                            icon = Icons.Filled.Lock,
                            title = "Close journals",
                            subtitle = "Irreversible · reviewed per entry",
                            onClick = { onOpenDestination(MoreDestination.Journals) },
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun bookSubtitle(openJournalCount: Int?): String {
    val count = openJournalCount ?: return "You'll review the list first"
    if (count == 0) return "All entries booked"
    val entries = if (count == 1) "1 open entry" else "$count open entries"
    return "$entries · you'll review the list first"
}

@Composable
private fun BulkActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Icon(icon, contentDescription = null, tint = NobleSlate, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        if (isUser) Spacer(Modifier.width(60.dp))
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            color = if (isUser) NobleEmerald else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        if (!isUser) Spacer(Modifier.width(60.dp))
    }
}
