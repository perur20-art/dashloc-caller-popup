package com.dealertools.callerpopup;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * When a Dashloc IVR call starts ringing, this service opens the Dashloc app, refreshes the
 * Call Leads list, reads the newest customer number from the screen and shows it in a popup.
 *
 * It only reads the Dashloc app's screen, only while a lookup is running, and the app has no
 * internet permission, so nothing leaves the phone.
 */
public class DashlocReaderService extends AccessibilityService {
    private static final String TAG = "CallerPopup";
    private static final int FIRST_TICK_MS = 900;
    private static final int TICK_MS = 1200;
    private static final int TIMEOUT_MS = 30000;

    private static volatile DashlocReaderService instance;

    static DashlocReaderService getInstance() {
        return instance;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private CallerPopup popup;

    private boolean active = false;
    private boolean testMode = false;
    private boolean clickedTab = false;
    private boolean relaunched = false;
    private long startedAt = 0;
    private int callStartMinute = 0;
    private int inAppTicks = 0;
    private String lastSeen = "nothing";

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            if (System.currentTimeMillis() - startedAt > TIMEOUT_MS) {
                fail("New call not found in Dashloc yet. Newest lead there: " + lastSeen + ".");
                return;
            }
            try {
                attempt();
            } catch (Exception e) {
                Log.w(TAG, "attempt failed", e);
            }
            if (active) handler.postDelayed(this, TICK_MS);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        prefs = new Prefs(this);
        popup = new CallerPopup(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Nothing to do here: the screen is read on a timer while a lookup is running.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        active = false;
        handler.removeCallbacks(ticker);
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    /** Starts looking for the customer number. test = true ignores the "fresh call" check. */
    public void startLookup(final boolean test) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                handler.removeCallbacks(ticker);
                DebugLog.add(DashlocReaderService.this, "lookup started (test=" + test + ")");
                active = true;
                testMode = test;
                clickedTab = false;
                relaunched = false;
                inAppTicks = 0;
                startedAt = System.currentTimeMillis();
                callStartMinute = minuteOfDay(startedAt);
                popup.showSearching();
                if (!launchDashloc()) return;
                handler.postDelayed(ticker, FIRST_TICK_MS);
            }
        });
    }

    private static int minuteOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    private boolean launchDashloc() {
        String pkg = prefs.getDashlocPackage();
        Intent i = TextUtils.isEmpty(pkg) ? null : getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) {
            fail("Choose the Dashloc app in Caller Popup settings.");
            return false;
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            DebugLog.add(this, "opening Dashloc (" + pkg + ")");
            startActivity(i);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "could not open Dashloc", e);
            fail("Could not open Dashloc. Allow 'Display over other apps' for Caller Popup.");
            return false;
        }
    }

    private void attempt() {
        String pkg = prefs.getDashlocPackage();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null || !pkg.contentEquals(root.getPackageName())) {
            // Dashloc is not on screen (yet). Try opening it once more after 6 seconds.
            DebugLog.add(this, "waiting, app on screen: "
                    + (root == null || root.getPackageName() == null ? "none" : root.getPackageName()));
            if (!relaunched && System.currentTimeMillis() - startedAt > 6000) {
                relaunched = true;
                launchDashloc();
            }
            return;
        }
        inAppTicks++;

        List<LeadParser.TextItem> items = new ArrayList<>();
        collect(root, items, 0);
        List<LeadParser.Lead> leads = LeadParser.parse(items);
        if (!leads.isEmpty()) {
            lastSeen = DebugLog.mask(leads.get(0).number) + " at " + leads.get(0).timeText;
        }
        DebugLog.add(this, "reading Dashloc: " + items.size() + " texts, " + leads.size() + " leads"
                + (leads.isEmpty() ? "" : ", top " + DebugLog.mask(leads.get(0).number)
                + " " + leads.get(0).timeText));

        if (leads.isEmpty()) {
            // Maybe we are on another screen: open the Call Leads tab once, then keep refreshing.
            if (!clickedTab) {
                clickedTab = clickByText(root, "Call Leads");
            } else if (inAppTicks % 3 == 0) {
                pullToRefresh(root);
            }
            return;
        }

        LeadParser.Lead chosen = null;
        if (testMode) {
            chosen = leads.get(0);
        } else {
            int now = minuteOfDay(System.currentTimeMillis());
            String last = prefs.getLastHandledKey();
            for (LeadParser.Lead l : leads) {
                if (LeadParser.isFresh(l, now, callStartMinute) && !l.key().equals(last)) {
                    chosen = l;
                    break;
                }
            }
        }

        if (chosen == null) {
            // The new call is not in the list yet: refresh and look again.
            if (inAppTicks % 3 == 2) pullToRefresh(root);
            return;
        }
        deliver(chosen);
    }

    private void deliver(LeadParser.Lead lead) {
        active = false;
        handler.removeCallbacks(ticker);
        DebugLog.add(this, "FOUND customer " + DebugLog.mask(lead.number) + ", showing popup");
        if (!testMode) prefs.setLastHandledKey(lead.key());
        String name = ContactLookup.find(this, lead.number);
        DebugLog.add(this, "contact match: " + (name != null ? "found" : "none"));
        popup.showResult(lead.number, name);
        if (prefs.isGoBack()) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                }
            }, 600);
        }
    }

    private void fail(String message) {
        DebugLog.add(this, "STOP: " + message);
        active = false;
        handler.removeCallbacks(ticker);
        popup.showError(message);
    }

    private void collect(AccessibilityNodeInfo n, List<LeadParser.TextItem> out, int depth) {
        if (n == null || depth > 40) return;
        CharSequence t = n.getText();
        if (t == null || t.length() == 0) t = n.getContentDescription();
        if (t != null && t.length() > 0 && n.isVisibleToUser()) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            out.add(new LeadParser.TextItem(t.toString(), r.top, r.left));
        }
        int count = n.getChildCount();
        for (int i = 0; i < count; i++) {
            collect(n.getChild(i), out, depth + 1);
        }
    }

    private boolean clickByText(AccessibilityNodeInfo root, String text) {
        List<AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByText(text);
        if (found == null) return false;
        for (AccessibilityNodeInfo n : found) {
            AccessibilityNodeInfo c = n;
            while (c != null && !c.isClickable()) c = c.getParent();
            if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        }
        return false;
    }

    private Rect findScrollableBounds(AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 40) return null;
        if (n.isScrollable()) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.height() > 300) return r;
        }
        int count = n.getChildCount();
        for (int i = 0; i < count; i++) {
            Rect r = findScrollableBounds(n.getChild(i), depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    /** Swipes down on the list, like pulling to refresh. */
    private void pullToRefresh(AccessibilityNodeInfo root) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        Rect r = findScrollableBounds(root, 0);
        int x;
        int y1;
        int y2;
        if (r != null) {
            x = r.centerX();
            // start well below the popup (it covers the top of the list), end near the bottom
            y1 = r.top + Math.round(r.height() * 0.45f);
            y2 = r.top + Math.round(r.height() * 0.90f);
        } else {
            x = dm.widthPixels / 2;
            y1 = Math.round(dm.heightPixels * 0.45f);
            y2 = Math.round(dm.heightPixels * 0.85f);
        }
        Path path = new Path();
        path.moveTo(x, y1);
        path.lineTo(x, y2);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 500);
        dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
    }
}
