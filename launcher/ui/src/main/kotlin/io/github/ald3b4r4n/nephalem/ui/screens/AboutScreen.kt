package io.github.ald3b4r4n.nephalem.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallDesktop
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

import io.github.ald3b4r4n.nephalem.core.tr
import io.github.ald3b4r4n.nephalem.ui.AppState
import io.github.ald3b4r4n.nephalem.ui.Updater
import io.github.ald3b4r4n.nephalem.ui.components.ProgressBar
import io.github.ald3b4r4n.nephalem.ui.components.NephalemCard
import io.github.ald3b4r4n.nephalem.ui.Screen
import io.github.ald3b4r4n.nephalem.ui.theme.Brand
import io.github.ald3b4r4n.nephalem.ui.theme.LocalNephalemColors

private const val SITE = "https://antoniorafael.com.br"
private const val GITHUB = "https://github.com/Ald3b4r4n"
private const val LINKEDIN = "https://www.linkedin.com/in/antonio-rafael-souza-cruz-de-noronha-249539111/"
private val Gold = Color(0xFFF5C76B)

/** Tela "Sobre": o desenvolvedor, links do projeto e o cartão de atualização. */
@Composable
fun AboutScreen(state: AppState, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    fun open(url: String) = runCatching { uri.openUri(url) }
    val photo = remember { state.platform.imageResource("about_photo.jpg") }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            // Cabeçalho com gradiente da marca e foto
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(Brush.verticalGradient(listOf(Brand.Blood, Color(0xFF4A0E12), Brand.Night))),
            ) {
                IconButton(onClick = { state.go(Screen.HOME) }, modifier = Modifier.padding(4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Voltar", "Back", "Volver"), tint = Color.White)
                }
                Column(
                    Modifier.fillMaxWidth().padding(top = 40.dp, bottom = 28.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val photoModifier = Modifier.size(112.dp).clip(CircleShape).border(3.dp, Gold, CircleShape)
                    if (photo != null) {
                        Image(photo, contentDescription = "Antônio Rafael", contentScale = ContentScale.Crop, modifier = photoModifier)
                    } else {
                        Box(photoModifier.background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Person, null, Modifier.size(56.dp), tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Antônio Rafael", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(tr("Desenvolvedor Android e Desktop", "Android and Desktop Developer", "Desarrollador Android y Desktop"), style = MaterialTheme.typography.titleMedium, color = Gold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "CEO — A&R Software Development",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }

            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                UpdateCard(state.updater)

                Text(
                    tr(
                        "Projeto e desenvolvo aplicativos Android, nativos em Kotlin e multiplataforma em Flutter, " +
                            "e softwares para desktop em C++, C# e Python. Arquitetura sólida, desempenho e qualidade, " +
                            "do protótipo à entrega.",
                        "I design and build Android apps, native in Kotlin and cross-platform in Flutter, " +
                            "and desktop software in C++, C# and Python. Solid architecture, performance and quality, " +
                            "from prototype to delivery.",
                        "Diseño y desarrollo aplicaciones Android, nativas en Kotlin y multiplataforma en Flutter, " +
                            "y software de escritorio en C++, C# y Python. Arquitectura sólida, rendimiento y calidad, " +
                            "del prototipo a la entrega.",
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    tr(
                        "Engenheiro de Software, policial militar, casado e pai. Fundei a A&R Software Development " +
                            "para construir produtos digitais que resolvem problemas reais do dia a dia.",
                        "Software engineer, military police officer, husband and father. I founded A&R Software Development " +
                            "to build digital products that solve real everyday problems.",
                        "Ingeniero de software, policía militar, casado y padre. Fundé A&R Software Development " +
                            "para crear productos digitales que resuelven problemas reales del día a día.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                StackCard(
                    Icons.Rounded.PhoneAndroid, "Android", tr("Apps nativos e multiplataforma, offline-first.", "Native and cross-platform apps, offline-first.", "Apps nativas y multiplataforma, offline-first."),
                    listOf("Kotlin", "Jetpack Compose", "Flutter", "Dart", "Room"), Color(0xFFB794FF),
                )
                StackCard(
                    Icons.Rounded.Computer, "Desktop", tr("Software para Windows, do utilitário ao runtime nativo.", "Windows software, from utilities to native runtimes.", "Software para Windows, de utilidades a runtimes nativos."),
                    listOf("C++", "C#", "Python", "Kotlin", "Compose Multiplatform", "CMake"), Color(0xFF6EA8FF),
                )

                Text("Links", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                LinkRow(Icons.Rounded.Language, tr("Site e portfólio", "Website and portfolio", "Sitio y portafolio"), "antoniorafael.com.br") { open(SITE) }
                LinkRow(Icons.Rounded.Code, tr("Repositório do Nephalem", "Nephalem repository", "Repositorio de Nephalem"), state.updater.repoUrl.removePrefix("https://")) { open(state.updater.repoUrl) }
                LinkRow(Icons.Rounded.Code, "GitHub", "github.com/Ald3b4r4n") { open(GITHUB) }
                LinkRow(Icons.Rounded.Work, "LinkedIn", "Antônio Rafael Souza Cruz de Noronha") { open(LINKEDIN) }

                Text(tr("Sobre o Nephalem", "About Nephalem", "Acerca de Nephalem"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                NephalemCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            tr(
                                "O Nephalem é uma edição do DevilutionX, a reconstrução aberta do motor de Diablo (1996), com launcher " +
                                    "próprio, painel de trapaças, filtros gráficos na GPU (AMD FSR 1.0) e atualização automática.",
                                "Nephalem is an edition of DevilutionX, the open rebuild of the Diablo (1996) engine, with its own " +
                                    "launcher, cheat panel, GPU graphics filters (AMD FSR 1.0) and automatic updates.",
                                "Nephalem es una edición de DevilutionX, la reconstrucción abierta del motor de Diablo (1996), con " +
                                    "launcher propio, panel de trucos, filtros gráficos en la GPU (AMD FSR 1.0) y actualización automática.",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            tr(
                                "Os dados do jogo não acompanham o app: use o DIABDAT.MPQ do seu Diablo original (CD ou GOG).",
                                "Game data is not included: use DIABDAT.MPQ from your original Diablo (CD or GOG).",
                                "Los datos del juego no vienen con la app: usa el DIABDAT.MPQ de tu Diablo original (CD o GOG).",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                LinkRow(Icons.Rounded.Code, tr("DevilutionX (projeto original)", "DevilutionX (original project)", "DevilutionX (proyecto original)"), "github.com/diasurgical/DevilutionX") { open("https://github.com/diasurgical/DevilutionX") }

                Text(tr("Licenças", "Licenses", "Licencias"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                NephalemCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LicenseLine("DevilutionX", "Sustainable Use License 1.0 · " + tr("uso e distribuição gratuitos e não comerciais", "free, non-commercial use and distribution", "uso y distribución gratuitos y no comerciales"))
                        LicenseLine("AMD FidelityFX Super Resolution 1.0", "MIT License · © 2021 Advanced Micro Devices, Inc.")
                        LicenseLine("SDL2, Kotlin, Jetpack Compose, Compose Multiplatform", "zlib / Apache License 2.0")
                        LicenseLine(
                            tr("Diablo e Hellfire", "Diablo and Hellfire", "Diablo y Hellfire"),
                            tr(
                                "Marcas e conteúdo da Blizzard Entertainment. Projeto de fãs sem vínculo com a Blizzard; nenhum dado do jogo é distribuído.",
                                "Trademarks and content of Blizzard Entertainment. Fan project not affiliated with Blizzard; no game data is distributed.",
                                "Marcas y contenido de Blizzard Entertainment. Proyecto de fans sin vínculo con Blizzard; no se distribuye ningún dato del juego.",
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    val logo = remember { state.platform.imageResource("nephalem.png") }
                    if (logo != null) Image(logo, "Nephalem", Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Nephalem ${state.platform.appVersion}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Kotlin + Compose · DevilutionX (C++) · FSR 1.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    tr("Feito no Brasil por Antônio Rafael", "Made in Brazil by Antônio Rafael", "Hecho en Brasil por Antônio Rafael"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StackCard(icon: ImageVector, title: String, lead: String, tech: List<String>, accent: Color) {
    NephalemCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = accent) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(lead, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tech.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    NephalemCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
        }
    }
}

/** Cartão do updater: verificar, baixar com progresso e instalar a release do GitHub. */
@Composable
fun UpdateCard(updater: Updater, modifier: Modifier = Modifier, compact: Boolean = false) {
    val state by updater.state.collectAsState()
    val uri = LocalUriHandler.current
    val highlight = state is Updater.State.Available || state is Updater.State.Downloading || state is Updater.State.Ready
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (highlight) MaterialTheme.colorScheme.primaryContainer else LocalNephalemColors.current.card)
            .border(1.dp, if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else LocalNephalemColors.current.cardBorder, RoundedCornerShape(24.dp))
            .animateContentSize(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (val s = state) {
                Updater.State.Idle -> {
                    Header(Icons.Rounded.SystemUpdate, tr("Versão", "Version", "Versión") + " ${updater.currentVersion}", tr("Atualizações pelo GitHub Releases", "Updates via GitHub Releases", "Actualizaciones por GitHub Releases"))
                    Button(onClick = { updater.check() }) { Text(tr("Verificar atualização", "Check for updates", "Buscar actualización")) }
                }
                Updater.State.Checking -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(tr("Consultando o GitHub…", "Checking GitHub…", "Consultando GitHub…"))
                    }
                }
                is Updater.State.UpToDate -> {
                    Header(
                        Icons.Rounded.CheckCircle,
                        tr("Você está na versão mais recente", "You are on the latest version", "Tienes la versión más reciente"),
                        tr("Instalada", "Installed", "Instalada") + ": ${updater.currentVersion} · " + tr("Última", "Latest", "Última") + ": ${s.latest}",
                    )
                    OutlinedButton(onClick = { updater.check() }) { Text(tr("Verificar de novo", "Check again", "Buscar de nuevo")) }
                }
                is Updater.State.Available -> {
                    val size = s.asset?.size?.takeIf { it > 0 }?.let { " · ${"${it / (1024 * 1024)} MB"}" } ?: ""
                    Header(Icons.Rounded.NewReleases, tr("Nova versão", "New version", "Nueva versión") + " ${s.release.version}", tr("Instalada", "Installed", "Instalada") + ": ${updater.currentVersion}$size")
                    if (!compact && s.release.notes.isNotBlank()) {
                        Text(
                            releaseNotesText(s.release.notes),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState()),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (s.asset != null) {
                            Button(onClick = { updater.download(s.release) }) {
                                Icon(Icons.Rounded.CloudDownload, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tr("Baixar e instalar", "Download and install", "Descargar e instalar"))
                            }
                        }
                        TextButton(onClick = { runCatching { uri.openUri(s.release.pageUrl) } }) { Text(tr("Ver no GitHub", "View on GitHub", "Ver en GitHub")) }
                    }
                }
                is Updater.State.Downloading -> {
                    Header(
                        Icons.Rounded.CloudDownload,
                        tr("Baixando", "Downloading", "Descargando") + " ${s.release.version}…",
                        s.progress?.let { "${(it * 100).toInt()}%" } ?: tr("Iniciando…", "Starting…", "Iniciando…"),
                    )
                    ProgressBar(s.progress ?: 0f, indeterminate = s.progress == null)
                    TextButton(onClick = { updater.cancel() }) { Text(tr("Cancelar", "Cancel", "Cancelar")) }
                }
                is Updater.State.Ready -> {
                    val desktop = s.file.name.endsWith(".exe", true) || s.file.name.endsWith(".msi", true)
                    Header(
                        if (desktop) Icons.Rounded.InstallDesktop else Icons.Rounded.InstallMobile,
                        tr("Pronto para instalar", "Ready to install", "Listo para instalar") + " ${s.release.version}",
                        if (desktop) {
                            tr("O launcher fecha e o instalador assume", "The launcher closes and the installer takes over", "El launcher se cierra y el instalador continúa")
                        } else {
                            tr("APK verificado (assinatura e integridade)", "APK verified (signature and integrity)", "APK verificado (firma e integridad)")
                        },
                    )
                    if (!updater.canInstall()) {
                        Text(tr("Permita que o Nephalem instale apps para concluir a atualização.", "Allow Nephalem to install apps to finish the update.", "Permite que Nephalem instale apps para completar la actualización."), style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { updater.requestInstallPermission() }) { Text(tr("Permitir", "Allow", "Permitir")) }
                            OutlinedButton(onClick = { updater.install(s.file) }) { Text(tr("Instalar", "Install", "Instalar")) }
                        }
                    } else {
                        Button(onClick = { updater.install(s.file) }) {
                            Icon(if (desktop) Icons.Rounded.InstallDesktop else Icons.Rounded.InstallMobile, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Instalar agora", "Install now", "Instalar ahora"))
                        }
                    }
                }
                is Updater.State.Failed -> {
                    Header(Icons.Rounded.ErrorOutline, tr("Não foi possível atualizar", "Could not update", "No se pudo actualizar"), s.message)
                    Button(onClick = { s.release?.let { updater.download(it) } ?: updater.check() }) { Text(tr("Tentar de novo", "Try again", "Reintentar")) }
                }
            }
        }
    }
}

@Composable
private fun Header(icon: ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LicenseLine(title: String, detail: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Notas da release em texto simples: se houver parágrafos "**Português:**", "**English:**" e "**Español:**",
 * mostra só o do idioma atual; remove a marcação markdown.
 */
private fun releaseNotesText(notes: String): String {
    val marker = Regex("""^\*\*(Português|English|Español):\*\*\s*""")
    val paragraphs = notes.split(Regex("""\n\s*\n""")).map { it.trim() }.filter { it.isNotEmpty() }
    val wanted = tr("Português", "English", "Español")
    val mine = paragraphs.firstOrNull { marker.find(it)?.groupValues?.get(1) == wanted }
    val chosen = if (mine != null) {
        // Parágrafo do idioma + trechos comuns (sem marcador de idioma).
        listOf(mine.replace(marker, "")) + paragraphs.filter { marker.find(it) == null }
    } else {
        paragraphs
    }
    return chosen.joinToString("\n\n")
        .lines()
        .filterNot { it.startsWith("|") || it.startsWith("---") }
        .joinToString("\n") { it.replace("**", "").replace(Regex("^#+\\s*"), "").replace(Regex("^[-*]\\s+"), "• ") }
        .trim()
}
