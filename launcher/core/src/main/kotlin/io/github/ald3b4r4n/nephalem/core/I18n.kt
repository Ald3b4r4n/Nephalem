package io.github.ald3b4r4n.nephalem.core

import java.util.Locale

/** Idiomas do launcher e do jogo. [gameCode] é o valor de [Language] Code no diablo.ini. */
enum class Language(val gameCode: String, val label: String) {
    PT("pt_BR", "Português"),
    EN("en", "English"),
    ES("es", "Español");

    companion object {
        fun fromCode(code: String?): Language? {
            val c = code?.lowercase()?.replace('-', '_') ?: return null
            return when {
                c.startsWith("pt") -> PT
                c.startsWith("es") -> ES
                c.startsWith("en") -> EN
                else -> null
            }
        }

        /** Idioma do sistema; inglês quando não é português nem espanhol. */
        fun system(): Language = fromCode(Locale.getDefault().language) ?: EN
    }
}

object I18n {
    @Volatile
    var language: Language = Language.system()
}

/** Texto no idioma atual: português, inglês e espanhol. */
fun tr(pt: String, en: String, es: String): String = when (I18n.language) {
    Language.PT -> pt
    Language.EN -> en
    Language.ES -> es
}
