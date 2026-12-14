package com.johny.bahasa;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.Locale;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private WebView web;
    private TextToSpeech tts;
    private boolean ttsOk;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF15304F);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.setBackgroundColor(0xFFECEAE6);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient());
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
        tts = new TextToSpeech(this, this);
        // 每天自動檢查一次線上句庫（背景、不打擾）
        long last = Trainer.prefs(this).getLong("checked", 0);
        if (System.currentTimeMillis() - last > 24L * 3600 * 1000) runUpdate(true);
    }

    private void runUpdate(boolean silent) {
        new Thread(() -> {
            String js;
            try {
                Trainer.update(this);
                Trainer.prefs(this).edit().putInt("w_idx", -1).apply();
                WidgetProvider.refreshAll(this);
                js = "window.onSentencesUpdated&&onSentencesUpdated(true,'')";
            } catch (Exception e) {
                Trainer.prefs(this).edit().putLong("checked", System.currentTimeMillis()).apply();
                if (silent) return;
                String m = e.getMessage() == null ? "請確認網路連線" : e.getMessage();
                js = "window.onSentencesUpdated&&onSentencesUpdated(false," + JSONObject.quote(m) + ")";
            }
            final String f = js;
            runOnUiThread(() -> web.evaluateJavascript(f, null));
        }).start();
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            int r = tts.setLanguage(new Locale("id", "ID"));
            ttsOk = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
            tts.setSpeechRate(0.85f);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.reloadState&&reloadState()", null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        WidgetProvider.refreshAll(this);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    private class Bridge {
        @JavascriptInterface public String sentences() { return Trainer.raw(MainActivity.this); }
        @JavascriptInterface public String info() { return Trainer.info(MainActivity.this); }
        @JavascriptInterface public void update() { runUpdate(false); }
        @JavascriptInterface public String load() { return Trainer.load(MainActivity.this).toString(); }
        @JavascriptInterface public void save(String json) {
            Trainer.save(MainActivity.this, json);
            WidgetProvider.refreshAll(MainActivity.this);
        }
        @JavascriptInterface public void speak(String text) {
            if (ttsOk) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "s");
            else runOnUiThread(() -> Toast.makeText(MainActivity.this,
                    "手機沒有印尼語語音：設定 → 文字轉語音 → 下載 Bahasa Indonesia", Toast.LENGTH_LONG).show());
        }
    }
}
