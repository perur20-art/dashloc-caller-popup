package com.dealertools.callerpopup;

import android.content.Context;
import android.content.SharedPreferences;

/** Small wrapper around SharedPreferences for the app settings. */
final class Prefs {
    private final SharedPreferences sp;

    Prefs(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    /** Numbers (comma separated) that the Dashloc IVR calls come from. */
    String getIvrNumbers() {
        return sp.getString("ivr_numbers", "");
    }

    void setIvrNumbers(String v) {
        sp.edit().putString("ivr_numbers", v == null ? "" : v.trim()).apply();
    }

    /** A call from a saved contact whose name contains this word also counts as an IVR call. */
    String getNameKeyword() {
        return sp.getString("name_keyword", "dashloc");
    }

    void setNameKeyword(String v) {
        sp.edit().putString("name_keyword", v == null ? "" : v.trim()).apply();
    }

    String getDashlocPackage() {
        return sp.getString("dashloc_pkg", "");
    }

    void setDashlocPackage(String v) {
        sp.edit().putString("dashloc_pkg", v == null ? "" : v).apply();
    }

    boolean isGoBack() {
        return sp.getBoolean("go_back", true);
    }

    void setGoBack(boolean v) {
        sp.edit().putBoolean("go_back", v).apply();
    }

    String getLastHandledKey() {
        return sp.getString("last_key", "");
    }

    void setLastHandledKey(String v) {
        sp.edit().putString("last_key", v == null ? "" : v).apply();
    }
}
