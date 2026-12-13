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
            Text("Painel de trapaças", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Um painel dentro do jogo, disponível em partidas de um jogador. O jogo fica pausado enquanto ele está aberto.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            NephalemCard(Modifier.fillMaxWidth(), highlight = true) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (desktop) Icons.Rounded.Keyboard else Icons.Rounded.TouchApp, null, tint = Brand.Gold, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Como abrir", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (desktop) {
                                "Pressione Insert ou F10, ou clique no botão NEPHALEM no canto superior direito da tela. " +
                                    "Tab troca de aba e Esc fecha."
                            } else {
                                "Toque no botão NEPHALEM no canto superior direito da tela. Toque longo em um item gera a versão mágica; " +
                                    "arraste a lista para rolar."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SectionTitle("O que dá para fazer")
            val cards = listOf(
                Feature(
                    Icons.Rounded.Backpack, "Itens", Brand.Gold,
                    "Todos os itens do jogo: armas, armaduras, joias, poções, pergaminhos, livros, itens de missão e todos os únicos. " +
                        "Busca por nome, filtro por categoria e geração direto no inventário (ou no chão, se estiver cheio).",
                    listOf("Normal ou mágico", "Únicos", "Busca"),
                ),
                Feature(
                    Icons.Rounded.Favorite, "Jogador", Color(0xFFFF6B6B),
                    "Vida infinita (invulnerável), mana infinita, restaurar vida e mana, +50.000 de ouro, subir de nível, atributos " +
                        "no máximo da classe, todas as magias no nível 15, revelar o mapa e identificar tudo.",
                    listOf("Vida ∞", "Mana ∞", "Ouro", "Nível"),
                ),
                Feature(
                    Icons.Rounded.Map, "Warp", Color(0xFF7FB3FF),
                    "Teleporte para Tristram, qualquer andar da Catedral, Catacumbas, Cavernas e Inferno (e Colmeia/Cripta no Hellfire) " +
                        "e para os níveis especiais de missão, como o Labirinto do Rei Leoric e o Covil do Arcebispo Lazarus.",
                    listOf("16/24 andares", "Níveis de missão"),
                ),
            )
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards.forEach { FeatureCard(it, Modifier.weight(1f)) }
                }
            } else {
                cards.forEach { FeatureCard(it, Modifier.fillMaxWidth()) }
            }

            NephalemCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = Brand.Flame)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        "As trapaças ficam desativadas no multijogador para não dessincronizar a partida dos outros jogadores. " +
                            "Personagens alterados continuam salvos normalmente.",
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
