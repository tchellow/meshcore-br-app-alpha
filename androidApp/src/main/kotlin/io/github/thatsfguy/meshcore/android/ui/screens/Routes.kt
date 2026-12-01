package io.github.thatsfguy.meshcore.android.ui.screens

const val CONVERSATION_ROUTE: String = "conversation/{kind}/{peer}"

fun conversationRoute(kind: String, peerKey: String): String = "conversation/$kind/$peerKey"

/** "Who repeats me" — declared by the NavHost, navigated to from Nodes. */
const val HEARD_REPEATS_ROUTE: String = "repeats"

/** Dedicated tab for live/last packet traffic and route map. */
const val TRAFFIC_ROUTE: String = "traffic"

/** Tela dedicada de GPS e posição no estilo Cairn. */
const val GPS_POSITION_ROUTE: String = "gps_position"

/** Tela dedicada de detalhe do nó no estilo Cairn. */
const val NODE_DETAIL_ROUTE: String = "node_detail/{keyHex}"

/** Tela dedicada de lista de nós no estilo Cairn. */
const val CAIRN_NODES_ROUTE: String = "cairn_nodes"

/** Tela dedicada de conversa no estilo Cairn. */
const val CAIRN_CHAT_ROUTE: String = "cairn_chat/{kind}/{peerKey}"
