package io.github.ald3b4r4n.nephalem.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.requiredWidth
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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ald3b4r4n.nephalem.core.GameEdition
import io.github.ald3b4r4n.nephalem.core.Language
import io.github.ald3b4r4n.nephalem.core.tr
import io.github.ald3b4r4n.nephalem.ui.AppState
import io.github.ald3b4r4n.nephalem.ui.ImportState
import io.github.ald3b4r4n.nephalem.ui.Screen
import io.github.ald3b4r4n.nephalem.ui.Updater
import io.github.ald3b4r4n.nephalem.ui.components.FireButton
import io.github.ald3b4r4n.nephalem.ui.components.NephalemCard
import io.github.ald3b4r4n.nephalem.ui.components.ProgressBar
import io.github.ald3b4r4n.nephalem.ui.components.StatusPill
import io.github.ald3b4r4n.nephalem.ui.theme.Brand

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(state: AppState, wide: Boolean, compactHeight: Boolean, hero: ImageBitmap? = null) {
    val settings by state.settings.collectAsState()
    val data by state.data.collectAsState()
    val import by state.import.collectAsState()
    val update by state.updater.state.collectAsState()
    val icon = remember { state.platform.imageResource("nephalem.png") }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (wide) 48.dp else 20.dp,
                    vertical = if (hero != null) 12.dp else if (compactHeight) 12.dp else 28.dp,
                ),
            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            // Aviso de atualização no topo
            if (update is Updater.State.Available) {
                val s = update as Updater.State.Available
                NephalemCard(Modifier.widthIn(max = 520.dp).fillMaxWidth(), highlight = true) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = Brand.Gold)
                        Spacer(Modifier.width(12.dp))
                        Text(tr("Nova versão ${s.release.version} disponível", "New version ${s.release.version} available", "Nueva versión ${s.release.version} disponible"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { state.go(Screen.ABOUT) }) { Text(tr("Atualizar", "Update", "Actualizar")) }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (hero != null) {
                // Celular em pé: título sobre o céu e a arte inteira logo abaixo, apagando-se no fundo.
                HeroHeader(hero, screenWidth) { TitleBlock(wide) }
                Spacer(Modifier.height(4.dp))
            } else {
                Spacer(Modifier.height(if (compactHeight) 0.dp else if (wide) 40.dp else 24.dp))

                if (!wide && icon != null && !compactHeight) {
                    Image(
                        icon,
                        contentDescription = null,
                        modifier = Modifier.size(112.dp).shadow(24.dp, RoundedCornerShape(24.dp), spotColor = Brand.Ember).clip(RoundedCornerShape(24.dp)),
                    )
                    Spacer(Modifier.height(16.dp))
                }

                TitleBlock(wide)

                Spacer(Modifier.height(if (compactHeight) 16.dp else 32.dp))
            }

            FireButton(
                text = if (data.ready) tr("JOGAR", "PLAY", "JUGAR") else tr("IMPORTAR DADOS", "IMPORT DATA", "IMPORTAR DATOS"),
                icon = if (data.ready) Icons.Rounded.PlayArrow else Icons.Rounded.FolderOpen,
                enabled = import is ImportState.Idle,
                modifier = Modifier.widthIn(min = 260.dp),
            ) {
                if (data.ready) state.play() else state.importData()
            }

            if (data.hasHellfire) {
                Spacer(Modifier.height(16.dp))
                SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 320.dp)) {
                    GameEdition.entries.forEachIndexed { i, edition ->
                        SegmentedButton(
                            selected = settings.edition == edition,
                            onClick = { state.update { it.copy(edition = edition) } },
                            shape = SegmentedButtonDefaults.itemShape(i, GameEdition.entries.size),
                        ) { Text(edition.label) }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // Dados do jogo
            NephalemCard(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storage, null, tint = Brand.Gold)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Dados do jogo", "Game data", "Datos del juego"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                data.diabdat?.let { "${it.name} · ${it.length() / (1024 * 1024)} MB" }
                                    ?: tr(
                                        "O Nephalem precisa do DIABDAT.MPQ do seu Diablo original (CD ou GOG).",
                                        "Nephalem needs DIABDAT.MPQ from your original Diablo (CD or GOG).",
                                        "Nephalem necesita el DIABDAT.MPQ de tu Diablo original (CD o GOG).",
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(if (data.ready) tr("Pronto", "Ready", "Listo") else tr("Faltando", "Missing", "Falta"), data.ready)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            if (data.hasHellfire) tr("Hellfire instalado", "Hellfire installed", "Hellfire instalado") else tr("Hellfire opcional", "Hellfire optional", "Hellfire opcional"),
                            data.hasHellfire,
                        )
                        StatusPill(tr("Filtro", "Filter", "Filtro") + ": ${settings.filter.label}", true)
                        StatusPill(settings.renderScale.label, true)
                    }
                    when (val s = import) {
                        is ImportState.Running -> {
                            Text(tr("Copiando arquivos…", "Copying files…", "Copiando archivos…"), style = MaterialTheme.typography.bodySmall)
                            ProgressBar(s.progress ?: 0f, indeterminate = s.progress == null)
                        }
                        ImportState.Idle -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { state.importData() }) {
                                Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (data.ready) tr("Trocar / adicionar MPQ", "Change / add MPQ", "Cambiar / añadir MPQ") else tr("Selecionar DIABDAT.MPQ", "Select DIABDAT.MPQ", "Seleccionar DIABDAT.MPQ"))
                            }
                            if (state.platform.isDesktop) {
                                TextButton(onClick = { state.platform.openFolder(state.platform.dataDir) }) { Text(tr("Abrir pasta", "Open folder", "Abrir carpeta")) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))

            // Idioma do launcher e do jogo
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, null, tint = Brand.Ash, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                SingleChoiceSegmentedButtonRow {
                    Language.entries.forEachIndexed { i, lang ->
                        SegmentedButton(
                            selected = settings.language == lang,
                            onClick = { state.setLanguage(lang) },
                            shape = SegmentedButtonDefaults.itemShape(i, Language.entries.size),
                            label = { Text(lang.label, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TitleBlock(wide: Boolean) {
    Column(horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally) {
            Text(
                "NEPHALEM",
                style = TextStyle(
                    brush = Brush.verticalGradient(listOf(Brand.GoldLight, Brand.Gold, Brand.GoldDark)),
                    fontSize = if (wide) 76.sp else 48.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
                    letterSpacing = if (wide) 10.sp else 6.sp,
                    shadow = Shadow(Brand.Ember.copy(alpha = 0.8f), blurRadius = 28f),
                ),
                textAlign = if (wide) TextAlign.Start else TextAlign.Center,
            )
            Text(
                tr("As trevas de Tristram, remasterizadas.", "The darkness of Tristram, remastered.", "Las tinieblas de Tristram, remasterizadas."),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFE9D8CF),
                textAlign = if (wide) TextAlign.Start else TextAlign.Center,
            )
            Text(
                tr("Baseado no DevilutionX · FSR 1.0 · Painel de trapaças", "Based on DevilutionX · FSR 1.0 · Cheat panel", "Basado en DevilutionX · FSR 1.0 · Panel de trucos"),
                style = MaterialTheme.typography.bodySmall,
                color = Brand.Ash,
            )
    }
}

/**
 * Arte de abertura em largura total (sai do recuo lateral da coluna), com o [title] sobre o céu.
 * As bordas de cima e de baixo somem em degradê e a parte de baixo fica sob o botão Jogar.
 */
@Composable
private fun HeroHeader(hero: ImageBitmap, screenWidth: Dp, title: @Composable () -> Unit) {
    val artTop = 60.dp
    val overlap = 44.dp
    Box(
        Modifier
            .requiredWidth(screenWidth)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val cut = overlap.roundToPx().coerceAtMost(placeable.height)
                layout(placeable.width, placeable.height - cut) { placeable.place(0, 0) }
            },
    ) {
        Image(
            hero,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(top = artTop)
                .fillMaxWidth()
                .aspectRatio(hero.width.toFloat() / hero.height)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.22f to Color.Black,
                            0.74f to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
        Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 20.dp)) { title() }
    }
}
