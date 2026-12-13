package io.github.ald3b4r4n.nephalem.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Castle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.ald3b4r4n.nephalem.core.GameConfigStore
import io.github.ald3b4r4n.nephalem.core.GameData
import io.github.ald3b4r4n.nephalem.core.GameSettings
import io.github.ald3b4r4n.nephalem.core.I18n
import io.github.ald3b4r4n.nephalem.core.Language
import io.github.ald3b4r4n.nephalem.core.tr
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen(val icon: ImageVector) {
    HOME(Icons.Rounded.Castle),
    GRAPHICS(Icons.Rounded.Tune),
    CHEATS(Icons.Rounded.AutoAwesome),
    ABOUT(Icons.Rounded.Info);

    val label: String
        get() = when (this) {
            HOME -> tr("Início", "Home", "Inicio")
            GRAPHICS -> tr("Gráficos", "Graphics", "Gráficos")
            CHEATS -> tr("Trapaças", "Cheats", "Trucos")
            ABOUT -> tr("Sobre", "About", "Acerca de")
        }
}

sealed interface ImportState {
    data object Idle : ImportState
    data class Running(val progress: Float?) : ImportState
}

class AppState(val platform: Platform, private val scope: CoroutineScope) {
    val updater = Updater(platform, scope)
    val snackbar = SnackbarHostState()

    private val store = GameConfigStore(File(platform.configDir, "diablo.ini"), platform.launcherPrefs)
    private val screen = platform.screenSize()

    private val _settings = MutableStateFlow(
        store.load(screen.first, screen.second, defaultSettings()).also { I18n.language = it.language },
    )
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _data = MutableStateFlow(GameData.scan(platform.dataDir))
    val data: StateFlow<GameData> = _data.asStateFlow()

    private val _import = MutableStateFlow<ImportState>(ImportState.Idle)
    val import: StateFlow<ImportState> = _import.asStateFlow()

    private val _current = MutableStateFlow(Screen.HOME)
    val current: StateFlow<Screen> = _current.asStateFlow()

    val screenSize: Pair<Int, Int> get() = screen

    init {
        updater.check(silent = true)
    }

    private fun defaultSettings() = GameSettings(
        filter = if (platform.isDesktop) io.github.ald3b4r4n.nephalem.core.UpscaleFilter.FSR else io.github.ald3b4r4n.nephalem.core.UpscaleFilter.SHARPEN,
        renderScale = if (platform.isDesktop) io.github.ald3b4r4n.nephalem.core.RenderScale.QUALITY else io.github.ald3b4r4n.nephalem.core.RenderScale.CLASSIC,
    )

    fun go(screen: Screen) {
        _current.value = screen
    }

    fun update(transform: (GameSettings) -> GameSettings) {
        val next = transform(_settings.value)
        I18n.language = next.language
        _settings.value = next
        scope.launch(Dispatchers.IO) {
            runCatching { store.save(next, screen.first, screen.second) }
                .onFailure { message(tr("Não foi possível salvar", "Could not save", "No se pudo guardar") + ": ${it.message}") }
        }
    }

    fun setLanguage(language: Language) = update { it.copy(language = language) }

    fun refreshData() {
        _data.value = GameData.scan(platform.dataDir)
    }

    fun importData() {
        if (_import.value is ImportState.Running) return
        scope.launch {
            _import.value = ImportState.Running(null)
            val result = runCatching { platform.importGameData { p -> _import.value = ImportState.Running(p) } }
            _import.value = ImportState.Idle
            refreshData()
            result.onSuccess { msg -> if (msg != null) message(msg) }
                .onFailure { message(tr("Falha ao importar", "Import failed", "Error al importar") + ": ${it.message}") }
        }
    }

    fun play() {
        val current = _settings.value
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { store.save(current, screen.first, screen.second) } }
            if (!_data.value.ready) {
                message(tr("Importe o DIABDAT.MPQ antes de jogar.", "Import DIABDAT.MPQ before playing.", "Importa DIABDAT.MPQ antes de jugar."))
                return@launch
            }
            platform.launchGame(current).onFailure { message(tr("Não foi possível iniciar o jogo", "Could not start the game", "No se pudo iniciar el juego") + ": ${it.message}") }
        }
    }

    fun message(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }
}
