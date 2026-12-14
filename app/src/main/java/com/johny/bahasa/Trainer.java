package com.johny.bahasa;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** 句子資料與複習進度，App 與桌面小工具共用。進度以印尼文句子為 key。 */
public final class Trainer {
    static final String URL_SENTENCES =
            "https://raw.githubusercontent.com/JohnyChen076/bahasa-widget/main/sentences/sentences.json";
    private static final int[] IV = {0, 1, 2, 4, 7, 15, 30};
    private static String raw;
    private static JSONArray list;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("bahasa", Context.MODE_PRIVATE); }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        return b.toString("UTF-8");
    }

    static String builtinRaw(Context c) {
        try (InputStream in = c.getAssets().open("sentences.json")) { return read(in); }
        catch (Exception e) { return "[]"; }
    }

    static synchronized String raw(Context c) {
        if (raw == null) {
            String r = prefs(c).getString("remote", null);
            raw = r != null ? r : builtinRaw(c);
        }
        return raw;
    }

    static synchronized JSONArray sentences(Context c) {
        if (list == null) {
            try { list = new JSONArray(raw(c)); } catch (Exception e) { list = new JSONArray(); }
        }
        return list;
    }

    static synchronized void resetCache() { raw = null; list = null; }

    static String key(Context c, int i) {
        JSONArray r = sentences(c).optJSONArray(i);
        return r == null ? String.valueOf(i) : r.optString(2, String.valueOf(i));
    }

    /** 下載線上句庫；成功回傳句數，失敗丟出例外。 */
    static int update(Context c) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(URL_SENTENCES + "?t=" + System.currentTimeMillis()).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        con.setUseCaches(false);
        int code = con.getResponseCode();
        if (code != 200) throw new Exception("伺服器回應 " + code);
        String body;
        try (InputStream in = con.getInputStream()) { body = read(in); } finally { con.disconnect(); }
        JSONArray arr = new JSONArray(body);
        if (arr.length() < 10) throw new Exception("句庫內容不完整");
        for (int i = 0; i < arr.length(); i++) {
            JSONArray r = arr.getJSONArray(i);
            if (r.length() < 3 || r.getString(1).isEmpty() || r.getString(2).isEmpty())
                throw new Exception("第 " + (i + 1) + " 句格式錯誤");
        }
        String at = new SimpleDateFormat("M/d HH:mm", Locale.TAIWAN).format(new Date());
        prefs(c).edit().putString("remote", body).putString("remote_at", at)
                .putLong("checked", System.currentTimeMillis()).apply();
        resetCache();
        return arr.length();
    }

    static String info(Context c) {
        try {
            SharedPreferences p = prefs(c);
            JSONObject o = new JSONObject();
            o.put("source", p.getString("remote", null) != null ? "線上" : "內建");
            o.put("at", p.getString("remote_at", ""));
            o.put("count", sentences(c).length());
            return o.toString();
        } catch (Exception e) { return "{}"; }
    }

    static String today() { return LocalDate.now().toString(); }

    static JSONObject load(Context c) {
        JSONObject o;
        try { o = new JSONObject(prefs(c).getString("state", "{}")); } catch (Exception e) { o = new JSONObject(); }
        try {
            if (o.optJSONObject("c") == null) o.put("c", new JSONObject());
            if (o.optJSONObject("log") == null) o.put("log", new JSONObject());
            if (!o.has("goal")) o.put("goal", 15);
            // 舊版以序號記錄進度，轉成以印尼文句子記錄
            JSONObject cards = o.getJSONObject("c");
            JSONArray builtin = new JSONArray(builtinRaw(c));
            List<String> old = new ArrayList<>();
            for (Iterator<String> it = cards.keys(); it.hasNext(); ) {
                String k = it.next();
                if (k.matches("\\d+")) old.add(k);
            }
            if (!old.isEmpty()) {
                for (String k : old) {
                    JSONArray r = builtin.optJSONArray(Integer.parseInt(k));
                    JSONObject v = cards.getJSONObject(k);
                    cards.remove(k);
                    if (r != null) cards.put(r.optString(2), v);
                }
                save(c, o.toString());
            }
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
            JSONObject k = cards.optJSONObject(key(c, i));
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
            String key = key(c, idx);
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
