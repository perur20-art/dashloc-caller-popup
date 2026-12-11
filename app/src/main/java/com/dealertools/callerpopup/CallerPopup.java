package com.dealertools.callerpopup;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The small card shown at the top of the screen while the phone is ringing. */
final class CallerPopup {
    private final Context ctx;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private TextView titleV;
    private TextView nameV;
    private TextView numberV;
    private LinearLayout actions;
    private boolean shown = false;

    private final Runnable autoDismiss = new Runnable() {
        @Override
        public void run() {
            dismiss();
        }
    };

    CallerPopup(AccessibilityService service) {
        this.ctx = service;
        this.wm = (WindowManager) service.getSystemService(Context.WINDOW_SERVICE);
    }

    private int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    private TextView text(int sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void ensureShown() {
        if (shown) return;

        root = new FrameLayout(ctx);
        root.setPadding(dp(12), 0, dp(12), 0);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(16), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(2), 0xFF1565C0);
        card.setBackground(bg);

        titleV = text(12, 0xFF1565C0, true);
        nameV = text(22, Color.BLACK, true);
        numberV = text(26, Color.BLACK, true);
        actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(6), 0, 0);

        card.addView(titleV);
        card.addView(nameV);
        card.addView(numberV);
        card.addView(actions);
        root.addView(card, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP;
        lp.y = dp(36);
        wm.addView(root, lp);
        shown = true;
    }

    private TextView button(String label, final Runnable onClick) {
        TextView b = text(14, 0xFF1565C0, true);
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(4), dp(10), dp(4), dp(10));
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onClick.run();
            }
        });
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    private void launch(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception ignored) {
            // no app to handle it
        }
    }

    void showSearching() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                ensureShown();
                handler.removeCallbacks(autoDismiss);
                titleV.setText("GOOGLE / IVR CALL");
                nameV.setTextSize(22);
                nameV.setText("Finding customer number...");
                numberV.setText("");
                actions.removeAllViews();
                actions.addView(button("Close", new Runnable() {
                    @Override
                    public void run() {
                        dismiss();
                    }
                }));
                handler.postDelayed(autoDismiss, 120000);
            }
        });
    }

    void showResult(final String number, final String name) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                ensureShown();
                handler.removeCallbacks(autoDismiss);
                titleV.setText(name != null ? "KNOWN CUSTOMER" : "NEW NUMBER");
                nameV.setTextSize(22);
                nameV.setText(name != null ? name : "Not in your contacts");
                numberV.setText(PhoneNumbers.pretty(number));
                actions.removeAllViews();
                actions.addView(button("Call back", new Runnable() {
                    @Override
                    public void run() {
                        launch(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
                        dismiss();
                    }
                }));
                actions.addView(button("WhatsApp", new Runnable() {
                    @Override
                    public void run() {
                        launch(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91" + number)));
                        dismiss();
                    }
                }));
                if (name == null) {
                    actions.addView(button("Save", new Runnable() {
                        @Override
                        public void run() {
                            Intent i = new Intent(ContactsContract.Intents.Insert.ACTION);
                            i.setType(ContactsContract.RawContacts.CONTENT_TYPE);
                            i.putExtra(ContactsContract.Intents.Insert.PHONE, number);
                            launch(i);
                            dismiss();
                        }
                    }));
                }
                actions.addView(button("Close", new Runnable() {
                    @Override
                    public void run() {
                        dismiss();
                    }
                }));
                handler.postDelayed(autoDismiss, 120000);
            }
        });
    }

    void showError(final String message) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                ensureShown();
                handler.removeCallbacks(autoDismiss);
                titleV.setText("CALLER POPUP");
                nameV.setText(message);
                nameV.setTextSize(16);
                numberV.setText("");
                actions.removeAllViews();
                actions.addView(button("Close", new Runnable() {
                    @Override
                    public void run() {
                        dismiss();
                    }
                }));
                handler.postDelayed(autoDismiss, 20000);
            }
        });
    }

    void dismiss() {
        handler.removeCallbacks(autoDismiss);
        if (shown) {
            try {
                wm.removeView(root);
            } catch (Exception ignored) {
                // already removed
            }
            shown = false;
            root = null;
        }
    }
}
