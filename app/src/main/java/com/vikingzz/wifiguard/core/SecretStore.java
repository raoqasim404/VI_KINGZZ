package com.vikingzz.wifiguard.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Small AES-256-GCM vault.
 *
 * The key lives in the Android Keystore (hardware-backed where the device
 * supports it) and is generated on first use; it can never be read out of the
 * keystore, only used for encrypt/decrypt inside it. Ciphertexts are stored as
 * base64(iv || ciphertext || tag) in a private SharedPreferences file, which is
 * excluded from backup (see AndroidManifest + data_extraction_rules.xml).
 */
public final class SecretStore {

    private static final String PREFS_NAME = "vk_secrets_v1";
    private static final String KEY_ALIAS = "vikingzz.guard.secret.v1";
    private static final String TRANSFORM = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;
    private static final int IV_BYTES = 12;

    private final SharedPreferences sp;

    public SecretStore(Context context) {
        this.sp = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Encrypts {@code plain} under {@code slot}; a null/empty value removes the slot. */
    public void put(String slot, String plain) {
        if (plain == null || plain.isEmpty()) {
            remove(slot);
            return;
        }
        try {
            SecretKey key = key(true);
            if (key == null) {
                return;
            }
            byte[] iv = new byte[IV_BYTES];
            SecureRandomHolder.fill(iv);
            Cipher c = Cipher.getInstance(TRANSFORM);
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = c.doFinal(plain.getBytes("UTF-8"));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            sp.edit().putString(slot, Base64.encodeToString(out, Base64.NO_WRAP)).apply();
        } catch (Exception e) {
            GuardLog.staticLog("secret-store: encryption unavailable (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** Returns the decrypted value, or null when absent or no longer decryptable. */
    public String get(String slot) {
        String enc = sp.getString(slot, null);
        if (enc == null) {
            return null;
        }
        try {
            byte[] all = Base64.decode(enc, Base64.NO_WRAP);
            if (all.length < IV_BYTES + 8) {
                remove(slot);
                return null;
            }
            SecretKey key = key(false);
            if (key == null) {
                return null;
            }
            Cipher c = Cipher.getInstance(TRANSFORM);
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
            byte[] pt = c.doFinal(all, IV_BYTES, all.length - IV_BYTES);
            return new String(pt, "UTF-8");
        } catch (Exception e) {
            // key invalidated (lock screen changed / factory reset) -> drop the blob
            remove(slot);
            GuardLog.staticLog("secret-store: value discarded (key invalidated)");
            return null;
        }
    }

    public boolean has(String slot) {
        return sp.contains(slot);
    }

    public void remove(String slot) {
        sp.edit().remove(slot).apply();
    }

    public void wipe() {
        sp.edit().clear().apply();
    }

    // ------------------------------------------------------------------

    private SecretKey key(boolean create) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        if (!create) {
            return null;
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build();
        kg.init(spec);
        return kg.generateKey();
    }

    private static final class SecureRandomHolder {
        private static final java.security.SecureRandom R = new java.security.SecureRandom();

        static void fill(byte[] b) {
            R.nextBytes(b);
        }
    }
}
