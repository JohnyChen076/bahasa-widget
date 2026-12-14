package com.johny.bahasa;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 句子資料與複習進度，App 與桌面小工具共用。 */
public final class Trainer {
    private static final int[] IV = {0, 1, 2, 4, 7, 15, 30};
    private static String raw;
    private static JSONArray list;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("bahasa", Context.MODE_PRIVATE); }

    static synchronized String raw(Context c) {
        if (raw == null) {
            try (InputStream in = c.getAssets().open("sentences.json")) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                raw = b.toString("UTF-8");
            } catch (Exception e) { raw = "[]"; }
        }
        return raw;
    }

    static synchronized JSONArray sentences(Context c) {
        if (list == null) {
            try { list = new JSONArray(raw(c)); } catch (Exception e) { list = new JSONArray(); }
        }
        return list;
    }

    static String today() { return LocalDate.now().toString(); }

    static JSONObject load(Context c) {
        JSONObject o;
        try { o = new JSONObject(prefs(c).getString("state", "{}")); } catch (Exception e) { o = new JSONObject(); }
        try {
            if (o.optJSONObject("c") == null) o.put("c", new JSONObject());
            if (o.optJSONObject("log") == null) o.put("log", new JSONObject());
            if (!o.has("goal")) o.put("goal", 15);
        } catch (Exception ignored) { }
        return o;
    }

    static void save(Context c, String json) { prefs(c).edit().putString("state", json).apply(); }

    static int pick(Context c, int exclude) {
        JSONObject cards = load(c).optJSONObject("c");
        int n = sentences(c).length();
        String t = today();
        List<Integer> due = new ArrayList<>(), fresh = new ArrayList<>(), rest = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (i == exclude) continue;
            rest.add(i);
            JSONObject k = cards.optJSONObject(String.valueOf(i));
            if (k == null) fresh.add(i);
            else if (k.optString("due", "").compareTo(t) <= 0) due.add(i);
        }
        List<Integer> from = !due.isEmpty() ? due : !fresh.isEmpty() ? fresh : rest;
        if (from.isEmpty()) return 0;
        return from.get(new Random().nextInt(from.size()));
    }

    /** g: 0 不會, 1 有點印象, 2 記住了 */
    static void grade(Context c, int idx, int g) {
        try {
            JSONObject st = load(c);
            JSONObject cards = st.getJSONObject("c");
            String key = String.valueOf(idx);
            JSONObject k = cards.optJSONObject(key);
            if (k == null) k = new JSONObject();
            int lv = k.optInt("lv", 0);
            lv = g == 0 ? 0 : g == 1 ? Math.max(1, lv) : lv + 1;
            k.put("lv", lv);
            k.put("due", LocalDate.now().plusDays(IV[Math.min(lv, 6)]).toString());
            cards.put(key, k);
            JSONObject log = st.getJSONObject("log");
            String t = today();
            log.put(t, log.optInt(t, 0) + 1);
            save(c, st.toString());
        } catch (Exception ignored) { }
    }

    static int todayCount(Context c) { return load(c).optJSONObject("log").optInt(today(), 0); }

    static int goal(Context c) { return Math.max(1, load(c).optInt("goal", 15)); }

    static int streak(Context c) {
        JSONObject log = load(c).optJSONObject("log");
        LocalDate d = LocalDate.now();
        if (log.optInt(d.toString(), 0) == 0) d = d.minusDays(1);
        int n = 0;
        while (log.optInt(d.toString(), 0) > 0) { n++; d = d.minusDays(1); }
        return n;
    }
}
