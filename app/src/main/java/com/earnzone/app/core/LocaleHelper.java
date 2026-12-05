package com.earnzone.app.core;

import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/**
 * Manages runtime localization for English (en), Hindi (hi), and Telugu (te).
 */
public final class LocaleHelper {

    private LocaleHelper() {}

    public static void applySavedLocale(Context context) {
        String lang = new SessionManager(context).getLanguage();
        applyLocale(lang);
    }

    public static void applyLocale(String languageCode) {
        String code = (languageCode == null || languageCode.isEmpty()) ? "en" : languageCode;
        LocaleListCompat appLocale = LocaleListCompat.forLanguageTags(code);
        AppCompatDelegate.setApplicationLocales(appLocale);
    }

    public static Context wrapContext(Context base) {
        String lang = new SessionManager(base).getLanguage();
        Locale locale = Locale.forLanguageTag(lang);
        Locale.setDefault(locale);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        return base.createConfigurationContext(config);
    }
}
