package app.workshopmanager.i18n

import androidx.compose.runtime.mutableStateOf
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Languages the app ships. [steamCode] is the value Steam's pages accept as `l=`, which also makes
 * Steam localize declared workshop tags server-side.
 */
enum class AppLanguage(val tag: String, val nativeName: String, val steamCode: String) {
    /** Follow the device language; never stored as a concrete language. */
    SYSTEM("", "", ""),
    ENGLISH("en", "English", "english"),
    SIMPLIFIED_CHINESE("zh-Hans", "简体中文", "schinese"),
    TRADITIONAL_CHINESE("zh-Hant", "繁體中文", "tchinese"),
    JAPANESE("ja", "日本語", "japanese"),
    KOREAN("ko", "한국어", "koreana"),
    RUSSIAN("ru", "Русский", "russian"),
    SPANISH("es", "Español", "spanish"),
    BRAZILIAN_PORTUGUESE("pt-BR", "Português (Brasil)", "brazilian"),
    FRENCH("fr", "Français", "french"),
    GERMAN("de", "Deutsch", "german"),
    ITALIAN("it", "Italiano", "italian"),
    POLISH("pl", "Polski", "polish"),
    TURKISH("tr", "Türkçe", "turkish"),
    ;

    companion object {
        fun of(tag: String): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM

        /** The UI language to use while the setting is "follow the system". */
        fun system(): AppLanguage {
            val locale = Locale.getDefault()
            return when (locale.language) {
                "zh" -> if (locale.country in setOf("TW", "HK", "MO") || locale.script == "Hant") {
                    TRADITIONAL_CHINESE
                } else {
                    SIMPLIFIED_CHINESE
                }
                "ja" -> JAPANESE
                "ko" -> KOREAN
                "ru" -> RUSSIAN
                "es" -> SPANISH
                "pt" -> BRAZILIAN_PORTUGUESE
                "fr" -> FRENCH
                "de" -> GERMAN
                "it" -> ITALIAN
                "pl" -> POLISH
                "tr" -> TURKISH
                else -> ENGLISH
            }
        }
    }
}

/**
 * UI text lookup. The keys are the Chinese source strings written in the code, so a missing
 * translation falls back to English and then to the Chinese key instead of failing to build.
 * Translations live in `src/jvmShared/resources/i18n/<tag>.json`.
 */
object I18n {
    /** Read during composition, so changing it recomposes every screen that shows text. */
    var language = mutableStateOf(AppLanguage.SYSTEM)
        private set

    fun set(tag: String) {
        language.value = AppLanguage.of(tag)
    }

    val resolved: AppLanguage
        get() = language.value.takeUnless { it == AppLanguage.SYSTEM } ?: AppLanguage.system()

    val steamCode: String get() = resolved.steamCode

    private val loaded = mutableMapOf<String, Map<String, String>>()
    // Android's java.util.regex rejects an unescaped `}` (the desktop JVM happens to accept it).
    private val placeholder = Regex("""\{(\d+)\}""")
    private val json = Json { ignoreUnknownKeys = true }

    // Keys are Chinese source strings, so JSON needs no escaping rules beyond its own. State
    // messages are built on worker threads too, so the first load must not race another one.
    private fun table(lang: AppLanguage): Map<String, String> = synchronized(loaded) {
        loaded.getOrPut(lang.tag) {
            val stream = I18n::class.java.getResourceAsStream("/i18n/${lang.tag}.json")
                ?: return@synchronized emptyMap()
            runCatching {
                stream.use { json.decodeFromString<Map<String, String>>(it.readBytes().decodeToString()) }
            }.getOrElse { emptyMap() }
        }
    }

    /** @param args fill `{0}`, `{1}` … in the translation; order can differ between languages. */
    fun format(source: String, vararg args: Any?): String {
        val lang = resolved
        val template = when {
            lang == AppLanguage.SIMPLIFIED_CHINESE -> source
            else -> table(lang)[source] ?: table(AppLanguage.ENGLISH)[source] ?: source
        }
        if (args.isEmpty()) return template
        return placeholder.replace(template) { match ->
            val index = match.groupValues[1].toIntOrNull()
            val value = if (index != null) args.getOrNull(index) else null
            value?.toString() ?: match.value
        }
    }
}

/** Shorthand used across the UI code: `t("下载失败：{0}", error)`. */
fun t(source: String, vararg args: Any?): String = I18n.format(source, *args)
