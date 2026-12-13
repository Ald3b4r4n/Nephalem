package io.github.ald3b4r4n.nephalem.ui

import androidx.compose.ui.graphics.ImageBitmap
import io.github.ald3b4r4n.nephalem.core.GameSettings
import io.github.ald3b4r4n.nephalem.core.ReleaseAsset
import io.github.ald3b4r4n.nephalem.core.ReleaseInfo
import java.io.File

/** Recursos que dependem do sistema (arquivos, execução do jogo, atualização). */
interface Platform {
    val appVersion: String
    val isDesktop: Boolean

    /** Pasta onde ficam DIABDAT.MPQ / hellfire.mpq. */
    val dataDir: File

    /** Pasta do diablo.ini do motor. */
    val configDir: File

    /** Arquivo de preferências próprias do launcher. */
    val launcherPrefs: File get() = File(configDir, "nephalem-launcher.ini")

    /** Resolução física da tela, usada para calcular a resolução interna do FSR. */
    fun screenSize(): Pair<Int, Int>

    /** Imagem empacotada com o app (arte de fundo, foto do Sobre). */
    fun imageResource(name: String): ImageBitmap?

    /**
     * Pede ao usuário o DIABDAT.MPQ (e opcionalmente os MPQs do Hellfire) e o deixa disponível em [dataDir].
     * Retorna uma mensagem de resultado para a interface, ou null se o usuário cancelou.
     */
    suspend fun importGameData(onProgress: (Float?) -> Unit): String?

    /** Abre o jogo com as configurações já gravadas. */
    fun launchGame(settings: GameSettings): Result<Unit>

    fun openFolder(dir: File)

    // ---- Atualização automática pelo GitHub Releases

    val updateDir: File
    fun pickUpdateAsset(release: ReleaseInfo): ReleaseAsset?
    fun verifyUpdate(file: File) {}
    fun canInstallUpdates(): Boolean = true
    fun requestInstallPermission() {}
    fun installUpdate(file: File)
}
