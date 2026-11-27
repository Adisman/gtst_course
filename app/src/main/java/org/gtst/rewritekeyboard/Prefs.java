package org.gtst.rewritekeyboard;

import android.content.Context;
import android.content.SharedPreferences;

/** Stores the API key and model choice in app-private preferences. */
final class Prefs {
    private static final String FILE = "rewrite_keyboard";
    private static final String KEY_API = "api_key";
    private static final String KEY_MODEL = "model";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static String apiKey(Context c) { return sp(c).getString(KEY_API, ""); }

    static String model(Context c) { return sp(c).getString(KEY_MODEL, AiWriter.DEFAULT_MODEL); }

    static void save(Context c, String apiKey, String model) {
        sp(c).edit().putString(KEY_API, apiKey.trim()).putString(KEY_MODEL, model).apply();
    }
}
