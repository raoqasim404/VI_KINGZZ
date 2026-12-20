package com.vikingzz.wifiguard.ui;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

import java.util.concurrent.Executor;

/**
 * Optional "confirm it's you" gate in front of the router controls.
 * API 30+: biometric prompt with device-credential fallback.
 * API 24-29: the system's own confirm-credential screen.
 * No secure lock set on the phone -> the option is hidden by the settings UI.
 */
public final class UnlockGate {

    public static final int REQ = 4711;

    private static Runnable pending;

    private UnlockGate() {
    }

    public static boolean available(Context c) {
        try {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        } catch (Exception e) {
            return false;
        }
    }

    public static void prompt(Activity activity, Runnable onSuccess) {
        pending = onSuccess;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Api30.prompt(activity, onSuccess);
                return;
            }
            KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null) {
                onSuccess.run();
                return;
            }
            Intent intent = km.createConfirmDeviceCredentialIntent(
                    "Unlock Wi-Fi Guard", "Confirm it's you to control the router");
            if (intent == null) {
                onSuccess.run();
                return;
            }
            activity.startActivityForResult(intent, REQ);
        } catch (Exception e) {
            // any platform hiccup must not lock the user out of their own app
            pending = null;
            onSuccess.run();
        }
    }

    /** Call from Activity#onActivityResult. */
    public static void handleResult(int requestCode, int resultCode) {
        if (requestCode != REQ) {
            return;
        }
        Runnable r = pending;
        pending = null;
        if (r != null && resultCode == Activity.RESULT_OK) {
            r.run();
        }
    }

    private static final class Api30 {
        static void prompt(final Activity activity, final Runnable onSuccess) {
            final Executor main = new Executor() {
                @Override
                public void execute(Runnable command) {
                    activity.runOnUiThread(command);
                }
            };
            BiometricPrompt prompt = new BiometricPrompt.Builder(activity)
                    .setTitle("Unlock Wi-Fi Guard")
                    .setSubtitle("Router controls are locked")
                    .setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_WEAK
                                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                    .build();
            prompt.authenticate(new CancellationSignal(), main,
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                            onSuccess.run();
                        }
                    });
        }
    }
}
