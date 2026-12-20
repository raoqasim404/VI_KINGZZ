package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.vikingzz.wifiguard.R;
import com.vikingzz.wifiguard.core.Bg;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.core.LanGuard;
import com.vikingzz.wifiguard.router.RouterDevice;
import com.vikingzz.wifiguard.router.RouterException;
import com.vikingzz.wifiguard.ui.views.AuroraView;

import java.util.List;

/**
 * Router sign-in, asked once. Everything is verified against the real router
 * before it is stored.
 */
public final class SetupActivity extends Activity {

    private EditText hostField;
    private EditText userField;
    private EditText passField;
    private TextView status;
    private TextView connectLabel;
    private View connectButton;
    private boolean working;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // credentials on screen must not end up in screenshots or recents
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(Ui.BG_TOP);
        getWindow().setNavigationBarColor(Ui.BG_TOP);
        setContentView(buildUi());
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new AuroraView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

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
        back.setPadding(0, Ui.dpi(this, 8), 0, Ui.dpi(this, 8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        col.addView(back);

        col.addView(Ui.spacer(this, 10));
        col.addView(Ui.headline(this, "Your router,\none tap away", 30f));
        col.addView(Ui.spacer(this, 10));
        TextView sub = Ui.text(this,
                "Sign in once. The app keeps the session and does the clicking for you.",
                13f, Ui.DIM, Ui.regular());
        sub.setLineSpacing(Ui.dp(this, 3), 1f);
        col.addView(sub);

        col.addView(Ui.spacer(this, 24));
        hostField = field("Router address", GuardApp.prefs().host(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        col.addView(hostField);

        col.addView(Ui.spacer(this, 12));
        userField = field("Router username", GuardApp.prefs().user(),
                InputType.TYPE_CLASS_TEXT);
        col.addView(userField);

        col.addView(Ui.spacer(this, 12));
        passField = field("Router password", GuardApp.prefs().password(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        col.addView(passField);

        col.addView(Ui.spacer(this, 20));
        connectButton = buildButton();
        col.addView(connectButton);

        col.addView(Ui.spacer(this, 14));
        status = Ui.text(this, "", 12f, Ui.DIM, Ui.regular());
        status.setGravity(Gravity.CENTER_HORIZONTAL);
        status.setLineSpacing(Ui.dp(this, 2), 1f);
        col.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        col.addView(Ui.spacer(this, 26));
        col.addView(infoCard());

        scroll.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private EditText field(String hint, String value, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.FAINT);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setBackground(Ui.inputBackground(this));
        int pad = Ui.dpi(this, 16);
        e.setPadding(pad, Ui.dpi(this, 14), pad, Ui.dpi(this, 14));
        e.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        try {
            e.setHighlightColor(Ui.alpha(Ui.VIOLET, 0.35f));
        } catch (Exception ignored) {
        }
        return e;
    }

    private View buildButton() {
        FrameLayout b = new FrameLayout(this);
        b.setBackground(Ui.primaryButton(this, Ui.VIOLET, 0xFF4C2BD0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(this, 54));
        b.setLayoutParams(lp);
        connectLabel = Ui.text(this, "Connect & find devices", 14f, Color.WHITE, Ui.medium());
        connectLabel.setGravity(Gravity.CENTER);
        b.addView(connectLabel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                connect();
            }
        });
        return b;
    }

    private View infoCard() {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.cardFlat(this));
        int p = Ui.dpi(this, 15);
        card.setPadding(p, p, p, p);

        LinearLayout head = Ui.row(this);
        head.addView(Ui.icon(this, R.drawable.ic_lock, Ui.MINT, 15));
        TextView t = Ui.text(this, "How this is stored", 11f, Ui.MINT, Ui.black());
        t.setAllCaps(true);
        t.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dpi(this, 8);
        head.addView(t, tlp);
        card.addView(head);

        card.addView(Ui.spacer(this, 9));
        TextView body = Ui.text(this,
                "The password is encrypted with an AES-256 key that lives in this phone's "
                        + "hardware keystore. It is only ever sent to your router's private "
                        + "address, over your own Wi-Fi - never to any server. Screenshots are "
                        + "blocked on this screen.",
                11.5f, Ui.DIM, Ui.regular());
        body.setLineSpacing(Ui.dp(this, 2.5f), 1f);
        card.addView(body);
        return card;
    }

    // ---------------------------------------------------------------- action

    private void connect() {
        if (working) {
            return;
        }
        final String host = LanGuard.normalizeHost(hostField.getText().toString());
        final String user = userField.getText().toString().trim();
        final String pass = passField.getText().toString();
        if (host.isEmpty() || user.isEmpty() || pass.isEmpty()) {
            say("Fill in all three fields.", Ui.AMBER);
            return;
        }
        if (!LanGuard.isPrivateV4(host) && !host.endsWith(".local")) {
            say("That is not a local address. Use something like 192.168.18.1", Ui.AMBER);
            return;
        }

        setWorking(true, "Signing in…", Ui.DIM);

        // Probe first, save only when the router actually accepted the login.
        GuardApp.controller().validate(host, user, pass, new Bg.Callback<List<RouterDevice>>() {
            @Override
            public void ok(List<RouterDevice> value) {
                GuardApp.prefs().setRouter(host, user, pass);
                GuardApp.controller().reset();
                setWorking(false, value.size() + " devices found. Choose the one to control.", Ui.MINT);
                startActivity(new Intent(SetupActivity.this, DevicePickerActivity.class));
                finish();
            }

            @Override
            public void fail(Exception e) {
                String title = e instanceof RouterException
                        ? ((RouterException) e).title() : "Could not connect";
                String msg = e.getMessage() == null ? "" : e.getMessage();
                setWorking(false, title + " · " + msg, Ui.DANGER);
            }
        });
    }

    private void setWorking(boolean working, String message, int color) {
        this.working = working;
        connectLabel.setText(working ? "Connecting…" : "Connect & find devices");
        connectButton.setAlpha(working ? 0.55f : 1f);
        say(message, color);
    }

    private void say(String message, int color) {
        status.setText(message);
        status.setTextColor(color);
    }
}
