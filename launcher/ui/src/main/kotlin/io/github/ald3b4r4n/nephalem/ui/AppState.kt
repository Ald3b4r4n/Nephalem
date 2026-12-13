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
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen(val label: String, val icon: ImageVector) {
    HOME("Início", Icons.Rounded.Castle),
    GRAPHICS("Gráficos", Icons.Rounded.Tune),
    CHEATS("Trapaças", Icons.Rounded.AutoAwesome),
    ABOUT("Sobre", Icons.Rounded.Info),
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

    private val _settings = MutableStateFlow(store.load(screen.first, screen.second, defaultSettings()))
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
        _settings.value = next
        scope.launch(Dispatchers.IO) {
            runCatching { store.save(next, screen.first, screen.second) }
                .onFailure { message("Não foi possível salvar: ${it.message}") }
        }
    }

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
                .onFailure { message("Falha ao importar: ${it.message}") }
        }
    }

    fun play() {
        val current = _settings.value
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { store.save(current, screen.first, screen.second) } }
            if (!_data.value.ready) {
                message("Importe o DIABDAT.MPQ antes de jogar.")
                return@launch
            }
            platform.launchGame(current).onFailure { message("Não foi possível iniciar o jogo: ${it.message}") }
        }
    }

    fun message(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }
}
