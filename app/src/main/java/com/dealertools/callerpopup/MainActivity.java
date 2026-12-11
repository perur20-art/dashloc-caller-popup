package com.dealertools.callerpopup;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Settings and set-up screen. */
public class MainActivity extends Activity {
    private Prefs prefs;
    private TextView statusView;
    private TextView logView;
    private TextView appView;
    private EditText ivrInput;
    private EditText keywordInput;

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView label(String text, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, dp(8), 0, dp(4));
        return t;
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(32));
        scroll.addView(col);

        col.addView(label("Dashloc Caller Popup", 24, true));
        col.addView(label("Shows the customer's real number (and contact name) while a Google / "
                + "Dashloc IVR call is still ringing.", 14, false));

        statusView = label("", 14, false);
        col.addView(statusView);

        logView = new TextView(this);
        logView.setTextSize(11);
        logView.setTypeface(android.graphics.Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setPadding(0, dp(4), 0, dp(8));
        col.addView(logView);

        col.addView(button("1. Allow phone, call log and contacts", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestPermissions(new String[]{
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_CALL_LOG,
                        Manifest.permission.READ_CONTACTS}, 1);
            }
        }));
        col.addView(button("2. Allow display over other apps", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            }
        }));
        col.addView(button("3. Turn on the accessibility service", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                Toast.makeText(MainActivity.this,
                        "Find 'Dashloc Caller Popup' and switch it on", Toast.LENGTH_LONG).show();
            }
        }));
        col.addView(label("If the switch is greyed out (Android 13+): Settings > Apps > Dashloc Caller "
                + "Popup > top-right menu (3 dots) > Allow restricted settings. Then try step 3 again.", 12, false));

        col.addView(button("4. Choose the Dashloc app", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseApp();
            }
        }));
        appView = label("", 14, false);
        col.addView(appView);

        col.addView(label("Dashloc IVR number(s)", 16, true));
        col.addView(label("The number that shows on the phone when an IVR call rings (see the call log). "
                + "Separate several numbers with commas.", 12, false));
        ivrInput = new EditText(this);
        ivrInput.setInputType(InputType.TYPE_CLASS_TEXT);
        ivrInput.setHint("e.g. 08000000000");
        ivrInput.setText(prefs.getIvrNumbers());
        col.addView(ivrInput);

        col.addView(label("Or: saved contact name contains", 16, true));
        col.addView(label("If the IVR number is saved in contacts with this word in the name, "
                + "it is detected automatically.", 12, false));
        keywordInput = new EditText(this);
        keywordInput.setInputType(InputType.TYPE_CLASS_TEXT);
        keywordInput.setText(prefs.getNameKeyword());
        col.addView(keywordInput);

        col.addView(button("Save numbers", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setIvrNumbers(ivrInput.getText().toString());
                prefs.setNameKeyword(keywordInput.getText().toString());
                Toast.makeText(MainActivity.this, "Saved", Toast.LENGTH_SHORT).show();
                refreshStatus();
            }
        }));

        Switch back = new Switch(this);
        back.setText("Go back to the previous screen after reading the number");
        back.setChecked(prefs.isGoBack());
        back.setPadding(0, dp(12), 0, dp(12));
        back.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setGoBack(checked);
            }
        });
        col.addView(back);

        col.addView(button("Test now (pretend a call is ringing)", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DashlocReaderService s = DashlocReaderService.getInstance();
                if (s == null) {
                    Toast.makeText(MainActivity.this,
                            "Turn on the accessibility service first", Toast.LENGTH_LONG).show();
                    return;
                }
                prefs.setIvrNumbers(ivrInput.getText().toString());
                prefs.setNameKeyword(keywordInput.getText().toString());
                s.startLookup(true);
            }
        }));

        col.addView(button("Clear activity log", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DebugLog.clear(MainActivity.this);
                refreshStatus();
            }
        }));

        col.addView(label("Works while the phone is unlocked. Keep the app's battery setting on "
                + "'Unrestricted' so Android does not stop it. This app has no internet permission: "
                + "nothing leaves the phone.", 12, false));

        setContentView(scroll);
        autoPickDashloc();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshStatus();
    }

    private boolean has(String perm) {
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean accessibilityOn() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return enabled != null && enabled.contains(getPackageName())
                && enabled.contains("DashlocReaderService");
    }

    private String tick(boolean ok, String text) {
        return (ok ? "✔ " : "✘ ") + text + "\n";
    }

    private void refreshStatus() {
        boolean perms = has(Manifest.permission.READ_PHONE_STATE)
                && has(Manifest.permission.READ_CALL_LOG)
                && has(Manifest.permission.READ_CONTACTS);
        String s = tick(perms, "Phone, call log and contacts allowed")
                + tick(Settings.canDrawOverlays(this), "Display over other apps allowed")
                + tick(accessibilityOn(), "Accessibility service on")
                + tick(!prefs.getDashlocPackage().isEmpty(), "Dashloc app chosen")
                + tick(!prefs.getIvrNumbers().isEmpty() || !prefs.getNameKeyword().isEmpty(),
                "IVR number or contact word set");
        statusView.setText(s);
        logView.setText("Recent activity:\n" + DebugLog.tail(this, 14));
        String pkg = prefs.getDashlocPackage();
        appView.setText(pkg.isEmpty() ? "No app chosen yet" : "Chosen: " + appName(pkg) + "  (" + pkg + ")");
    }

    private String appName(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private List<ResolveInfo> launchableApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = new ArrayList<>(pm.queryIntentActivities(main, 0));
        final PackageManager fpm = pm;
        Collections.sort(list, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                return a.loadLabel(fpm).toString().compareToIgnoreCase(b.loadLabel(fpm).toString());
            }
        });
        return list;
    }

    /** On first run, pick the app whose name or package contains "dashloc". */
    private void autoPickDashloc() {
        if (!prefs.getDashlocPackage().isEmpty()) return;
        PackageManager pm = getPackageManager();
        for (ResolveInfo ri : launchableApps()) {
            String label = ri.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            String pkg = ri.activityInfo.packageName.toLowerCase(Locale.ROOT);
            if (label.contains("dashloc") && !pkg.equals(getPackageName())) {
                prefs.setDashlocPackage(ri.activityInfo.packageName);
                return;
            }
            if (pkg.contains("dashloc") && !pkg.equals(getPackageName())) {
                prefs.setDashlocPackage(ri.activityInfo.packageName);
                return;
            }
        }
    }

    private void chooseApp() {
        final List<ResolveInfo> apps = launchableApps();
        final PackageManager pm = getPackageManager();
        String[] names = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            names[i] = apps.get(i).loadLabel(pm).toString();
        }
        new AlertDialog.Builder(this)
                .setTitle("Choose the Dashloc app")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        prefs.setDashlocPackage(apps.get(which).activityInfo.packageName);
                        refreshStatus();
                    }
                })
                .show();
    }
}
