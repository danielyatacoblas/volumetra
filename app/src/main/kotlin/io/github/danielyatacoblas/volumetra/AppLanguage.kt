package io.github.danielyatacoblas.volumetra

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import java.util.Locale

/** Per-app language choice. [SYSTEM] follows the phone; the others pin the app to one language. */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    SPANISH("es"),
    ENGLISH("en");

    companion object {
        /**
         * Language of the first entry of [languageTags] (as returned by `LocaleList.toLanguageTags()`).
         * Empty or unsupported tags mean [SYSTEM]; regional variants ("es-PE") match their language.
         */
        fun fromTags(languageTags: String): AppLanguage {
            val first = languageTags.split(',').firstOrNull()?.trim().orEmpty()
            if (first.isEmpty()) return SYSTEM
            val language = Locale.forLanguageTag(first).language
            return entries.firstOrNull { it != SYSTEM && it.tag == language } ?: SYSTEM
        }
    }
}

/** Reads and applies the per-app language through [LocaleManager] (API 33+). */
object AppLocales {
    /** Below API 33 there is no per-app language: the app follows the system. */
    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun current(context: Context): AppLanguage =
        AppLanguage.fromTags(context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags())

    /** Persisted by the platform; the activity is recreated in the new language. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun apply(context: Context, language: AppLanguage) {
        val locales = if (language == AppLanguage.SYSTEM) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(language.tag)
        }
        context.getSystemService(LocaleManager::class.java).applicationLocales = locales
    }
}
