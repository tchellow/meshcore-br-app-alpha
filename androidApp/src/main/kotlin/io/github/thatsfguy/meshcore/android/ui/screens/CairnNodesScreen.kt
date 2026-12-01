package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.thatsfguy.meshcore.android.storage.ContactEntity
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.UnitSystem
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val NodesBgTop = Color(0xFF0F2537)
private val NodesBgMid = Color(0xFF131D2E)
private val NodesBgBottom = Color(0xFF080C14)
private val NodesCardBg = Color(0xFF162436).copy(alpha = 0.86f)
private val NodesCardBorder = Color(0xFF4BA3C7).copy(alpha = 0.34f)
private val NodesTeal = Color(0xFF2DD4BF)
private val NodesBlue = Color(0xFF60A5FA)
private val NodesAmber = Color(0xFFFBBF24)

@Composable
fun CairnNodesScreen(
    vm: MeshCoreViewModel,
    nav: NavController,
) {
    val dbContacts by vm.dbContacts.collectAsStateWithLifecycle()
    val selfInfo by vm.selfInfo.collectAsStateWithLifecycle()
    val reachability by vm.reachability.collectAsStateWithLifecycle()
    val unitSystem by vm.unitSystem.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Todos") }
    var discovering by remember { mutableStateOf(false) }

    val filters = listOf("Todos", "Repetidores", "Com GPS", "Recentes")

    val selfLat = selfInfo?.latitude ?: 0.0
    val selfLon = selfInfo?.longitude ?: 0.0
    val hasSelfCoords = selfLat != 0.0 || selfLon != 0.0

    val filteredNodes = remember(dbContacts, query, selectedFilter) {
        val q = query.trim().lowercase(Locale("pt", "BR"))
        val base = dbContacts.filter { contact ->
            val matchesQuery = q.isEmpty() ||
                contact.name.lowercase(Locale("pt", "BR")).contains(q) ||
                contact.keyHex.lowercase(Locale("pt", "BR")).contains(q)
            val matchesFilter = when (selectedFilter) {
                "Repetidores" -> contact.type == 2
                "Com GPS" -> ((contact.latitude ?: 0.0) != 0.0 || (contact.longitude ?: 0.0) != 0.0)
                "Recentes" -> contact.lastSeen > 0L
                else -> true
            }
            matchesQuery && matchesFilter
        }
        if (selectedFilter == "Recentes") {
            base.sortedByDescending { it.lastSeen }
        } else {
            base.sortedBy { it.name.lowercase(Locale("pt", "BR")) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NodesBgTop, NodesBgMid, NodesBgBottom)))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = { nav.popBackStack() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NodesCardBg),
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
                                text = "Nós da Rede",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${filteredNodes.size} de ${dbContacts.size} nó(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = NodesTeal,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { nav.navigate(GPS_POSITION_ROUTE) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NodesCardBg),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "GPS e Posição",
                                tint = NodesBlue,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!discovering) {
                                    discovering = true
                                    scope.launch {
                                        try {
                                            vm.discoverNodes()
                                        } finally {
                                            discovering = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NodesCardBg),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Descobrir nós",
                                tint = if (discovering) NodesAmber else Color.White,
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Buscar por nome ou chave...",
                            color = Color.White.copy(alpha = 0.52f),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = NodesTeal,
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = NodesTeal,
                        unfocusedBorderColor = NodesCardBorder,
                        focusedContainerColor = NodesCardBg,
                        unfocusedContainerColor = NodesCardBg,
                    ),
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filters.forEach { chip ->
                        val active = chip == selectedFilter
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) NodesTeal.copy(alpha = 0.24f) else NodesCardBg,
                            border = BorderStroke(
                                1.dp,
                                if (active) NodesTeal else NodesCardBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedFilter = chip },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) NodesTeal else Color.White.copy(alpha = 0.78f),
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (filteredNodes.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NodesCardBg,
                        border = BorderStroke(1.dp, NodesCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Nenhum nó encontrado",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ajuste o filtro ou toque em atualizar para buscar nós na rede MeshCore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
            } else {
                items(filteredNodes, key = { it.keyHex }) { contact ->
                    val reachLabel = reachability[contact.keyHex]?.toString() ?: "Em observação"
                    val distanceText = formatNodeDistance(
                        hasSelfCoords = hasSelfCoords,
                        selfLat = selfLat,
                        selfLon = selfLon,
                        contact = contact,
                        unitSystem = unitSystem,
                    )
                    CairnNodeRow(
                        contact = contact,
                        reachLabel = reachLabel,
                        distanceText = distanceText,
                        onClick = { nav.navigate("node_detail/${contact.keyHex}") },
                    )
                }
            }
        }
    }
}

@Composable
private fun CairnNodeRow(
    contact: ContactEntity,
    reachLabel: String,
    distanceText: String?,
    onClick: () -> Unit,
) {
    val roleLabel = when (contact.type) {
        2 -> "Repetidor"
        3 -> "Sala"
        else -> "Nó"
    }
    val displayName = contact.name.ifBlank { "Nó ${contact.keyHex.take(8).uppercase()}" }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NodesCardBg,
        border = BorderStroke(1.dp, NodesCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = NodesTeal.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = NodesTeal,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "$reachLabel · ${contact.pathLen} salto(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (distanceText != null) {
                Text(
                    text = distanceText,
                    style = MaterialTheme.typography.labelMedium,
                    color = NodesBlue,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun formatNodeDistance(
    hasSelfCoords: Boolean,
    selfLat: Double,
    selfLon: Double,
    contact: ContactEntity,
    unitSystem: UnitSystem,
): String? {
    val lat = contact.latitude
    val lon = contact.longitude
    if (!hasSelfCoords || lat == null || lon == null || (lat == 0.0 && lon == 0.0)) {
        return null
    }
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat - selfLat)
    val dLon = Math.toRadians(lon - selfLon)
    val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
        cos(Math.toRadians(selfLat)) * cos(Math.toRadians(lat)) *
        sin(dLon / 2.0) * sin(dLon / 2.0)
    val meters = r * 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    return if (unitSystem == UnitSystem.Imperial) {
        val feet = meters * 3.28084
        if (feet < 5280.0) String.format(Locale("pt", "BR"), "%.0f ft", feet)
        else String.format(Locale("pt", "BR"), "%.1f mi", feet / 5280.0)
    } else {
        if (meters < 1000.0) String.format(Locale("pt", "BR"), "%.0f m", meters)
        else String.format(Locale("pt", "BR"), "%.2f km", meters / 1000.0)
    }
}
