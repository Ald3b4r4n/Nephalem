package io.github.ald3b4r4n.nephalem.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.ald3b4r4n.nephalem.core.RenderScale
import io.github.ald3b4r4n.nephalem.core.UpscaleFilter
import io.github.ald3b4r4n.nephalem.ui.AppState
import io.github.ald3b4r4n.nephalem.ui.components.ChoiceTile
import io.github.ald3b4r4n.nephalem.ui.components.NephalemCard
import io.github.ald3b4r4n.nephalem.ui.components.SectionTitle
import io.github.ald3b4r4n.nephalem.ui.components.SwitchRow
import io.github.ald3b4r4n.nephalem.ui.theme.Brand

@Composable
fun GraphicsScreen(state: AppState, wide: Boolean) {
    val s by state.settings.collectAsState()
    val (screenW, screenH) = state.screenSize

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 980.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(if (wide) 32.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Gráficos", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Os filtros rodam na GPU dentro do motor. O FSR 1.0 da AMD reconstrói a imagem a partir da resolução interna " +
                    "até a da sua tela, com bordas nítidas e sem serrilhado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val columns: @Composable (left: @Composable () -> Unit, right: @Composable () -> Unit) -> Unit = { left, right ->
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { left() }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { right() }
                    }
                } else {
                    left()
                    right()
                }
            }

            columns(
                {
                    SectionTitle("Filtro de upscale")
                    UpscaleFilter.entries.forEach { f ->
                        ChoiceTile(
                            f.label,
                            f.description,
                            selected = s.filter == f,
                            badge = if (f == UpscaleFilter.FSR) "RECOMENDADO" else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) { state.update { it.copy(filter = f) } }
                    }
                },
                {
                    SectionTitle("Resolução interna")
                    RenderScale.entries.forEach { r ->
                        val (w, h) = r.resolution(screenW, screenH)
                        ChoiceTile(
                            "${r.label}  ·  ${w}×${h}",
                            r.description,
                            selected = s.renderScale == r,
                            modifier = Modifier.fillMaxWidth(),
                        ) { state.update { it.copy(renderScale = r) } }
                    }
                },
            )

            SectionTitle("Ajustes")
            NephalemCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text("Nitidez (RCAS): ${sharpnessLabel(s.sharpness)}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Usada pelos filtros FSR e Nitidez. Valores menores deixam a imagem mais nítida.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val steps = listOf(0, 2, 4, 6, 8, 10, 15, 20)
                    Slider(
                        value = steps.indexOf(s.sharpness).coerceAtLeast(0).toFloat(),
                        onValueChange = { v -> state.update { it.copy(sharpness = steps[v.toInt().coerceIn(0, steps.lastIndex)]) } },
                        valueRange = 0f..steps.lastIndex.toFloat(),
                        steps = steps.size - 2,
                        enabled = s.filter == UpscaleFilter.FSR || s.filter == UpscaleFilter.SHARPEN,
                        colors = SliderDefaults.colors(thumbColor = Brand.Gold, activeTrackColor = MaterialTheme.colorScheme.primary),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (state.platform.isDesktop) {
                    SwitchRow("Tela cheia", "Ocupa o monitor inteiro sem bordas.", s.fullscreen) { v -> state.update { it.copy(fullscreen = v) } }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                SwitchRow("Sincronização vertical (VSync)", "Evita cortes na imagem; desligue para limitar FPS pela CPU.", s.vsync) { v ->
                    state.update { it.copy(vsync = v) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow("Escala inteira", "Apenas múltiplos exatos (pixel perfeito, pode deixar bordas).", s.integerScaling) { v ->
                    state.update { it.copy(integerScaling = v) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow("Mostrar FPS", "Exibe os quadros por segundo no canto da tela.", s.showFps) { v -> state.update { it.copy(showFps = v) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow("Pular vídeos de abertura", "Vai direto ao menu principal.", s.skipIntro) { v -> state.update { it.copy(skipIntro = v) } }
            }

            SectionTitle("Texturas HD")
            NephalemCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pacotes de texturas", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Não há um pacote HD pronto e livre para download: os projetos de arte HD (ex.: diablo1-4k, " +
                            "diablo-hd-bundle) geram as texturas por IA a partir da sua própria cópia do jogo e usam forks com " +
                            "carregador próprio. O Nephalem melhora a imagem com FSR e filtros na GPU; mods .mpq compatíveis " +
                            "com o DevilutionX (sons, fontes, interface) vão na pasta \"mods\" dos dados do jogo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun sharpnessLabel(v: Int) = when {
    v == 0 -> "máxima"
    v <= 4 -> "alta"
    v <= 10 -> "média"
    else -> "suave"
}
