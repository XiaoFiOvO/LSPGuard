package com.xiaofiovo.lspguard.container.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import com.xiaofiovo.lspguard.container.R;

import java.util.Locale;

public final class AppLanguage {

    public static final String SYSTEM = "system";
    public static final String ZH_HANT = "zh-Hant";
    public static final String ZH_CN = "zh-CN";
    public static final String EN = "en";

    private static final String KEY = "language";

    private AppLanguage() {
    }

    public static String current(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE);
        String value = prefs.getString(KEY, SYSTEM);
        if (!ZH_HANT.equals(value) && !ZH_CN.equals(value) && !EN.equals(value)) {
            return SYSTEM;
        }
        return value;
    }

    public static void set(Context context, String value) {
        context.getSharedPreferences("ui", Context.MODE_PRIVATE)
            .edit().putString(KEY, value).apply();
    }

    public static Context wrap(Context base) {
        String value = current(base);
        if (SYSTEM.equals(value)) {
            return base;
        }
        Locale locale;
        if (ZH_HANT.equals(value)) {
            locale = Locale.forLanguageTag("zh-Hant");
        } else if (ZH_CN.equals(value)) {
            locale = Locale.SIMPLIFIED_CHINESE;
        } else {
            locale = Locale.ENGLISH;
        }
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return base.createConfigurationContext(configuration);
    }

    public static String label(Context context, String value) {
        if (ZH_HANT.equals(value)) {
            return context.getString(R.string.language_zh_hant);
        }
        if (ZH_CN.equals(value)) {
            return context.getString(R.string.language_zh_cn);
        }
        if (EN.equals(value)) {
            return context.getString(R.string.language_en);
        }
        return context.getString(R.string.language_follow_system);
    }
}
