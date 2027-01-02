package com.codestudy.app;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;

/** 화면과 기능은 assets 폴더에 있고, 여기서는 그 화면을 띄우기만 한다. */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true); // 진도 저장
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    /** 뒤로 가기: 앱 안에서 갈 곳이 없으면 종료한다. */
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("goBack()", handled -> {
            if (!"true".equals(handled)) finish();
        });
    }
}
