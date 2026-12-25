package com.bdphotostudio.app;

import android.app.Activity;
import android.print.PrintManager;
import android.print.PrintDocumentAdapter;
import android.os.Bundle;
import android.webkit.*;
import android.content.*;
import android.net.Uri;
import android.os.Environment;
import android.widget.Toast;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private static final int PICK_IMAGE = 41;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        setContentView(web);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        web.addJavascriptInterface(new AppBridge(), "AndroidApp");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.setType("image/*");
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(Intent.createChooser(intent, "ছবি নির্বাচন করুন"), PICK_IMAGE);
                return true;
            }
        });
        web.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            if (url != null && url.startsWith("data:")) saveDataUrl(url, "photo-export");
        });
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && fileCallback != null) {
            Uri[] result = resultCode == RESULT_OK && data != null ? new Uri[]{data.getData()} : null;
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    private class AppBridge {
        @JavascriptInterface public void printPage() {
            runOnUiThread(() -> {
                try {
                    PrintManager manager = (PrintManager) getSystemService(PRINT_SERVICE);
                    PrintDocumentAdapter adapter = web.createPrintDocumentAdapter("Photo-Layout");
                    manager.print("Photo Layout", adapter, new android.print.PrintAttributes.Builder().build());
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Print চালু করা যায়নি", Toast.LENGTH_LONG).show();
                }
            });
        }
        @JavascriptInterface public void saveFile(String dataUrl, String filename) {
            runOnUiThread(() -> saveDataUrl(dataUrl, filename));
        }
    }

    private void saveDataUrl(String dataUrl, String filename) {
        try {
            int comma = dataUrl.indexOf(',');
            if (comma < 0) throw new Exception("Invalid file data");
            String meta = dataUrl.substring(0, comma);
            byte[] bytes = android.util.Base64.decode(dataUrl.substring(comma + 1), android.util.Base64.DEFAULT);
            String ext = meta.contains("image/png") ? ".png" : meta.contains("pdf") ? ".pdf" : ".jpg";
            String safe = filename == null ? "photo-export" : filename.replaceAll("[^a-zA-Z0-9._-]", "_");
            if (!safe.contains(".")) safe += ext;
            File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (dir == null) dir = getFilesDir();
            File file = new File(dir, safe);
            try (FileOutputStream out = new FileOutputStream(file)) { out.write(bytes); }
            Toast.makeText(this, "ফাইল সেভ হয়েছে: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "ফাইল সেভ করা যায়নি: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
