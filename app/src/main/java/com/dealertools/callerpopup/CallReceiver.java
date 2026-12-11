package com.dealertools.callerpopup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;
import android.widget.Toast;

import java.util.Locale;

/**
 * Listens for incoming calls. When the call comes from the Dashloc IVR number,
 * it asks the accessibility service to read the customer's number from the Dashloc app.
 */
public class CallReceiver extends BroadcastReceiver {
    private static long lastTrigger = 0;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(intent.getAction())) return;
        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) return;

        // Android sends this broadcast twice; one copy has no number.
        String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        if (number == null || number.isEmpty()) return;

        Prefs prefs = new Prefs(ctx);
        boolean isIvr = PhoneNumbers.matchesAny(number, prefs.getIvrNumbers());
        if (!isIvr) {
            String kw = prefs.getNameKeyword();
            if (kw != null && !kw.isEmpty()) {
                String name = ContactLookup.find(ctx, number);
                isIvr = name != null && name.toLowerCase(Locale.ROOT).contains(kw.toLowerCase(Locale.ROOT));
            }
        }
        if (!isIvr) return;

        long now = System.currentTimeMillis();
        if (now - lastTrigger < 5000) return;
        lastTrigger = now;

        DashlocReaderService svc = DashlocReaderService.getInstance();
        if (svc == null) {
            Toast.makeText(ctx, "Caller Popup: turn on the accessibility service", Toast.LENGTH_LONG).show();
            return;
        }
        svc.startLookup(false);
    }
}
