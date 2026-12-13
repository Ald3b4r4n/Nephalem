package io.github.ald3b4r4n.nephalem.core

import java.io.File
import kotlin.math.roundToInt

/** Filtro de upscale da GPU implementado no motor (valores iguais ao enum UpscaleFilter do C++). */
enum class UpscaleFilter(val id: Int) {
    OFF(0),
    FSR(1),
    SHARPEN(2),
    SHARP_PIXELS(3),
    CRT(4);

    val label: String
        get() = when (this) {
            OFF -> tr("Desligado", "Off", "Desactivado")
            FSR -> "AMD FSR 1.0"
            SHARPEN -> tr("Nitidez (RCAS)", "Sharpen (RCAS)", "Nitidez (RCAS)")
            SHARP_PIXELS -> tr("Pixels nítidos", "Sharp pixels", "Píxeles nítidos")
            CRT -> tr("CRT retrô", "Retro CRT", "CRT retro")
        }

    val description: String
        get() = when (this) {
            OFF -> tr(
                "Escala simples da GPU, sem pós-processamento.",
                "Plain GPU scaling, no post-processing.",
                "Escalado simple de la GPU, sin posprocesado.",
            )
            FSR -> tr(
                "EASU + RCAS: upscale com detecção de bordas e nitidez adaptativa.",
                "EASU + RCAS: edge-aware upscaling with adaptive sharpening.",
                "EASU + RCAS: escalado con detección de bordes y nitidez adaptativa.",
            )
            SHARPEN -> tr(
                "Escala bilinear com a nitidez adaptativa do FSR.",
                "Bilinear scaling with FSR adaptive sharpening.",
                "Escalado bilineal con la nitidez adaptativa de FSR.",
            )
            SHARP_PIXELS -> tr(
                "Pixel art fiel, sem serrilhado em escalas fracionárias.",
                "Faithful pixel art, no shimmering at fractional scales.",
                "Pixel art fiel, sin dientes de sierra en escalas fraccionarias.",
            )
            CRT -> tr(
                "Linhas de varredura e máscara de fósforo de monitor de tubo.",
                "Scanlines and phosphor mask of a tube monitor.",
                "Líneas de barrido y máscara de fósforo de monitor de tubo.",
            )
        }

    companion object {
        fun of(id: Int?) = entries.firstOrNull { it.id == id } ?: FSR
    }
}

/**
 * Resolução interna (render) do jogo. O FSR reconstrói a imagem a partir dela até a resolução da tela,
 * como nos modos de qualidade do FSR oficial.
 */
enum class RenderScale(val factor: Float?) {
    CLASSIC(null),
    ULTRA_QUALITY(1.3f),
    QUALITY(1.5f),
    BALANCED(1.7f),
    PERFORMANCE(2.0f),
    NATIVE(1.0f);

    val label: String
        get() = when (this) {
            CLASSIC -> tr("Clássico 640×480", "Classic 640×480", "Clásico 640×480")
            ULTRA_QUALITY -> tr("FSR Ultra Qualidade", "FSR Ultra Quality", "FSR Ultra Calidad")
            QUALITY -> tr("FSR Qualidade", "FSR Quality", "FSR Calidad")
            BALANCED -> tr("FSR Equilibrado", "FSR Balanced", "FSR Equilibrado")
            PERFORMANCE -> tr("FSR Desempenho", "FSR Performance", "FSR Rendimiento")
            NATIVE -> tr("Nativa", "Native", "Nativa")
        }

    val description: String
        get() = when (this) {
            CLASSIC -> tr(
                "A resolução original de 1996, com interface intacta.",
                "The original 1996 resolution, untouched interface.",
                "La resolución original de 1996, con la interfaz intacta.",
            )
            ULTRA_QUALITY -> tr(
                "Renderiza a 1/1,3 da tela. Mais campo de visão.",
                "Renders at 1/1.3 of the screen. Wider field of view.",
                "Renderiza a 1/1,3 de la pantalla. Más campo de visión.",
            )
            QUALITY -> tr(
                "Renderiza a 1/1,5 da tela. Equilíbrio recomendado.",
                "Renders at 1/1.5 of the screen. Recommended balance.",
                "Renderiza a 1/1,5 de la pantalla. Equilibrio recomendado.",
            )
            BALANCED -> tr("Renderiza a 1/1,7 da tela.", "Renders at 1/1.7 of the screen.", "Renderiza a 1/1,7 de la pantalla.")
            PERFORMANCE -> tr(
                "Renderiza na metade da tela. Visual mais próximo do original.",
                "Renders at half the screen. Closest to the original look.",
                "Renderiza a la mitad de la pantalla. Aspecto más cercano al original.",
            )
            NATIVE -> tr(
                "Renderiza na resolução da tela, sem upscale.",
                "Renders at screen resolution, no upscaling.",
                "Renderiza a la resolución de la pantalla, sin escalado.",
            )
        }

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
    val language: Language = Language.system(),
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
            language = Language.fromCode(prefs.get("Launcher", "Language"))
                ?: Language.fromCode(ini.get("Language", "Code"))
                ?: defaults.language,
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
        ini.set("Language", "Code", settings.language.gameCode)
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
        prefs.set("Launcher", "Language", settings.language.name)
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
