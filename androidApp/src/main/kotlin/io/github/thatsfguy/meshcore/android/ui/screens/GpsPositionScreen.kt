package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.presentation.UnitSystem
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val GpsBgTop = Color(0xFF1F1635)
private val GpsBgMid = Color(0xFF3A1D2E)
private val GpsBgBottom = Color(0xFF16131E)
private val GpsCardBg = Color(0xFF231B33).copy(alpha = 0.84f)
private val GpsCardBorder = Color(0xFF9D7BEA).copy(alpha = 0.34f)
private val GpsAccentTeal = Color(0xFF2DD4BF)
private val GpsAccentBlue = Color(0xFF60A5FA)
private val GpsAccentCoral = Color(0xFFFB7185)


@Composable
fun GpsPositionScreen(
    vm: MeshCoreViewModel,
    nav: NavController,
) {
    val selfInfo by vm.selfInfo.collectAsStateWithLifecycle()
    val unitSystem by vm.unitSystem.collectAsStateWithLifecycle()
    val dbContacts by vm.dbContacts.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf("Posição") }
    var headingDeg by remember { mutableStateOf<Float?>(null) }

    val radioLat = selfInfo?.latitude ?: 0.0
    val radioLon = selfInfo?.longitude ?: 0.0
    val hasRadioCoords = radioLat != 0.0 || radioLon != 0.0

    val nearestContactWithCoords = remember(dbContacts, radioLat, radioLon) {
        if (!hasRadioCoords) null
        else dbContacts
            .filter { (it.latitude ?: 0.0) != 0.0 || (it.longitude ?: 0.0) != 0.0 }
            .minByOrNull {
                haversineMeters(radioLat, radioLon, it.latitude ?: 0.0, it.longitude ?: 0.0)
            }
    }

    val distanceLabel = remember(hasRadioCoords, nearestContactWithCoords, unitSystem) {
        if (!hasRadioCoords || nearestContactWithCoords == null) {
            "Sem referência GPS"
        } else {
            val meters = haversineMeters(
                radioLat,
                radioLon,
                nearestContactWithCoords.latitude ?: 0.0,
                nearestContactWithCoords.longitude ?: 0.0,
            )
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

    val freqMhz = selfInfo?.freqKhz?.let { it / 1000.0 }
    val nodeTitle = selfInfo?.name?.takeIf { it.isNotBlank() } ?: "Nó Local"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GpsBgTop, GpsBgMid, GpsBgBottom)))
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { nav.popBackStack() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GpsCardBg),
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
                                text = "GPS e Posição",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = freqMhz?.let { String.format(Locale("pt", "BR"), "%s · %.3f MHz", nodeTitle, it) } ?: nodeTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = GpsAccentTeal,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            headingDeg = if (headingDeg == null) 0f else ((headingDeg!! + 45f) % 360f)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(GpsCardBg),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Atualizar leitura",
                            tint = Color.White,
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GpsCardBg)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Posição", "Mapa").forEach { tab ->
                        val active = selectedTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { selectedTab = tab }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            if (selectedTab == "Mapa") {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = GpsCardBg,
                        border = BorderStroke(1.dp, GpsCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Visualização de Mapa da Rede",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Abra o mapa interativo completo com nós próximos, repetidores e trilhas de rota no estilo Meshcore Brasil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                            Button(
                                onClick = { nav.navigate("map") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GpsAccentCoral,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abrir Mapa Completo")
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = GpsCardBg,
                            border = BorderStroke(1.dp, GpsCardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(144.dp)
                                .clickable { nav.navigate("map") },
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                MiniRadarMapCanvas(
                                    hasFix = hasRadioCoords,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp),
                                ) {
                                    Text(
                                        text = if (hasRadioCoords) "Fixado" else "Sem fixação",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasRadioCoords) GpsAccentTeal else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = GpsCardBg,
                            border = BorderStroke(1.dp, GpsCardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(144.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Rumo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = headingDeg?.let { String.format(Locale("pt", "BR"), "%.0f°", it) } ?: "Sem rumo",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Bússola do dispositivo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.58f),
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
                        CoordinateCard(
                            title = "RÁDIO",
                            subtitle = nodeTitle,
                            coordText = if (hasRadioCoords) formatLatLon(radioLat, radioLon) else "Posição não definida",
                            statusText = if (hasRadioCoords) "Coordenada salva" else "Aguardando GPS do rádio",
                            accent = GpsAccentCoral,
                            modifier = Modifier.weight(1f),
                        )
                        CoordinateCard(
                            title = "TELEFONE",
                            subtitle = "Aparelho local",
                            coordText = if (hasRadioCoords) formatLatLon(radioLat, radioLon) else "Localização indisponível",
                            statusText = if (hasRadioCoords) "Sincronizado" else "Verifique permissão GPS",
                            accent = GpsAccentBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = GpsCardBg,
                        border = BorderStroke(1.dp, GpsCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Distância Entre Nós",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = distanceLabel,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = nearestContactWithCoords?.name?.let { "Nó mais próximo com GPS: $it" }
                                    ?: "Nenhum contato com coordenadas GPS registradas",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = GpsCardBg,
                        border = BorderStroke(1.dp, GpsCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { nav.navigate("settings/radio") },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    tint = GpsAccentCoral,
                                )
                                Column {
                                    Text(
                                        text = "Configurações de GPS e Rádio",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Ajustar política de localização, frequência e telemetria",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.68f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordinateCard(
    title: String,
    subtitle: String,
    coordText: String,
    statusText: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GpsCardBg,
        border = BorderStroke(1.dp, GpsCardBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = coordText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniRadarMapCanvas(
    hasFix: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.52f
        val cy = h * 0.56f

        drawRect(color = Color(0xFF19242E))
        for (i in 1..3) {
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(0f, h * i / 4f),
                end = Offset(w, h * i / 4f),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(w * i / 4f, 0f),
                end = Offset(w * i / 4f, h),
                strokeWidth = 1.dp.toPx(),
            )
        }

        drawCircle(
            color = GpsAccentBlue.copy(alpha = 0.20f),
            radius = 34.dp.toPx(),
            center = Offset(cx, cy),
        )
        drawCircle(
            color = GpsAccentBlue.copy(alpha = 0.55f),
            radius = 34.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = if (hasFix) GpsAccentCoral else Color.White.copy(alpha = 0.6f),
            radius = 7.dp.toPx(),
            center = Offset(cx, cy),
        )
    }
}

private fun formatLatLon(lat: Double, lon: Double): String {
    val ns = if (lat >= 0.0) "N" else "S"
    val ew = if (lon >= 0.0) "L" else "O"
    return String.format(
        Locale("pt", "BR"),
        "%.6f° %s\n%.6f° %s",
        kotlin.math.abs(lat),
        ns,
        kotlin.math.abs(lon),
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
