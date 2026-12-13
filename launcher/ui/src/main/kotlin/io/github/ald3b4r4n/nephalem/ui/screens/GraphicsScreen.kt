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
import io.github.ald3b4r4n.nephalem.core.tr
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
            Text(tr("Gráficos", "Graphics", "Gráficos"), style = MaterialTheme.typography.headlineMedium)
            Text(
                tr(
                    "Os filtros rodam na GPU dentro do motor. O FSR 1.0 da AMD reconstrói a imagem a partir da resolução interna " +
                        "até a da sua tela, com bordas nítidas e sem serrilhado.",
                    "Filters run on the GPU inside the engine. AMD FSR 1.0 rebuilds the image from the internal resolution " +
                        "up to your screen's, with sharp edges and no jaggies.",
                    "Los filtros se ejecutan en la GPU dentro del motor. AMD FSR 1.0 reconstruye la imagen desde la resolución " +
                        "interna hasta la de tu pantalla, con bordes nítidos y sin dientes de sierra.",
                ),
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
                    SectionTitle(tr("Filtro de upscale", "Upscale filter", "Filtro de escalado"))
                    UpscaleFilter.entries.forEach { f ->
                        ChoiceTile(
                            f.label,
                            f.description,
                            selected = s.filter == f,
                            badge = if (f == UpscaleFilter.FSR) tr("RECOMENDADO", "RECOMMENDED", "RECOMENDADO") else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) { state.update { it.copy(filter = f) } }
                    }
                },
                {
                    SectionTitle(tr("Resolução interna", "Internal resolution", "Resolución interna"))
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

            SectionTitle(tr("Ajustes", "Settings", "Ajustes"))
            NephalemCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(tr("Nitidez (RCAS)", "Sharpness (RCAS)", "Nitidez (RCAS)") + ": ${sharpnessLabel(s.sharpness)}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr(
                            "Usada pelos filtros FSR e Nitidez. Valores menores deixam a imagem mais nítida.",
                            "Used by the FSR and Sharpen filters. Lower values give a sharper image.",
                            "La usan los filtros FSR y Nitidez. Valores menores dan una imagen más nítida.",
                        ),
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
                    SwitchRow(
                        tr("Tela cheia", "Fullscreen", "Pantalla completa"),
                        tr("Ocupa o monitor inteiro sem bordas.", "Fills the whole monitor, borderless.", "Ocupa todo el monitor sin bordes."),
                        s.fullscreen,
                    ) { v -> state.update { it.copy(fullscreen = v) } }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                SwitchRow(
                    tr("Sincronização vertical (VSync)", "Vertical sync (VSync)", "Sincronización vertical (VSync)"),
                    tr(
                        "Evita cortes na imagem; desligue para limitar FPS pela CPU.",
                        "Prevents tearing; turn off to cap FPS on the CPU.",
                        "Evita cortes en la imagen; desactívalo para limitar los FPS por CPU.",
                    ),
                    s.vsync,
                ) { v ->
                    state.update { it.copy(vsync = v) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    tr("Escala inteira", "Integer scaling", "Escalado entero"),
                    tr(
                        "Apenas múltiplos exatos (pixel perfeito, pode deixar bordas).",
                        "Exact multiples only (pixel perfect, may leave borders).",
                        "Solo múltiplos exactos (píxel perfecto, puede dejar bordes).",
                    ),
                    s.integerScaling,
                ) { v ->
                    state.update { it.copy(integerScaling = v) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    tr("Mostrar FPS", "Show FPS", "Mostrar FPS"),
                    tr("Exibe os quadros por segundo no canto da tela.", "Shows frames per second in the corner.", "Muestra los fotogramas por segundo en la esquina."),
                    s.showFps,
                ) { v -> state.update { it.copy(showFps = v) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    tr("Pular vídeos de abertura", "Skip intro videos", "Saltar vídeos de introducción"),
                    tr("Vai direto ao menu principal.", "Goes straight to the main menu.", "Va directo al menú principal."),
                    s.skipIntro,
                ) { v -> state.update { it.copy(skipIntro = v) } }
            }

            SectionTitle(tr("Texturas HD", "HD textures", "Texturas HD"))
            NephalemCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Pacotes de texturas", "Texture packs", "Paquetes de texturas"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr(
                            "Não há um pacote HD pronto e livre para download: os projetos de arte HD (ex.: diablo1-4k, " +
                                "diablo-hd-bundle) geram as texturas por IA a partir da sua própria cópia do jogo e usam forks com " +
                                "carregador próprio. O Nephalem melhora a imagem com FSR e filtros na GPU; mods .mpq compatíveis " +
                                "com o DevilutionX (sons, fontes, interface) vão na pasta \"mods\" dos dados do jogo.",
                            "There is no ready, free HD pack to download: HD art projects (e.g. diablo1-4k, diablo-hd-bundle) " +
                                "AI-generate textures from your own copy of the game and use forks with their own loader. Nephalem " +
                                "improves the image with FSR and GPU filters; .mpq mods compatible with DevilutionX (sounds, fonts, " +
                                "interface) go in the \"mods\" folder of the game data.",
                            "No hay un paquete HD listo y libre para descargar: los proyectos de arte HD (p. ej. diablo1-4k, " +
                                "diablo-hd-bundle) generan las texturas con IA a partir de tu propia copia del juego y usan forks con " +
                                "cargador propio. Nephalem mejora la imagen con FSR y filtros en la GPU; los mods .mpq compatibles " +
                                "con DevilutionX (sonidos, fuentes, interfaz) van en la carpeta \"mods\" de los datos del juego.",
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

private fun sharpnessLabel(v: Int) = when {
    v == 0 -> tr("máxima", "maximum", "máxima")
    v <= 4 -> tr("alta", "high", "alta")
    v <= 10 -> tr("média", "medium", "media")
    else -> tr("suave", "soft", "suave")
}
