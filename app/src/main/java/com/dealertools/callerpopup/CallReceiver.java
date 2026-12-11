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
        String number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        DebugLog.add(ctx, "phone " + state + ", number " + DebugLog.mask(number));

        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) return;

        // Android sends this broadcast twice; one copy has no number.
        if (number == null || number.isEmpty()) return;

        Prefs prefs = new Prefs(ctx);
        boolean isIvr = PhoneNumbers.matchesAny(number, prefs.getIvrNumbers());
        String how = isIvr ? "number list" : "";
        if (!isIvr) {
            String kw = prefs.getNameKeyword();
            if (kw != null && !kw.isEmpty()) {
                String name = ContactLookup.find(ctx, number);
                isIvr = name != null && name.toLowerCase(Locale.ROOT).contains(kw.toLowerCase(Locale.ROOT));
                if (isIvr) how = "contact name";
            }
        }
        DebugLog.add(ctx, isIvr ? "IVR call matched by " + how : "not an IVR call, ignored");
        if (!isIvr) return;

        long now = System.currentTimeMillis();
        if (now - lastTrigger < 5000) return;
        lastTrigger = now;

        DashlocReaderService svc = DashlocReaderService.getInstance();
        if (svc == null) {
            DebugLog.add(ctx, "STOP: accessibility service is not running");
            Toast.makeText(ctx, "Caller Popup: turn on the accessibility service", Toast.LENGTH_LONG).show();
            return;
        }
        DebugLog.add(ctx, "starting lookup");
        svc.startLookup(false);
    }
}
