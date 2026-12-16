package io.github.ald3b4r4n.nephalem.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.ald3b4r4n.nephalem.core.tr
import io.github.ald3b4r4n.nephalem.ui.AppState
import io.github.ald3b4r4n.nephalem.ui.components.NephalemCard
import io.github.ald3b4r4n.nephalem.ui.components.SectionTitle
import io.github.ald3b4r4n.nephalem.ui.theme.Brand

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheatsScreen(state: AppState, wide: Boolean) {
    val desktop = state.platform.isDesktop
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 980.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(if (wide) 32.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("Painel de trapaças", "Cheat panel", "Panel de trucos"), style = MaterialTheme.typography.headlineMedium)
            Text(
                tr(
                    "Um painel dentro do jogo, disponível em partidas de um jogador. O jogo fica pausado enquanto ele está aberto.",
                    "An in-game panel, available in single player. The game is paused while it is open.",
                    "Un panel dentro del juego, disponible en partidas de un jugador. El juego se pausa mientras está abierto.",
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            NephalemCard(Modifier.fillMaxWidth(), highlight = true) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (desktop) Icons.Rounded.Keyboard else Icons.Rounded.TouchApp, null, tint = Brand.Gold, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(tr("Como abrir", "How to open", "Cómo abrirlo"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (desktop) {
                                tr(
                                    "Pressione Insert ou F10, ou clique no botão NEPHALEM no topo central da tela. Tab troca de aba e Esc fecha.",
                                    "Press Insert or F10, or click the NEPHALEM button at the top center of the screen. Tab switches tabs and Esc closes.",
                                    "Pulsa Insert o F10, o haz clic en el botón NEPHALEM arriba en el centro de la pantalla. Tab cambia de pestaña y Esc cierra.",
                                )
                            } else {
                                tr(
                                    "Toque no botão NEPHALEM no topo central da tela. Toque longo em um item gera a versão mágica; arraste a lista para rolar. O botão ITENS, ao lado, mostra os nomes dos itens no chão (como o Alt no PC).",
                                    "Tap the NEPHALEM button at the top center of the screen. Long-press an item for the magic version; drag the list to scroll. The ITEMS button next to it shows item names on the ground (like Alt on PC).",
                                    "Toca el botón NEPHALEM arriba en el centro de la pantalla. Mantén pulsado un objeto para la versión mágica; arrastra la lista para desplazarte. El botón OBJETOS, al lado, muestra los nombres de los objetos en el suelo (como Alt en PC).",
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SectionTitle(tr("O que dá para fazer", "What you can do", "Qué puedes hacer"))
            val cards = listOf(
                Feature(
                    Icons.Rounded.Backpack, tr("Itens", "Items", "Objetos"), Brand.Gold,
                    tr(
                        "Todos os itens do jogo: armas, armaduras, joias, poções, pergaminhos, livros, itens de missão e todos os únicos. " +
                            "Busca por nome, filtro por categoria e geração direto no inventário (ou no chão, se estiver cheio).",
                        "Every item in the game: weapons, armor, jewelry, potions, scrolls, books, quest items and all uniques. " +
                            "Search by name, filter by category and spawn straight into the inventory (or on the floor if it is full).",
                        "Todos los objetos del juego: armas, armaduras, joyas, pociones, pergaminos, libros, objetos de misión y todos los únicos. " +
                            "Búsqueda por nombre, filtro por categoría y creación directa en el inventario (o en el suelo si está lleno).",
                    ),
                    listOf(tr("Normal ou mágico", "Normal or magic", "Normal o mágico"), tr("Únicos", "Uniques", "Únicos"), tr("Busca", "Search", "Búsqueda")),
                ),
                Feature(
                    Icons.Rounded.Favorite, tr("Jogador", "Player", "Jugador"), Color(0xFFFF6B6B),
                    tr(
                        "Vida infinita (invulnerável), mana infinita, restaurar vida e mana, +50.000 de ouro, subir de nível, atributos " +
                            "no máximo da classe, todas as magias no nível 15, revelar o mapa e identificar tudo.",
                        "Infinite life (invulnerable), infinite mana, restore life and mana, +50,000 gold, level up, class maximum " +
                            "attributes, every spell at level 15, reveal the map and identify everything.",
                        "Vida infinita (invulnerable), maná infinito, restaurar vida y maná, +50.000 de oro, subir de nivel, atributos " +
                            "al máximo de la clase, todos los hechizos a nivel 15, revelar el mapa e identificar todo.",
                    ),
                    listOf(tr("Vida ∞", "Life ∞", "Vida ∞"), tr("Mana ∞", "Mana ∞", "Maná ∞"), tr("Ouro", "Gold", "Oro"), tr("Nível", "Level", "Nivel")),
                ),
                Feature(
                    Icons.Rounded.Map, "Warp", Color(0xFF7FB3FF),
                    tr(
                        "Teleporte para Tristram, qualquer andar da Catedral, Catacumbas, Cavernas e Inferno (e Colmeia/Cripta no Hellfire) " +
                            "e para os níveis especiais de missão, como o Labirinto do Rei Leoric e o Covil do Arcebispo Lazarus. Na cidade: fonte, Wirt e Adria.",
                        "Teleport to Tristram, any floor of the Cathedral, Catacombs, Caves and Hell (and Hive/Crypt in Hellfire) " +
                            "and to the special quest levels, such as King Leoric's Tomb and Archbishop Lazarus' Lair. In town: fountain, Wirt and Adria.",
                        "Teletransporte a Tristram, cualquier piso de la Catedral, Catacumbas, Cavernas e Infierno (y Colmena/Cripta en Hellfire) " +
                            "y a los niveles especiales de misión, como la Tumba del Rey Leoric y la Guarida del Arzobispo Lazarus. En la ciudad: fuente, Wirt y Adria.",
                    ),
                    listOf(tr("16/24 andares", "16/24 floors", "16/24 pisos"), tr("Níveis de missão", "Quest levels", "Niveles de misión"), tr("Fonte · Wirt · Adria", "Fountain · Wirt · Adria", "Fuente · Wirt · Adria")),
                ),
                Feature(
                    Icons.Rounded.AutoStories, tr("Missões", "Quests", "Misiones"), Color(0xFFC79BFF),
                    tr(
                        "Veja o estado de cada missão e conceda, refaça, conclua ou resete quando quiser, inclusive as que o jogo " +
                            "não sorteou para a sua partida. O andar da missão é gerado de novo quando preciso.",
                        "See the state of every quest and grant, redo, complete or reset it whenever you like, including the ones the " +
                            "game did not draw for your playthrough. The quest level is generated again when needed.",
                        "Consulta el estado de cada misión y concédela, rehazla, complétala o reiníciala cuando quieras, incluso las que " +
                            "el juego no sorteó para tu partida. El nivel de la misión se genera de nuevo si hace falta.",
                    ),
                    listOf(tr("Conceder", "Grant", "Conceder"), tr("Concluir", "Complete", "Completar"), tr("Resetar", "Reset", "Reiniciar")),
                ),
            )
            if (wide) {
                cards.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { FeatureCard(it, Modifier.weight(1f)) }
                    }
                }
            } else {
                cards.forEach { FeatureCard(it, Modifier.fillMaxWidth()) }
            }

            NephalemCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = Brand.Flame)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        tr(
                            "As trapaças ficam desativadas no multijogador para não dessincronizar a partida dos outros jogadores. " +
                                "Personagens alterados continuam salvos normalmente.",
                            "Cheats are disabled in multiplayer so other players' games do not go out of sync. " +
                                "Modified characters are saved as usual.",
                            "Los trucos se desactivan en multijugador para no desincronizar la partida de los demás jugadores. " +
                                "Los personajes modificados se guardan con normalidad.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private data class Feature(val icon: ImageVector, val title: String, val accent: Color, val text: String, val tags: List<String>)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeatureCard(f: Feature, modifier: Modifier) {
    NephalemCard(modifier) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(f.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(f.icon, null, tint = f.accent)
                }
                Spacer(Modifier.width(12.dp))
                Text(f.title, style = MaterialTheme.typography.titleLarge)
            }
            Text(f.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                f.tags.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = f.accent,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(f.accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
