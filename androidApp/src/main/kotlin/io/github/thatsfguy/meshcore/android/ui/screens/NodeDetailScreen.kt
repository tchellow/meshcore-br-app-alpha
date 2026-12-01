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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.UnitSystem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val NodeBgTop = Color(0xFF14213D)
private val NodeBgMid = Color(0xFF1A1B2E)
private val NodeBgBottom = Color(0xFF0B0E17)
private val NodeCardBg = Color(0xFF1B2238).copy(alpha = 0.86f)
private val NodeCardBorder = Color(0xFF5C7AEA).copy(alpha = 0.34f)
private val NodeTeal = Color(0xFF2DD4BF)
private val NodeBlue = Color(0xFF60A5FA)
private val NodeAmber = Color(0xFFFBBF24)

@Composable
fun NodeDetailScreen(
    vm: MeshCoreViewModel,
    nav: NavController,
    keyHex: String,
) {
    val dbContacts by vm.dbContacts.collectAsStateWithLifecycle()
    val selfInfo by vm.selfInfo.collectAsStateWithLifecycle()
    val unitSystem by vm.unitSystem.collectAsStateWithLifecycle()
    val reachability by vm.reachability.collectAsStateWithLifecycle()
    val heardSignals by vm.heardSignals.collectAsStateWithLifecycle()

    val contact = remember(dbContacts, keyHex) {
        dbContacts.firstOrNull { it.keyHex.equals(keyHex, ignoreCase = true) }
    }

    val nodeName = contact?.name?.takeIf { it.isNotBlank() }
        ?: if (keyHex.length >= 8) "Nó ${keyHex.take(8).uppercase()}" else "Nó Unknown"

    val roleLabel = when (contact?.type) {
        2 -> "Repetidor"
        3 -> "Sala de Bate-Papo"
        else -> "Nó / Companheiro"
    }

    val lat = contact?.latitude
    val lon = contact?.longitude
    val hasCoords = lat != null && lon != null && (lat != 0.0 || lon != 0.0)

    val selfLat = selfInfo?.latitude ?: 0.0
    val selfLon = selfInfo?.longitude ?: 0.0
    val hasSelfCoords = selfLat != 0.0 || selfLon != 0.0

    val distanceLabel = remember(hasCoords, hasSelfCoords, lat, lon, selfLat, selfLon, unitSystem) {
        if (!hasCoords || !hasSelfCoords) {
            "Distância indisponível"
        } else {
            val meters = haversineMeters(selfLat, selfLon, lat!!, lon!!)
            if (unitSystem == UnitSystem.Imperial) {
                val feet = meters * 3.28084
                if (feet < 5280.0) String.format(Locale("pt", "BR"), "%.0f ft", feet)
                else String.format(Locale("pt", "BR"), "%.1f mi", feet / 5280.0)
            } else {
                if (meters < 1000.0) String.format(Locale("pt", "BR"), "%.0f m", meters)
                else String.format(Locale("pt", "BR"), "%.2f km", meters / 1000.0)
            }
        }
    }

    val reachVerdict = reachability[keyHex]?.toString() ?: "Em observação"
    val signalInfo = heardSignals[keyHex]?.toString() ?: "Sem leitura RF recente"

    val lastSeenLabel = remember(contact?.lastSeen) {
        val ts = contact?.lastSeen ?: 0L
        if (ts <= 0L) {
            "Nunca visto"
        } else {
            val millis = if (ts < 10_000_000_000L) ts * 1000L else ts
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(millis))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NodeBgTop, NodeBgMid, NodeBgBottom)))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                .background(NodeCardBg),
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
                                text = nodeName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$roleLabel · $reachVerdict",
                                style = MaterialTheme.typography.labelMedium,
                                color = NodeTeal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { nav.navigate("chat/$keyHex") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NodeTeal,
                            contentColor = Color(0xFF061316),
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Enviar Mensagem", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { nav.navigate("map") },
                        border = BorderStroke(1.dp, NodeCardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = NodeBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ver no Mapa", color = Color.White)
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NodeCardBg,
                    border = BorderStroke(1.dp, NodeCardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = NodeAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "POSIÇÃO E DISTÂNCIA",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = if (hasCoords) {
                                formatCoordinatesPtBr(lat!!, lon!!)
                            } else {
                                "Coordenadas GPS não informadas por este nó"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "Distância estimada: $distanceLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = NodeTeal,
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NodeCardBg,
                    border = BorderStroke(1.dp, NodeCardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = NodeBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "TELEMETRIA E ROTA",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        DetailLine(label = "Visto por último", value = lastSeenLabel)
                        DetailLine(
                            label = "Saltos configurados",
                            value = contact?.pathLen?.let { "$it salto(s)" } ?: "Não informado",
                        )
                        DetailLine(label = "Sinal / Recepção", value = signalInfo)
                        DetailLine(label = "Chave pública", value = keyHex)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.62f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatCoordinatesPtBr(lat: Double, lon: Double): String {
    val ns = if (lat >= 0.0) "N" else "S"
    val ew = if (lon >= 0.0) "L" else "O"
    return String.format(
        Locale("pt", "BR"),
        "%.6f° %s · %.6f° %s",
        abs(lat),
        ns,
        abs(lon),
        ew,
    )
}

private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2.0) * sin(dLon / 2.0)
    val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    return r * c
}
