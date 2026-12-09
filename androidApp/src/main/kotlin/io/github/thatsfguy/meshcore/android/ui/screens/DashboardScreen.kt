package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel
import io.github.thatsfguy.meshcore.engine.EngineState
import io.github.thatsfguy.meshcore.presentation.BatteryLevel
import io.github.thatsfguy.meshcore.presentation.BatteryChemistry
import io.github.thatsfguy.meshcore.presentation.BatteryProfile
import io.github.thatsfguy.meshcore.presentation.RadioFacts
import io.github.thatsfguy.meshcore.util.isPlausiblePosition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private val CairnTealDark = Color(0xFF0A1F1D)
private val CairnTealMid = Color(0xFF102E2B)
private val CairnCardBg = Color(0xFF133330).copy(alpha = 0.88f)
private val CairnCardBorder = Color(0xFF3E756B).copy(alpha = 0.35f)
private val CairnAccentGreen = Color(0xFF34D399)
private val CairnAccentBlue = Color(0xFF38BDF8)

@Composable
fun DashboardScreen(vm: MeshCoreViewModel, nav: NavController) {
    val scope = rememberCoroutineScope()
    val engineState by vm.engineState.collectAsState()
    val selfInfo by vm.selfInfo.collectAsState()
    val deviceInfo by vm.deviceInfo.collectAsState()
    val battery by vm.battery.collectAsState()
    val batteryProfileRevision by vm.batteryProfileRevision.collectAsState()
    val connectionLabel by vm.connectionLabel.collectAsState()
    val contacts by vm.dbContacts.collectAsState()
    val discovered by vm.discovered.collectAsState()
    val conversations by vm.shownConversations.collectAsState()

    val ready = engineState == EngineState.Ready
    val batteryProfile = remember(selfInfo?.publicKeyHex, batteryProfileRevision) {
        selfInfo?.let { vm.batteryProfile(it.publicKeyHex) }
            ?: BatteryProfile.defaults(BatteryChemistry.LI_ION_1S)
    }
    val facts = RadioFacts.of(selfInfo, deviceInfo, battery, batteryProfile)
    val unread = conversations.sumOf { it.unread }
    val located = selfInfo?.let { isPlausiblePosition(it.latitude, it.longitude) } == true

    val dateLabel = remember {
        SimpleDateFormat("EEE, MMM d", Locale("pt", "BR")).format(Date())
    }

    val freqFact = facts.firstOrNull { it.label == "Frequência" }?.value ?: "—"
    val sfFact = facts.firstOrNull { it.label == "Fator de espalhamento" }?.value
    val bwFact = facts.firstOrNull { it.label == "Largura de banda" }?.value
    val crFact = facts.firstOrNull { it.label == "Taxa de codificação" }?.value
    val txFact = facts.firstOrNull { it.label == "Potência de transmissão" }?.value
    val radioParamsLine = listOfNotNull(sfFact, bwFact, crFact).joinToString(" · ").ifBlank {
        "Aguardando configuração"
    }

    val batteryPercent = battery?.let {
        BatteryLevel.percent(it.batteryMillivolts, batteryProfile)
    }
    val batteryStatus = battery?.takeIf { it.batteryMillivolts > 0 }?.let {
        BatteryLevel.label(it.batteryMillivolts, batteryProfile)
    } ?: "—"

    val sunTimes = remember(selfInfo?.latitude, selfInfo?.longitude, located) {
        if (located && selfInfo != null) {
            solarTimesLabel(selfInfo!!.latitude, selfInfo!!.longitude)
        } else {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CairnTealMid, CairnTealDark, Color(0xFF071413))
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                CairnTopHeader(
                    title = "Meshcore Brasil",
                    connected = ready,
                    onSettingsClick = { nav.navigate("settings") },
                )
            }

            item {
                CairnSurfaceCard(onClick = { nav.navigate("settings/identity") }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (ready) {
                                    selfInfo?.name?.takeIf { it.isNotBlank() } ?: "Rádio conectado"
                                } else {
                                    "Sem rádio conectado"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = CairnAccentGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        val firmwareLabel = deviceInfo?.let { info ->
                            info.firmwareVersion?.trim()?.takeIf { it.isNotEmpty() }
                                ?.let { "Firmware $it" }
                                ?: "Firmware não informado · protocolo Companion v${info.firmwareVerCode}"
                        } ?: if (ready) "Firmware não informado" else "Conecte um rádio para iniciar"
                        Text(
                            text = firmwareLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (sunTimes != null) {
                            Text(
                                text = sunTimes,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFBBF24),
                            )
                        }
                    }
                }
            }

            item {
                WeatherForecastCard(
                    latitude = if (located) selfInfo?.latitude else null,
                    longitude = if (located) selfInfo?.longitude else null,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CairnSurfaceCard(
                        modifier = Modifier.weight(1f),
                        onClick = { nav.navigate("settings") },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CairnCardHeader(
                                icon = Icons.Filled.Info,
                                iconTint = CairnAccentGreen,
                                title = "BATERIA",
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = batteryPercent?.let { "$it%" } ?: "—",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = batteryStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CairnAccentGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = battery?.takeIf { it.batteryMillivolts > 0 }?.let {
                                    "${it.batteryMillivolts} mV"
                                } ?: "Sem leitura ainda",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LinearProgressIndicator(
                                progress = { (batteryPercent ?: 0) / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = CairnAccentGreen,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                            )
                        }
                    }

                    CairnSurfaceCard(
                        modifier = Modifier.weight(1f),
                        onClick = { nav.navigate("settings/connection") },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CairnCardHeader(
                                icon = Icons.Filled.Refresh,
                                iconTint = CairnAccentBlue,
                                title = "REDE",
                            )
                            Text(
                                text = connectionLabel?.takeIf { it.isNotBlank() } ?: "Sem enlace",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when (engineState) {
                                    EngineState.Ready -> "Pronto"
                                    EngineState.Connecting -> "Conectando…"
                                    EngineState.Handshaking -> "Negociando…"
                                    else -> "Desconectado"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ready) CairnAccentGreen else Color.White.copy(alpha = 0.7f),
                            )
                            Text(
                                text = if (ready) "Sessão ativa" else "Toque para conectar",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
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
                    CairnSurfaceCard(
                        modifier = Modifier.weight(1f),
                        onClick = { nav.navigate("settings/radio") },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CairnCardHeader(
                                icon = Icons.Filled.Info,
                                iconTint = Color(0xFFF59E0B),
                                title = "RÁDIO",
                            )
                            Text(
                                text = freqFact,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = radioParamsLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = txFact ?: "TX —",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                    }

                    CairnSurfaceCard(
                        modifier = Modifier.weight(1f),
                        onClick = { nav.navigate("map") },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CairnCardHeader(
                                icon = Icons.Filled.LocationOn,
                                iconTint = CairnAccentGreen,
                                title = "GPS",
                            )
                            Text(
                                text = if (located) "Fixado" else "Sem fix",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (located && selfInfo != null) {
                                    String.format(Locale.US, "%.4f, %.4f", selfInfo!!.latitude, selfInfo!!.longitude)
                                } else {
                                    "Sem posição válida"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Ver no mapa",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CairnSurfaceCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { nav.navigate("nodes") },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CairnCardHeader(
                                icon = Icons.Filled.Person,
                                iconTint = CairnAccentBlue,
                                title = "NÓS",
                            )
                            Text(
                                text = (contacts.size + discovered.size).toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = if (discovered.isEmpty()) {
                                    "${contacts.size} salvos"
                                } else {
                                    "${contacts.size} salvos · ${discovered.size} novos"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    CairnSurfaceCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { nav.navigate("chats") },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CairnCardHeader(
                                    icon = Icons.Filled.Email,
                                    iconTint = CairnAccentBlue,
                                    title = "CHATS",
                                )
                                if (unread > 0) {
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xFF2563EB), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = unread.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }

                            val previews = conversations.take(2)
                            if (previews.isEmpty()) {
                                Text(
                                    text = "Sem conversas",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.75f),
                                )
                            } else {
                                previews.forEach { conv ->
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CairnAccentBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = conv.subtitle.ifBlank { "Sem mensagens" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Refresh,
                        iconBg = Color(0xFF6366F1),
                        title = "Enviar Anúncio",
                        subtitle = "Anunciar nó na malha",
                        onClick = { vm.sendSelfAdvert(flood = true) },
                    )
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Person,
                        iconBg = Color(0xFF2563EB),
                        title = "Buscar Nós",
                        subtitle = "Descobrir nós próximos",
                        onClick = { scope.launch { vm.discoverNodes() } },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Info,
                        iconBg = Color(0xFF10B981),
                        title = "Saúde da Rede",
                        subtitle = "Repetidoras ouvidas",
                        onClick = { nav.navigate(HEARD_REPEATS_ROUTE) },
                    )
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.LocationOn,
                        iconBg = Color(0xFF22C55E),
                        title = "Localização",
                        subtitle = "Mapa e coordenadas",
                        onClick = { nav.navigate("map") },
                    )
                }
            }

            item {
                CairnSurfaceCard(onClick = { nav.navigate(TRAFFIC_ROUTE) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Tráfego e Ferramentas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Pacotes · Rotas · Repetidoras · Mapa",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.5f),
                        )
                    }
                }
            }

            item {
                CairnSurfaceCard {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        LocalRadioConsole(vm, engineState, deviceInfo?.firmwareVerCode)
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun CairnTopHeader(
    title: String,
    connected: Boolean,
    onSettingsClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(CairnCardBg, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(
                        if (connected) CairnAccentGreen else Color.White.copy(alpha = 0.35f),
                        CircleShape,
                    ),
            )
        }

        Surface(
            color = CairnCardBg,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, CairnCardBorder),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier
                .size(40.dp)
                .background(CairnCardBg, CircleShape),
        ) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = "Configurações",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CairnSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        color = CairnCardBg,
        border = BorderStroke(1.dp, CairnCardBorder),
        content = content,
    )
}

@Composable
private fun CairnCardHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    CairnSurfaceCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(iconBg, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WeatherForecastCard(latitude: Double?, longitude: Double?) {
    var refreshCount by remember(latitude, longitude) { mutableStateOf(0) }
    var forecast by remember(latitude, longitude) { mutableStateOf<WeatherForecast?>(null) }
    var loading by remember(latitude, longitude) { mutableStateOf(false) }
    var failed by remember(latitude, longitude) { mutableStateOf(false) }

    LaunchedEffect(latitude, longitude, refreshCount) {
        val lat = latitude
        val lon = longitude
        if (lat == null || lon == null) {
            forecast = null
            loading = false
            failed = false
        } else {
            loading = true
            failed = false
            forecast = null
            val loaded = try {
                WeatherForecastApi.fetch(lat, lon, forceRefresh = refreshCount > 0)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            forecast = loaded
            failed = loaded == null
            loading = false
        }
    }

    CairnSurfaceCard(
        onClick = {
            if (latitude != null && longitude != null && !loading) refreshCount += 1
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CairnCardHeader(
                    icon = Icons.Filled.LocationOn,
                    iconTint = CairnAccentBlue,
                    title = "PREVISÃO DO TEMPO",
                )
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Toque para atualizar a previsão",
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp),
                )
            }

            when {
                latitude == null || longitude == null -> Text(
                    "Sem coordenadas GPS válidas no nó",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
                loading -> Text(
                    "Consultando a previsão para o local do nó…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
                forecast != null -> {
                    val weather = forecast!!
                    val details = buildList {
                        weather.minimumCelsius?.let { add("Mín. ${it.roundToInt()}°") }
                        weather.maximumCelsius?.let { add("Máx. ${it.roundToInt()}°") }
                        weather.precipitationChancePercent?.let { add("Chuva $it%") }
                        weather.windSpeedKmh?.let { add("Vento ${it.roundToInt()} km/h") }
                    }.joinToString(" · ")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = weatherEmoji(weather.weatherCode),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = weatherDescription(weather.weatherCode),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = details.ifBlank { "Previsão do dia" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${weather.temperatureCelsius.roundToInt()}°C",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    Text(
                        "GPS do nó · Open-Meteo · toque para atualizar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.58f),
                    )
                }
                failed -> Text(
                    "Previsão indisponível. Toque para tentar novamente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }
    }
}

private fun solarTimesLabel(lat: Double, lon: Double): String? {
    return runCatching {
        val now = Date()
        val cal = java.util.Calendar.getInstance().apply { time = now }
        val dayOfYear = cal.get(java.util.Calendar.DAY_OF_YEAR)
        val offsetHours = cal.get(java.util.Calendar.ZONE_OFFSET) / 3_600_000.0 +
            cal.get(java.util.Calendar.DST_OFFSET) / 3_600_000.0

        fun sunEvent(isSunrise: Boolean): String? {
            val zenith = Math.toRadians(90.833)
            val lngHour = lon / 15.0
            val t = dayOfYear + ((if (isSunrise) 6.0 else 18.0) - lngHour) / 24.0
            val m = (0.9856 * t) - 3.289
            var l = m + (1.916 * sin(Math.toRadians(m))) + (0.020 * sin(Math.toRadians(2 * m))) + 282.634
            l = ((l % 360.0) + 360.0) % 360.0
            var ra = Math.toDegrees(kotlin.math.atan(0.91764 * tan(Math.toRadians(l))))
            ra = ((ra % 360.0) + 360.0) % 360.0
            val lQuadrant = floor(l / 90.0) * 90.0
            val raQuadrant = floor(ra / 90.0) * 90.0
            ra = (ra + (lQuadrant - raQuadrant)) / 15.0

            val sinDec = 0.39782 * sin(Math.toRadians(l))
            val cosDec = cos(kotlin.math.asin(sinDec))
            val cosH = (cos(zenith) - (sinDec * sin(Math.toRadians(lat)))) /
                (cosDec * cos(Math.toRadians(lat)))
            if (cosH > 1.0 || cosH < -1.0) return null

            val hDeg = if (isSunrise) 360.0 - Math.toDegrees(acos(cosH)) else Math.toDegrees(acos(cosH))
            val h = hDeg / 15.0
            val ut = ((h + ra - (0.06571 * t) - 6.622) - lngHour + offsetHours + 24.0) % 24.0
            val hh = floor(ut).toInt()
            val mm = ((ut - hh) * 60.0).toInt().coerceIn(0, 59)
            return String.format(Locale.US, "%02d:%02d", hh, mm)
        }

        val rise = sunEvent(true) ?: return null
        val set = sunEvent(false) ?: return null
        "☀ $rise   🌅 $set"
    }.getOrNull()
}
