package io.github.ald3b4r4n.nephalem.core

import java.io.File
import kotlin.math.roundToInt

/** Filtro de upscale da GPU implementado no motor (valores iguais ao enum UpscaleFilter do C++). */
enum class UpscaleFilter(val id: Int, val label: String, val description: String) {
    OFF(0, "Desligado", "Escala simples da GPU, sem pós-processamento."),
    FSR(1, "AMD FSR 1.0", "EASU + RCAS: upscale com detecção de bordas e nitidez adaptativa."),
    SHARPEN(2, "Nitidez (RCAS)", "Escala bilinear com a nitidez adaptativa do FSR."),
    SHARP_PIXELS(3, "Pixels nítidos", "Pixel art fiel, sem serrilhado em escalas fracionárias."),
    CRT(4, "CRT retrô", "Linhas de varredura e máscara de fósforo de monitor de tubo.");

    companion object {
        fun of(id: Int?) = entries.firstOrNull { it.id == id } ?: FSR
    }
}

/**
 * Resolução interna (render) do jogo. O FSR reconstrói a imagem a partir dela até a resolução da tela,
 * como nos modos de qualidade do FSR oficial.
 */
enum class RenderScale(val factor: Float?, val label: String, val description: String) {
    CLASSIC(null, "Clássico 640×480", "A resolução original de 1996, com interface intacta."),
    ULTRA_QUALITY(1.3f, "FSR Ultra Qualidade", "Renderiza a 1/1,3 da tela. Mais campo de visão."),
    QUALITY(1.5f, "FSR Qualidade", "Renderiza a 1/1,5 da tela. Equilíbrio recomendado."),
    BALANCED(1.7f, "FSR Equilibrado", "Renderiza a 1/1,7 da tela."),
    PERFORMANCE(2.0f, "FSR Desempenho", "Renderiza na metade da tela. Visual mais próximo do original."),
    NATIVE(1.0f, "Nativa", "Renderiza na resolução da tela, sem upscale.");

    /** Resolução interna para uma tela [screenW]x[screenH]; mínimo de 640x480 exigido pelo jogo. */
    fun resolution(screenW: Int, screenH: Int): Pair<Int, Int> {
        val f = factor ?: return 640 to 480
        val aspect = screenW.toFloat() / screenH.coerceAtLeast(1)
        var h = (screenH / f).roundToInt().coerceAtLeast(480)
        var w = (h * aspect).roundToInt()
        if (w < 640) {
            w = 640
            h = (w / aspect).roundToInt().coerceAtLeast(480)
        }
        return (w and 1.inv()) to (h and 1.inv())
    }

    companion object {
        fun detect(width: Int?, height: Int?, screenW: Int, screenH: Int): RenderScale {
            if (width == null || height == null) return QUALITY
            if (width == 640 && height == 480) return CLASSIC
            return entries.filter { it.factor != null }.minByOrNull { s ->
                val (w, h) = s.resolution(screenW, screenH)
                kotlin.math.abs(w - width) + kotlin.math.abs(h - height)
            } ?: QUALITY
        }
    }
}

enum class GameEdition(val label: String, val arg: String) {
    DIABLO("Diablo", "--diablo"),
    HELLFIRE("Hellfire", "--hellfire"),
}

data class GameSettings(
    val filter: UpscaleFilter = UpscaleFilter.FSR,
    val sharpness: Int = 2,
    val renderScale: RenderScale = RenderScale.QUALITY,
    val fullscreen: Boolean = true,
    val vsync: Boolean = true,
    val showFps: Boolean = false,
    val integerScaling: Boolean = false,
    val edition: GameEdition = GameEdition.DIABLO,
    val skipIntro: Boolean = false,
)

/** Lê e grava as opções do Nephalem no diablo.ini do motor. */
class GameConfigStore(private val iniFile: File, private val prefsFile: File) {

    fun load(screenW: Int, screenH: Int, defaults: GameSettings = GameSettings()): GameSettings {
        val ini = IniFile.load(iniFile)
        val prefs = IniFile.load(prefsFile)
        return GameSettings(
            filter = ini.getInt("Graphics", "Upscale Filter")?.let { UpscaleFilter.of(it) } ?: defaults.filter,
            sharpness = ini.getInt("Graphics", "Upscale Sharpness") ?: defaults.sharpness,
            renderScale = prefs.get("Launcher", "RenderScale")?.let { n -> RenderScale.entries.firstOrNull { it.name == n } }
                ?: if (iniFile.isFile) RenderScale.detect(ini.getInt("Graphics", "Width"), ini.getInt("Graphics", "Height"), screenW, screenH) else defaults.renderScale,
            fullscreen = ini.getBool("Graphics", "Fullscreen") ?: defaults.fullscreen,
            vsync = ini.getInt("Graphics", "Frame Rate Control")?.let { it == 1 } ?: defaults.vsync,
            showFps = ini.getBool("Graphics", "Show FPS") ?: defaults.showFps,
            integerScaling = ini.getBool("Graphics", "Integer Scaling") ?: defaults.integerScaling,
            edition = prefs.get("Launcher", "Edition")?.let { n -> GameEdition.entries.firstOrNull { it.name == n } } ?: defaults.edition,
            skipIntro = prefs.getBool("Launcher", "SkipIntro") ?: defaults.skipIntro,
        )
    }

    fun save(settings: GameSettings, screenW: Int, screenH: Int) {
        val ini = IniFile.load(iniFile)
        val (w, h) = settings.renderScale.resolution(screenW, screenH)
        ini.set("Graphics", "Width", w)
        ini.set("Graphics", "Height", h)
        ini.set("Graphics", "Upscale", true)
        ini.set("Graphics", "Fit to Screen", true)
        ini.set("Graphics", "Fullscreen", settings.fullscreen)
        ini.set("Graphics", "Integer Scaling", settings.integerScaling)
        ini.set("Graphics", "Upscale Filter", settings.filter.id)
        ini.set("Graphics", "Upscale Sharpness", settings.sharpness)
        ini.set("Graphics", "Frame Rate Control", if (settings.vsync) 1 else 2)
        ini.set("Graphics", "Show FPS", settings.showFps)
        if (ini.get("Language", "Code") == null) ini.set("Language", "Code", "pt_BR")
        if (settings.skipIntro) {
            ini.set("StartUp", "Diablo Intro", 0)
            ini.set("StartUp", "Hellfire Intro", 0)
            ini.set("StartUp", "Splash", 0)
        }
        ini.save(iniFile)

        val prefs = IniFile.load(prefsFile)
        prefs.set("Launcher", "RenderScale", settings.renderScale.name)
        prefs.set("Launcher", "Edition", settings.edition.name)
        prefs.set("Launcher", "SkipIntro", settings.skipIntro)
        prefs.save(prefsFile)
    }
}

/** Situação dos dados do jogo (MPQs do usuário). */
data class GameData(
    val diabdat: File?,
    val hellfire: File?,
    val hdPack: File?,
) {
    val ready get() = diabdat != null
    val hasHellfire get() = hellfire != null

    companion object {
        fun scan(dir: File): GameData {
            fun find(vararg names: String) = names.asSequence().map { File(dir, it) }.firstOrNull { it.isFile }
                ?: dir.listFiles()?.firstOrNull { f -> names.any { it.equals(f.name, true) } }
            return GameData(
                diabdat = find("DIABDAT.MPQ", "diabdat.mpq", "spawn.mpq"),
                hellfire = find("hellfire.mpq", "HELLFIRE.MPQ"),
                hdPack = File(dir, "mods").listFiles()?.firstOrNull { it.name.contains("hd", true) },
            )
        }
    }
}
