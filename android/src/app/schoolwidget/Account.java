package app.schoolwidget;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** The diary login, kept on the phone and encrypted with a key that never leaves its key store. */
final class Account {
    private static final String ALIAS = "diary";
    /** Only for tests, where there is no key store. */
    static SecretKey testKey;

    private final SharedPreferences prefs;

    Account(Context c) { prefs = c.getSharedPreferences("account", Context.MODE_PRIVATE); }

    boolean exists() { return prefs.contains("user"); }

    void save(String user, String password, String token) throws GeneralSecurityException, IOException {
        prefs.edit().putString("user", lock(user)).putString("password", lock(password))
                .putString("token", lock(token)).commit();
    }

    void saveToken(String token) throws GeneralSecurityException, IOException {
        prefs.edit().putString("token", lock(token)).commit();
    }

    String get(String name) throws GeneralSecurityException, IOException { return open(prefs.getString(name, "")); }

    void clear() { prefs.edit().clear().commit(); }

    private static SecretKey key() throws GeneralSecurityException, IOException {
        if (testKey != null) return testKey;
        KeyStore s = KeyStore.getInstance("AndroidKeyStore");
        s.load(null);
        SecretKey k = (SecretKey) s.getKey(ALIAS, null);
        if (k != null) return k;
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }

    private static String lock(String s) throws GeneralSecurityException, IOException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key());
        return Base64.encodeToString(c.getIV(), Base64.NO_WRAP) + ":"
                + Base64.encodeToString(c.doFinal(s.getBytes("UTF-8")), Base64.NO_WRAP);
    }

    private static String open(String s) throws GeneralSecurityException, IOException {
        String[] p = s.split(":");
        if (p.length != 2) throw new GeneralSecurityException("nothing saved");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(p[1], Base64.NO_WRAP)), "UTF-8");
    }
}
