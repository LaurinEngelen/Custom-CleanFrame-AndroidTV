package com.example.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * CleanFrame-styled floating glass side-sheet for switching TV video inputs.
 * Handles D-Pad / Enter / Back directly in dispatchKeyEvent so the very first
 * remote press always responds immediately (no ListView focus/touch-mode lag).
 */
public class InputPickerActivity extends Activity {

    private static class InputOption {
        final String id;
        final String badge;
        final String title;
        final String subtitle;

        InputOption(String id, String badge, String title, String subtitle) {
            this.id = id;
            this.badge = badge;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    private static final InputOption[] OPTIONS = new InputOption[]{
            new InputOption(TvInputHelper.INPUT_HDMI1, "HDMI 1", "HDMI 1", "PlayStation 5"),
            new InputOption(TvInputHelper.INPUT_HDMI2, "HDMI 2", "HDMI 2", "Externes Gerät"),
            new InputOption(TvInputHelper.INPUT_HDMI3, "HDMI 3", "HDMI 3", "Audio Return (ARC)"),
            new InputOption(TvInputHelper.INPUT_AV,    "AV",     "AV / Composite", "Analoger Eingang"),
            new InputOption(TvInputHelper.INPUT_TUNER, "TV",     "Live TV", "Antenne / Tuner")
    };

    private int selectedIndex = 0;
    private long createdAtMs = 0L;
    private LinearLayout[] rowViews;
    private TextView[] badgeViews;
    private TextView[] titleViews;
    private TextView[] subViews;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        createdAtMs = SystemClock.elapsedRealtime();

        Typeface outfit;
        try {
            outfit = getResources().getFont(R.font.outfit);
        } catch (Throwable ignored) {
            outfit = Typeface.SANS_SERIF;
        }

        // Fullscreen dimmed backdrop
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.argb(158, 6, 9, 14));
        root.setOnClickListener(v -> finish());

        // Right-aligned CleanFrame frosted glass panel
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(28), dp(28), dp(28), dp(24));
        panel.setClickable(true);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(Color.argb(238, 18, 22, 30));
        panelBg.setCornerRadius(dp(26));
        panelBg.setStroke(dp(1), Color.argb(46, 255, 255, 255));
        panel.setBackground(panelBg);
        panel.setElevation(dp(18));

        // Header
        TextView headerTitle = new TextView(this);
        headerTitle.setText("Eingang wählen");
        headerTitle.setTypeface(outfit, Typeface.BOLD);
        headerTitle.setTextSize(24f);
        headerTitle.setTextColor(Color.parseColor("#F2F5F9"));
        panel.addView(headerTitle);

        TextView headerSub = new TextView(this);
        headerSub.setText("▲/▼ auswählen  ·  OK bestätigen");
        headerSub.setTypeface(outfit, Typeface.NORMAL);
        headerSub.setTextSize(13f);
        headerSub.setTextColor(Color.parseColor("#8D99AB"));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subLp.topMargin = dp(4);
        subLp.bottomMargin = dp(18);
        panel.addView(headerSub, subLp);

        // Input rows
        rowViews = new LinearLayout[OPTIONS.length];
        badgeViews = new TextView[OPTIONS.length];
        titleViews = new TextView[OPTIONS.length];
        subViews = new TextView[OPTIONS.length];

        for (int i = 0; i < OPTIONS.length; i++) {
            final int idx = i;
            InputOption opt = OPTIONS[i];

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(14), dp(18), dp(14));
            row.setOnClickListener(v -> {
                selectedIndex = idx;
                updateRowStyles();
                confirmSelection();
            });

            // Badge pill on left
            TextView badge = new TextView(this);
            badge.setText(opt.badge);
            badge.setTypeface(outfit, Typeface.BOLD);
            badge.setTextSize(12f);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(dp(64));
            badge.setPadding(dp(10), dp(6), dp(10), dp(6));
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                    dp(68),
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            badgeLp.rightMargin = dp(16);
            row.addView(badge, badgeLp);

            // Title + subtitle column
            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView title = new TextView(this);
            title.setText(opt.title);
            title.setTypeface(outfit, Typeface.BOLD);
            title.setTextSize(16f);
            textCol.addView(title);

            TextView sub = new TextView(this);
            sub.setText(opt.subtitle);
            sub.setTypeface(outfit, Typeface.NORMAL);
            sub.setTextSize(12.5f);
            textCol.addView(sub);

            row.addView(textCol, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            ));

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rowLp.bottomMargin = (i < OPTIONS.length - 1) ? dp(8) : 0;
            panel.addView(row, rowLp);

            rowViews[i] = row;
            badgeViews[i] = badge;
            titleViews[i] = title;
            subViews[i] = sub;
        }

        FrameLayout.LayoutParams panelLp = new FrameLayout.LayoutParams(
                dp(410),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.CENTER_VERTICAL
        );
        panelLp.rightMargin = dp(48);
        root.addView(panel, panelLp);

        setContentView(root);
        updateRowStyles();

        // Smooth slide-in + fade-in
        panel.setAlpha(0f);
        panel.setTranslationX(dp(36));
        panel.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(200L)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void updateRowStyles() {
        for (int i = 0; i < OPTIONS.length; i++) {
            boolean sel = (i == selectedIndex);

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setCornerRadius(dp(16));
            if (sel) {
                rowBg.setColor(Color.argb(54, 112, 196, 200));
                rowBg.setStroke(dp(1), Color.argb(175, 130, 214, 218));
            } else {
                rowBg.setColor(Color.argb(22, 255, 255, 255));
                rowBg.setStroke(dp(1), Color.argb(18, 255, 255, 255));
            }
            rowViews[i].setBackground(rowBg);

            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setCornerRadius(dp(10));
            if (sel) {
                badgeBg.setColor(Color.parseColor("#70C4C8"));
                badgeViews[i].setTextColor(Color.parseColor("#0A1318"));
            } else {
                badgeBg.setColor(Color.argb(34, 255, 255, 255));
                badgeViews[i].setTextColor(Color.parseColor("#BAC4D4"));
            }
            badgeViews[i].setBackground(badgeBg);

            titleViews[i].setTextColor(sel ? Color.WHITE : Color.parseColor("#D5DCE6"));
            subViews[i].setTextColor(sel ? Color.parseColor("#CBE8EA") : Color.parseColor("#808B9C"));
        }
    }

    private void confirmSelection() {
        if (selectedIndex >= 0 && selectedIndex < OPTIONS.length) {
            InputOption opt = OPTIONS[selectedIndex];
            TvInputHelper.switchToInput(this, opt.id, opt.title);
        }
        finish();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                selectedIndex = (selectedIndex + 1) % OPTIONS.length;
                updateRowStyles();
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_UP) {
                selectedIndex = (selectedIndex - 1 + OPTIONS.length) % OPTIONS.length;
                updateRowStyles();
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_CENTER
                    || code == KeyEvent.KEYCODE_ENTER
                    || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                confirmSelection();
                return true;
            }
            if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
                finish();
                return true;
            }
            if (code == KeyEvent.KEYCODE_TV_INPUT || code == 178 || code == 182 || code == 170) {
                if (SystemClock.elapsedRealtime() - createdAtMs > 600L) {
                    selectedIndex = (selectedIndex + 1) % OPTIONS.length;
                    updateRowStyles();
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Ignore duplicate GlobalKey/MainActivity launch firing right after onCreate
        if (SystemClock.elapsedRealtime() - createdAtMs > 700L) {
            selectedIndex = (selectedIndex + 1) % OPTIONS.length;
            updateRowStyles();
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
