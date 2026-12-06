package com.offlineapplocker.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class AppSettings {
    private static final String PREFS = "offline_locker_settings";
    private static final String KEY_ARMED = "armed";
    private static final String KEY_PACKAGES = "blocked_packages";
    private static final String KEY_START = "start_minutes";
    private static final String KEY_END = "end_minutes";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_UNLOCK_UNTIL = "unlock_until";
    private static final String KEY_SERVICE_CONNECTED_AT = "service_connected_at";
    private static final int PIN_ITERATIONS = 120_000;
    private static final int PIN_BITS = 256;

    private AppSettings() { }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isArmed(Context context) {
        return prefs(context).getBoolean(KEY_ARMED, false);
    }

    static void setArmed(Context context, boolean armed) {
        prefs(context).edit().putBoolean(KEY_ARMED, armed).apply();
    }

    static Set<String> getBlockedPackages(Context context) {
        Set<String> stored = prefs(context).getStringSet(KEY_PACKAGES, Collections.emptySet());
        return new HashSet<>(stored == null ? Collections.emptySet() : stored);
    }

    static void setBlockedPackages(Context context, Set<String> packages) {
        prefs(context).edit().putStringSet(KEY_PACKAGES, new HashSet<>(packages)).apply();
    }

    static int getStartMinutes(Context context) {
        return prefs(context).getInt(KEY_START, 21 * 60);
    }

    static int getEndMinutes(Context context) {
        return prefs(context).getInt(KEY_END, 7 * 60);
    }

    static void setSchedule(Context context, int start, int end) {
        prefs(context).edit()
                .putInt(KEY_START, start)
                .putInt(KEY_END, end)
                .apply();
    }

    static boolean isWithinSchedule(Context context) {
        int start = getStartMinutes(context);
        int end = getEndMinutes(context);
        Calendar now = Calendar.getInstance();
        int current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        if (start == end) {
            return true;
        }
        if (start < end) {
            return current >= start && current < end;
        }
        return current >= start || current < end;
    }

    static boolean isPackageLocked(Context context, String packageName) {
        if (!isArmed(context) || packageName == null || packageName.equals(context.getPackageName())) {
            return false;
        }
        if (System.currentTimeMillis() < prefs(context).getLong(KEY_UNLOCK_UNTIL, 0L)) {
            return false;
        }
        return getBlockedPackages(context).contains(packageName) && isWithinSchedule(context);
    }

    static void recordServiceConnected(Context context) {
        prefs(context).edit().putLong(KEY_SERVICE_CONNECTED_AT, System.currentTimeMillis()).apply();
    }

    static long getServiceConnectedAt(Context context) {
        return prefs(context).getLong(KEY_SERVICE_CONNECTED_AT, 0L);
    }

    static void grantTemporaryUnlock(Context context, int minutes) {
        long until = System.currentTimeMillis() + minutes * 60_000L;
        prefs(context).edit().putLong(KEY_UNLOCK_UNTIL, until).apply();
    }

    static void setPin(Context context, String pin) throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] hash = derivePinHash(pin, salt);

        prefs(context).edit()
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply();
    }

    static boolean verifyPin(Context context, String pin) {
        String saltText = prefs(context).getString(KEY_SALT, null);
        String hashText = prefs(context).getString(KEY_HASH, null);
        if (saltText == null || hashText == null || pin == null) {
            return false;
        }

        try {
            byte[] salt = Base64.decode(saltText, Base64.NO_WRAP);
            byte[] expected = Base64.decode(hashText, Base64.NO_WRAP);
            byte[] actual = derivePinHash(pin, salt);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception exception) {
            return false;
        }
    }

    private static byte[] derivePinHash(String pin, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, PIN_ITERATIONS, PIN_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
