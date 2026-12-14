package io.github.ald3b4r4n.nephalem.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.ald3b4r4n.nephalem.core.GameSettings
import io.github.ald3b4r4n.nephalem.core.ReleaseAsset
import io.github.ald3b4r4n.nephalem.core.ReleaseInfo
import io.github.ald3b4r4n.nephalem.core.tr
import io.github.ald3b4r4n.nephalem.ui.AppState
import io.github.ald3b4r4n.nephalem.ui.NephalemApp
import io.github.ald3b4r4n.nephalem.ui.Platform
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import javax.swing.UIManager
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Paths {
    val isWindows = System.getProperty("os.name").lowercase().contains("windows")

    /** %APPDATA%\Nephalem (Windows) ou ~/.local/share/nephalem. */
    val home: File = run {
        val appData = System.getenv("APPDATA")
        if (isWindows && !appData.isNullOrBlank()) File(appData, "Nephalem") else File(System.getProperty("user.home"), ".local/share/nephalem")
    }.apply { mkdirs() }

    val data = File(home, "data").apply { mkdirs() }
    val saves = File(home, "saves").apply { mkdirs() }

    /** Pasta com o motor do jogo empacotado (resources do jpackage) ou, em desenvolvimento, a do build CMake. */
    val gameDir: File? = run {
        val packaged = System.getProperty("compose.application.resources.dir")?.let { File(it, "game") }
        val dev = System.getenv("NEPHALEM_GAME_DIR")?.let { File(it) }
        listOfNotNull(packaged, dev, File("../../build-win")).firstOrNull { File(it, exeName()).isFile }
    }

    val installed: Boolean get() = System.getProperty("jpackage.app-path") != null

    fun exeName() = if (isWindows) "devilutionx.exe" else "devilutionx"
}

class DesktopPlatform : Platform {
    override val appVersion: String = BuildInfo.VERSION
    override val isDesktop = true
    override val dataDir: File get() = Paths.data
    override val configDir: File get() = Paths.home
    var frame: Frame? = null
    var onQuit: () -> Unit = {}

    override fun screenSize(): Pair<Int, Int> = runCatching {
        val mode = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.displayMode
        mode.width to mode.height
    }.getOrDefault(1920 to 1080)

    override fun imageResource(name: String): ImageBitmap? = runCatching {
        DesktopPlatform::class.java.getResourceAsStream("/$name")?.use { ImageIO.read(it).toComposeImageBitmap() }
    }.getOrNull()

    override suspend fun importGameData(onProgress: (Float?) -> Unit): String? {
        val chosen = withContext(Dispatchers.Main) {
            val dialog = FileDialog(frame, tr("Selecione o DIABDAT.MPQ (ou hellfire.mpq)", "Select DIABDAT.MPQ (or hellfire.mpq)", "Selecciona DIABDAT.MPQ (o hellfire.mpq)"), FileDialog.LOAD)
            dialog.setFilenameFilter { _, name -> name.endsWith(".mpq", ignoreCase = true) }
            dialog.file = "*.mpq"
            dialog.isVisible = true
            val name = dialog.file ?: return@withContext null
            File(dialog.directory, name)
        } ?: return null

        return withContext(Dispatchers.IO) {
            // Copia o MPQ escolhido e os MPQs do Hellfire que estiverem na mesma pasta.
            val known = listOf("diabdat.mpq", "spawn.mpq", "hellfire.mpq", "hfmonk.mpq", "hfmusic.mpq", "hfvoice.mpq", "hfbard.mpq", "hfbarb.mpq")
            val sources = (chosen.parentFile.listFiles() ?: emptyArray())
                .filter { it.isFile && it.name.lowercase() in known }
                .ifEmpty { listOf(chosen) }
            val total = sources.sumOf { it.length() }.coerceAtLeast(1)
            var done = 0L
            for (src in sources) {
                val target = File(Paths.data, src.name.lowercase().let { if (it == "diabdat.mpq") "DIABDAT.MPQ" else it })
                if (target.canonicalPath == src.canonicalPath) continue
                src.inputStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(1 shl 20)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            done += n
                            onProgress(done.toFloat() / total)
                        }
                    }
                }
            }
            tr("Importado", "Imported", "Importado") + ": ${sources.joinToString { it.name }}"
        }
    }

    override fun launchGame(settings: GameSettings): Result<Unit> = runCatching {
        val dir = Paths.gameDir ?: error(tr("motor do jogo não encontrado na instalação", "game engine not found in the installation", "motor del juego no encontrado en la instalación"))
        val cmd = listOf(
            File(dir, Paths.exeName()).absolutePath,
            "--data-dir", Paths.data.absolutePath,
            "--config-dir", Paths.home.absolutePath,
            "--save-dir", Paths.saves.absolutePath,
            settings.edition.arg,
            "--lang", settings.language.gameCode,
        )
        val process = ProcessBuilder(cmd).directory(dir).redirectErrorStream(true)
            .redirectOutput(File(Paths.home, "game.log")).start()
        SwingUtilities.invokeLater { frame?.state = Frame.ICONIFIED }
        thread(isDaemon = true, name = "game-watch") {
            process.waitFor()
            SwingUtilities.invokeLater {
                frame?.let {
                    it.state = Frame.NORMAL
                    it.toFront()
                }
            }
        }
    }

    override fun openFolder(dir: File) {
        thread {
            dir.mkdirs()
            if (Paths.isWindows) ProcessBuilder("explorer.exe", dir.absolutePath).start() else Desktop.getDesktop().open(dir)
        }
    }

    override val updateDir: File get() = File(Paths.home, "updates").apply { mkdirs() }

    /** Só a versão instalada se atualiza sozinha (o instalador substitui a instalação). */
    override fun pickUpdateAsset(release: ReleaseInfo): ReleaseAsset? =
        if (Paths.isWindows && Paths.installed) release.asset { it.endsWith("-windows-setup.exe") } else null

    override fun installUpdate(file: File) {
        ProcessBuilder(file.absolutePath).directory(file.parentFile).start()
        onQuit()
    }
}

fun main() {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    val platform = DesktopPlatform()
    val icon = BitmapPainter(ImageIO.read(DesktopPlatform::class.java.getResourceAsStream("/nephalem.png")).toComposeImageBitmap())

    application(exitProcessOnExit = true) {
        val scope = rememberCoroutineScope()
        val state = remember { AppState(platform, scope) }
        val windowState = rememberWindowState(size = DpSize(1280.dp, 800.dp), position = WindowPosition.PlatformDefault)
        platform.onQuit = { exitApplication() }

        Window(
            onCloseRequest = { exitApplication() },
            state = windowState,
            title = "Nephalem",
            icon = icon,
        ) {
            DisposableEffect(Unit) {
                platform.frame = window
                window.minimumSize = java.awt.Dimension(420, 640)
                onDispose { platform.frame = null }
            }
            NephalemApp(state)
        }
    }
}
