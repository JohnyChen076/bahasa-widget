package com.johny.bahasa;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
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
