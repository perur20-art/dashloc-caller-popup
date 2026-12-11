package com.dealertools.callerpopup;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;

/** Finds the saved contact name for a phone number. */
final class ContactLookup {
    private ContactLookup() {}

    /** Returns the saved contact name, or null if the number is not in contacts. */
    static String find(Context ctx, String number) {
        if (number == null || number.isEmpty()) return null;
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            DebugLog.add(ctx, "contacts: permission NOT granted");
            return null;
        }
        String ten = PhoneNumbers.last10(number);

        // 1. Android's own phone lookup (handles most formats).
        String[] variants = new String[]{number, ten, "+91" + ten, "0" + ten};
        for (String v : variants) {
            if (v == null || v.length() < 5) continue;
            Cursor c = null;
            try {
                Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(v));
                c = ctx.getContentResolver().query(uri,
                        new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    String name = c.getString(0);
                    if (name != null && !name.isEmpty()) return name;
                }
            } catch (Exception ignored) {
                // try the next variant
            } finally {
                if (c != null) c.close();
            }
        }

        // 2. Fallback: compare the last 10 digits with every saved number.
        if (ten.length() >= 7) {
            Cursor c = null;
            try {
                c = ctx.getContentResolver().query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER,
                                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME},
                        null, null, null);
                if (c != null) {
                    while (c.moveToNext()) {
                        String n = c.getString(0);
                        if (n != null && PhoneNumbers.last10(n).equals(ten)) {
                            String name = c.getString(1);
                            if (name != null && !name.isEmpty()) return name;
                        }
                    }
                }
            } catch (Exception e) {
                DebugLog.add(ctx, "contacts: scan failed");
            } finally {
                if (c != null) c.close();
            }
        }
        return null;
    }
}
