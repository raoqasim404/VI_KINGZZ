package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.vikingzz.wifiguard.R;
import com.vikingzz.wifiguard.core.Bg;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.router.GuardController;
import com.vikingzz.wifiguard.router.RouterDevice;

import java.util.List;
import java.util.Locale;

/**
 * Lists what the router sees, suggests the OPPO, and stores the choice.
 */
public final class DevicePickerActivity extends Activity {

    private LinearLayout list;
    private TextView header;
    private View manualRow;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG_TOP);
        getWindow().setNavigationBarColor(Ui.BG_TOP);
        setContentView(buildUi());
        load();
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new com.vikingzz.wifiguard.ui.views.AuroraView(this),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout col = Ui.column(this);
        int p = Ui.dpi(this, 22);
        col.setPadding(p, Ui.dpi(this, 28), p, Ui.dpi(this, 28));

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
        col.addView(Ui.headline(this, "Which device?", 28f));
        col.addView(Ui.spacer(this, 8));
        header = Ui.text(this, "Talking to your router…", 12.5f, Ui.DIM, Ui.regular());
        header.setLineSpacing(Ui.dp(this, 3), 1f);
        col.addView(header);

        col.addView(Ui.spacer(this, 18));
        list = Ui.column(this);
        col.addView(list);

        col.addView(Ui.spacer(this, 16));
        manualRow = manualButton();
        col.addView(manualRow);

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        GuardApp.controller().devices(new Bg.Callback<List<RouterDevice>>() {
            @Override
            public void ok(List<RouterDevice> value) {
                loading = false;
                render(value);
            }

            @Override
            public void fail(Exception e) {
                loading = false;
                header.setText(e.getMessage() == null ? "Could not read the device list"
                        : e.getMessage());
                header.setTextColor(Ui.DANGER);
            }
        });
    }

    private void render(List<RouterDevice> devices) {
        list.removeAllViews();
        if (devices.isEmpty()) {
            header.setText("The router did not list any devices. Reconnect the phone to Wi-Fi and try again.");
            header.setTextColor(Ui.AMBER);
            return;
        }
        header.setText(devices.size() + " devices on your network. Tap to choose.");
        header.setTextColor(Ui.DIM);

        String current = GuardController.normalizeMac(GuardApp.prefs().targetMac());
        boolean suggestedOnce = false;

        for (final RouterDevice d : devices) {
            boolean selected = GuardController.normalizeMac(d.mac).equals(current);
            boolean suggested = !suggestedOnce && looksLikeTarget(d);
            if (suggested) {
                suggestedOnce = true;
            }
            View row = deviceRow(d, selected, suggested);
            list.addView(row);
            list.addView(Ui.spacer(this, 10));
        }
    }

    private boolean looksLikeTarget(RouterDevice d) {
        String name = d.name.toLowerCase(Locale.US);
        if (name.contains("oppo") || name.contains("cph")) {
            return true;
        }
        return name.contains("f7");
    }

    private View deviceRow(final RouterDevice d, boolean selected, boolean suggested) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.card(this));
        int p = Ui.dpi(this, 14);
        card.setPadding(p, p, p, p);

        LinearLayout row = Ui.row(this);
        TextView avatar = Ui.text(this, d.initial(), 15f, Color.WHITE, Ui.black());
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.oval(selected ? Ui.alpha(Ui.VIOLET, 0.65f) : 0x22FFFFFF));
        row.addView(avatar, new LinearLayout.LayoutParams(
                Ui.dpi(this, 40), Ui.dpi(this, 40)));

        LinearLayout texts = Ui.column(this);
        TextView name = Ui.text(this, d.name.isEmpty() ? d.mac : d.name, 14.5f, Ui.TEXT, Ui.medium());
        String meta = (d.ip.isEmpty() ? "no ip" : d.ip) + "  ·  " + d.mac.toUpperCase(Locale.US);
        TextView metaTv = Ui.text(this, meta, 11f, Ui.FAINT, Ui.regular());
        texts.addView(name);
        texts.addView(Ui.spacer(this, 3));
        texts.addView(metaTv);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dpi(this, 12);
        row.addView(texts, tlp);

        if (selected || suggested) {
            TextView badge = Ui.text(this, selected ? "SELECTED" : "OPPO F7?",
                    9f, selected ? Color.WHITE : Ui.MINT, Ui.black());
            badge.setLetterSpacing(0.1f);
            badge.setBackground(Ui.pill(selected ? Ui.alpha(Ui.VIOLET, 0.75f) : 0x1A2BE8C4,
                    selected ? 0x00FFFFFF : Ui.alpha(Ui.MINT, 0.4f)));
            badge.setPadding(Ui.dpi(this, 8), Ui.dpi(this, 4),
                    Ui.dpi(this, 8), Ui.dpi(this, 4));
            row.addView(badge);
        } else {
            row.addView(Ui.icon(this, R.drawable.ic_chevron, Ui.FAINT, 15));
        }

        card.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GuardApp.prefs().setTarget(d.mac, d.name.isEmpty() ? d.mac : d.name, d.ip);
                GuardApp.controller().reset();
                finish();
            }
        });
        return card;
    }

    private View manualButton() {
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.cardFlat(this));
        int p = Ui.dpi(this, 14);
        row.setPadding(p, p, p, p);
        row.addView(Ui.icon(this, R.drawable.ic_device, Ui.DIM, 16));
        TextView t = Ui.text(this, "Enter a MAC address instead", 12.5f, Ui.DIM, Ui.medium());
        t.setPadding(Ui.dpi(this, 10), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askForMac();
            }
        });
        return row;
    }

    private void askForMac() {
        final EditText input = new EditText(this);
        input.setHint("AA:BB:CC:DD:EE:FF");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.FAINT);
        input.setText(GuardApp.prefs().targetMac());
        int p = Ui.dpi(this, 18);
        input.setPadding(p, p, p, p);

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("MAC address")
                .setView(input)
                .setPositiveButton("Use it", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String mac = GuardController.normalizeMac(input.getText().toString());
                        if (mac.matches("([0-9a-f]{2}:){5}[0-9a-f]{2}")) {
                            GuardApp.prefs().setTarget(mac, "Device " + mac.substring(12).toUpperCase(Locale.US), "");
                            GuardApp.controller().reset();
                            finish();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
