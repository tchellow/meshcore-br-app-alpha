package io.github.thatsfguy.meshcore.android.ui.screens

import android.app.Application
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.storage.CrashLogEntry
import io.github.thatsfguy.meshcore.android.storage.CrashLogs
import java.text.DateFormat
import java.util.Date

@Composable
internal fun HelpSection() {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Suporte e comunidade MeshCore Brasil",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "Acesse o site ou converse com a comunidade pelo Telegram.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SupportLinkCard(
            title = "MeshCore Brasil",
            subtitle = "Documentação, informações e suporte",
            url = "https://meshcore.com.br/",
            icon = { Icon(Icons.Filled.Info, contentDescription = null) },
        ) { runCatching { uriHandler.openUri("https://meshcore.com.br/") } }
        SupportLinkCard(
            title = "Comunidade no Telegram",
            subtitle = "Dúvidas e troca de informações com outros usuários",
            url = "https://t.me/meshcorebrasil",
            icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
        ) { runCatching { uriHandler.openUri("https://t.me/meshcorebrasil") } }
        Text(
            "Os links são abertos pelo navegador ou pelo aplicativo compatível instalado no aparelho.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SupportLinkCard(
    title: String,
    subtitle: String,
    url: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            icon()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
internal fun CrashLogsSection() {
    val context = LocalContext.current.applicationContext as Application
    var enabled by remember { mutableStateOf(CrashLogs.isEnabled(context)) }
    var entries by remember { mutableStateOf(CrashLogs.list(context)) }
    var selected by remember { mutableStateOf<CrashLogEntry?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Diagnóstico neste aparelho",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "Registros não são enviados automaticamente. Falhas Java/Kotlin são salvas no momento do encerramento. " +
                "Em Android 11 ou mais recente, o próximo início também pode registrar ANR, falhas nativas e encerramentos reportados pelo sistema.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Registrar falhas", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (enabled) "Ativo · somente armazenamento local"
                        else "Desativado · nenhum novo registro será salvo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        CrashLogs.setEnabled(context, it)
                    },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { entries = CrashLogs.list(context) }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Atualizar")
            }
            OutlinedButton(
                enabled = entries.isNotEmpty(),
                onClick = {
                    val report = entries.joinToString("\n\n--------------------\n\n") { it.text }
                        .take(128 * 1024)
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Crash Logs — MeshCore Brasil")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    // The application context requires NEW_TASK on the chooser itself;
                    // setting it only on the nested ACTION_SEND intent causes AndroidRuntimeException.
                    val chooser = Intent.createChooser(sendIntent, "Compartilhar registros")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(chooser) }
                        .onFailure {
                            Toast.makeText(context, "Não foi possível abrir o compartilhamento.", Toast.LENGTH_LONG).show()
                        }
                },
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Compartilhar")
            }
        }

        if (entries.isEmpty()) {
            Text(
                "Nenhuma falha ou encerramento inesperado foi registrado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("REGISTROS RECENTES (${entries.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            entries.forEach { entry ->
                val reason = entry.text.lineSequence().firstOrNull { it.startsWith("Motivo:") }
                    ?.removePrefix("Motivo:")?.trim().orEmpty()
                Card(
                    onClick = { selected = entry },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(Date(entry.modifiedAtMillis)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(reason.ifBlank { entry.fileName }, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            TextButton(onClick = { confirmClear = true }) {
                Icon(Icons.Filled.Delete, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Apagar registros locais")
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    selected?.let { entry ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Detalhes do registro") },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    val preview = entry.text.take(16_000)
                    Text(
                        preview + if (preview.length < entry.text.length) "\n\n[Prévia truncada; use Compartilhar para exportar.]" else "",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Fechar") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Apagar Crash Logs?") },
            text = { Text("Os registros locais serão removidos deste aparelho.") },
            confirmButton = {
                TextButton(onClick = {
                    CrashLogs.clear(context)
                    entries = emptyList()
                    confirmClear = false
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } },
        )
    }
}
