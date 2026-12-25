package com.moh.mawaqithome;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * What must never leave the device in a readable backup (file, mail, clipboard) or in a saved profile: access keys, and
 * web addresses that work like a key because whoever knows them can use them.
 */
final class BackupRules {
    private static final Set<String> SECRET = new HashSet<>(Arrays.asList(
            "sync_token", "bg_pexels", "bg_pixabay", "alexa_url", "alexa_sleep_url", "ha_url",
            "br_code", "br_share_code",
            "stats_id"));                              // who this device is for the dashboard (DeviceId): never on another one

    private BackupRules() { }

    static boolean secret(String key) {
        return SECRET.contains(key);
    }

    /** Removes the secrets from [o], also from the profiles saved inside it by older versions. */
    static JSONObject strip(JSONObject o) {
        for (String k : SECRET) o.remove(k);
        if (o.has("profiles")) {
            String clean = stripProfiles(o.optString("profiles", "{}"));
            try {
                o.put("profiles", clean);
            } catch (Exception e) {
                o.remove("profiles");
            }
        }
        return o;
    }

    /** The saved profiles (name -> settings) without secrets; unreadable text is dropped rather than passed on. */
    static String stripProfiles(String json) {
        try {
            JSONObject all = new JSONObject(json);
            List<String> names = new ArrayList<>();
            for (Iterator<String> it = all.keys(); it.hasNext(); ) names.add(it.next());
            for (String n : names) {
                JSONObject one = all.optJSONObject(n);
                if (one != null) for (String k : SECRET) one.remove(k);
            }
            return all.toString();
        } catch (Exception e) {
            return "{}";
        }
    }
}
