package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.vikingzz.wifiguard.R;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.core.Prefs;
import com.vikingzz.wifiguard.router.GuardController;
import com.vikingzz.wifiguard.router.RouterException;
import com.vikingzz.wifiguard.ui.views.AuroraView;
import com.vikingzz.wifiguard.ui.views.PowerOrb;

import java.util.Locale;

/**
 * One screen: the orb, the device, the router. Everything else is one tap away.
 */
public final class HomeActivity extends Activity {

    private PowerOrb orb;
    private TextView stateLabel;
    private TextView stateHint;
    private TextView deviceName;
    private TextView deviceMeta;
    private TextView deviceStatus;
    private TextView routerValue;
    private TextView routerState;
    private View deviceDot;
    private LinearLayout errorCard;
    private TextView errorTitle;
    private TextView errorBody;
    private LinearLayout deviceCard;

    private boolean busy;
    private GuardController.Status last;
    private boolean unlockedOnce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG_TOP);
        getWindow().setNavigationBarColor(Ui.BG_TOP);
        setContentView(buildUi());

        Prefs prefs = GuardApp.prefs();
        if (prefs.requireUnlock() && UnlockGate.available(this) && !unlockedOnce) {
            UnlockGate.prompt(this, new Runnable() {
                @Override
                public void run() {
                    unlockedOnce = true;
                    refresh();
                }
            });
        } else {
            unlockedOnce = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!GuardApp.prefs().hasCredentials()) {
            renderSetupNeeded();
            return;
        }
        if (!GuardApp.prefs().hasTarget()) {
            startActivity(new Intent(this, DevicePickerActivity.class));
            return;
        }
        refresh();
    }

    /** First run: nothing configured yet, but never trap the user in a loop. */
    private void renderSetupNeeded() {
        busy = false;
        orb.setBusy(false);
        orb.setAccent(Ui.VIOLET);
        stateLabel.setText("SET UP");
        stateLabel.setTextColor(Ui.VIOLET);
        stateHint.setText("Tap the orb to sign in to your router once.");
        deviceName.setText(GuardApp.prefs().targetName());
        deviceMeta.setText("not connected yet");
        deviceStatus.setText("offline");
        deviceStatus.setTextColor(Ui.FAINT);
        deviceDot.setBackground(Ui.oval(Ui.FAINT));
        routerState.setText("NOT SET");
        routerState.setTextColor(Ui.FAINT);
        errorCard.setVisibility(View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        UnlockGate.handleResult(requestCode, resultCode);
    }

    // ------------------------------------------------------------------- ui

    private View buildUi() {
        final FrameLayout root = new FrameLayout(this);
        root.addView(new AuroraView(this),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        LinearLayout col = Ui.column(this);
        int pad = Ui.dpi(this, 20);
        col.setPadding(pad, Ui.dpi(this, 20), pad, Ui.dpi(this, 28));

        // ---- header -------------------------------------------------------
        LinearLayout header = Ui.row(this);
        header.addView(Ui.icon(this, R.drawable.ic_shield, Ui.VIOLET, 18));
        TextView brand = Ui.text(this, "VI KINGZZ", 11f, Ui.DIM, Ui.black());
        brand.setLetterSpacing(0.26f);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandLp.leftMargin = Ui.dpi(this, 9);
        header.addView(brand, brandLp);
        header.addView(Ui.flexible(this));
        header.addView(iconButton(R.drawable.ic_refresh, "Refresh", new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        }));
        header.addView(iconButton(R.drawable.ic_sliders, "Settings", new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(HomeActivity.this, DiagnosticsActivity.class));
            }
        }));
        col.addView(header, matchWrap());

        // ---- title --------------------------------------------------------
        col.addView(Ui.spacer(this, 22));
        TextView title = Ui.headline(this, "Wi-Fi Guard", 30f);
        col.addView(title);
        col.addView(Ui.spacer(this, 6));
        TextView sub = Ui.text(this, "Cut one device off your Wi-Fi. Tap on, tap off.",
                13f, Ui.DIM, Ui.regular());
        sub.setLineSpacing(Ui.dp(this, 3), 1f);
        col.addView(sub);

        // ---- orb ----------------------------------------------------------
        col.addView(Ui.spacer(this, 14));
        orb = new PowerOrb(this);
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(
                Ui.dpi(this, 248), Ui.dpi(this, 248));
        orbLp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(orb, orbLp);
        orb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onOrbTap();
            }
        });

        stateLabel = Ui.text(this, "CHECKING", 15f, Ui.VIOLET, Ui.black());
        stateLabel.setLetterSpacing(0.22f);
        stateLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(stateLabel, matchWrap());

        col.addView(Ui.spacer(this, 5));
        stateHint = Ui.text(this, "Looking at your network…", 12.5f, Ui.DIM, Ui.regular());
        stateHint.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(stateHint, matchWrap());

        // ---- device card ---------------------------------------------------
        col.addView(Ui.spacer(this, 20));
        deviceCard = card();
        LinearLayout deviceRow = Ui.row(this);
        TextView avatar = Ui.text(this, "O", 17f, 0xFFFFFFFF, Ui.black());
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.oval(0x33FFFFFF));
        deviceRow.addView(avatar, new LinearLayout.LayoutParams(
                Ui.dpi(this, 44), Ui.dpi(this, 44)));

        LinearLayout names = Ui.column(this);
        deviceName = Ui.text(this, "OPPO-F7", 16f, Ui.TEXT, Ui.medium());
        deviceMeta = Ui.text(this, "not seen yet", 11.5f, Ui.FAINT, Ui.regular());
        names.addView(deviceName);
        names.addView(Ui.spacer(this, 3));
        names.addView(deviceMeta);
        LinearLayout.LayoutParams namesLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        namesLp.leftMargin = Ui.dpi(this, 13);
        deviceRow.addView(names, namesLp);

        deviceDot = Ui.dot(this, Ui.FAINT, 7);
        deviceRow.addView(deviceDot);
        deviceStatus = Ui.text(this, "—", 10f, Ui.FAINT, Ui.medium());
        deviceStatus.setAllCaps(true);
        deviceStatus.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams dsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dsLp.leftMargin = Ui.dpi(this, 6);
        deviceRow.addView(deviceStatus, dsLp);

        deviceCard.addView(deviceRow, matchWrap());
        deviceCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, DevicePickerActivity.class));
            }
        });
        col.addView(deviceCard);

        // ---- router card ---------------------------------------------------
        col.addView(Ui.spacer(this, 12));
        LinearLayout routerCard = card();
        LinearLayout routerRow = Ui.row(this);
        ImageView wifi = Ui.icon(this, R.drawable.ic_wifi, Ui.MINT, 19);
        routerRow.addView(wifi);
        LinearLayout rtext = Ui.column(this);
        TextView rlabel = Ui.label(this, "Router");
        routerValue = Ui.text(this, GuardApp.prefs().host(), 13.5f, Ui.TEXT, Ui.medium());
        rtext.addView(rlabel);
        rtext.addView(Ui.spacer(this, 3));
        rtext.addView(routerValue);
        LinearLayout.LayoutParams rtextLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rtextLp.leftMargin = Ui.dpi(this, 13);
        routerRow.addView(rtext, rtextLp);

        routerState = Ui.text(this, "CHECKING", 9.5f, Ui.DIM, Ui.black());
        routerState.setLetterSpacing(0.12f);
        routerState.setBackground(Ui.pill(0x14FFFFFF, 0x22FFFFFF));
        routerState.setPadding(Ui.dpi(this, 9), Ui.dpi(this, 5),
                Ui.dpi(this, 9), Ui.dpi(this, 5));
        routerRow.addView(routerState);

        routerCard.addView(routerRow, matchWrap());
        routerCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, DiagnosticsActivity.class));
            }
        });
        col.addView(routerCard);

        // ---- error card ----------------------------------------------------
        col.addView(Ui.spacer(this, 12));
        errorCard = card();
        errorCard.setBackground(Ui.solid(0x1AFF4767, Ui.dp(this, 20)));
        LinearLayout errRow = Ui.row(this);
        errRow.setGravity(Gravity.TOP);
        ImageView warn = Ui.icon(this, R.drawable.ic_alert, Ui.DANGER, 18);
        errRow.addView(warn);
        LinearLayout errText = Ui.column(this);
        errorTitle = Ui.text(this, "", 13.5f, Ui.TEXT, Ui.medium());
        errorBody = Ui.text(this, "", 11.5f, 0xFFE0A7B4, Ui.regular());
        errorBody.setLineSpacing(Ui.dp(this, 2), 1f);
        errText.addView(errorTitle);
        errText.addView(Ui.spacer(this, 4));
        errText.addView(errorBody);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        errLp.leftMargin = Ui.dpi(this, 11);
        errRow.addView(errText, errLp);
        errorCard.addView(errRow, matchWrap());
        errorCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(HomeActivity.this, DiagnosticsActivity.class));
            }
        });
        errorCard.setVisibility(View.GONE);
        col.addView(errorCard);

        // ---- footer --------------------------------------------------------
        col.addView(Ui.spacer(this, 20));
        TextView footer = Ui.text(this, "Local network only · no cloud · v" + versionName(),
                10.5f, Ui.FAINT, Ui.medium());
        footer.setLetterSpacing(0.06f);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(footer, matchWrap());

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private LinearLayout card() {
        LinearLayout l = Ui.column(this);
        l.setBackground(Ui.card(this));
        int p = Ui.dpi(this, 15);
        l.setPadding(p, p, p, p);
        l.setClickable(true);
        l.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        l.setLayoutParams(lp);
        return l;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private View iconButton(int res, String desc, final Runnable action) {
        FrameLayout holder = new FrameLayout(this);
        int size = Ui.dpi(this, 42);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.leftMargin = Ui.dpi(this, 6);
        holder.setLayoutParams(lp);
        holder.setBackground(Ui.circularButton(this));
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(Ui.TEXT);
        int inner = Ui.dpi(this, 18);
        FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(inner, inner);
        ivLp.gravity = Gravity.CENTER;
        holder.addView(iv, ivLp);
        holder.setContentDescription(desc);
        holder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return holder;
    }

    // ---------------------------------------------------------------- state

    private void refresh() {
        if (busy || !GuardApp.prefs().hasCredentials()) {
            return;
        }
        setBusy(true, "CHECKING", "Talking to your router…");
        GuardApp.controller().refresh(new com.vikingzz.wifiguard.core.Bg.Callback<GuardController.Status>() {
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
        if (busy) {
            return;
        }
        final boolean wantBlock = !(last != null && last.blocked);
        setBusy(true, wantBlock ? "BLOCKING" : "ALLOWING",
                wantBlock ? "Cutting " + GuardApp.prefs().targetName() + " off…"
                        : "Letting " + GuardApp.prefs().targetName() + " back on…");
        GuardApp.controller().setBlocked(wantBlock,
                new com.vikingzz.wifiguard.core.Bg.Callback<GuardController.Status>() {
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

    private void setBusy(boolean isBusy, String label, String hint) {
        busy = isBusy;
        orb.setBusy(isBusy);
        if (isBusy) {
            orb.setAccent(Ui.VIOLET);
            stateLabel.setText(label);
            stateLabel.setTextColor(Ui.VIOLET);
            stateHint.setText(hint);
        }
    }

    private void render(GuardController.Status s) {
        busy = false;
        last = s;
        orb.setBusy(false);
        int accent = s.blocked ? Ui.DANGER : Ui.MINT;
        orb.setAccent(accent);

        stateLabel.setText(s.blocked ? "BLOCKED" : "ALLOWED");
        stateLabel.setTextColor(accent);
        stateHint.setText(s.blocked
                ? s.name + " is cut off. Tap the orb to let it back on."
                : "Tap the orb to cut " + s.name + " off your Wi-Fi.");

        deviceName.setText(s.name);
        String ip = s.ip == null || s.ip.isEmpty() ? "no address yet" : s.ip;
        deviceMeta.setText(ip + "  ·  " + s.mac.toUpperCase(Locale.US));
        if (!s.online) {
            stateHint.setText(s.blocked
                    ? s.name + " is cut off. Tap the orb to let it back on."
                    : s.name + " looks offline right now. The block still applies the "
                    + "moment it reconnects.");
        }
        deviceStatus.setText(s.online ? "online" : "offline");
        deviceStatus.setTextColor(s.online ? Ui.MINT : Ui.FAINT);
        deviceDot.setBackground(Ui.oval(s.online ? Ui.MINT : Ui.FAINT));

        routerState.setText("CONNECTED");
        routerState.setTextColor(Ui.MINT);
        routerValue.setText(GuardApp.prefs().host());
        errorCard.setVisibility(View.GONE);
    }

    private void renderError(Exception e) {
        busy = false;
        orb.setBusy(false);
        orb.setAccent(Ui.AMBER);
        stateLabel.setText("NOT CONNECTED");
        stateLabel.setTextColor(Ui.AMBER);
        stateHint.setText("Tap the orb to try again.");

        String title = "Something did not work";
        String body = e.getMessage() == null ? e.toString() : e.getMessage();
        if (e instanceof RouterException) {
            RouterException re = (RouterException) e;
            title = re.title();
            body = re.getMessage();
        }
        errorTitle.setText(title);
        errorBody.setText(body);
        errorCard.setVisibility(View.VISIBLE);
        routerState.setText("OFFLINE");
        routerState.setTextColor(Ui.AMBER);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }
}
