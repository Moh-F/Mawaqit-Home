package com.moh.mawaqithome;

import java.util.regex.Pattern;

/** Removes personal data and secrets from text that leaves the device (error reports to the dashboard). */
final class Redact {
    private Redact() {}

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    private static final Pattern GH_TOKEN = Pattern.compile("(gh[pousr]_[A-Za-z0-9]{16,}|github_pat_[A-Za-z0-9_]{16,})");
    private static final Pattern SECRET = Pattern.compile(
            "(?i)(bearer|token|authorization|password|passwd|secret|apikey|api_key|key)([\"\\s:=]+)[^\\s\",}&]+");
    private static final Pattern IP = Pattern.compile("\\b\\d{1,3}(\\.\\d{1,3}){3}\\b");
    private static final Pattern URL_QUERY = Pattern.compile("(https?://[^\\s?\"]+)\\?[^\\s\"]*");

    static String text(String s) {
        if (s == null) return null;
        s = EMAIL.matcher(s).replaceAll("<email>");
        s = GH_TOKEN.matcher(s).replaceAll("<token>");
        s = SECRET.matcher(s).replaceAll("$1$2<redacted>");
        s = IP.matcher(s).replaceAll("<ip>");
        s = URL_QUERY.matcher(s).replaceAll("$1?<query>");
        return s;
    }
}
