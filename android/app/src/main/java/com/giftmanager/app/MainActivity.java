package com.giftmanager.app;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        webView.setWebViewClient(new WebViewClient());

        try {
            // Chaquopy 的 Python 解释器需要在APP启动时初始化一次
            if (!Python.isStarted()) {
                Python.start(new AndroidPlatform(this));
            }

            prepareFiles();

            File filesDir = getFilesDir();
            String baseDir = new File(filesDir, "www").getAbsolutePath();
            String dbPath = new File(filesDir, "gift").getAbsolutePath();

            Python py = Python.getInstance();
            int port = py.getModule("mobile_entry")
                         .callAttr("start", baseDir, dbPath)
                         .toInt();

            webView.loadUrl("http://127.0.0.1:" + port + "/");
        } catch (Exception e) {
            // 启动失败时给出可见提示，避免只有一闪而过、无法排查的崩溃
            String message = e.getMessage() == null ? e.toString() : e.getMessage();
            message = message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
            webView.loadDataWithBaseURL(null,
                    "<html><body style='font-family:sans-serif;padding:24px;line-height:1.6'>"
                            + "<h3>启动失败</h3><pre style='white-space:pre-wrap'>" + message
                            + "</pre><p>请把以上信息反馈给开发者。</p></body></html>",
                    "text/html", "UTF-8", null);
        }
    }

    /** 把随包资源解包到应用私有目录：静态文件每次覆盖，数据库仅在首次创建。 */
    private void prepareFiles() throws IOException {
        File filesDir = getFilesDir();
        File www = new File(filesDir, "www");
        if (!www.exists()) www.mkdirs();

        // 首页模板位于 templates/index.html，由 Handler 在请求 "/" 时映射，
        // assets 根目录没有 index.html，不要在这里单独拷贝。
        copyAssetDir("templates", new File(www, "templates"));
        copyAssetDir("static", new File(www, "static"));
        copyAsset("gift", new File(filesDir, "gift"), false);
    }

    /** 递归解包 assets 中的页面模板与静态资源目录。 */
    private void copyAssetDir(String assetDir, File destDir) throws IOException {
        String[] children = getAssets().list(assetDir);
        if (children == null) return; // 不是目录
        if (!destDir.exists()) destDir.mkdirs();
        for (String child : children) {
            String assetPath = assetDir + "/" + child;
            File dest = new File(destDir, child);
            if (getAssets().list(assetPath) != null) {
                copyAssetDir(assetPath, dest);
            } else {
                copyAsset(assetPath, dest, true);
            }
        }
    }

    private void copyAsset(String asset, File dest, boolean overwrite) throws IOException {
        if (dest.exists() && !overwrite) return;
        try (InputStream in = getAssets().open(asset);
             OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
