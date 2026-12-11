package com.dealertools.callerpopup;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Tiny on-phone activity log shown on the main screen, to see where a call lookup stops.
 * Phone numbers are always masked (only the last 4 digits are kept). Stored on the phone only.
 */
final class DebugLog {
    private static final int MAX_LINES = 60;

    private DebugLog() {}

    static String mask(String number) {
        if (number == null || number.isEmpty()) return "none";
        String d = PhoneNumbers.digits(number);
        if (d.length() <= 4) return "****";
        return "****" + d.substring(d.length() - 4);
    }

    static synchronized void add(Context ctx, String msg) {
        try {
            SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences("log", Context.MODE_PRIVATE);
            String old = sp.getString("lines", "");
            String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + msg;
            String[] parts = old.isEmpty() ? new String[0] : old.split("\n");
            StringBuilder sb = new StringBuilder();
            int start = Math.max(0, parts.length - (MAX_LINES - 1));
            for (int i = start; i < parts.length; i++) {
                sb.append(parts[i]).append('\n');
            }
            sb.append(line);
            sp.edit().putString("lines", sb.toString()).apply();
        } catch (Exception ignored) {
            // logging must never break the app
        }
    }

    /** The last n lines, newest last. */
    static String tail(Context ctx, int n) {
        String all = ctx.getApplicationContext().getSharedPreferences("log", Context.MODE_PRIVATE)
                .getString("lines", "");
        if (all.isEmpty()) return "(nothing yet)";
        String[] parts = all.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = Math.max(0, parts.length - n); i < parts.length; i++) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(parts[i]);
        }
        return sb.toString();
    }

    static void clear(Context ctx) {
        ctx.getApplicationContext().getSharedPreferences("log", Context.MODE_PRIVATE).edit().clear().apply();
    }
}
