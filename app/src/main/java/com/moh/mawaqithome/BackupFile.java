// Copyright (c) 2026 Moh-F. All rights reserved. Proprietary source-available license, see LICENSE.
package com.moh.mawaqithome;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The settings backup of all of Moh's apps: one small JSON text with an encrypted part.
 * AES-256-GCM, key from the backup code (16 characters = 80 random bits) with PBKDF2-HMAC-SHA256.
 * The header (app, version, time) is readable, so a list can be shown without the code, but it cannot be changed.
 *
 * Shared file, written in Java so that Mawaqit Home can use the same copy: change it in App-Template, then run
 * scripts/sync-backup.py. Format and rules: docs/BACKUP-SYSTEM.md. No Android classes here (unit-tested on the JVM).
 */
public final class BackupFile {
    private BackupFile() {}

    /** The text is no backup, is damaged, or was written by a newer app. */
    public static final class BadFile extends Exception {
        BadFile(String m) { super(m); }
    }

    /** The code does not open this backup (or somebody changed the file). */
    public static final class BadCode extends Exception {
        BadCode() { super("wrong backup code"); }
    }

    public static final class Header {
        public final String app, version;
        public final long at;

        Header(String app, String version, long at) {
            this.app = app;
            this.version = version;
            this.at = at;
        }
    }

    public static final int MAX_BYTES = 4_000_000;
    private static final int FORMAT = 1;
    private static final int ITER = 60_000;
    private static final int MAX_ITER = 1_000_000;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    // ------------------------------------------------------------------ code

    /** Same letters as the FA IPTV sync code: no 0/O and no 1/I. */
    private static final String ALPHA = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int CODE_LEN = 16;

    public static String newCode() {
        byte[] r = random(CODE_LEN);
        StringBuilder b = new StringBuilder();
        for (byte x : r) b.append(ALPHA.charAt(x & 31));
        return pretty(b.toString());
    }

    /** What was typed as XXXX-XXXX-XXXX-XXXX, or null while it is not a complete code. */
    public static String parseCode(String typed) {
        StringBuilder b = new StringBuilder();
        for (char c : (typed == null ? "" : typed).toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            if (c == '-' || Character.isWhitespace(c)) continue;
            if (ALPHA.indexOf(c) < 0) return null;
            b.append(c);
        }
        return b.length() == CODE_LEN ? pretty(b.toString()) : null;
    }

    private static String pretty(String s) {
        return s.substring(0, 4) + "-" + s.substring(4, 8) + "-" + s.substring(8, 12) + "-" + s.substring(12);
    }

    // ------------------------------------------------------------------ file

    public static String seal(String app, String version, long at, JSONObject data, String code) throws Exception {
        String c = parseCode(code);
        if (c == null) throw new IllegalArgumentException("no valid backup code");
        byte[] salt = random(16), iv = random(12);
        Cipher g = Cipher.getInstance("AES/GCM/NoPadding");
        g.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(c, salt, ITER), "AES"), new GCMParameterSpec(128, iv));
        g.updateAAD(aad(app, version, at, ITER));
        byte[] sealed = g.doFinal(data.toString().getBytes(UTF8));
        return new JSONObject().put("mohBackup", FORMAT).put("app", app).put("version", version).put("at", at)
                .put("iter", ITER).put("salt", encode(salt)).put("iv", encode(iv)).put("data", encode(sealed)).toString();
    }

    public static boolean looksLikeBackup(String text) {
        try {
            peek(text);
            return true;
        } catch (BadFile e) {
            return false;
        }
    }

    public static Header peek(String text) throws BadFile {
        JSONObject o = parse(text);
        return new Header(o.optString("app"), o.optString("version"), o.optLong("at"));
    }

    public static JSONObject open(String text, String code) throws BadFile, BadCode {
        JSONObject o = parse(text);
        String c = parseCode(code);
        if (c == null) throw new BadCode();
        int iter = o.optInt("iter");
        if (iter < 1 || iter > MAX_ITER) throw new BadFile("unexpected key settings");
        byte[] salt = decode(o.optString("salt")), iv = decode(o.optString("iv")), data = decode(o.optString("data"));
        if (salt.length < 8 || iv.length != 12 || data.length < 16) throw new BadFile("incomplete");
        byte[] plain;
        try {
            Cipher g = Cipher.getInstance("AES/GCM/NoPadding");
            g.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(c, salt, iter), "AES"), new GCMParameterSpec(128, iv));
            g.updateAAD(aad(o.optString("app"), o.optString("version"), o.optLong("at"), iter));
            plain = g.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new BadCode();
        }
        try {
            return new JSONObject(new String(plain, UTF8));
        } catch (org.json.JSONException e) {
            throw new BadFile("unreadable content");
        }
    }

    private static JSONObject parse(String text) throws BadFile {
        if (text == null || text.length() > MAX_BYTES) throw new BadFile("too large");
        JSONObject o;
        try {
            o = new JSONObject(text.trim());
        } catch (org.json.JSONException e) {
            throw new BadFile("not a backup");
        }
        int v = o.optInt("mohBackup");
        if (v < 1) throw new BadFile("not a backup");
        if (v > FORMAT) throw new BadFile("written by a newer version");
        return o;
    }

    private static byte[] aad(String app, String version, long at, int iter) {
        return ("mohBackup" + FORMAT + "\n" + app + "\n" + version + "\n" + at + "\n" + iter).getBytes(UTF8);
    }

    // ------------------------------------------------------------------ helpers (Android 5 to 7 lack PBKDF2-SHA256 and java.util.Base64)

    private static byte[] random(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return b;
    }

    /** PBKDF2-HMAC-SHA256, first block = 32 bytes. */
    static byte[] key(String code, byte[] salt, int iterations) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(code.getBytes(UTF8), "HmacSHA256"));
        mac.update(salt);
        mac.update(new byte[]{0, 0, 0, 1});
        byte[] u = mac.doFinal(), t = u.clone();
        for (int i = 1; i < iterations; i++) {
            u = mac.doFinal(u);
            for (int j = 0; j < t.length; j++) t[j] ^= u[j];
        }
        return t;
    }

    private static final String B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    static String encode(byte[] d) {
        StringBuilder b = new StringBuilder((d.length + 2) / 3 * 4);
        for (int i = 0; i < d.length; i += 3) {
            int n = (d[i] & 255) << 16 | (i + 1 < d.length ? (d[i + 1] & 255) << 8 : 0) | (i + 2 < d.length ? d[i + 2] & 255 : 0);
            b.append(B64.charAt(n >> 18)).append(B64.charAt(n >> 12 & 63))
                    .append(i + 1 < d.length ? B64.charAt(n >> 6 & 63) : '=')
                    .append(i + 2 < d.length ? B64.charAt(n & 63) : '=');
        }
        return b.toString();
    }

    static byte[] decode(String s) throws BadFile {
        ByteArrayOutputStream out = new ByteArrayOutputStream(s.length() * 3 / 4);
        int acc = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=') break;
            int v = B64.indexOf(c);
            if (v < 0) throw new BadFile("damaged");
            acc = (acc << 6 | v) & 0xFFFFFF;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                out.write(acc >> bits & 255);
            }
        }
        return out.toByteArray();
    }
}
