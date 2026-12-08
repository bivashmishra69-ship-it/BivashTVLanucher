package com.bivash.tvlauncher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Fullscreen immersive mode
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        );

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);
        webView.requestFocus();

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.evaluateJavascript("if(typeof syncApps === 'function'){ syncApps(); }", null);
        }
    }

    @Override
    public void onBackPressed() {
        // Home screen par accidental Back dabane se band na ho
    }

    public class AndroidBridge {
        @JavascriptInterface
        public String getInstalledApps() {
            JSONArray jsonArray = new JSONArray();
            PackageManager pm = getPackageManager();
            Set<String> addedPackages = new HashSet<>();

            // Standard Launcher + Android TV Leanback Launcher dono scan karein
            String[] categories = {
                    Intent.CATEGORY_LAUNCHER,
                    Intent.CATEGORY_LEANBACK_LAUNCHER
            };

            for (String category : categories) {
                Intent intent = new Intent(Intent.ACTION_MAIN, null);
                intent.addCategory(category);
                List<ResolveInfo> apps = pm.queryIntentActivities(intent, 0);

                for (ResolveInfo info : apps) {
                    try {
                        String pkg = info.activityInfo.packageName;
                        if (pkg.equals(getPackageName()) || addedPackages.contains(pkg)) {
                            continue;
                        }
                        addedPackages.add(pkg);

                        JSONObject obj = new JSONObject();
                        obj.put("name", info.loadLabel(pm).toString());
                        obj.put("pkg", pkg);
                        obj.put("icon", drawableToBase64(info.loadIcon(pm)));
                        jsonArray.put(obj);
                    } catch (Exception ignored) {}
                }
            }
            return jsonArray.toString();
        }

        @JavascriptInterface
        public void launchPackage(String pkg) {
            PackageManager pm = getPackageManager();
            Intent launchIntent = pm.getLaunchIntentForPackage(pkg);
            if (launchIntent == null) {
                launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg);
            }
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launchIntent);
            }
        }

        @JavascriptInterface
        public void openSettings() {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        }

        @JavascriptInterface
        public void exitLauncher() {
            runOnUiThread(() -> finish());
        }

        private String drawableToBase64(Drawable drawable) {
            int width = drawable.getIntrinsicWidth() > 0 ? Math.min(drawable.getIntrinsicWidth(), 96) : 96;
            int height = drawable.getIntrinsicHeight() > 0 ? Math.min(drawable.getIntrinsicHeight(), 96) : 96;
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 85, stream);
            return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP);
        }
    }
}