package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.vikingzz.wifiguard.R;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.core.GuardLog;
import com.vikingzz.wifiguard.core.Prefs;

/**
 * The honest screen: what the app is doing, what it stores, and the switches
 * that touch security.
 */
public final class DiagnosticsActivity extends Activity implements GuardLog.Listener {

    private TextView logView;
    private TextView pageView;
    private TextView capsView;
    private LinearLayout routerCard;
    private ScrollView page;
    private boolean loadingRouter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applySystemBars(this);
        setContentView(buildUi());
        GuardApp.log().addListener(this);
        refreshLog();
        loadRouterView();
        loadPageExcerpt();
        loadCapabilities();
    }

    /** Which control pages this router actually has - one screenshot tells all. */
    private void loadCapabilities() {
        if (capsView == null) {
            return;
        }
        capsView.setText("Probing…");
        GuardApp.controller().capabilities(
                new com.vikingzz.wifiguard.core.Bg.Callback<String>() {
                    @Override
                    public void ok(String value) {
                        capsView.setText(value == null || value.isEmpty()
                                ? "No pages answered." : value);
                    }

                    @Override
                    public void fail(Exception e) {
                        capsView.setText(e.getMessage() == null ? "No answer" : e.getMessage());
                    }
                });
    }

    /** The router's own macfilter.asp, trimmed to the lines that matter. */
    private void loadPageExcerpt() {
        if (pageView == null) {
            return;
        }
        pageView.setText("Reading…");
        GuardApp.controller().filterPageExcerpt(
                new com.vikingzz.wifiguard.core.Bg.Callback<String>() {
                    @Override
                    public void ok(String value) {
                        pageView.setText(value == null || value.isEmpty()
                                ? "The router did not return a filter page." : value);
                    }

                    @Override
                    public void fail(Exception e) {
                        pageView.setText(e.getMessage() == null ? "No answer from the router"
                                : e.getMessage());
                    }
                });
    }

    /** The router's own view of the filter, in words, for a screenshot. */
    private void loadRouterView() {
        if (loadingRouter) {
            return;
        }
        loadingRouter = true;
        renderRouterView(null);
        GuardApp.controller().refresh(
                new com.vikingzz.wifiguard.core.Bg.Callback<
                        com.vikingzz.wifiguard.router.GuardController.Status>() {
                    @Override
                    public void ok(com.vikingzz.wifiguard.router.GuardController.Status value) {
                        loadingRouter = false;
                        renderRouterView(value);
                    }

                    @Override
                    public void fail(Exception e) {
                        loadingRouter = false;
                        renderRouterView(null);
                        if (routerCard != null && routerCard.getChildCount() > 1) {
                            TextView row = Ui.text(DiagnosticsActivity.this,
                                    e.getMessage() == null ? "No answer from the router"
                                            : e.getMessage(), 11.5f, Ui.RED, Ui.regular());
                            routerCard.addView(row);
                        }
                    }
                });
    }

    private void renderRouterView(com.vikingzz.wifiguard.router.GuardController.Status s) {
        if (routerCard == null) {
            return;
        }
        routerCard.removeAllViews();
        LinearLayout head = Ui.row(this);
        head.addView(Ui.label(this, "What the router says"));
        head.addView(Ui.flexible(this));
        TextView refresh = Ui.text(this, "Re-check", 11.5f, Ui.GREEN_DEEP, Ui.medium());
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadRouterView();
            }
        });
        head.addView(refresh);
        routerCard.addView(head);
        routerCard.addView(Ui.spacer(this, 6));

        if (s == null) {
            routerCard.addView(Ui.text(this, "Asking the router…", 12f, Ui.INK_SOFT, Ui.regular()));
            return;
        }
        routerCard.addView(fact("MAC filter",
                s.filterEnabled ? (s.whitelist ? "ON · allow list" : "ON · block list") : "OFF"));
        routerCard.addView(fact("Switches", s.filterRaw.isEmpty() ? "not on the page" : s.filterRaw));
        routerCard.addView(fact("Page", s.filterPage));
        routerCard.addView(fact("Rules", String.valueOf(s.filterEntries)));
        routerCard.addView(fact("OPPO F7",
                (s.online ? "online" : "offline") + (s.blocked ? " · in block list" : " · not blocked")));
        routerCard.addView(fact("Reported", s.at == 0 ? "-" : android.text.format.DateFormat
                .format("HH:mm:ss", s.at).toString()));
    }

    @Override
    protected void onDestroy() {
        GuardApp.log().removeListener(this);
        super.onDestroy();
    }

    @Override
    public void onLogChanged() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                refreshLog();
            }
        });
    }

    private void refreshLog() {
        if (logView == null) {
            return;
        }
        String dump = GuardApp.log().dump();
        logView.setText(dump.isEmpty() ? "Nothing logged yet - open the home screen once." : dump);
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        page = new ScrollView(this);
        page.setFillViewport(true);
        page.setVerticalScrollBarEnabled(false);

        LinearLayout col = Ui.column(this);
        int p = Ui.dpi(this, 22);
        col.setPadding(p, Ui.dpi(this, 28), p, Ui.dpi(this, 30));

        LinearLayout back = Ui.row(this);
        back.addView(Ui.icon(this, R.drawable.ic_chevron, Ui.DIM, 16));
        TextView backLabel = Ui.text(this, "Back", 12f, Ui.DIM, Ui.medium());
        backLabel.setPadding(Ui.dpi(this, 6), 0, 0, 0);
        back.addView(backLabel);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        col.addView(back);

        col.addView(Ui.spacer(this, 12));
        col.addView(Ui.headline(this, "Settings & safety", 26f));
        col.addView(Ui.spacer(this, 6));
        TextView sub = Ui.text(this, "Everything here stays on this phone.", 12.5f, Ui.DIM, Ui.regular());
        col.addView(sub);

        // ---- what the router reports
        col.addView(Ui.spacer(this, 18));
        routerCard = Ui.column(this);
        routerCard.setBackground(Ui.cardFlat(this));
        int rp = Ui.dpi(this, 15);
        routerCard.setPadding(rp, rp, rp, rp);
        col.addView(routerCard);

        // ---- the router's filter page, for when something refuses to work
        col.addView(Ui.spacer(this, 12));
        LinearLayout pageCard = Ui.column(this);
        pageCard.setBackground(Ui.cardFlat(this));
        int pp = Ui.dpi(this, 15);
        pageCard.setPadding(pp, pp, pp, pp);
        LinearLayout pageHead = Ui.row(this);
        pageHead.addView(Ui.label(this, "Router page"));
        pageHead.addView(Ui.flexible(this));
        TextView pageRefresh = Ui.text(this, "Re-read", 11.5f, Ui.GREEN_DEEP, Ui.medium());
        pageRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadPageExcerpt();
            }
        });
        pageHead.addView(pageRefresh);
        pageCard.addView(pageHead);
        pageCard.addView(Ui.spacer(this, 8));
        pageView = Ui.text(this, "", 9.5f, Ui.INK_SOFT, Ui.mono());
        pageView.setLineSpacing(Ui.dp(this, 1.5f), 1f);
        pageView.setTextIsSelectable(true);
        pageCard.addView(pageView);
        col.addView(pageCard);

        // ---- what else this router exposes
        col.addView(Ui.spacer(this, 12));
        LinearLayout capsCard = Ui.column(this);
        capsCard.setBackground(Ui.cardFlat(this));
        int cp = Ui.dpi(this, 15);
        capsCard.setPadding(cp, cp, cp, cp);
        LinearLayout capsHead = Ui.row(this);
        capsHead.addView(Ui.label(this, "Router capabilities"));
        capsHead.addView(Ui.flexible(this));
        TextView capsRefresh = Ui.text(this, "Probe again", 11.5f, Ui.GREEN_DEEP, Ui.medium());
        capsRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadCapabilities();
            }
        });
        capsHead.addView(capsRefresh);
        capsCard.addView(capsHead);
        capsCard.addView(Ui.spacer(this, 8));
        capsView = Ui.text(this, "", 9.5f, Ui.INK_SOFT, Ui.mono());
        capsView.setLineSpacing(Ui.dp(this, 1.5f), 1f);
        capsView.setTextIsSelectable(true);
        capsCard.addView(capsView);
        col.addView(capsCard);

        // ---- connection facts
        col.addView(Ui.spacer(this, 12));
        col.addView(factCard());

        // ---- unlock switch
        col.addView(Ui.spacer(this, 12));
        col.addView(unlockCard());

        // ---- log
        col.addView(Ui.spacer(this, 12));
        LinearLayout logCard = Ui.column(this);
        logCard.setBackground(Ui.cardFlat(this));
        int lp = Ui.dpi(this, 14);
        logCard.setPadding(lp, lp, lp, lp);
        LinearLayout logHead = Ui.row(this);
        logHead.addView(Ui.label(this, "Activity log"));
        logHead.addView(Ui.flexible(this));
        logCard.addView(logHead, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        logCard.addView(Ui.spacer(this, 8));
        logView = Ui.text(this, "", 10.5f, Ui.INK_SOFT, Ui.mono());
        logView.setLineSpacing(Ui.dp(this, 2), 1f);
        logView.setTextIsSelectable(true);
        logCard.addView(logView);
        logCard.addView(Ui.spacer(this, 12));
        LinearLayout logButtons = Ui.row(this);
        logButtons.addView(smallButton("Run check", new Runnable() {
            @Override
            public void run() {
                GuardApp.controller().refresh(
                        new com.vikingzz.wifiguard.core.Bg.Callback<com.vikingzz.wifiguard.router.GuardController.Status>() {
                            @Override
                            public void ok(com.vikingzz.wifiguard.router.GuardController.Status value) {
                                Toast.makeText(DiagnosticsActivity.this,
                                        value.blocked ? "Blocked state confirmed on router"
                                                : "Allowed state confirmed on router",
                                        Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void fail(Exception e) {
                                Toast.makeText(DiagnosticsActivity.this,
                                        e.getMessage() == null ? "Check failed" : e.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            }
                        });
            }
        }));
        logButtons.addView(Ui.space(this, 10));
        logButtons.addView(smallButton("Copy", new Runnable() {
            @Override
            public void run() {
                copyLog();
            }
        }));
        logButtons.addView(Ui.space(this, 10));
        logButtons.addView(smallButton("Clear", new Runnable() {
            @Override
            public void run() {
                GuardApp.log().clear();
                refreshLog();
            }
        }));
        logCard.addView(logButtons);
        col.addView(logCard);

        // ---- danger zone
        col.addView(Ui.spacer(this, 12));
        col.addView(forgetCard());

        page.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private View factCard() {
        Prefs prefs = GuardApp.prefs();
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.cardFlat(this));
        int p = Ui.dpi(this, 15);
        card.setPadding(p, p, p, p);

        card.addView(fact("Router", prefs.host()));
        card.addView(fact("Account", prefs.user()));
        card.addView(fact("Controlled device", prefs.targetName()));
        card.addView(fact("MAC address", prefs.targetMac().toUpperCase()));
        card.addView(fact("Transport", "HTTP on your private network only"));
        card.addView(fact("Password storage", "AES-256-GCM, key in Android Keystore"));
        return card;
    }

    private View fact(String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dpi(this, 6), 0, Ui.dpi(this, 6));
        TextView l = Ui.text(this, label, 11.5f, Ui.FAINT, Ui.regular());
        row.addView(l, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0.42f));
        TextView v = Ui.text(this, value == null || value.isEmpty() ? "—" : value,
                11.5f, Ui.TEXT, Ui.medium());
        v.setGravity(Gravity.END);
        row.addView(v, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0.58f));
        return row;
    }

    private View unlockCard() {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.cardFlat(this));
        int p = Ui.dpi(this, 15);
        card.setPadding(p, p, p, p);

        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, "Require unlock", 13.5f, Ui.TEXT, Ui.medium()));
        texts.addView(Ui.spacer(this, 3));
        TextView hint = Ui.text(this,
                UnlockGate.available(this)
                        ? "Ask for fingerprint or PIN before changing anything."
                        : "Set a screen lock on this phone to enable this.",
                11f, Ui.FAINT, Ui.regular());
        hint.setLineSpacing(Ui.dp(this, 2), 1f);
        texts.addView(hint);
        card.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Switch sw = new Switch(this);
        sw.setChecked(GuardApp.prefs().requireUnlock());
        sw.setEnabled(UnlockGate.available(this));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                GuardApp.prefs().setRequireUnlock(isChecked);
            }
        });
        card.addView(sw);
        return card;
    }

    private View forgetCard() {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.solid(Ui.RED_WASH, Ui.dp(this, 20)));
        int p = Ui.dpi(this, 15);
        card.setPadding(p, p, p, p);
        card.addView(Ui.text(this, "Forget router & device", 13.5f, Ui.RED_DEEP, Ui.medium()));
        card.addView(Ui.spacer(this, 4));
        TextView hint = Ui.text(this,
                "Deletes the saved password and the chosen device. The router settings stay as they are.",
                11f, Ui.INK_SOFT, Ui.regular());
        hint.setLineSpacing(Ui.dp(this, 2), 1f);
        card.addView(hint);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmForget();
            }
        });
        return card;
    }

    private View smallButton(String label, final Runnable action) {
        TextView t = Ui.text(this, label, 11.5f, Ui.TEXT, Ui.medium());
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.pill(Ui.WASH, Ui.HAIR));
        t.setPadding(Ui.dpi(this, 16), Ui.dpi(this, 9), Ui.dpi(this, 16), Ui.dpi(this, 9));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return t;
    }

    private void copyLog() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("VI KINGZZ log", GuardApp.log().dump()));
                Toast.makeText(this, "Log copied", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception ignored) {
        }
    }

    private void confirmForget() {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Forget everything?")
                .setMessage("The saved router password and device choice will be deleted from this phone.")
                .setPositiveButton("Forget", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        GuardApp.prefs().forgetEverything();
                        GuardApp.controller().reset();
                        startActivity(new Intent(DiagnosticsActivity.this, SetupActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                        finish();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
