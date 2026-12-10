package io.github.thatsfguy.meshcore.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.thatsfguy.meshcore.android.R
import io.github.thatsfguy.meshcore.android.ui.MeshCoreViewModel

/**
 * About — PARITY.md §10 (`AboutScreen`, `ChangeLogScreen`).
 *
 * Small, but it is the one place the app's actual promises are written
 * down for the person using it rather than for whoever reads the repo.
 * The claims here are testable ones (no accounts, no analytics, one
 * outbound connection) — not slogans — because a security claim a user
 * can't check is just marketing.
 */
@Composable
fun AboutSection(vm: MeshCoreViewModel) {
    val context = LocalContext.current
    var changelog by remember { mutableStateOf(false) }
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()
    }

    Text("MeshCore BR Alpha", style = MaterialTheme.typography.titleSmall)
    HintText(
        "Protótipo de testes da comunidade MeshCore Brasil, não oficial — " +
            "baseado no MeshCore Hardened (thatSFguy), licença AGPL-3.0.",
    )
    HintText(stringResource(R.string.about_version, version ?: stringResource(R.string.about_version_unknown)))
    Spacer(Modifier.height(8.dp))
    HintText(stringResource(R.string.about_intro))
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.about_scope_title), style = MaterialTheme.typography.labelLarge)
    for (line in listOf(
        stringResource(R.string.about_internet),
        stringResource(R.string.about_storage),
        stringResource(R.string.about_channels),
        stringResource(R.string.about_adverts),
        stringResource(R.string.about_secrets),
        stringResource(R.string.about_hardened),
    )) {
        Text(line, style = MaterialTheme.typography.bodySmall)
    }

    Spacer(Modifier.height(8.dp))
    ButtonFlowRow {
        TextButton(onClick = { changelog = true }) { Text(stringResource(R.string.about_news)) }
    }

    if (changelog) {
        AlertDialog(
            onDismissRequest = { changelog = false },
            title = { Text(stringResource(R.string.about_news)) },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    for ((release, notes) in CHANGELOG) {
                        Text(release, style = MaterialTheme.typography.labelLarge)
                        for (note in notes) {
                            Text("• $note", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { changelog = false }) { Text(stringResource(R.string.about_close)) } },
        )
    }
}

/**
 * Release notes, newest first.
 *
 * Kept in the app rather than pointed at a URL: the whole premise is
 * that this thing works with no network, and a changelog behind a link
 * is a changelog you can't read in the field.
 */
private val CHANGELOG: List<Pair<String, List<String>>> = listOf(
    "0.12.3" to listOf(
        "O mapa de trajetória enquadra os pontos disponíveis sem repetir o mundo. Pacotes RX têm " +
            "descrições por tipo, barras de RSSI, SNR e conteúdo de canal quando realmente disponível.",
        "Compartilhe metadados RX em CSV ou JSON sem mensagens nem segredos; pause ou limpe a " +
            "captura com confirmação. As medições usam até 300 pacotes e distinguem rotas desconhecidas. " +
            "Ao trocar de conexão, o histórico de tráfego é reiniciado para não misturar rádios.",
        "A conexão mostra a identidade, o tempo conectado, QR de compartilhamento e RSSI Bluetooth " +
            "quando disponível. Leituras não informadas aparecem como indisponíveis.",
        "Mais detalhes reúne sinal, caminhos, permissões e consulta de localização. A região individual " +
            "e o envio de CLI remota ainda não estão disponíveis; o mapa acompanha a posição anunciada.",
        "Repetidoras têm tela Anúncio e teste Ping direto com RTT e SNR nos dois sentidos quando " +
            "respondem. Respostas sem identificação não confirmam o anúncio; o Ping não distingue " +
            "todos os erros de timeout e pode alcançar outro nó com hash igual.",
        "Rádio apresenta ruído e sinal em cards separados; notificações e ícone temático usam a " +
            "silhueta monocromática do logo do aplicativo. " +
            "Sobre está em português e Novidades permite rolagem.",
        "O banco existente separa mensagens pela chave pública do rádio. A troca de conexão não usa " +
            "a identidade anterior, e uma leitura incompleta de canais não apaga seu histórico. " +
            "Duplicatas ainda são filtradas enquanto a mensagem original estiver armazenada; uma mensagem " +
            "apagada pode reaparecer se for reenviada pelo rádio.",
        "O usuário informou que os testes realizados por ele estão OK; as últimas alterações no " +
            "isolamento de tráfego e no ícone ainda não foram validadas em aparelho ou rádio real. " +
            "Histórico já apagado não pode ser recuperado por esta atualização. A retenção e a exclusão " +
            "de um canal continuam removendo mensagens conforme a configuração existente.",
    ),
    "0.12.2" to listOf(
        "Meu nó agora é Dashboard: previsão acima de bateria e rede, e cards de Nós e Chats alinhados.",
        "Console do rádio local disponível com protocolo Companion 14+ (firmware oficial 1.18.0+); " +
            "comandos sensíveis são protegidos e uma resposta não recebida exige reconexão.",
        "Tráfego: gráfico RSSI/SNR dos últimos 60 segundos e mapa do trajeto recebido quando disponível; " +
            "setas animadas ligam apenas saltos adjacentes localizados, sem preencher lacunas.",
        "O gráfico avança a cada segundo, mostra mínimos e máximos e indica ausência de pacote RX " +
            "sem inventar medições de 0 dBm ou 0 dB.",
        "O último pacote enviado tem card próprio; seu sinal e trajeto efetivo ficam como indisponíveis " +
            "quando não informados pelo rádio.",
        "Compatibilidade com MeshCore 1.9.0: ajuda inclui advert.loc e comandos GPS comuns " +
        "(gps, gps once, gps period, gps fix, gps setloc; gps guard quando compilado).",
        "Configurações de repetidoras e sensores definem ro.password em campo mascarado e só de gravação; " +
            "o login respeita a permissão do nó.",
        "adc.multiplier, ble.name e buzzer são comandos locais do companion; o console exige protocolo 14+.",
        "O firmware mantém gps advert por compatibilidade. Telemetria segue sob demanda, " +
            "sem push ou mDNS no app; TCP segue manual.",
        "Os demais recursos de placas, rádio, sensores, telas e LEDs são do firmware, não do app.",
        "As alterações desta versão não foram testadas com rádio real; console local, trajetos " +
            "animados e gráfico com tráfego recebido ainda precisam de validação em hardware.",
    ),
    "0.12.1" to listOf(
        "A detecção de \"comando não suportado\" do firmware voltou a funcionar, inclusive na atualização de firmware.",
        "Acentos corrompidos nos textos foram corrigidos.",
        "Restaurar um backup não mostra mais um aviso falso sobre o Keystore.",
        "Tradução revisada: frases que misturavam inglês e português foram reescritas.",
    ),
    "0.12.0" to listOf(
        "Primeira versão MeshCore BR Alpha: protótipo da comunidade MeshCore Brasil, não oficial.",
        "Interface em português, painel, tráfego de pacotes e espectro, tráfego no mapa.",
        "Telas novas de chat, nós e detalhe do nó; posição GPS; perfil de bateria.",
        "Registro de falhas para enviar ao suporte; links da comunidade.",
        "Previsão do tempo para a posição de um nó (consulta api.open-meteo.com).",
    ),
    "0.11.4" to listOf(
        "Conversas e mensagens seguem a ordem de chegada, evitando que o relógio adiantado de um nó altere sua posição.",
        "Mensagem privada: se a aceitação se perder, a outra pessoa pode solicitar novamente e você pode aceitar outra vez.",
    ),
    "0.11.3" to listOf(
        "Rádios ESP32 (T-LoRa, Heltec, T-Beam) não ficam mais presos na conexão: o aplicativo usa o PIN quando necessário e verifica a criptografia do enlace.",
        "PIN incorreto, pareamento cancelado ou esquecido pelo rádio agora são informados.",
    ),
    "0.11.2" to listOf(
        "Mensagens de um canal excluído não aparecem mais no próximo canal que ocupar seu espaço. Excluir remove o histórico; renomear mantendo a chave o preserva.",
        "As opções de silenciar e fixar não passam mais para o próximo canal no mesmo espaço.",
    ),
    "0.11.1" to listOf(
        "Renomear um contato não impede mais suas atualizações: o rádio ignorava anúncios após receber o horário do celular.",
        "Mensagens de um nó com relógio reiniciado eram excluídas ao chegar. A retenção agora usa o horário de chegada ao celular.",
        "Um código de configuração não é mais indicado como aplicado quando o rádio o recusa.",
        "As configurações de repetidor preservam quebras de linha no texto do proprietário e enviam números inteiros nos valores de encaminhamento.",
        "O rastreamento posiciona cada salto usando o tamanho informado na resposta.",
        "A exportação de nós em GPX foi removida.",
    ),
    "0.11.0" to listOf(
        "Modo simples: somente conversas e configurações para quem precisa apenas do canal de um grupo; não altera configurações.",
        "Links meshcore:// de outros aplicativos abrem a mesma confirmação de um QR Code. Códigos de contato de outros aplicativos agora são adicionados.",
        "Mantenha uma mensagem de canal pressionada e escolha “Mensagem privada” para solicitar uma conversa. Ao aceitar, ambos os celulares adicionam o contato.",
        "A lista de nós mostra se a comunicação é bidirecional, se o nó ouviu você, se apenas foi ouvido ou se ainda não respondeu.",
        "Nós distantes sem sinal de que ouviram você ficam recolhidos; antes de adicioná-los há confirmação, e pessoas e sensores têm um botão de consulta.",
    ),
    "0.10.17" to listOf(
        "Reconecta automaticamente quando o serviço Bluetooth do celular é reiniciado, em vez de mostrar " +
            "\"conectado\" enquanto nenhuma comunicação é possível.",
        "Encerra a conexão imediatamente quando o Bluetooth é desligado.",
        "Corrige o ciclo de falhas quando o Android reinicia o aplicativo em segundo plano e " +
            "impede a execução de um serviço em primeiro plano.",
    ),
    "0.10.16" to listOf(
        "Configurações → Rádio mostra o nível de ruído do rádio, o sinal do último pacote e a quantidade de pacotes " +
            "recebidos, consultados a cada 2 segundos sem consumir tempo de transmissão.",
        "Permite testar um repetidor ou servidor de sala pela tela de detalhes, verificando a conexão direta e o " +
            "sinal em cada sentido.",
        "Balões de mensagens retransmitidas dizem \"último salto\", pois esse SNR é o do último repetidor, " +
            "e não o do remetente. Mensagens de canal na fila mantêm seu SNR.",
        "Repetidores detectados mostram a distância, a lista é ordenada do mais próximo ao mais distante, e a seção de nós ouvidos " +
            "segue essa ordenação.",
        "Nomes longos de canais permanecem em uma única linha na barra superior, em vez de exibir apenas \"#\".",
    ),
    "0.10.15" to listOf(
        "A telemetria consulta primeiro, sem fazer login, evitando o envio da senha salva a cada tentativa. " +
            "Um nó responde a qualquer rádio que já tenha feito login nele.",
        "Se um nó não responder, o aplicativo corrige a rota e tenta novamente, primeiro com uma " +
            "consulta sem senha e depois com a senha salva.",
    ),
    "0.10.14" to listOf(
        "A telemetria voltou a mostrar a bateria. As respostas eram lidas com deslocamento de um byte, transformando a " +
            "tensão em \"Digital out\" e adicionando uma entrada inexistente \"Digital in 0\".",
        "A telemetria de repetidores, salas ou sensores faz login primeiro, usando a senha salva ou uma senha " +
            "em branco, pois esses dispositivos só respondem a quem já fez login.",
        "As leituras da bateria mostram uma porcentagem estimada, baseada no indicador exibido na própria " +
            "tela do rádio (3,0 V a 4,2 V). Fora da faixa de uma célula de lítio, somente a tensão é exibida.",
        "A telemetria dos sensores de umidade do solo não é mais interrompida após a leitura de umidade.",
        "Os campos de busca agora têm um ✕ para limpar o conteúdo.",
    ),
    "0.10.13" to listOf(
        "Ao tocar em uma sala, você faz login e ela é aberta. Uma sala recebe publicações somente de pessoas que fizeram login e " +
            "envia novas publicações somente para essas pessoas.",
        "A tela de login da sala informa que muitas salas mantêm a senha padrão \"hello\". Quando uma sala é aberta " +
            "sem login, isso é informado acima da caixa de mensagem.",
        "Ao entrar com a senha da sala, o status exibido é MEMBER e você pode publicar, em vez de ficar em modo somente leitura. " +
            "Administradores encontram as ferramentas da sala no menu → Gerenciar sala…",
        "Salas e sensores passam a oferecer Regiões, Encaminhamento de pacotes e os comandos repeat, flood.max e region: ambos encaminham pacotes, a menos que repeat esteja desativado.",
    ),
    "0.10.12" to listOf(
        "Somente canais do tipo hashtag exibem #. Canais públicos mostram um globo e canais privados, um cadeado, definidos " +
            "pela chave, não pelo nome. Os nomes são exibidos conforme foram salvos.",
        "O subtítulo de uma conversa informa quem pode lê-la: Público, Hashtag (qualquer pessoa pode ler) ou " +
            "Privado (não seguro).",
        "Ao adicionar um canal, são oferecidas as opções Público, Criar privado, Entrar em privado e Hashtag, cada uma com sua explicação. " +
            "Um canal privado não pode receber um nome como #x, pois isso fazia com que ele se tornasse o canal público #x.",
    ),
    "0.10.11" to listOf(
        "Políticas da mesh → O escopo global do Flood é salvo no rádio como região padrão e permanece " +
            "mesmo após reinicializações. A tela mostra o que está salvo no rádio.",
        "Limpar agora significa não usar região. Antes, a região padrão salva no rádio permanecia ativa, enquanto " +
            "a tela indicava escopo global.",
        "Os próprios anúncios Flood do rádio agora também incluem a região. Uma região definida em uma versão anterior " +
            "é salva no rádio caso ele ainda não tenha uma.",
    ),
    "0.10.10" to listOf(
        "Como convidado, o painel do repetidor mostra o Estado e um cartão para solicitar informações do proprietário e as " +
            "regiões que ele retransmite por Flood. Configurações, Regiões e Ajuda dos comandos são exclusivas do administrador: o repetidor " +
            "executa comandos de texto somente para administradores, inclusive comandos de leitura.",
        "As informações do proprietário e as regiões só são solicitadas quando você toca em Consultar nó. A consulta de regiões exige uma " +
            "rota direta salva e lista somente as regiões retransmitidas pelo repetidor.",
        "Uma senha em branco permite usar o nível de acesso que o repetidor tem registrado para o seu rádio, inclusive o de " +
            "administrador. Sair do aplicativo não altera essa condição.",
    ),
    "0.10.9" to listOf(
        "Toque ou mantenha pressionado um nó detectado, mas ainda não adicionado, para abrir uma tela com informações como as de um contato: chave, " +
            "localização, horário da última detecção e saltos. A opção Adicionar abre a tela completa do contato.",
        "No menu da lista de Nós → \"Ocultar nós não adicionados\", você pode ocultar novos nós e seus indicadores na aba; " +
            "a lista informa quantos estão ocultos e oferece um botão para exibi-los.",
        "Políticas da mesh → Regiões exibe os nomes sem '#', que é interpretado como parte do nome. " +
            "A região em si não é alterada.",
    ),
    "0.10.8" to listOf(
        "Um código de configurações da mesh pode incluir a árvore de regiões de uma área (por exemplo, midwest › mi › west › grr) " +
            "e uma região padrão. Ao ler o código, todos os níveis são oferecidos, com a região padrão pré-selecionada.",
        "Quando lido nas configurações de um repetidor, o código mostra somente o que seria alterado nele e " +
            "permite gravar as regiões. Ler o mesmo código novamente não envia nada, e uma região configurada para " +
            "recusar Flood continua com essa configuração.",
        "Uma árvore inválida é recusada e exibida; a região padrão continua sendo aplicada. " +
            "Versões anteriores do aplicativo usam a região padrão.",
        "O gerador web cria a árvore e seleciona uma região padrão. Também pode gravar ambas em um " +
            "repetidor por USB (firmware 1.16 ou superior).",
    ),
    "0.10.7" to listOf(
        "A tela Regiões não exibe mais \"Retransmitir tudo\" quando a resposta do repetidor é perdida; " +
            "um limite de saltos não consultado indica essa condição.",
        "Uma consulta sem resposta ao repetidor é repetida até três vezes. Comandos " +
            "que alteram configurações continuam sendo enviados apenas uma vez.",
        "A resposta do repetidor é associada à consulta pelo seu formato, evitando que uma resposta atrasada seja " +
            "interpretada como resposta à consulta seguinte.",
        "Os comandos de administração são enviados um de cada vez, inclusive os comandos de alteração das configurações do repetidor.",
    ),
    "0.10.6" to listOf(
        "A tela Regiões do repetidor lê as regiões realmente configuradas nele, organizadas em árvore, em vez " +
            "de informar que a resposta do nó não foi reconhecida.",
        "O escopo padrão agora é lido corretamente; antes, aparecia como desconhecido em todos os nós.",
        "\"Tráfego sem identificação (*)\" indica se o repetidor retransmite pacotes sem " +
            "região, e o administrador pode recusá-los.",
        "A lista de regiões informa quando foi cortada devido ao limite de tamanho da resposta do nó.",
        "Toque em uma região para defini-la como padrão ou inicial, adicionar uma região subordinada ou alterá-la. A região nova " +
            "tem sua região superior selecionada na árvore, sem necessidade de digitá-la.",
        "O tráfego sem identificação possui um único controle: retransmitir tudo, retransmitir somente nas proximidades (com limite de saltos, no " +
            "firmware 1.16 ou superior) ou recusar.",
        "Ao ler um código de configurações da mesh que identifica uma região, o aplicativo oferece defini-la, com uma opção própria " +
            "de seleção. Uma região cujo nome não esteja em letras minúsculas e no formato válido é recusada, sem ser reescrita.",
        "Configurações → Rádio → \"Compartilhar estas configurações…\" exibe as configurações deste rádio em formato de código.",
        "Sua região é mantida quando o aplicativo é reiniciado; antes, ela era perdida na reinicialização seguinte do rádio.",
        "O gerador web de QR Code converte o nome da região para letras minúsculas e recusa nomes que o aplicativo também recusaria.",
    ),
    "0.10.5" to listOf(
        "Os nós detectados, mas não adicionados, mostram a distância: \"direto\", \"1 salto\" ou " +
            "\"N saltos\", indicando o menor número de saltos percorrido por seus anúncios.",
        "O nível de sinal é exibido somente ao lado de \"direto\". Quando o anúncio é retransmitido, a medição corresponde " +
            "ao último repetidor, e não ao próprio nó.",
    ),
    "0.10.4" to listOf(
        "Contatos, inclusive os favoritos, podiam desaparecer do aplicativo enquanto ainda estavam no rádio: " +
            "a adição de vários nós em sequência podia fazer uma leitura parcial da lista de contatos " +
            "ser interpretada como uma lista completa. Agora, a leitura só é considerada completa quando " +
            "retorna a mesma quantidade de contatos que o rádio informa armazenar.",
        "Nós adicionados em sequência agora aparecem corretamente: um nó adicionado no mesmo segundo que o " +
            "anterior podia chegar ao rádio, mas não ao aplicativo.",
        "Os repetidores detectados mostram por que vale a pena adicioná-los: \"retransmitiu N mensagens suas " +
            "recebidas\" (3 ou mais em uma semana) e \"detectado diretamente\". Esses aparecem primeiro.",
        "Mesmo com a adição automática de repetidores do rádio desativada, duas novas opções permitem adicionar automaticamente os mais úteis: " +
            "os que retransmitiram suas mensagens e os detectados diretamente. Por padrão, " +
            "essas opções ficam desativadas.",
        "A contagem de retransmissões considera toda a rota. Assim, um repetidor distante em uma rota Flood movimentada pode " +
            "ser considerado relevante; a detecção direta é um indicador mais rigoroso para identificar nós vizinhos.",
        "Um nome iniciado por emoji exibe sua inicial no círculo do avatar, em vez do caractere \"�\".",
        "A busca nas telas Nós ou Conversas é mantida depois de abrir um resultado e voltar.",
    ),
    "0.10.3" to listOf(
        "O celular não fica mais em silêncio quando o aplicativo é minimizado durante uma conversa. Antes, a conversa " +
            "que estava aberta por último era considerada lida mesmo com a tela desligada, fazendo com que suas " +
            "mensagens não emitissem som nem fossem contabilizadas como não lidas.",
        "Enquanto você está visualizando uma conversa, ela continua sem emitir notificações; ao voltar para ela, " +
            "a notificação é removida.",
        "O registro de diagnóstico armazena cada decisão de notificação, mas nunca o conteúdo das mensagens.",
    ),
    "0.10.2" to listOf(
        "O ícone do aplicativo não exibe mais um indicador permanentemente. Antes, a notificação de conexão contínua " +
            "também era contabilizada, fazendo com que o indicador nunca desaparecesse; agora, somente as mensagens exibem " +
            "um indicador no ícone.",
    ),
    "0.10.1" to listOf(
        "O texto agora respeita o tamanho definido no celular. O aplicativo utilizava uma escala de fontes reduzida — o texto principal " +
            "tinha 14 sp, enquanto outros aplicativos usam 16 — e por isso parecia menor que o restante, independentemente da configuração do sistema. " +
            "Agora são utilizados os tamanhos padrão do Android.",
        "Uma mensagem recebida enquanto o aplicativo estava em segundo plano agora aparece quando você retorna, " +
            "em vez de ser perdida. (PR #4, de Verlintas.)",
    ),
    "0.10.0" to listOf(
        "Um repetidor que não responde é consultado novamente. Os comandos enviados a um repetidor não possuem " +
            "confirmação de entrega. Por isso, uma resposta perdida parecia indicar que o comando também havia sido perdido, e uma atualização de firmware " +
            "poderia ficar parada aguardando uma resposta de versão.",
        "board e ver são consultados novamente após 10 segundos sem resposta, por até três vezes. " +
            "start ota é reenviado apenas uma vez: uma segunda execução retorna \"Erro\" quando a primeira " +
            "foi concluída, e agora o aplicativo informa isso em vez de indicar uma recusa.",
        "A aba Novos foi removida: um nó detectado pelo rádio, mas ainda não adicionado, aparece no início da " +
            "aba correspondente ao seu tipo, na seção \"Ouvidos, não adicionados\", e cada aba exibe uma contagem. " +
            "Com a adição automática ativada, ele não aparece nessa lista; quando é adicionado, deixa de ser exibido ali.",
    ),
    "0.9.8" to listOf(
        "As atualizações de firmware agora distinguem os dois bootloaders nRF52, pois eles apresentam falhas de " +
            "formas opostas. Depois que uma atualização começa, o firmware antigo é apagado. Ao reiniciar, " +
            "o bootloader padrão da Adafruit aparece como uma unidade USB, enquanto o OTAFIX retorna ao " +
            "modo de atualização por Bluetooth.",
        "Um nó com bootloader padrão nunca é reiniciado depois que seu firmware é apagado, nem " +
            "recebe uma nova tentativa: ele rejeita qualquer atualização até ser reiniciado. O aplicativo informa que é necessário usar " +
            "um cabo USB, em vez de tentar atualizá-lo sem ele.",
        "Um nó com OTAFIX se recupera sozinho: se uma transferência falhar no meio do processo, ela é reiniciada e " +
            "tentada novamente, por até duas vezes. Esse comportamento foi testado desligando o Bluetooth durante a atualização.",
        "\"Tentar novamente\" aparece somente quando pode funcionar, e a opção \"Tentar novamente mais devagar\" foi removida. " +
            "Cada mensagem de falha informa o comportamento correspondente àquele bootloader.",
        "Correção: uma atualização podia ficar travada indefinidamente em \"Solicitando que o rádio reinicie no modo de atualização " +
            "modo\" — o aplicativo se reconectava antes que o celular encerrasse a conexão anterior.",
        "O comando start ota não registrava o endereço Bluetooth do nó e frequentemente identificava como " +
            "estando \"sem anúncio\" um nó que estava anunciando: desde a versão 0.8.1, o console armazenava respostas com " +
            "os endereços ocultos, e o endereço era recuperado dessa resposta. Agora, somente os segredos " +
            "são ocultados, permitindo que a próxima atualização encontre o nó imediatamente.",
        "Correções: um comando start ota sem resposta de uma tentativa anterior bloqueava a próxima; os bootloaders OTAFIX " +
            "não eram reconhecidos pelo nome; uma busca era encerrada enquanto o Bluetooth ainda estava " +
            "iniciando; a taxa de transferência registrada incluía o tempo da busca.",
        "Uma atualização concluída não interfere mais na seguinte, e a versão exibida para um nó " +
            "agora corresponde ao firmware em execução, e não à versão anterior à última gravação.",
    ),
    "0.9.7" to listOf(
        "A lista de contatos agora permanece sincronizada com o rádio. Quando o rádio remove um contato " +
            "para liberar espaço, o aplicativo também o remove — inclusive quando isso acontece sem o celular " +
            "conectado, pois essas remoções são identificadas na próxima conexão.",
        "Um nó para o qual você iniciou uma atualização de firmware é mantido na lista: o endereço " +
            "Bluetooth registrado permite localizar novamente um nó preso no bootloader. " +
            "As conversas são sempre preservadas.",
        "Agora é possível adicionar um nó pela aba Novos. Antes, isso não funcionava: o botão enviava ao rádio uma " +
            "cópia do anúncio que ele não conseguia ler e atribuía a falha à assinatura.",
        "Nós rejeitados pelo rádio não são mais adicionados à lista de contatos sem autorização. Desde o firmware " +
            "1.12, o rádio anuncia um nó rejeitado no formato de um registro de contato, e " +
            "o aplicativo o interpretava como um contato; agora, consulta o rádio.",
        "Quando a memória do rádio está cheia, essa informação é exibida na aba Novos e também quando uma adição é recusada.",
        "\"Sincronizar contatos\" foi removido dos menus Nós e Mapa: essa opção nunca removia nada " +
            "que pudesse ser visto, e sua função agora é executada automaticamente.",
        "As configurações de adição automática agora informam que os favoritos nunca são sobrescritos.",
    ),
    "0.9.6" to listOf(
        "As conversas agora informam em que dia uma mensagem foi enviada. Antes, o balão mostrava apenas o horário, " +
            "sem nenhuma outra indicação. Assim, ao abrir uma conversa, não havia como distinguir uma mensagem desta manhã " +
            "de outra enviada três semanas antes. Os dias agora são separados por títulos: Hoje, Ontem, " +
            "o dia da semana para os últimos seis dias e a data completa para períodos anteriores.",
        "O título utiliza o horário do remetente, pois é esse horário que o balão abaixo " +
            "exibe e que determina a ordenação da conversa.",
        "O período de exibição do dia da semana termina em seis dias: há sete dias, o dia da semana é igual ao de hoje, então " +
            "essa mensagem passa a exibir a data completa. Mensagens com horário futuro também mostram a data, " +
            "em vez de serem apresentadas como se fossem de um dia conhecido.",
        "A mensagem mais antiga exibida na tela sempre recebe um título — o início do histórico rolável é " +
            "justamente onde é mais difícil identificar o contexto das mensagens.",
        "Enviar duas vezes os mesmos bytes de um datagrama não produz efeito: um datagrama não possui horário, " +
            "portanto, um tipo e conteúdo idênticos geram um pacote que a mesh descarta por já ter sido " +
            "recebido anteriormente. Mesmo assim, o aplicativo exibe \"Enviado\". Altere o conteúdo do pacote.",
    ),
    "0.9.5" to listOf(
        "O MeshCore publica as especificações do protocolo, mas este aplicativo ainda não as havia consultado. Uma verificação sistemática " +
            "não encontrou divergências nos valores dos códigos e identificou três pontos que valiam a pena " +
            "corrigir.",
        "Os nomes dos nós poderiam ser corrompidos por um anúncio que o aplicativo nunca havia encontrado. Um anúncio " +
            "contém dois campos opcionais \"feature\" entre as coordenadas e o " +
            "nome. Ambos são reservados, então ignorá-los não causava problemas — até que o firmware começasse a " +
            "preenchê-los, fazendo com que esses nomes passassem a apresentar dados binários no início.",
        "Um byte de flags que nunca existiu: os bytes reservados do quadro de canal V3 estavam sendo " +
            "interpretados como uma flag com o significado \"há uma rota a seguir\". Isso só funcionava porque o firmware " +
            "gravava zeros nesses campos. Nenhuma rota é enviada ao cliente em qualquer quadro recebido.",
        "Os datagramas de dados de canal agora funcionam nos dois sentidos — conteúdos binários endereçados a um " +
            "canal e identificados por um tipo de 16 bits que informa qual aplicativo os enviou.",
        "Os datagramas recebidos são registrados em formato hexadecimal no log de diagnóstico, nunca convertidos em texto: " +
            "os bytes pertencem a outro aplicativo e são definidos por quem os enviou.",
    ),
    "0.9.4" to listOf(
        "Distâncias, temperaturas e altitudes agora podem ser exibidas em milhas, pés e °F. " +
            "Configurações -> Aparência e alertas -> Unidades, com três opções: Sistema, Métrico e " +
            "Imperial.",
        "\"Sistema\" corresponde à região do celular, consultada sempre que necessário — assim, viajar " +
            "ou alterar a região do dispositivo atualiza as unidades sem modificar esta " +
            "configuração.",
        "Itens convertidos: a linha \"Distância\" nos detalhes de um nó, a distância na lista de nós do gerador de identidade " +
            "e a temperatura e a altitude nos dois painéis de telemetria.",
        "Itens que não são convertidos, intencionalmente: a pressão permanece em hPa, e todos os valores de rádio continuam iguais — " +
            "frequência em MHz e sinal em dB e dBm.",
        "Nenhum valor convertido é armazenado. Cada leitura é mantida nas unidades enviadas pelo próprio nó e " +
            "convertida apenas na exibição, sem perda de informação ao alternar entre as unidades.",
    ),
    "0.9.3" to listOf(
        "Uma mensagem enviada para você não chega mais nove vezes. Um contato a 4–11 saltos de distância " +
            "entregava a mesma mensagem direta nove vezes, algumas cópias exibindo contagens de saltos diferentes. " +
            "Cada cópia era uma transmissão real e independente.",
        "Uma mensagem direta é reenviada quando seu ACK não chega a tempo. Cada tentativa " +
            "leva seu próprio número de tentativa no conteúdo criptografado — por isso, gera um hash diferente, " +
            "a mesh a retransmite e o rádio receptor coloca cada cópia na fila sem " +
            "verificar duplicidades. Isso é intencional e deixa a eliminação de duplicatas " +
            "inteiramente a cargo do aplicativo.",
        "As mensagens diretas eram armazenadas sem nenhuma chave de deduplicação. Agora, ela considera o remetente, o " +
            "horário registrado pelo próprio remetente e o texto. As cópias adicionais são contabilizadas, em vez de " +
            "descartadas: a conversa exibe uma única mensagem, e sua tela de informações mostra quantas cópias chegaram. " +
            "Uma mensagem que você enviar duas vezes intencionalmente continuará sendo exibida como duas mensagens.",
        "Uma nova tentativa não faz o celular vibrar novamente, e uma reação reenviada não contabiliza seu " +
            "emoji uma vez por tentativa.",
        "\"Flood\" e a contagem de saltos eram exibidos de forma invertida. Ao receber uma mensagem, o " +
            "firmware não informa a quantidade de saltos quando o pacote NÃO foi enviado por Flood, mas informa a contagem real " +
            "quando foi. Agora, as mensagens exibem a rota ou a contagem de saltos por Flood.",
        "Este aplicativo aguarda mais tempo pelo ACK antes de tentar novamente enviar uma mensagem a um nó distante. O tempo limite de Flood do rádio " +
            "é o mesmo, independentemente de o destinatário estar a um ou onze saltos. Assim, em distâncias maiores, " +
            "o envio expira enquanto o ACK ainda está a caminho — e a nova tentativa acaba sendo uma " +
            "duplicata no celular de outra pessoa.",
        "O próprio ACK nunca esteve sob controle do aplicativo: o rádio o gera ao receber a mensagem, sem " +
            "qualquer participação do celular.",
    ),
    "0.9.2" to listOf(
        "A localização de um nó e o campo \"ouvido pela última vez\" agora são atualizados quando ele anuncia sua presença, em vez de " +
            "aguardar a próxima reconexão. Um repetidor podia exibir uma localização com 31 dias de idade " +
            "— e incorreta — mesmo enquanto o nó anunciava uma localização correta.",
        "O anúncio chegava ao aplicativo, mas era descartado: para um nó que o rádio já " +
            "armazenava, o manipulador encerrava sem fazer nada. Assim, o nome, a localização " +
            "e o horário de chegada verificados eram perdidos.",
        "O registro mantido pelo próprio rádio nunca foi o problema. O firmware atualiza um contato a cada " +
            "anúncio recebido; este aplicativo relia essa lista somente ao se conectar, e um serviço " +
            "em primeiro plano pode manter a conexão ativa por semanas.",
        "Somente as informações presentes no anúncio são gravadas. Nome e localização são opcionais, e " +
            "um anúncio sem algum desses dados não significa que o nó esteja sem nome ou tenha se movido para " +
            "lugar nenhum. Portanto, um campo ausente não altera o valor armazenado.",
        "A lista de contatos também é relida a cada 15 minutos enquanto há conexão, e não apenas ao " +
            "se conectar. O aplicativo solicita somente os registros modificados pelo rádio desde a última " +
            "consulta. Assim, normalmente não há alterações e nenhuma transmissão é necessária.",
    ),
    "0.9.1" to listOf(
        "Um nó sem localização não aparece mais no Golfo da Guiné. Ao abrir as informações de um nó, " +
            "podia ser exibido \"Posição 0.00000, 0.00000\" com \"Distância: desconhecida\" " +
            "logo abaixo — duas informações contraditórias na mesma tela.",
        "As coordenadas são transmitidas como int32 em mic graus, portanto \"não definido\" nem sempre é exatamente " +
            "zero: uma localização parcial ou inválida chega como algumas unidades brutas, a poucos metros " +
            "da Ilha Nula e igualmente fictícia. Qualquer coordenada a aproximadamente 111 m de 0, 0 " +
            "agora é considerada não definida durante a leitura do quadro e nunca se torna uma localização.",
        "Agora, essa regra está centralizada em um único lugar. \"Esta posição é real?\" estava repetida diretamente no código " +
            "oito vezes, e a implementação menos confiável era a usada na tela de contatos — por isso " +
            "o mapa ocultava corretamente esse nó, enquanto a tela de contatos o posicionava no Equador.",
        "O Equador continua sendo um lugar real: um nó realmente localizado na latitude 0 ou no meridiano de Greenwich " +
            "tem uma das coordenadas igual a zero, mas isso não significa que sua localização esteja indefinida.",
    ),
    "0.9.0" to listOf(
        "Agora você pode mencionar alguém em uma mensagem. Ao digitar \"@\" o aplicativo sugere os nomes conhecidos, e " +
            "ao selecionar um deles, insere \"@[Nome]\" — no mesmo formato usado pelo aplicativo oficial MeshCore, " +
            "assim, uma menção enviada daqui é reconhecida como tal no outro aplicativo. Uma mensagem que menciona você fica " +
            "destacada por uma cor e um contorno na conversa.",
        "Uma menção é uma convenção, não um recurso do protocolo: o MeshCore não possui um campo específico para menções, portanto " +
            "trata-se de texto simples que os aplicativos concordam em exibir de forma especial. Ele contém um nome, mas " +
            "não uma chave — não identifica um destinatário específico, e qualquer pessoa pode ser mencionada usando qualquer nome. " +
            "Por isso, a menção é destacada visualmente, mas não pode ser selecionada.",
        "As sugestões de menção aparecem onde fazem sentido: em um canal, são exibidos os nomes de quem publica mensagens " +
            "nele; em uma mensagem direta, aparece a única pessoa que vai recebê-la.",
        "Ao tocar em Responder, o aplicativo agora cita somente o autor com uma menção no formato @[Nome]:; " +
            "o conteúdo da mensagem anterior não é copiado para a resposta.",
        "As coordenadas 0, 0 indicam um nó sem localização válida, não um lugar no Golfo da Guiné. Ao escolher uma localização " +
            "sem GPS válido e sem uma visualização anterior do mapa, a tela abria mostrando o mundo inteiro em 0, 0; " +
            "agora, ela começa centralizada nos nós cuja localização é conhecida.",
        "Configurações → Identidade deixa as coordenadas em branco quando o rádio não possui uma localização, em vez de " +
            "exibir 0,0 e 0,0 — valores que, em um campo de texto, parecem ter sido digitados por você.",
        "O sensor GPS de um repetidor não informa mais uma localização que não possui. Um canal GPS sem " +
            "sinal de satélite informa 0, 0, e a página de status exibia esse valor como \"Latitude 0.0000 °\" — " +
            "uma medição, justamente na tela em que alguém poderia acreditar que fosse real.",
    ),
    "0.8.10" to listOf(
        "Consultas de status, acessos e vizinhos de repetidores distantes não usam mais um limite fixo de 30 segundos, que podia expirar mesmo após o login funcionar.",
        "A espera usa a estimativa do rádio para tempo de transmissão e saltos, dobrada para incluir a resposta e limitada entre 20 e 90 segundos.",
        "A tela informa a rota utilizada e o tempo estimado restante; depois desse prazo, informa que continua aguardando.",
        "Não foi adicionada outra tentativa: a solicitação autenticada já tenta novamente após redefinir a rota e mais uma vez após nova autenticação. Cada tentativa recebe o tempo adequado.",
    ),
    "0.8.9" to listOf(
        "\"Ouvido pela última vez\" agora indica quando seu rádio recebeu o sinal do nó, e não o horário informado pelo próprio nó. " +
            "um repetidor ouvido naquela manhã aparecia como \"há 20.688 dias · 1º de janeiro de 1970\", e " +
            "outros como tendo sido ouvidos há 830 dias — esses nós estavam ativos; seus relógios é que estavam incorretos.",
        "A ordenação por \"Ouvido pela última vez\" e o filtro \"Ouvidos nas últimas 24 h\" eram os recursos que " +
            "realmente importavam: um nó com o relógio parado nunca aparecia como ouvido recentemente, independentemente de " +
            "quando seu sinal havia sido recebido; já um nó que informava uma data futura permanecia sempre no topo da lista.",
        "A lista de nós, a tela de contatos e a janela do mapa exibiam o mesmo tempo incorreto.",
        "Agora, o aplicativo informa quando o relógio de um nó está incorreto, em vez de corrigi-lo silenciosamente — a " +
            "tela de contatos mostra o horário informado pelo próprio nó, mas somente quando ele diverge " +
            "em mais de um dia do horário observado pelo rádio.",
    ),
    "0.8.8" to listOf(
        "O mapa agora mostra os vizinhos de um repetidor. Tocar em um marcador antes não fazia nada; agora abre " +
            "o nó e, no caso de um repetidor, desenha linhas até cada vizinho cuja posição o aplicativo consegue identificar, " +
            "com cores que representam a intensidade do sinal recebido pelo repetidor e a qualidade indicada na própria " +
            "linha — \"Forte · 12,0 dB\" — sem necessidade de consultar uma legenda de cores.",
        "Remover nós inativos: um controle deslizante de 3 a 30 dias no menu Nós. Todos os nós " +
            "dos quais não se recebe nenhum sinal há mais tempo que o período selecionado são removidos da lista de contatos " +
            "do rádio. Os favoritos nunca são removidos, independentemente do período selecionado. Também não é removido um nó " +
            "do qual nunca se recebeu um sinal. A lista de remoção é exibida antes da confirmação.",
        "\"Ouvido pela última vez\" significa quando ESTE rádio recebeu o sinal, e não o horário informado pelo nó. Um anúncio " +
            "contém o relógio do próprio nó transmissor. Nesta mesh, isso fazia nós ativos aparecerem como se tivessem sido ouvidos " +
            "pela última vez havia 830 dias. Usar esse horário na limpeza teria excluído esses nós por causa de seus relógios incorretos " +
            ".",
        "Agora, a tabela de vizinhos é armazenada com a data e a hora da consulta. O rádio informa " +
            "há quanto tempo recebeu o sinal de cada nó — um tempo decorrido medido pelo próprio relógio. Assim, uma consulta armazenada " +
            "sem horário de coleta não continuará informando \"há 4 minutos\" mesmo uma semana " +
            "depois. A janela informa há quanto tempo a consulta completa foi realizada.",
        "Toda consulta de vizinhos agora é registrada, independentemente da tela que a iniciou. Assim, uma consulta feita na tela " +
            "Estado do repetidor também atualiza as informações exibidas no mapa.",
        "A consulta iniciada pelo mapa faz a autenticação automaticamente: primeiro usa a sessão já conectada, depois a senha " +
            "salva para aquele nó e, se não houver, tenta uma senha em branco, que permite o acesso normal somente para leitura. " +
            "O aplicativo informa qual método será utilizado e nunca salva uma senha em branco.",
        "Quando um repetidor rejeita uma senha, ele não envia nenhuma resposta. Por isso, a ausência de resposta não é mais " +
            "interpretada como uma recusa: ele pode exigir uma senha de convidado ou simplesmente estar fora de alcance.",
        "Uma linha só é desenhada quando o aplicativo consegue identificar com segurança o nó de destino. Cada vizinho é identificado por " +
            "seis bytes de sua chave pública. Por isso, uma entrada que corresponda a dois nós conhecidos, a nenhum deles ou a um nó " +
            "sem localização é exibida com a explicação correspondente, em vez de ser desenhada com base em uma suposição.",
    ),
    "0.8.7" to listOf(
        "Uma conversa longa agora é aberta na mensagem mais recente, e não na mais antiga. Antes, ao sair de uma conversa extensa " +
            "e entrar novamente, o aplicativo levava você ao início, acima de \"Carregar mensagens antigas\", obrigando a percorrer " +
            "toda a conversa até chegar às mensagens mais recentes.",
        "A opção \"Carregar mensagens antigas\" não aparece mais antes das mensagens. A contagem e as mensagens são " +
            "consultas separadas ao banco de dados, e a contagem é mais rápida. Por isso, durante alguns instantes, a " +
            "lista continha apenas essa opção. Como a lista memoriza sua posição pelo item que estava " +
            "visível, ela permanecia presa a esse item enquanto as mensagens eram carregadas antes dele.",
        "Agora, assim que o conteúdo é carregado, a conversa é posicionada na mensagem mais recente, independentemente do que a " +
            "lista tenha feito enquanto estava vazia. As correções anteriores dependiam de a própria lista manter o posicionamento " +
            "correto em todas as situações de carregamento da conversa; agora, a regra é definida explicitamente. " +
            "Isso acontece uma única vez por conversa, portanto carregar mensagens antigas não altera sua posição.",
        "A lista de mensagens agora é testada em um celular real, em vez de ser validada apenas pela leitura do código-fonte. " +
            "Esse problema foi relatado cinco vezes, e cada correção era protegida por um teste que " +
            "verificava se o código continuava apresentando o comportamento esperado — mas não conseguia avaliar o layout. Por isso, todas as " +
            "versões do problema passavam nos testes. Agora, seis testes verificam se a mensagem mais recente realmente aparece " +
            "na tela; três deles falham quando executados na versão anteriormente publicada.",
        "O README agora documenta qual formato de reação este aplicativo envia e por quê — uma pesquisa " +
            "na mesh local apontou uma preferência de aproximadamente 6 para 1 pelo formato do MeshCore Open. Se isso mudar, " +
            "o aplicativo também mudará o formato enviado. Ambos os formatos continuam sendo reconhecidos.",
    ),
    "0.8.6" to listOf(
        "As reações enviadas pelo MeshCore One agora aparecem na mensagem correta. Antes, elas chegavam como " +
            "mensagens comuns contendo um emoji, um nome entre colchetes e oito " +
            "caracteres aparentemente aleatórios — exatamente como uma reação é exibida por um " +
            "aplicativo que não reconhece esse formato. O MeshCore não possui um campo específico para reações, então " +
            "cada aplicativo implementa seu próprio formato. Agora, este aplicativo reconhece tanto o formato do MeshCore One quanto o " +
            "formato que já enviava.",
        "O aplicativo continua enviando o mesmo formato de antes, portanto os recursos que já funcionavam continuam funcionando.",
        "Quando não é possível localizar a mensagem de destino de uma reação, agora é exibido \"reagiu a uma mensagem anterior " +
            "em vez do conteúdo bruto do protocolo, independentemente do formato recebido.",
        "Uma mensagem que apenas menciona alguém continua sendo uma mensagem comum: o padrão de reação é " +
            "identificado de forma rigorosa, pois uma correspondência incorreta ocultaria o texto digitado por alguém.",
    ),
    "0.8.5" to listOf(
        "As conversas voltaram a abrir na mensagem mais recente. Uma lista de mensagens em ordem inversa posiciona seu " +
            "conteúdo junto ao campo de envio — é isso que mantém a mensagem mais recente " +
            "visível ao abrir a conversa, ao receber mensagens e ao abrir o teclado. O espaçamento de 4 dp " +
            "entre as mensagens havia substituído silenciosamente esse comportamento padrão. Conversas curtas ficavam " +
            "no topo, deixando um espaço vazio acima do campo de envio, e o teclado empurrava as mensagens mais recentes " +
            "para fora da área visível.",
        "Uma conversa não é mais reaberta no ponto em que você a deixou. Em conversas longas, isso significava " +
            "abrir mensagens de vários dias atrás e precisar rolar por todo o conteúdo recebido desde então.",
        "Uma etapa da rota que pode corresponder a mais de um nó agora identifica todos eles, começando pelo mais próximo, " +
            "em vez de exibir apenas \"(2 correspondências)\". Um salto é identificado por um hash truncado, portanto vários nós " +
            "podem corresponder a ele. Exibir todos os possíveis nós não confirma qual retransmitiu o pacote, mas o mais próximo é o " +
            "candidato mais provável. Um nó sem posição conhecida aparece por último — uma localização desconhecida " +
            "não significa que ele esteja próximo.",
    ),
    "0.8.4" to listOf(
        "A substituição da chave de identidade de um repetidor pode reiniciar o nó, e agora você não precisa mais ficar " +
            "aguardando sem saber. A janela de confirmação possui a opção \"Reiniciar o nó agora\", " +
            "marcada por padrão — uma chave armazenada só entra em vigor depois que o nó é reiniciado.",
        "A nova identidade é adicionada imediatamente à lista de contatos do rádio, preservando " +
            "o nome, a marcação de favorito, o endereço Bluetooth, o apelido e a senha salva da entrada anterior. " +
            "Após reiniciar, o nó anuncia sua presença somente aos rádios que estão ao alcance direto. " +
            "O próximo anúncio Flood pode demorar até 47 horas, portanto esperar por ele não é " +
            "uma solução. A entrada antiga é mantida até que você a exclua: enquanto o nó " +
            "não reiniciar, ela continua sendo a identidade ativa.",
        "O resultado da reinicialização é informado com precisão. Um nó nunca confirma que foi reiniciado, por isso o aplicativo " +
            "aguarda seu retorno e tenta autenticar-se com a nova identidade — uma " +
            "sessão autenticada é a única confirmação efetiva. A ausência de resposta significa \"ainda não confirmado\", " +
            "e não deve ser interpretada como falha.",
        "O campo de comandos administrativos não corrige mais o texto automaticamente. Antes, ele era um campo de texto comum, então " +
            "o Android colocava a primeira letra em maiúscula e \"corrigia\" o restante — justamente em uma tela " +
            "cuja finalidade é enviar sequências de caracteres que o nó compara byte a byte. Um " +
            "comando alterado retorna um erro sem explicação, fazendo o aplicativo parecer " +
            "com defeito, embora o campo pareça correto. O mesmo ajuste foi aplicado aos campos de nome e região principal. " +
            " ",
        "A aba Conversas agora exibe a contagem de mensagens não lidas. Cada conversa já tinha seu próprio " +
            "indicador na lista, mas ele não podia ser visto nas abas Nós, Mapa ou Configurações. " +
            "O total é limitado a \"99+\" e nenhum indicador é exibido quando a contagem é zero.",
    ),
    "0.8.3" to listOf(
        "A geração de uma chave de identidade para repetidor produzia uma chave que nenhum nó aceitava. O MeshCore " +
            "armazena uma chave privada de 64 bytes e lê exatamente 128 caracteres hexadecimais; o aplicativo " +
            "enviava a semente de 32 bytes como se tivesse 64, fazendo com que todas as chaves geradas retornassem \"Error, bad " +
            "key\" — além disso, toda chave lida de um nó tinha 128 caracteres, formato que o aplicativo não " +
            "reconhecia e interpretava como uma recusa. Os dois sentidos foram corrigidos, e o campo " +
            "agora aceita ambos os formatos.",
        "\"Gerar uma nova\" agora produz uma chave cujos bytes iniciais são exclusivos deste nó. " +
            "Uma rota identifica um repetidor por um a três bytes iniciais de sua " +
            "chave pública. Portanto, dois repetidores com os mesmos bytes iniciais são considerados o mesmo nó por uma " +
            "rota armazenada. O gerador consulta o nó para descobrir o tamanho do hash utilizado nas rotas, " +
            "evita conflitos com todos os nós conhecidos pelo celular e informa quais bytes a nova " +
            "identidade poderá compartilhar com outros nós.",
        "Quando não há mais identificadores livres na mesh, o conflito é escolhido de forma controlada, em vez de ser aceito aleatoriamente. Cada " +
            "candidato é avaliado pelo pior conflito que poderia causar — considerando a distância " +
            "em relação a este rádio quando ambos os nós têm localização conhecida; caso contrário, considera-se o número de saltos. Um nó comum " +
            "sempre tem prioridade sobre um repetidor — assim, o conflito fica associado a um nó distante, " +
            "em vez de afetar o repetidor que está logo adiante. A opção escolhida é exibida na " +
            "tela.",
        "Chaves que o firmware rejeita imediatamente — chaves públicas iniciadas por 00 ou ff, aproximadamente uma em " +
            "128 — nunca são oferecidas. Uma chave digitada manualmente também é verificada de acordo com as mesmas " +
            "regras.",
        "A leitura de uma chave agora informa que o nó responde somente pelo console serial USB, nunca " +
            "pela mesh. Assim, a ausência de resposta não é mais confundida com uma falha de conexão.",
    ),
    "0.8.2" to listOf(
        "A lista de nós agora possui um menu de ordenação e filtros ao lado da busca. É possível ordenar por atividade recente, " +
            "última vez ouvido, nome ou menor número de saltos; e exibir somente favoritos, mensagens não lidas " +
            "ou nós ouvidos nas últimas 24 horas. A escolha é salva, e quando um filtro " +
            "não encontra resultados, o aplicativo informa isso em vez de mostrar uma lista aparentemente vazia.",
        "As linhas dos nós mostram há quanto tempo cada um foi ouvido — \"há 14 min\" — em vez de uma data " +
            "que exigia calcular o tempo decorrido e aparecia igual para todos os nós ouvidos naquele dia. " +
            "A tela de detalhes continua mostrando o horário exato.",
    ),
    "0.8.1" to listOf(
        "Quando um rádio sai do alcance, a conexão é restabelecida automaticamente ao retornar. Antes, uma tentativa de conexão " +
            "iniciada enquanto o rádio se afastava podia ficar travada indefinidamente, mantendo o processo de " +
            "reconexão bloqueado — por isso, voltar ao alcance não resolvia o problema. " +
            "Agora, as tentativas têm um tempo limite e, após a primeira tentativa, o aplicativo solicita ao Bluetooth " +
            "que conclua a conexão automaticamente assim que o rádio voltar a ser detectado.",
        "O intervalo progressivo entre as tentativas de reconexão não contabiliza mais o tempo em que a conexão falhou como tempo conectado. Assim, um rádio " +
            "ausente passa a ser procurado em intervalos cada vez maiores, em vez de ser consultado a cada segundo.",
        "A conexão Bluetooth agora registra informações no log de diagnóstico. Os endereços dos rádios são reduzidos " +
            "aos dois últimos octetos, permitindo compartilhar o log e ainda " +
            "diferenciar os rádios.",
    ),
    "0.8.0" to listOf(
        "Atualizações de firmware via Bluetooth. Um rádio nRF52 pode ser atualizado em Configurações → " +
            "Firmware: escolha uma versão, confirme a placa e acompanhe a gravação. Requer firmware complementar " +
            "v1.15 ou superior, versão em que o MeshCore passou a disponibilizar o serviço de atualização. " +
            "A tela informa claramente quando o rádio não oferece esse serviço.",
        "Repetidores e servidores de sala também possuem uma seção Firmware para administradores. O comando `start ota` " +
            "é enviado pela mesh; o arquivo de firmware, porém, não é transmitido por ela — é necessário estar " +
            "ao alcance Bluetooth do nó para concluir a atualização. O nó continua retransmitindo pacotes com o Bluetooth ligado " +
            "e só reinicia quando a transferência começa.",
        "O rádio informa o firmware em execução. O nome da placa, a versão do firmware e a " +
            "data de compilação já estavam presentes no quadro DEVICE_INFO, mas não eram exibidos.",
        "O firmware pode ser baixado pelo aplicativo ou aberto a partir do armazenamento. A busca consulta " +
            "a lista de versões do MeshCore no GitHub — a segunda solicitação externa feita pelo aplicativo, " +
            "depois dos mapas, e somente quando você solicita. Os arquivos baixados são verificados " +
            "com o checksum publicado na versão e rejeitados quando há divergência.",
        "A placa é confirmada pelo nome antes de qualquer gravação. Um pacote DFU não informa " +
            "para qual placa foi criado — todas as placas nRF52 declaram o mesmo tipo de dispositivo. " +
            "Por isso, o nome do arquivo é a única referência, e a confirmação precisa ser feita por uma pessoa.",
        "Para placas ESP32, o aplicativo informa corretamente que a atualização sem fio é feita por um ponto de acesso Wi-Fi e " +
            "um navegador, recursos que este aplicativo não oferece nem tenta simular.",
        "Você escolhe a versão, não apenas a mais recente. Todas as versões publicadas são listadas, " +
            "e a versão instalada é identificada. O MeshCore recebe atualizações frequentes, e a versão " +
            "mais adequada para instalar em um nó de difícil acesso geralmente é uma que já esteja em execução " +
            "em algum dispositivo ao qual você tenha acesso. Também é possível instalar versões anteriores.",
        "Um nó preso no modo de atualização pode ser recuperado mantendo-o pressionado na " +
            "lista de nós. O endereço anunciado por ele é armazenado, permitindo reiniciá-lo ou " +
            "gravar o firmware novamente sem depender da mesh, à qual ele já não tem acesso.",
        "A transferência é recusada quando a conexão é fraca demais para concluí-la. O nó apaga o " +
            "firmware antes de gravar a nova versão. Portanto, uma transferência interrompida exige uma visita ao local. " +
            "Abaixo de -95 dBm, o aplicativo avisa sobre o risco e oferece a opção de continuar mesmo assim.",
        "Quando uma atualização falha, o aplicativo informa em que estado o nó ficou. Interrompida significa que ele está aguardando " +
            "no modo de atualização, e não inutilizado — a diferença entre tentar novamente e precisar subir até uma antena.",
        "A conexão de atualização solicita o menor intervalo de conexão possível. O padrão do Android " +
            "agrupa vários pacotes em cada evento de conexão. Assim, o bootloader " +
            "recebe uma janela inteira de dados em dois ou três blocos — mais rápido do que consegue gravar na memória flash, " +
            "e retorna \"falha na operação\" após algumas centenas de bytes. Um nó que ainda " +
            "não conseguir acompanhar a transferência passa automaticamente a ser atualizado em uma velocidade menor.",
        "Uma atualização concluída não é mais indicada como falha na última gravação — o nó " +
            "reinicia durante o processamento dessa gravação, portanto ela nunca pode ser confirmada. O tamanho dos pacotes também " +
            "agora é definido de acordo com a conexão, em vez de permanecer fixo em 20 bytes, tornando a transferência até doze vezes " +
            "mais rápida em bootloaders que negociam pacotes maiores.",
        "\"Tentar novamente mais devagar\" era um botão sem funcionamento. Ele aparecia na tela de falha, mas " +
            "não fazia nada justamente quando o nó estava com o firmware apagado.",
        "O aplicativo consulta a versão do nó antes de solicitar a entrada no modo de atualização. O comando `start " +
            "ota` não pode ser desfeito sem ir até o nó. Portanto, enviá-lo a um dispositivo " +
            "que parou de responder não gera uma falha: apenas faz o aplicativo acreditar " +
            "que algo aconteceu. Primeiro é enviado `ver`: se não houver resposta, não há consequência; se houver, isso comprova que o firmware " +
            "está em execução e permite registrar a versão no último momento em que " +
            "ainda é possível consultá-la. Somente a resposta do próprio nó confirma sua entrada no modo de atualização.",
        "Autenticar-se em um nó comprova que ele saiu do modo de atualização. Um bootloader não possui pilha LoRa, " +
            "portanto, qualquer resposta à tentativa de autenticação — até mesmo uma senha recusada — comprova que ele está fora desse modo.",
        "A resposta do nó ao comando `start ota` agora é lida uma única vez. O console administrativo " +
            "é armazenado, e por isso a resposta era relida a cada " +
            "acesso como se ainda fosse atual, impedindo que qualquer correção permanecesse salva.",
        "O modelo da placa e a versão do firmware do nó não são mais confundidos. Ambos eram consultados " +
            "ao mesmo tempo, e as respostas podiam ser associadas ao comando errado. Assim, " +
            "a versão acabava armazenada como nome da placa — informação utilizada pelo seletor de firmware " +
            "e pela busca de nós no modo de atualização.",
        "O controle de fluxo dos pacotes agora segue os valores específicos de cada placa publicados nas perguntas frequentes do MeshCore, e o nome da placa " +
            "também é preservado até a etapa de gravação do firmware, mesmo quando o nó já saiu da mesh.",
        "A transferência não pode mais ficar travada durante o envio de um único pacote. Todas as etapas já tinham um tempo limite, " +
            "exceto o envio dos dados: cada gravação aguardava a confirmação da pilha Bluetooth, " +
            "mas essa espera não tinha limite. Assim, quando a confirmação não chegava, " +
            "a transferência ficava congelada na contagem do último byte enviado, sem erro nem possibilidade de sair " +
            "sem encerrar o aplicativo.",
        "O intervalo curto de conexão é solicitado novamente durante a transferência. Esse parâmetro é " +
            "apenas uma preferência: a pilha Bluetooth pode deixar de aplicá-lo, e não há como consultar o valor efetivo. Por isso, solicitá-lo apenas " +
            "no início não era suficiente para garantir sua manutenção durante todo o processo.",
        "Um nó que anuncia seu endereço de atualização agora é localizado por esse mesmo endereço. Antes, a busca aplicava " +
            "o deslocamento +1 do bootloader a um endereço para o qual o nó ainda não havia mudado, deixando o nome " +
            "`_OTA` — utilizado por todos os nós no modo de atualização — como único critério de " +
            "identificação. Agora, o endereço anunciado identifica o nó em ambos os estados.",
        "O rádio conectado ao celular é liberado antes da gravação do firmware em outro nó, em vez de " +
            "manter uma segunda conexão Bluetooth ativa durante a transferência.",
        "O envio dos pacotes agora é controlado por intervalos, o que tornou possível concluir uma atualização sem fio. O " +
            "bootloader armazena os pacotes em um buffer e os grava na memória flash em segundo plano. Ele " +
            "retorna \"falha na operação\" quando esse buffer fica cheio. As notificações de recebimento " +
            "não evitam esse problema, pois indicam apenas que o pacote foi recebido, e não " +
            "que chegou à memória flash. Enviar pacotes na velocidade máxima permitida pelo Bluetooth fazia a transferência falhar " +
            "sempre entre 5 e 15 KB. Uma pausa de 20 ms entre os pacotes, aplicada somente quando a conexão " +
            "não negocia um MTU maior, permite transferir uma imagem de 404 KB em aproximadamente oito minutos.",
        "O modelo da placa e a versão do firmware de um nó não são mais preenchidos com respostas de comandos não relacionados. " +
            "A resposta `OK - mac: …` era rejeitada como nome de placa e aceita como versão, " +
            "fazendo um repetidor aparecer como \"ProMicro DIY · OK - mac: FF:5C:…\". Essa informação " +
            "era armazenada e comparada com as identificações das versões publicadas.",
        "Um nó cujo firmware já foi apagado nunca mais é reiniciado pelo aplicativo. Antes, ao abandonar uma " +
            "transferência, o aplicativo reiniciava o nó para que o bootloader esquecesse a " +
            "sessão incompleta. Isso funcionava até a etapa inicial ser aceita, momento em que o nó " +
            "apaga seu firmware principal. Um bootloader reiniciado sem nada " +
            "para inicializar entra no modo de armazenamento USB e deixa de anunciar sua presença via " +
            "Bluetooth. Assim, a reinicialização que deveria recuperar o nó acabava tornando-o " +
            "inacessível. Agora, ele permanece anunciando sua presença e pode receber uma nova tentativa de atualização.",
        "O envio dos pacotes não aguarda mais uma confirmação que talvez nunca chegue. O Android " +
            "informa que uma gravação sem resposta foi concluída quando libera o buffer, mas isso é apenas " +
            "uma indicação, não uma garantia. Aguardar essa confirmação travava a transferência em " +
            "dispositivos reais, enquanto todas as gravações do ponto de controle eram concluídas imediatamente. O controle de fluxo " +
            "agora utiliza a própria notificação de recebimento enviada pelo nó.",
        "O modelo da placa, a versão do firmware e o endereço de atualização do nó são preservados após a reconexão " +
            "com o rádio. Como o rádio controla a lista de contatos, ela é lida novamente a cada " +
            "conexão, o que apagava todas as informações descobertas pelo aplicativo, mas que o rádio não " +
            "armazenava — justamente os dados que precisam ser preservados porque não é possível consultar o nó novamente.",
        "O log de atualização não apaga mais seu próprio histórico. O progresso era registrado a cada " +
            "confirmação — cerca de 1.860 linhas para um buffer de apenas 500. Assim, uma " +
            "gravação malsucedida deixava no log apenas as próprias mensagens de progresso. Agora, o progresso " +
            "é registrado por amostragem e inclui a velocidade da transferência.",
    ),
    "0.7.16" to listOf(
        "Os códigos de canal agora preservam o escopo Flood da região. O campo region_scope é documentado e vem sendo enviado pelo aplicativo oficial desde a versão v1.47.0. Este aplicativo descartava esse campo, fazendo com que entrar em um canal com escopo regional propagasse mensagens por toda a mesh, embora o responsável acreditasse que a transmissão estivesse limitada à região. Agora, o escopo é exibido antes de entrar, aplicado depois e incluído nos códigos compartilhados.",
        "Agora, a tela de entrada informa quando o aplicativo não consegue utilizar a região indicada no código. Antes, essa situação era indistinguível de um código sem região.",
        "Ao compartilhar novamente um código com escopo regional com alguém que já participa do canal, o escopo agora é aplicado. É assim que uma comunidade distribui uma região, mas antes essa ação não produzia efeito.",
        "Ao excluir um canal, sua região também é esquecida. O rádio libera o espaço e o utiliza na próxima entrada em um canal, que antes acabava herdando o escopo do canal excluído.",
        "Marcar um contato como favorito ou fixar sua rota não interrompe mais seus anúncios. O firmware interpreta esse campo como o horário do último anúncio do contato e descarta anúncios mais antigos como repetições. Ao gravar nele o relógio do celular, o nome, a localização e a rota do contato ficavam congelados até o relógio do próprio nó alcançar aquele horário.",
        "Um canal não pode mais ser sobrescrito por uma leitura malsucedida. Além disso, a chave de um canal não pode ser recuperada do rádio depois de ser perdida.",
        "Contatos diretos não exibem mais uma rota fixada que nunca tiveram em meshes que utilizam hashes de salto de 2 bytes.",
        "Mensagens recebidas não são mais descartadas nos primeiros instantes após a conexão.",
        "Links meshcore:// colados junto com uma frase depois deles agora funcionam, inclusive quando há qualquer conteúdo depois de #.",
        "Em dispositivos cujo armazenamento seguro do Android não aceita salvar segredos, o aplicativo agora informa o problema em vez de deixar de salvar uma senha silenciosamente. Um canal cuja chave não possa ser armazenada em cache também permanece na lista de conversas.",
        "Nomes de nós terminados em emoji não são mais cortados ao meio quando gravados no rádio.",
    ),
    "0.7.15" to listOf(
        "O leitor de QR Code agora consegue ler códigos invertidos. Aplicativos no modo escuro geram códigos brancos sobre fundo quase preto, que antes não eram reconhecidos. A versão 0.7.11 afirmava corrigir isso, mas não corrigia: as configurações eram aplicadas a um decodificador que a biblioteca de leitura substituía logo depois, antes que chegassem a qualquer imagem.",
        "Códigos QR de canais gerados por outros aplicativos MeshCore agora funcionam. A chave do canal é identificada pelo campo \"secret\", mas este aplicativo solicitava \"channel_secret\", um nome que havia inventado e também utilizava ao gerar códigos. Por isso, os códigos só podiam ser lidos pelo próprio aplicativo. Códigos antigos gerados por ele continuam funcionando.",
        "Os espaços em nomes lidos por QR Code são preservados. Antes, um canal compartilhado como West+Michigan+GMRS aparecia com os sinais de mais no nome.",
        "Agora é possível colar um código em Nós → ⋮. Outros clientes compartilham contatos copiando um link meshcore:// em vez de exibir um QR Code, e antes não havia como fornecer esse link ao aplicativo.",
        "Entrar em um canal do qual você já participa não cria mais uma cópia duplicada. A identificação é feita pela chave, e não pelo nome, pois é a chave que define o canal.",
    ),
    "0.7.14" to listOf(
        "Códigos QR de contatos gerados por outros clientes MeshCore agora podem ser importados. O formato meshcore://<hex> — um anúncio bruto compartilhado — era sempre rejeitado com uma mensagem de falha de importação e possível assinatura inválida. O rádio exporta um pacote completo, mas este aplicativo verificava a assinatura como se o conteúdo fosse apenas o anúncio, interpretando o cabeçalho do pacote como o primeiro byte da chave pública.",
        "Esse código nunca havia sido importado: nenhum código gerado por este aplicativo utiliza esse formato. Portanto, os únicos códigos que chegavam a esse fluxo eram provenientes de outros aplicativos.",
        "Espaços em nomes lidos por QR Code não são mais convertidos em \"+\". Um contato compartilhado como name=Example+Contact — formato descrito na própria documentação de QR Code do MeshCore — aparecia com o nome \"Example+Contact\".",
    ),
    "0.7.13" to listOf(
        "Bloquear um repetidor não interrompe mais seu console. Na prática, o bloqueio nunca poderia impedir o tráfego de um repetidor: os pacotes encaminhados por ele carregam a chave do remetente original, portanto não há nada na chave do repetidor que possa ser bloqueado. O que acontecia era o descarte silencioso das respostas CLI do próprio nó. Assim, o Console ficava sem respostas, embora o formulário de Configurações continuasse funcionando.",
        "Um bloqueio nunca é aplicado a uma resposta que você solicitou explicitamente pelo nome.",
        "A ação Bloquear foi removida de repetidores e sensores, que não enviam mensagens próprias. Ela permanece nas salas, pois as mensagens de uma sala realmente chegam como mensagens diretas do servidor. A opção também continua visível em qualquer item já bloqueado, para que sempre seja possível desfazer o bloqueio.",
    ),
    "0.7.12" to listOf(
        "Um repetidor que deixa de responder agora pode recuperar a conexão automaticamente. O aplicativo limpa a rota, estabelece uma nova e tenta novamente — o mesmo procedimento que antes era feito manualmente com Sair da sessão / Entrar na sessão. A primeira tentativa de recuperação faz login sem senha, o que basta para um nó que já conhece você. Sua credencial só volta a ser transmitida se isso não funcionar.",
        "Uma sessão de repetidor não expira: o login é permanente e continua válido após uma reinicialização. O que o novo login corrigia, na verdade, era a rota.",
        "Quando você fixa a rota manualmente, o aplicativo informa essa condição. Uma rota fixada não pode ser recuperada dessa maneira, então a operação falha imediatamente e identifica a rota fixada.",
        "O gerador de QR Code das configurações estima a sensibilidade e a perda de percurso para todos os fatores de espalhamento e larguras de banda, exibindo também o tempo de transmissão. Não estima a distância: isso exigiria dados do terreno, e um número incorreto apresentado com confiança é pior do que não apresentar nenhum.",
    ),
    "0.7.11" to listOf(
        "A opção \"Ler QR Code de configurações…\" está disponível nas duas telas de rádio, ao lado de \"Escolher uma configuração regional…\". Ela aparece em Configurações → Rádio para o rádio conectado ao celular e também no painel Rádio de um repetidor acessado pela mesh.",
        "A leitura iniciada pelo botão Conversas agora funciona corretamente. Antes, as caixas de confirmação eram exibidas somente pela tela Nós. Assim, ao ler um código em qualquer outra tela, a configuração era aplicada, mas nada era mostrado — inclusive para cartões de contato e compartilhamentos de canais.",
        "O leitor abre na orientação correta e agora consegue ler QR Codes do modo escuro a partir de qualquer botão. Um dos inicializadores era criado manualmente e não incluía a configuração necessária para os dois tipos de código, impedindo silenciosamente a leitura de aproximadamente metade dos códigos existentes.",
    ),
    "0.7.10" to listOf(
        "A lista de acessos agora funciona. Antes, o aplicativo solicitava pela rede uma informação que somente o console serial do próprio nó poderia responder. O nó retornava \"??: acl\", o que parecia indicar um firmware antigo, quando na verdade a pergunta não podia ser respondida por aquele meio.",
        "A lista também deixou de inventar uma entrada. A primeira versão funcional exibia uma quarta linha, 000000000000 Guest, representando uma conta com acesso ao repetidor que não existia. A resposta criptografada contém preenchimento, e esse preenchimento tinha exatamente o tamanho de mais uma entrada.",
        "Espaços de canais não utilizados deixaram de aparecer na lista Conversas. Duas partes do aplicativo discordavam sobre o que deveria ser considerado um canal, e abrir Configurações → Canais fazia os espaços vazios reaparecerem. Agora existe uma única regra, que também remove um canal recém-limpo em vez de deixar uma linha sem nome.",
        "Configurações → Canais agora mostra somente os canais existentes e o botão Adicionar canal, em vez de todos os espaços vazios disponíveis no rádio.",
    ),
    "0.7.9" to listOf(
        "Agora é possível entrar em uma mesh lendo um QR Code. O código pode conter a frequência, a largura de banda, o fator de espalhamento, a taxa de codificação, a largura do hash de rota e a região Flood de uma área. A leitura exibe todos os valores e solicita confirmação antes de aplicá-los — nenhum dado de um QR Code é assinado.",
        "O código não contém potência de transmissão nem chaves de canal. A potência deve respeitar o limite legal do local onde você está; uma chave transformaria o código em um segredo, em vez de algo que pode ser impresso e compartilhado com segurança.",
        "Ao aplicar configurações de rádio a um repetidor, o aplicativo agora oferece a opção de reiniciá-lo. O nó salva os parâmetros, mas continua funcionando com os antigos até ser reiniciado. Sem essa opção, parecia que a configuração não havia produzido efeito. No rádio conectado diretamente ao celular, a aplicação é imediata.",
        "Os códigos podem ser gerados em thatsfguy.github.io/meshcore-mobile-app/settings-qr/. A ferramenta funciona no navegador e a imagem contém as configurações em texto legível.",
    ),
    "0.7.8" to listOf(
        "Nova configuração regional: USA Rural — 906,375 MHz, 250 kHz, SF9, CR4/5 e 22 dBm. Largura de banda ampla e fator de espalhamento mais alto, para áreas com cobertura esparsa, onde os saltos são longos e pouco frequentes.",
        "As configurações regionais agora podem ser aplicadas a repetidores e salas, não apenas ao rádio conectado ao celular. A confirmação identifica o nó que será reconfigurado e avisa que, depois da alteração, este rádio poderá não conseguir mais alcançá-lo para desfazer uma configuração incorreta.",
        "Ao aplicar uma configuração regional remotamente, a potência TX é enviada antes da alteração dos parâmetros de rádio. Qualquer comando enviado depois da mudança utilizaria parâmetros que o nó já teria deixado de usar.",
    ),
    "0.7.7" to listOf(
        "A frequência agora é exibida em MHz e a largura de banda em kHz nas telas do rádio local e remoto. Antes, os valores divergiam porque os meios de comunicação utilizam unidades diferentes: a API companion usa kHz e Hz, enquanto o CLI usa MHz e kHz. Cada tela exibia as unidades recebidas de seu próprio meio. O protocolo permanece inalterado; a conversão ocorre na interface.",
        "A frequência não aparece mais como 910.5250244. O nó armazena o valor como número de ponto flutuante de 32 bits, e 910.525 não possui representação exata nesse formato. O CLI exibia o valor aproximado completo. Agora ele é abreviado somente quando a forma reduzida representa o mesmo valor para o rádio.",
    ),
    "0.7.6" to listOf(
        "Uma mensagem entregue não pode mais ser indicada como falha. Cada tentativa de reenvio abria seu próprio listener, mas o fluxo de eventos do mecanismo não reproduz eventos anteriores. Assim, uma confirmação ACK recebida quando não havia um listener ativo era perdida — durante o intervalo entre tentativas, referente a uma tentativa anterior ou logo depois que a última tentativa era encerrada.",
        "Uma confirmação ACK recebida com atraso agora corrige o estado da mensagem. Ela ainda passa para Falha quando as tentativas terminam, mas o aplicativo continua aguardando por mais 30 segundos e altera o estado para Entregue se a resposta chegar. Um tempo limite é uma estimativa, não um prazo acordado pela mesh.",
    ),
    "0.7.5" to listOf(
        "A opção de hash de rota \"4 B\" nunca funcionou e foi removida. O modo 3 é reservado e o firmware o rejeita em todas as camadas. Por isso, selecioná-lo não fazia nada nem apresentava uma mensagem. O intervalo válido é de 1 a 3 bytes; a própria ajuda dos comandos também informava incorretamente \"0–3\".",
        "Agora é possível configurar pelo aplicativo a largura do hash de rota de um repetidor — o único parâmetro de rádio que ainda exigia o console. Acesse Configurações → Rádio no nó que você está administrando. Todos os nós de uma mesma mesh precisam utilizar o mesmo valor.",
        "O nível de ruído agora é exibido em dBm, e não em dB, pois representa uma potência absoluta, assim como o RSSI exibido ao lado. O SNR representa uma relação entre sinais e continua sendo exibido em dB.",
    ),
    "0.7.4" to listOf(
        "A rota de um contato agora é desenhada diretamente na tela em que ela é editada. Antes, a opção \"Mostrar rota no mapa\" ativava uma configuração lida pela aba Mapa, mas deixava o usuário na tela de roteamento, sem navegar até o mapa. Além disso, o resumo desenhado no mapa era encoberto pelo próprio mapa. Tocar na opção não produzia nenhum resultado visível.",
        "A rota agora é exibida diretamente na tela de roteamento, utilizando o mesmo componente da tela de informações da mensagem. A aba Mapa voltou a exibir somente o mapa dos nós.",
        "Quando o último salto de uma rota já é o destino, dois marcadores não são mais sobrepostos no mesmo local. Um salto que não conseguimos identificar nunca substitui o destino, mesmo que seu hash corresponda perfeitamente.",
    ),
    "0.7.3" to listOf(
        "A consulta de vizinhos agora funciona. Antes, a solicitação tinha um byte, mas o firmware esperava onze. O nó interpretava os dados seguintes como \"retornar zero entradas\" e respondia com uma tabela vazia. A mensagem \"Tente novamente, a tabela pode estar paginada\" estava incorreta: não havia paginação e repetir a consulta não resolveria o problema.",
        "A consulta de vizinhos agora solicita um prefixo de chave de 6 bytes, em vez de 4. Cada vizinho também exibe há quanto tempo foi ouvido, usando o tempo decorrido no relógio do nó, que é o valor efetivamente enviado pelo firmware.",
        "A seção agora explica o que é uma tabela de vizinhos: outros repetidores ouvidos diretamente, com zero saltos. Salas, dispositivos companion e sensores não aparecem nessa lista. Por isso, um repetidor em funcionamento normalmente apresenta dois ou três vizinhos. Nós que não mantêm uma tabela não exibem esse botão.",
        "Novidade: Consultar. Nenhum mecanismo mantém a tabela de vizinhos atualizada automaticamente. Ela lista os nós que anunciaram sua presença desde a inicialização, não necessariamente os que estão ao alcance agora. A consulta faz os repetidores próximos responderem imediatamente. Em um nó ativo, ela encontrou um repetidor com SNR de 3,5 dB que estava ausente da lista havia horas. Como consome tempo de transmissão, a função tem um botão próprio e está disponível somente para administradores.",
        "O console administrativo agora mostra somente o tráfego do console. Antes, ele exibia toda a conversa com o nó, fazendo com que mensagens da própria sala aparecessem entre as respostas CLI. A opção \"Limpar console\" também apagava essas mensagens. Agora, a limpeza afeta exclusivamente o console.",
        "O console agora é ordenado pelo momento em que as informações chegaram ao aplicativo, e não pelo horário informado pelo nó. Repetidores raramente possuem o relógio correto, então uma resposta podia aparecer horas distante do comando que a originou.",
    ),
    "0.7.2" to listOf(
        "As retransmissões de mensagens diretas agora são identificadas corretamente. Na versão 0.7.1, uma retransmissão só era contabilizada quando havia exatamente uma mensagem enviada para aquele contato em uma janela de dois minutos. Ao enviar várias mensagens em sequência, todos os resultados eram descartados. Agora, a associação é feita pelo intervalo entre os ecos.",
        "Funcionamento confirmado em uma mesh ativa: uma mensagem foi retransmitida por dois nós, e as duas cópias foram recebidas e associadas à mensagem correta.",
        "Uma mensagem agora pode exibir algo como ✗ (tentativa 3) · ↻ 2 — falhou, mas foi retransmitida por dois nós. Isso informa que a mesh transportou a mensagem, embora ninguém tenha respondido, algo que o indicador de entrega sozinho não consegue mostrar.",
        "O indicador na mensagem agora mostra somente o símbolo e a quantidade. A tela de detalhes identifica cada nó pelo nome completo.",
    ),
    "0.7.1" to listOf(
        "As retransmissões agora aparecem na própria mensagem enviada, e a tela de detalhes identifica cada nó na seção \"Retransmitida por\".",
        "As publicações em canais são identificadas com precisão: o aplicativo descriptografa o eco e o compara com sua própria fila de envio. As mensagens diretas são associadas por correlação, e o aplicativo não atribui uma retransmissão quando duas mensagens enviadas podem corresponder ao mesmo resultado.",
        "Quando nenhuma retransmissão é detectada, nada é exibido em vez de \"0\". Um nó que encaminhou sua mensagem, mas cuja cópia não retornou, não pode ser identificado por este rádio.",
        "A terminologia foi corrigida para \"nó\". A primeira medição em uma mesh ativa foi retransmitida por um servidor de sala, e dispositivos companion também encaminham retransmissões de clientes.",
    ),
    "0.7.0" to listOf(
        "Novidade: \"Quem retransmite meus pacotes\" (Nós → ⋮) — veja quais repetidores estão realmente encaminhando seu tráfego. Toque em Enviar anúncio Flood e observe quais deles enviam uma cópia de volta.",
        "Cada linha diferencia \"recebeu seu sinal\" de \"você recebeu o sinal dele\". Somente o repetidor cuja transmissão chegou a este rádio possui um SNR medido e, por isso, somente ele exibe um valor. Um repetidor que realiza as duas funções é identificado como Comunicação bidirecional.",
        "Cada linha é baseada em uma cópia do seu próprio anúncio assinado. Portanto, ninguém pode adicionar um repetidor à sua lista sem possuir sua chave privada.",
        "Esta lista representa um limite mínimo, não um mapa de cobertura. Um repetidor que encaminhou seu tráfego, mas não enviou uma cópia de volta, não pode aparecer. A tela informa essa limitação.",
    ),
    "0.6.7" to listOf(
        "A opção \"Esquecer\" de um nó salvo agora se chama \"Remover\". O termo anterior podia ser confundido com a opção \"Esquecer dispositivo\" do Android, que remove o pareamento Bluetooth. Somente o Android pode executar essa ação.",
        "Depois de alterar o PIN e reiniciar o rádio, o aplicativo informa o que aconteceu e oferece a opção de abrir as configurações do Bluetooth. Caso contrário, o celular tenta se reconectar usando o pareamento antigo, fazendo parecer que o novo PIN não produziu efeito.",
    ),
    "0.6.6" to listOf(
        "A opção Esquecer agora realmente remove o rádio da memória de reconexão automática. Antes, ele permanecia nessa lista, reaparecia na próxima conexão e depois não era encontrado em Nós salvos.",
        "Qualquer conexão bem-sucedida agora adiciona o dispositivo a Nós salvos, inclusive as reconexões automáticas.",
    ),
    "0.6.5" to listOf(
        "Corrige a tela de PIN da versão 0.6.4: ela aceitava PINs que o rádio rejeita (qualquer valor iniciado por 0), informava que o PIN não podia ser lido mesmo quando o nó o disponibilizava e não avisava que era necessário reiniciar o rádio para aplicar a alteração.",
        "A tela agora exibe o PIN configurado e oferece a opção de reiniciar o rádio imediatamente.",
    ),
    "0.6.4" to listOf(
        "Altere o PIN de pareamento Bluetooth do rádio em Configurações → Conexão do rádio → PIN do Bluetooth. Nós sem tela são fornecidos com o PIN 123456, que é público e igual em todos eles.",
        "O PIN atual nunca é exibido, pois o firmware não oferece uma maneira de consultá-lo.",
        "A alteração invalida o pareamento Bluetooth existente com seu celular. O aplicativo agora informa isso antes de prosseguir.",
    ),
    "0.6.3" to listOf(
        "A restauração de um backup agora realmente restaura os contatos. Antes, a opção existia, contabilizava os contatos, mas não os gravava no rádio.",
        "Qualquer QR Code MeshCore agora pode ser lido por qualquer um dos leitores do aplicativo. Antes, um código de contato de repetidor lido pela tela Conversas retornava \"Invalid community code\".",
    ),
    "0.6.2" to listOf(
        "O mapa de rotas encobria as linhas ao redor, e o gesto de pinça para ampliar espalhava as linhas da rota por toda a tela. Agora, o desenho fica limitado à sua própria área.",
        "A tela de informações da mensagem agora permite rolagem. Antes, o mapa empurrava a lista de saltos para fora da área visível.",
    ),
    "0.6.1" to listOf(
        "O mapa de rotas não exibia os blocos do mapa a menos que a aba Mapa tivesse sido aberta anteriormente na mesma sessão. O resultado parecia exatamente com a opção de blocos do mapa desativada.",
        "Uma rota curta ampliava o mapa além do nível máximo que possui blocos disponíveis, produzindo a mesma grade vazia, mas por outro motivo.",
    ),
    "0.6.0" to listOf(
        "A tela de informações da mensagem agora exibe a rota em um mapa. Mantenha uma mensagem recebida pressionada e selecione Informações.",
        "Nós que nunca anunciaram uma localização são posicionados aproximadamente, permitindo visualizar o formato da rota. Eles aparecem com um marcador \"?\" vazado sobre uma linha pontilhada, nunca como um marcador sólido.",
        "Um salto que não pôde ser identificado não recebe uma posição no mapa. A linha que passa por ele é tracejada, indicando que nenhuma rota está sendo afirmada naquele trecho.",
    ),
    "0.5.7" to listOf(
        "Ao tocar em uma notificação de mensagem, agora a conversa correspondente é aberta diretamente, em vez de apenas abrir o aplicativo e deixar você procurá-la. Ao voltar, você retorna à tela Conversas.",
    ),
    "0.5.6" to listOf(
        "As notificações de resposta exibiam a mensagem citada e a resposta juntas. Uma resposta \"good\" para \"yeah\", por exemplo, chegava como \">yeah good\". Agora, a linha exibida antes de expandir mostra somente a resposta; ao expandir, a mensagem citada aparece acima dela.",
    ),
    "0.5.5" to listOf(
        "A lista de conversas mostrava a mensagem à qual alguém respondeu, em vez da própria resposta. Como uma resposta é enviada com o texto citado seguido do que você escreveu, a prévia acabava exibindo os primeiros 80 caracteres da mensagem citada.",
        "As reações agora geram notificações. Muitas vezes, um sinal de positivo é a resposta inteira, mas antes chegava silenciosamente. As notificações são geradas somente para reações às suas próprias mensagens.",
        "Ao abrir uma conversa, sua notificação agora é removida. Antes, ela só era apagada quando você tocava diretamente na notificação.",
        "As opções Enviar anúncio (0 saltos) e Enviar anúncio (Flood) agora estão no menu Conversas. Anunciar sua presença depende da situação e antes exigia navegar por três níveis de Configurações.",
    ),
    "0.5.4" to listOf(
        "A entrada em um repetidor agora é repetida automaticamente quando não há resposta, respeitando o tempo de espera informado pelo rádio, em vez de utilizar um limite fixo de 20 segundos. Na última tentativa, a rota inativa é limpa e a solicitação é enviada por Flood, como acontece com uma mensagem.",
        "Uma senha rejeitada nunca é enviada novamente. Ela não passará a funcionar em uma nova tentativa e, a cada envio, a senha é transmitida em texto sem criptografia.",
        "Agora existem mensagens diferentes para \"O nó rejeitou essa senha\" e \"Nenhuma resposta do nó\", pois cada situação exige uma solução diferente.",
    ),
    "0.5.3" to listOf(
        "Uma mensagem direta que falha duas vezes agora tem uma terceira tentativa por Flood. Antes disso, a rota inativa é removida para que o rádio possa aprender uma rota válida a partir da resposta. Anteriormente, as três tentativas utilizavam a mesma rota defeituosa.",
        "Esse é o comportamento padrão documentado pelo MeshCore. Assim como no aplicativo oficial, ele pode ser desativado em Configurações → Políticas da mesh → Flood na última tentativa de envio.",
    ),
    "0.5.2" to listOf(
        "A ajuda dos comandos não exibe mais \"1 commands\" quando a busca encontra exatamente um resultado.",
    ),
    // The first release in this project's history where the layout was
    // driven on a phone against a live repeater BEFORE it shipped,
    // rather than after.
    "0.5.1" to listOf(
        "Ao tocar em um repetidor, sala ou sensor, o aplicativo agora inicia diretamente o processo de login, que leva às ferramentas de administração. Consultar o status de um repetidor passou de cinco toques e uma rolagem para apenas três toques.",
        "A tela Status agora solicita os dados diretamente ao nó quando é aberta, em vez de exibir cinco botões \"Consultar\" e aguardar uma ação manual.",
        "Não existe mais uma versão da tela administrativa que permita ficar preso sem estar conectado. Você entra na sessão ou retorna à tela anterior.",
        "Aparência, notificações, privacidade e log de diagnóstico voltaram a ficar em uma única tela. Antes, a divisão criava quatro páginas com apenas uma opção cada.",
        "As linhas de Configurações que precisam de um rádio conectado não ficam mais desativadas em cinza. Antes, seis das dez primeiras opções pareciam não funcionar antes mesmo de qualquer configuração.",
        "Mantenha um nó pressionado para abrir seus detalhes: chave, localização, roteamento, renomeação e QR Code.",
    ),
    "0.5.0" to listOf(
        "A administração de repetidores, salas e sensores agora está organizada em um painel central, com uma tela para cada ferramenta: Status, Configurações, Regiões, Identidade, Console e Ajuda dos comandos. Antes, seis abas compartilhavam a mesma tela.",
        "O login em um nó agora é feito por uma caixa de diálogo, e a resposta do nó — ADMIN ou GUEST — é exibida no painel. O nível de acesso da sessão nunca é presumido com base no que você digitou.",
        "Configurações agora é uma lista de páginas, em vez de onze seções expansíveis. Cada linha mostra seu valor atual, permitindo verificar quais meios de conexão estão ativos, qual frequência o rádio utiliza e se os blocos do mapa estão sendo carregados, sem precisar abrir cada página.",
        "Explicações longas agora aparecem em uma única linha, com a opção Mais para expandir, em vez de ocupar três frases em todas as linhas.",
        "Esta versão altera a organização visual do aplicativo. Ela ainda não foi testada com um rádio.",
    ),
    "0.4.0" to listOf(
        "\"Chegou por\": mostra a rota realmente percorrida por uma mensagem recebida, salto por salto. Só aparece quando a rota é conhecida; uma mensagem enviada por Flood informa isso em vez de apresentar uma rota presumida.",
        "O roteamento manual agora permite selecionar e ordenar os repetidores: toque em um repetidor para adicioná-lo e use as setas para alterar a ordem. Não é mais necessário digitar valores hexadecimais.",
        "Backup e restauração da configuração, com segredos criptografados por uma frase secreta ou excluídos do backup.",
        "Configuração do período de retenção de mensagens e uma única ação para apagar os dados locais.",
        "Contatos bloqueados pela chave pública e nomes de remetentes de canais ocultos pelo nome — um filtro, não um bloqueio.",
        "Configurações regionais de rádio e um assistente de configuração na primeira inicialização.",
        "Permissões de contatos, descoberta de nós ativos e níveis de notificação individuais por conversa.",
        "Tabelas de vizinhos dos repetidores e gerenciamento de chaves de identidade.",
        "Nós sensores reconhecidos como um tipo próprio. As rotas são desenhadas no mapa, com lacunas nos trechos em que não é possível posicionar um salto, em vez de desenhar uma linha presumida.",
        "Correções: canais não configurados que apareciam em Conversas; solicitação de rastreamento de rota que nenhum nó respondia; opção \"Aplicar rota\" que não fazia nada silenciosamente; e contagens de saltos que, na verdade, exibiam quantidades de bytes.",
    ),
    // 0.3.0 shipped regions and nothing else. The rest of this list was
    // written into the changelog in the same run but landed AFTER the
    // tag, so the released 0.3.0 build never contained it — moved to
    // 0.4.0, where it actually ships.
    "0.3.0" to listOf(
        "Regiões: escopos Flood identificados por nome, definição de região por canal e descoberta a partir de repetidores próximos.",
        "Administração das regiões dos repetidores.",
    ),
    "0.2.x" to listOf(
        "Administração de repetidores: lista de acessos, ajuda dos comandos, nível de ruído, desvio do relógio e seleção de localização.",
        "Mensagens: links, respostas com citação, reações, rascunhos, fixação de conversas e apelidos.",
        "Telemetria por contato, compartilhamento de canais por QR Code e identificação dos autores de publicações em salas.",
    ),
    "0.1.0" to listOf(
        "Primeira versão: conexões BLE, USB e TCP; mensagens diretas e canais; mapa de nós.",
    ),
)
