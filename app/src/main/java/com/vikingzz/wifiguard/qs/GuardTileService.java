package com.vikingzz.wifiguard.qs;

import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.vikingzz.wifiguard.R;
import com.vikingzz.wifiguard.core.Bg;
import com.vikingzz.wifiguard.core.GuardApp;
import com.vikingzz.wifiguard.router.GuardController;
import com.vikingzz.wifiguard.ui.SetupActivity;

/**
 * Quick Settings tile: one tap from anywhere, same behaviour as the orb.
 * State shown reflects the last known router state until a fresh read lands.
 */
public final class GuardTileService extends TileService {

    private volatile boolean busy;

    @Override
    public void onStartListening() {
        super.onStartListening();
        int last = GuardApp.prefs().lastBlocked();
        render(last == 1, last == -1);
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!GuardApp.prefs().hasCredentials() || !GuardApp.prefs().hasTarget()) {
            Intent i = new Intent(this, SetupActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    android.app.PendingIntent pi = android.app.PendingIntent.getActivity(
                            this, 0, i,
                            android.app.PendingIntent.FLAG_IMMUTABLE
                                    | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
                    startActivityAndCollapse(pi);
                } else {
                    startActivityAndCollapse(i);
                }
            } catch (Exception e) {
                startActivity(i);
            }
            return;
        }
        if (busy) {
            return;
        }
        busy = true;
        render(false, true);

        GuardApp.controller().toggle(new Bg.Callback<GuardController.Status>() {
            @Override
            public void ok(final GuardController.Status value) {
                busy = false;
                render(value.blocked, false);
            }

            @Override
            public void fail(Exception e) {
                busy = false;
                int last = GuardApp.prefs().lastBlocked();
                render(last == 1, last == -1);
            }
        });
    }

    private void render(boolean blocked, boolean unknown) {
        try {
            Tile tile = getQsTile();
            if (tile == null) {
                return;
            }
            tile.setState(blocked ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            // setLabel/setSubtitle only exist from API 29; the icon carries the
            // state on older releases.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (unknown) {
                    tile.setLabel("Wi-Fi Guard");
                    tile.setSubtitle("Tap to check");
                } else if (blocked) {
                    tile.setLabel(GuardApp.prefs().targetName() + " blocked");
                    tile.setSubtitle("Tap to allow");
                } else {
                    tile.setLabel(GuardApp.prefs().targetName() + " allowed");
                    tile.setSubtitle("Tap to block");
                }
            }
            Icon icon = Icon.createWithResource(this,
                    blocked ? R.drawable.ic_shield : R.drawable.ic_wifi);
            tile.setIcon(icon);
            tile.updateTile();
        } catch (Exception ignored) {
            // the tile host can vanish at any time; never crash the service
        }
    }
}
