package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.vikingzz.wifiguard.R;
import com.vikingzz.wifiguard.core.Bg;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.router.GuardController;
import com.vikingzz.wifiguard.router.RouterException;
import com.vikingzz.wifiguard.ui.views.PowerOrb;

import java.util.Locale;

/**
 * The whole app: one device, one button, one state word.
 *
 * Green = the device can use the Wi-Fi. Red = it is blocked. The rest of the
 * screen is paper.
 */
public final class HomeActivity extends Activity {

    /** Deliberately dark, neutral "working / unknown" colour. */
    private static final int NEUTRAL = 0xFF2E2C25;

    private PowerOrb orb;
    private TextView deviceName;
    private TextView deviceMeta;
    private TextView stateLabel;
    private TextView hintLabel;
    private TextView detailsLink;
    private TextView routerText;
    private View routerDot;
    private View refreshButton;

    private boolean busy;
    private GuardController.Status last;
    private boolean unlockedOnce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applySystemBars(this);
        setContentView(buildUi());
        // The unlock prompt is driven from onResume, never here: onCreate is
        // always followed by onResume, which would ask twice.
        unlockedOnce = !needsUnlock();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!GuardApp.prefs().hasCredentials()) {
            renderNeedSetup();
            return;
        }
        if (needsUnlock() && !unlockedOnce) {
            renderLocked();
            askToUnlock();
            return;
        }
        refresh();
    }

    private boolean needsUnlock() {
        return GuardApp.prefs().requireUnlock() && UnlockGate.available(this);
    }

    private void askToUnlock() {
        UnlockGate.prompt(this, new Runnable() {
            @Override
            public void run() {
                unlockedOnce = true;
                refresh();
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        UnlockGate.handleResult(requestCode, resultCode);
    }

    // ------------------------------------------------------------------- ui

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout col = Ui.column(this);
        col.setBackgroundColor(Ui.BG);
        int padH = Ui.dpi(this, 26);
        col.setPadding(padH, Ui.dpi(this, 16), padH, Ui.dpi(this, 22));

        // ---- header -------------------------------------------------------
        LinearLayout header = Ui.row(this);
        TextView brand = Ui.label(this, "VI KINGZZ");
        brand.setTextColor(Ui.INK);
        brand.setLetterSpacing(0.28f);
        header.addView(brand);
        header.addView(Ui.flexible(this));
        header.addView(refreshButton());
        col.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(this, 44)));

        col.addView(flexSpace(1f));

        // ---- device -------------------------------------------------------
        deviceName = Ui.display(this, "OPPO F7", 34f);
        deviceName.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(deviceName, matchWrap());

        col.addView(Ui.spacer(this, 7));
        deviceMeta = Ui.text(this, "", 12.5f, Ui.INK_FAINT, Ui.regular());
        deviceMeta.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(deviceMeta, matchWrap());

        // ---- the button ---------------------------------------------------
        col.addView(Ui.spacer(this, 24));
        orb = new PowerOrb(this);
        orb.setAccent(NEUTRAL);
        int orbSize = Math.min(Ui.dpi(this, 252), Math.round(Ui.dp(this, screenHeightDp() * 0.40f)));
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(orbSize, orbSize);
        orbLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(orb, orbLp);
        orb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onOrbTap();
            }
        });
        orb.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });

        // ---- state --------------------------------------------------------
        col.addView(Ui.spacer(this, 20));
        stateLabel = Ui.text(this, "CHECKING", 22f, NEUTRAL, Ui.bold());
        stateLabel.setLetterSpacing(0.16f);
        stateLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(stateLabel, matchWrap());

        col.addView(Ui.spacer(this, 7));
        hintLabel = Ui.text(this, "Looking at your router…", 15f, Ui.INK_SOFT, Ui.regular());
        hintLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        hintLabel.setLineSpacing(Ui.dp(this, 2f), 1f);
        col.addView(hintLabel, matchWrap());

        detailsLink = Ui.text(this, "Show details", 13f, Ui.INK_SOFT, Ui.medium());
        detailsLink.setGravity(Gravity.CENTER_HORIZONTAL);
        detailsLink.setPadding(0, Ui.dpi(this, 12), 0, 0);
        detailsLink.setVisibility(View.GONE);
        detailsLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        });
        col.addView(detailsLink, matchWrap());

        col.addView(flexSpace(1.25f));

        // ---- router + credit ----------------------------------------------
        LinearLayout routerRow = Ui.row(this);
        routerRow.setGravity(Gravity.CENTER);
        routerDot = Ui.dot(this, Ui.INK_FAINT, 6);
        routerRow.addView(routerDot);
        routerText = Ui.text(this, "Router", 12.5f, Ui.INK_FAINT, Ui.medium());
        routerText.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rtLp.leftMargin = Ui.dpi(this, 7);
        routerRow.addView(routerText, rtLp);
        col.addView(routerRow, matchWrap());

        col.addView(Ui.spacer(this, 22));
        TextView credit = Ui.text(this, "Made by Rao Qasim", 15f, Ui.INK, Ui.medium());
        credit.setLetterSpacing(0.04f);
        credit.setGravity(Gravity.CENTER_HORIZONTAL);
        credit.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });
        col.addView(credit, matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private View refreshButton() {
        FrameLayout holder = new FrameLayout(this);
        int size = Ui.dpi(this, 44);
        holder.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        holder.setBackground(Ui.iconButton(this));
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_refresh);
        iv.setColorFilter(Ui.INK);
        int inner = Ui.dpi(this, 17);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(inner, inner);
        lp.gravity = Gravity.CENTER;
        holder.addView(iv, lp);
        holder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh();
            }
        });
        holder.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });
        refreshButton = holder;
        return holder;
    }

    private void openSettings() {
        startActivity(new Intent(this, DiagnosticsActivity.class));
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private View flexSpace(float weight) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, weight));
        return v;
    }

    private int screenHeightDp() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return Math.round(m.heightPixels / m.density);
    }

    // ---------------------------------------------------------------- state

    private void refresh() {
        if (busy || !GuardApp.prefs().hasCredentials()) {
            return;
        }
        setBusyState("CHECKING", "Reading the router…");
        GuardApp.controller().refresh(new Bg.Callback<GuardController.Status>() {
            @Override
            public void ok(GuardController.Status value) {
                render(value);
            }

            @Override
            public void fail(Exception e) {
                renderError(e);
            }
        });
    }

    private void onOrbTap() {
        if (!GuardApp.prefs().hasCredentials()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        if (!GuardApp.prefs().hasTarget()) {
            startActivity(new Intent(this, DevicePickerActivity.class));
            return;
        }
        if (busy) {
            return;
        }
        if (needsUnlock() && !unlockedOnce) {
            askToUnlock();
            return;
        }
        if (last == null) {
            refresh();
            return;
        }
        final boolean wantBlock = !last.blocked;
        setBusyState(wantBlock ? "BLOCKING" : "ALLOWING", "Talking to the router…");
        GuardApp.controller().setBlocked(wantBlock, new Bg.Callback<GuardController.Status>() {
            @Override
            public void ok(GuardController.Status value) {
                render(value);
            }

            @Override
            public void fail(Exception e) {
                renderError(e);
            }
        });
    }

    private void setBusyState(String label, String hint) {
        busy = true;
        orb.setBusy(true);
        orb.setAccent(NEUTRAL);
        stateLabel.setText(label);
        stateLabel.setTextColor(NEUTRAL);
        hintLabel.setTextColor(Ui.INK_SOFT);
        hintLabel.setText(hint);
        detailsLink.setVisibility(View.GONE);
    }

    private void render(GuardController.Status s) {
        busy = false;
        last = s;
        orb.setBusy(false);
        int accent = s.blocked ? Ui.RED : Ui.GREEN;
        orb.setAccent(accent);

        stateLabel.setText(s.blocked ? "BLOCKED" : "ALLOWED");
        stateLabel.setTextColor(accent);
        hintLabel.setTextColor(Ui.INK_SOFT);
        if (s.blocked) {
            hintLabel.setText(s.online
                    // the honest case: the rule is on the router, but the phone
                    // kept the session it already had
                    ? "Rule is set. Turn " + shortName(s.name) + "'s Wi-Fi off and on to apply it."
                    : shortName(s.name) + " is off the Wi-Fi. Tap to allow it back.");
        } else {
            hintLabel.setText("Tap to cut " + shortName(s.name) + " off the Wi-Fi.");
        }

        deviceName.setText(shortName(s.name));
        String ip = s.ip == null || s.ip.isEmpty() ? "address pending" : s.ip;
        deviceMeta.setText(ip + " · " + s.mac.toUpperCase(Locale.US)
                + (s.online ? " · online" : " · offline"));

        routerDot.setBackground(Ui.oval(accent));
        routerText.setText("Router " + GuardApp.prefs().host() + " · connected");
        routerText.setTextColor(Ui.INK_FAINT);
        detailsLink.setVisibility(View.GONE);
    }

    private void renderError(Exception e) {
        busy = false;
        orb.setBusy(false);
        orb.setAccent(NEUTRAL);
        stateLabel.setText("NOT CONNECTED");
        stateLabel.setTextColor(Ui.RED);

        String title = e.getMessage() == null ? "Something went wrong" : e.getMessage();
        if (e instanceof RouterException) {
            title = ((RouterException) e).getMessage();
        }
        hintLabel.setTextColor(Ui.INK_SOFT);
        hintLabel.setText(title + "  Tap the button to retry.");
        detailsLink.setVisibility(View.VISIBLE);

        routerDot.setBackground(Ui.oval(Ui.RED));
        routerText.setText("Router " + GuardApp.prefs().host() + " · no answer");
        routerText.setTextColor(Ui.RED);
    }

    private void renderLocked() {
        busy = false;
        orb.setBusy(false);
        orb.setAccent(NEUTRAL);
        stateLabel.setText("LOCKED");
        stateLabel.setTextColor(NEUTRAL);
        hintLabel.setTextColor(Ui.INK_SOFT);
        hintLabel.setText("Unlock this phone to change the Wi-Fi.");
        detailsLink.setVisibility(View.GONE);
    }

    private void renderNeedSetup() {
        busy = false;
        orb.setBusy(false);
        orb.setAccent(NEUTRAL);
        stateLabel.setText("SET UP");
        stateLabel.setTextColor(NEUTRAL);
        hintLabel.setTextColor(Ui.INK_SOFT);
        hintLabel.setText("Tap the button and sign in to the router once.");
        deviceName.setText("VI KINGZZ Guard");
        deviceMeta.setText("router not linked yet");
        routerDot.setBackground(Ui.oval(Ui.INK_FAINT));
        routerText.setText("Router not set");
        routerText.setTextColor(Ui.INK_FAINT);
        detailsLink.setVisibility(View.GONE);
    }

    /** "OPPO-F7" -> "OPPO F7" reads better in a 32sp headline. */
    private static String shortName(String name) {
        if (name == null || name.isEmpty()) {
            return "the device";
        }
        String n = name.replace('-', ' ').replace('_', ' ').trim();
        return n.length() > 22 ? n.substring(0, 22) : n;
    }
}
