package com.netshell.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NetShell Launcher as a single local WebView.
 *
 * <p>The screen is one HTML page in android/assets (index.html, style.css, app.js). This activity
 * only hosts it and gives the page a small bridge: the phone's launchable apps with their icons,
 * the pinned home apps, the saved theme colour, and the actions to open apps, tiles, Android app
 * info and the uninstall screen. Layout and styling live in CSS and JS, not in Android XML.
 */
public class MainActivity extends Activity {

    private static final String NETCONNECT_PACKAGE = "com.netshell.netconnect";
    private static final String PHONE2NET_PACKAGE = "com.example.usbnetworkadapter";
    private static final String NETCONNECT_RELEASES =
            "https://github.com/theskysanctum/netshell-connect/releases/latest";
    private static final String PHONE2NET_RELEASES =
            "https://github.com/theskysanctum/Phone2Net/releases/latest";

    private static final String PREFS = "home";
    private static final String KEY_PINNED = "pinned_components";
    private static final String KEY_PALETTE = "palette";
    private static final String HOME_URL = "file:///android_asset/index.html";
    private static final int ICON_PX = 72;

    private WebView webView;
    private SharedPreferences prefs;
    private final Map<String, String> iconCache = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // A solid black window keeps the HOME window opaque when the user returns from an app.
        getWindow().setFormat(PixelFormat.OPAQUE);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(Uri.parse(url));
            }
        });
        webView.addJavascriptInterface(new Bridge(), "NetShell");

        setContentView(webView);
        webView.loadUrl(HOME_URL);

        // Back never leaves the home screen. It closes an open dialog first, if there is one.
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    new OnBackInvokedCallback() {
                        @Override
                        public void onBackInvoked() {
                            handleBack();
                        }
                    });
        }
    }

    /** Only the local asset page stays in the WebView; links open in the phone's browser. */
    private boolean handleUrl(Uri uri) {
        if (uri == null) {
            return true;
        }
        String url = uri.toString();
        if (url.startsWith("file:///android_asset/")) {
            return false;
        }
        String scheme = uri.getScheme();
        if ("http".equals(scheme) || "https".equals(scheme)) {
            openUrlExternally(url);
        }
        return true;
    }

    private void handleBack() {
        if (webView != null) {
            webView.evaluateJavascript(
                    "window.netshellHandleBack && window.netshellHandleBack()", null);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        handleBack();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.post(new Runnable() {
                @Override
                public void run() {
                    if (webView != null) {
                        webView.evaluateJavascript(
                                "window.netshellOnResume && window.netshellOnResume()", null);
                    }
                }
            });
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("NetShell");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    // ---------------------------------------------------------------------------------------------
    // Bridge called from app.js
    // ---------------------------------------------------------------------------------------------

    private final class Bridge {

        @JavascriptInterface
        public String getApps() {
            return loadAppsJson();
        }

        @JavascriptInterface
        public String getPinned() {
            return new JSONArray(readPinned()).toString();
        }

        @JavascriptInterface
        public void setPinned(String joined) {
            List<String> clean = new ArrayList<>();
            if (joined != null) {
                for (String line : joined.split("\n")) {
                    String key = line.trim();
                    if (key.isEmpty() || clean.contains(key)) {
                        continue;
                    }
                    ComponentName component = ComponentName.unflattenFromString(key);
                    if (component != null) {
                        clean.add(key);
                    }
                }
            }
            prefs.edit().putString(KEY_PINNED, joinLines(clean)).apply();
        }

        @JavascriptInterface
        public String getPalette() {
            return prefs.getString(KEY_PALETTE, "");
        }

        @JavascriptInterface
        public void setPalette(String hex) {
            if (hex != null && hex.matches("^#[0-9a-fA-F]{6}$")) {
                prefs.edit().putString(KEY_PALETTE, hex.toLowerCase()).apply();
            }
        }

        @JavascriptInterface
        public boolean isInstalled(String packageName) {
            return isPackageInstalled(packageName);
        }

        @JavascriptInterface
        public boolean is24Hour() {
            return DateFormat.is24HourFormat(MainActivity.this);
        }

        @JavascriptInterface
        public void openTile(String which) {
            if ("phone2net".equals(which)) {
                openAppOrRelease(PHONE2NET_PACKAGE, PHONE2NET_RELEASES);
            } else if ("netconnect".equals(which)) {
                openAppOrRelease(NETCONNECT_PACKAGE, NETCONNECT_RELEASES);
            }
        }

        @JavascriptInterface
        public void launchApp(final String key, final String label) {
            final ComponentName component = ComponentName.unflattenFromString(key == null ? "" : key);
            if (component == null) {
                return;
            }
            final Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(component);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        startActivity(intent);
                    } catch (Exception error) {
                        toast("Could not open " + (label == null ? "app" : label));
                    }
                }
            });
        }

        @JavascriptInterface
        public void appInfo(final String packageName, final String label) {
            if (packageName == null || packageName.isEmpty()) {
                return;
            }
            final Intent intent = new Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null));
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        startActivity(intent);
                    } catch (Exception error) {
                        toast("Could not open " + (label == null ? "app" : label));
                    }
                }
            });
        }

        @JavascriptInterface
        public void uninstall(final String packageName, final String label) {
            if (packageName == null || packageName.isEmpty()) {
                return;
            }
            final Intent intent = new Intent(
                    Intent.ACTION_DELETE,
                    Uri.fromParts("package", packageName, null));
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        startActivity(intent);
                    } catch (Exception error) {
                        toast("Could not open " + (label == null ? "app" : label));
                    }
                }
            });
        }

        @JavascriptInterface
        public void toast(String message) {
            final String text = message == null ? "" : message;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Toast.makeText(MainActivity.this, text, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Apps, tiles, storage
    // ---------------------------------------------------------------------------------------------

    private String loadAppsJson() {
        PackageManager packageManager = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved;
        try {
            resolved = packageManager.queryIntentActivities(launcher, 0);
        } catch (Exception error) {
            resolved = Collections.emptyList();
        }

        final class Row {
            final String key;
            final String packageName;
            final String activityName;
            final String label;
            final String icon;
            final boolean system;

            Row(String key, String packageName, String activityName, String label, String icon, boolean system) {
                this.key = key;
                this.packageName = packageName;
                this.activityName = activityName;
                this.label = label;
                this.icon = icon;
                this.system = system;
            }
        }

        List<Row> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String ownPackage = getPackageName();

        for (ResolveInfo info : resolved) {
            ActivityInfo activity = info.activityInfo;
            if (activity == null || activity.packageName == null || activity.name == null) {
                continue;
            }
            if (ownPackage.equals(activity.packageName)) {
                continue;
            }
            String key = activity.packageName + "/" + activity.name;
            if (!seen.add(key)) {
                continue;
            }

            String label = "";
            try {
                CharSequence rawLabel = info.loadLabel(packageManager);
                if (rawLabel != null) {
                    label = rawLabel.toString().trim();
                }
            } catch (Exception ignored) {
                // Fall back to the package name below.
            }
            if (label.isEmpty()) {
                label = activity.packageName;
            }

            String icon = iconCache.get(key);
            if (icon == null) {
                try {
                    icon = drawableToDataUrl(info.loadIcon(packageManager));
                } catch (Exception error) {
                    icon = "";
                }
                iconCache.put(key, icon);
            }

            boolean system = activity.applicationInfo != null
                    && (activity.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;

            rows.add(new Row(key, activity.packageName, activity.name, label, icon, system));
        }

        final Collator collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(rows, new Comparator<Row>() {
            @Override
            public int compare(Row left, Row right) {
                int result = collator.compare(left.label, right.label);
                if (result != 0) {
                    return result;
                }
                return left.key.compareTo(right.key);
            }
        });

        try {
            JSONArray array = new JSONArray();
            for (Row row : rows) {
                JSONObject object = new JSONObject();
                object.put("key", row.key);
                object.put("package", row.packageName);
                object.put("activity", row.activityName);
                object.put("label", row.label);
                object.put("icon", row.icon);
                object.put("system", row.system);
                array.put(object);
            }
            return array.toString();
        } catch (Exception error) {
            return "[]";
        }
    }

    private String drawableToDataUrl(Drawable drawable) {
        if (drawable == null) {
            return "";
        }
        Bitmap bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, ICON_PX, ICON_PX);
        drawable.draw(canvas);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        return "data:image/png;base64,"
                + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    private boolean isPackageInstalled(String packageName) {
        if (packageName == null) {
            return false;
        }
        return getPackageManager().getLaunchIntentForPackage(packageName) != null;
    }

    private void openAppOrRelease(final String packageName, final String releasesUrl) {
        final Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) {
            openUrlExternally(releasesUrl);
            return;
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    startActivity(launch);
                } catch (Exception error) {
                    openUrlExternallyNow(releasesUrl);
                }
            }
        });
    }

    private void openUrlExternally(final String url) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                openUrlExternallyNow(url);
            }
        });
    }

    private void openUrlExternallyNow(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception error) {
            toast("No app found to open the link");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private List<String> readPinned() {
        String raw = prefs.getString(KEY_PINNED, "");
        List<String> list = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return list;
        }
        for (String line : raw.split("\n")) {
            String key = line.trim();
            if (!key.isEmpty() && !list.contains(key)
                    && ComponentName.unflattenFromString(key) != null) {
                list.add(key);
            }
        }
        return list;
    }

    private static String joinLines(List<String> list) {
        StringBuilder raw = new StringBuilder();
        for (String line : list) {
            if (raw.length() > 0) {
                raw.append('\n');
            }
            raw.append(line);
        }
        return raw.toString();
    }
}
