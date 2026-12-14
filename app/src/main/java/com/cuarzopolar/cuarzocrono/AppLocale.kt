package com.cuarzopolar.cuarzocrono

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import com.cuarzopolar.cuarzocrono.model.AppLanguage
import java.util.Locale

/**
 * The app language. On Android 13+ it is the system's per-app language (also in Settings › Apps ›
 * Cuarzo Crono, like iOS); changing it recreates the activity. Before Android 13 the activity
 * applies it to its own context ([wrap]) and is recreated by hand.
 */
object AppLocale {

    /** Whether the system keeps the per-app language (Android 13+). */
    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
    val usesSystemSetting: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** Android 13+: the language chosen in the system setting. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun systemSelection(context: Context): AppLanguage =
        AppLanguage.fromLanguageTags(localeManager(context).applicationLocales.toLanguageTags())

    /** Android 13+: sets the system per-app language (the system recreates the activity). */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun setSystemSelection(context: Context, language: AppLanguage) {
        localeManager(context).applicationLocales =
            language.tag?.let { LocaleList.forLanguageTags(it) } ?: LocaleList.getEmptyLocaleList()
    }

    /** Before Android 13: [base] with [language] applied (unchanged for "System"). */
    fun wrap(base: Context, language: AppLanguage): Context {
        val tag = language.tag ?: return base
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(configuration)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun localeManager(context: Context): LocaleManager = context.getSystemService(LocaleManager::class.java)
}
