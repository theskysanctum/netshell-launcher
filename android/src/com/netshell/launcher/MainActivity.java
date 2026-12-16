package com.netshell.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.text.Collator;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * NetShell Launcher: a simple home screen with NetShell apps kept separate.
 *
 * <p>Two direct tiles sit at the top. One opens Phone2Net and one opens NetConnect; if an app is
 * not installed, its tile opens the release page. The launcher does not copy either app's screens,
 * status or pairing logic.
 *
 * <p>Below the tiles are only the apps the user adds. The Add apps button opens a checklist of the
 * phone's launchable apps. Pinned apps are saved on the device, open with a tap, and show Remove
 * from home, App info and Uninstall on a long press. There is no app drawer.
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
    private static final long CLOCK_TICK_MS = 1000L;

    private static final int MENU_REMOVE = 1;
    private static final int MENU_APP_INFO = 2;
    private static final int MENU_UNINSTALL = 3;

    /** One launchable app on this phone. */
    private static final class AppEntry {
        final ComponentName component;
        final String label;
        final Drawable icon;
        final boolean system;

        AppEntry(ComponentName component, String label, Drawable icon, boolean system) {
            this.component = component;
            this.label = label;
            this.icon = icon;
            this.system = system;
        }
    }

    private ScrollView rootScroll;
    private TextView brandLabel;
    private TextView clockText;
    private TextView dateText;
    private View themeButton;
    private ImageView themeIcon;
    private View phone2netTile;
    private TextView phone2netSubtitle;
    private View netConnectTile;
    private TextView netConnectSubtitle;
    private TextView addAppsButton;
    private View emptyHomeApps;
    private ImageView emptyPlus;
    private LinearLayout appList;
    private Theme theme;

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> pinnedApps = new ArrayList<>();
    private final List<String> pinnedComponents = new ArrayList<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;

    private final Runnable clockTicker = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, CLOCK_TICK_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The window must be opaque: a translucent HOME window picks up a gray backdrop when the
        // user comes back from another app.
        getWindow().setFormat(PixelFormat.OPAQUE);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        bindViews();
        theme = Theme.from(prefs.getString(KEY_PALETTE, ""));
        applyTheme();
        pinnedComponents.addAll(readPinned());

        phone2netTile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openAppOrRelease(PHONE2NET_PACKAGE, PHONE2NET_RELEASES);
            }
        });
        netConnectTile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openAppOrRelease(NETCONNECT_PACKAGE, NETCONNECT_RELEASES);
            }
        });
        themeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openThemeDialog();
            }
        });
        addAppsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openAddAppsDialog();
            }
        });
        emptyHomeApps.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openAddAppsDialog();
            }
        });

        // Back never leaves the home screen. Android 13 and newer send Back here; older versions
        // call onBackPressed below.
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    new OnBackInvokedCallback() {
                        @Override
                        public void onBackInvoked() {
                            // The home screen stays put.
                        }
                    });
        }
    }

    private void bindViews() {
        rootScroll = (ScrollView) findViewById(R.id.root_scroll);
        brandLabel = (TextView) findViewById(R.id.brand_label);
        clockText = (TextView) findViewById(R.id.clock);
        dateText = (TextView) findViewById(R.id.date);
        themeButton = findViewById(R.id.theme_button);
        themeIcon = (ImageView) findViewById(R.id.theme_icon);
        phone2netTile = findViewById(R.id.phone2net_tile);
        phone2netSubtitle = (TextView) findViewById(R.id.phone2net_tile_subtitle);
        netConnectTile = findViewById(R.id.netconnect_tile);
        netConnectSubtitle = (TextView) findViewById(R.id.netconnect_tile_subtitle);
        addAppsButton = (TextView) findViewById(R.id.add_apps_button);
        emptyHomeApps = findViewById(R.id.empty_home_apps);
        emptyPlus = (ImageView) findViewById(R.id.empty_plus);
        appList = (LinearLayout) findViewById(R.id.app_list);
    }

    // ---------------------------------------------------------------------------------------------
    // Theme: one palette colour, the same 128 colours and derived shades as NetShell
    // ---------------------------------------------------------------------------------------------

    private void applyTheme() {
        rootScroll.setBackground(buildBackdrop());
        brandLabel.setTextColor(theme.accent);

        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(theme.accentSoft);
        badge.setStroke(dp(1), Theme.withAlpha(theme.accent, 0x59));
        GradientDrawable badgeMask = new GradientDrawable();
        badgeMask.setShape(GradientDrawable.OVAL);
        badgeMask.setColor(Color.WHITE);
        themeButton.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33FFFFFF), badge, badgeMask));
        themeIcon.setImageTintList(ColorStateList.valueOf(theme.accent));

        phone2netTile.setBackground(buildTileBackground(theme.accent));
        netConnectTile.setBackground(buildTileBackground(theme.secondary));

        addAppsButton.setBackground(buildAddButtonBackground());
        addAppsButton.setTextColor(theme.accent);
        addAppsButton.setCompoundDrawableTintList(ColorStateList.valueOf(theme.accent));

        emptyHomeApps.setBackground(buildEmptyPanelBackground());
        emptyPlus.setImageTintList(ColorStateList.valueOf(theme.accent));
    }

    private Drawable buildBackdrop() {
        GradientDrawable base = new GradientDrawable();
        base.setShape(GradientDrawable.RECTANGLE);
        base.setColor(getColor(R.color.bg));

        GradientDrawable topLight = new GradientDrawable();
        topLight.setShape(GradientDrawable.RECTANGLE);
        topLight.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        topLight.setGradientCenter(0.86f, 0.03f);
        topLight.setGradientRadius(dp(360));
        topLight.setColors(new int[]{Theme.withAlpha(theme.accent, 0x33), 0x00000000});

        GradientDrawable bottomLight = new GradientDrawable();
        bottomLight.setShape(GradientDrawable.RECTANGLE);
        bottomLight.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        bottomLight.setGradientCenter(0.04f, 0.94f);
        bottomLight.setGradientRadius(dp(300));
        bottomLight.setColors(new int[]{Theme.withAlpha(theme.secondary, 0x33), 0x00000000});

        return new LayerDrawable(new Drawable[]{base, topLight, bottomLight});
    }

    private GradientDrawable buildTileBackground(int tint) {
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Theme.withAlpha(tint, 0x2E), getColor(R.color.card)});
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), Theme.withAlpha(tint, 0x4D));
        return shape;
    }

    private Drawable buildAddButtonBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, addButtonShape(0x33, 0x99));
        states.addState(new int[]{android.R.attr.state_focused}, addButtonShape(0x33, 0x99));
        states.addState(new int[0], addButtonShape(0x1F, 0x59));
        return states;
    }

    private GradientDrawable addButtonShape(int fillAlpha, int strokeAlpha) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(Theme.withAlpha(theme.accent, fillAlpha));
        shape.setCornerRadius(dp(18));
        shape.setStroke(dp(1), Theme.withAlpha(theme.accent, strokeAlpha));
        return shape;
    }

    private GradientDrawable buildEmptyPanelBackground() {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(Theme.withAlpha(theme.accent, 0x0D));
        shape.setCornerRadius(dp(20));
        shape.setStroke(dp(1), Theme.withAlpha(theme.accent, 0x40), dp(6), dp(5));
        return shape;
    }

    private Drawable buildAppItemBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, appItemShape(0x14FFFFFF, 0));
        states.addState(new int[]{android.R.attr.state_focused},
                appItemShape(Theme.withAlpha(theme.accent, 0x24), 0x80));
        states.addState(new int[0], appItemShape(0x00000000, 0));
        return states;
    }

    private GradientDrawable appItemShape(int fill, int strokeAlpha) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(fill);
        shape.setCornerRadius(dp(14));
        if (strokeAlpha != 0) {
            shape.setStroke(dp(1), Theme.withAlpha(theme.accent, strokeAlpha));
        }
        return shape;
    }

    private void openThemeDialog() {
        int gap = dp(2);
        int cellHeight = dp(34);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(20), dp(8), dp(20), dp(8));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.theme_title)
                .setView(grid)
                .setPositiveButton(android.R.string.ok, null)
                .create();

        int families = Theme.PALETTES.length / 8;
        for (int family = 0; family < families; family++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int tone = 0; tone < 8; tone++) {
                final String hex = Theme.PALETTES[family * 8 + tone];
                View swatch = new View(this);
                swatch.setClickable(true);
                swatch.setFocusable(true);
                swatch.setContentDescription(getString(R.string.theme_colour_desc, hex));
                swatch.setBackground(buildSwatchBackground(hex, hex.equals(theme.palette)));
                swatch.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        selectTheme(hex);
                        dialog.dismiss();
                    }
                });
                LinearLayout.LayoutParams params =
                        new LinearLayout.LayoutParams(0, cellHeight, 1f);
                params.setMargins(gap, gap, gap, gap);
                row.addView(swatch, params);
            }
            grid.addView(row);
        }

        dialog.show();
        tintDialog(dialog);
    }

    private GradientDrawable buildSwatchBackground(String hex, boolean selected) {
        int base = Color.parseColor(hex);
        GradientDrawable shape = new GradientDrawable();
        shape.setOrientation(GradientDrawable.Orientation.TL_BR);
        shape.setColors(
                new int[]{
                        Theme.shiftLightness(base, 0.17),
                        base,
                        Theme.shiftLightness(base, -0.16)
                },
                new float[]{0f, 0.52f, 1f});
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(dp(10));
        if (selected) {
            shape.setStroke(dp(2), theme.accentInk);
        }
        return shape;
    }

    private void selectTheme(String hex) {
        theme = Theme.from(hex);
        prefs.edit().putString(KEY_PALETTE, hex).apply();
        applyTheme();
        renderPinnedApps();
    }

    private void tintDialog(AlertDialog dialog) {
        Button positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (positive != null) {
            positive.setTextColor(theme.accent);
        }
        Button negative = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (negative != null) {
            negative.setTextColor(theme.accent);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------------------------------

    @Override
    protected void onResume() {
        super.onResume();
        refreshTiles();
        reloadApps();
        handler.removeCallbacks(clockTicker);
        handler.post(clockTicker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(clockTicker);
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Home pressed while already home: return to the top.
        rootScroll.scrollTo(0, 0);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // The home screen stays put.
    }

    // ---------------------------------------------------------------------------------------------
    // Clock and the two NetShell tiles
    // ---------------------------------------------------------------------------------------------

    private void updateClock() {
        Date date = new Date();
        SimpleDateFormat time = new SimpleDateFormat(
                android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm",
                Locale.getDefault());
        clockText.setText(time.format(date));
        dateText.setText(DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault()).format(date));
    }

    private void refreshTiles() {
        phone2netSubtitle.setText(isInstalled(PHONE2NET_PACKAGE)
                ? R.string.tile_phone2net_sub
                : R.string.tile_not_installed);
        netConnectSubtitle.setText(isInstalled(NETCONNECT_PACKAGE)
                ? R.string.tile_netconnect_sub
                : R.string.tile_not_installed);
    }

    private boolean isInstalled(String packageName) {
        return getPackageManager().getLaunchIntentForPackage(packageName) != null;
    }

    private void openAppOrRelease(String packageName, String releasesUrl) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) {
            openUrl(releasesUrl);
            return;
        }
        try {
            startActivity(launch);
        } catch (Exception error) {
            openUrl(releasesUrl);
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception error) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Pinned home apps
    // ---------------------------------------------------------------------------------------------

    private String keyOf(AppEntry app) {
        return app.component.flattenToString();
    }

    private List<String> readPinned() {
        String raw = prefs.getString(KEY_PINNED, "");
        List<String> list = new ArrayList<>();
        if (raw.isEmpty()) {
            return list;
        }
        for (String line : raw.split("\n")) {
            String key = line.trim();
            if (!key.isEmpty() && !list.contains(key)) {
                list.add(key);
            }
        }
        return list;
    }

    private void savePinned() {
        StringBuilder raw = new StringBuilder();
        for (String key : pinnedComponents) {
            if (raw.length() > 0) {
                raw.append('\n');
            }
            raw.append(key);
        }
        prefs.edit().putString(KEY_PINNED, raw.toString()).apply();
    }

    private void reloadApps() {
        loadAllApps();
        resolvePinnedApps();
        renderPinnedApps();
    }

    /** Drops pinned entries whose app was removed, and fills pinnedApps with fresh labels/icons. */
    private void resolvePinnedApps() {
        Map<String, AppEntry> byKey = new HashMap<>();
        for (AppEntry app : allApps) {
            byKey.put(keyOf(app), app);
        }

        pinnedApps.clear();
        List<String> kept = new ArrayList<>();
        for (String key : pinnedComponents) {
            AppEntry app = byKey.get(key);
            if (app != null) {
                pinnedApps.add(app);
                kept.add(key);
            }
        }
        if (kept.size() != pinnedComponents.size()) {
            pinnedComponents.clear();
            pinnedComponents.addAll(kept);
            savePinned();
        }
    }

    private void loadAllApps() {
        PackageManager packageManager = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved;
        try {
            resolved = packageManager.queryIntentActivities(launcher, 0);
        } catch (Exception error) {
            resolved = Collections.emptyList();
        }

        List<AppEntry> loaded = new ArrayList<>();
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

            Drawable icon;
            try {
                icon = info.loadIcon(packageManager);
            } catch (Exception error) {
                icon = packageManager.getDefaultActivityIcon();
            }

            boolean system = activity.applicationInfo != null
                    && (activity.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;

            loaded.add(new AppEntry(
                    new ComponentName(activity.packageName, activity.name),
                    label,
                    icon,
                    system));
        }

        final Collator collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(loaded, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry left, AppEntry right) {
                int result = collator.compare(left.label, right.label);
                if (result != 0) {
                    return result;
                }
                return left.component.flattenToString().compareTo(right.component.flattenToString());
            }
        });

        allApps.clear();
        allApps.addAll(loaded);
    }

    private void renderPinnedApps() {
        appList.removeAllViews();
        boolean empty = pinnedApps.isEmpty();
        emptyHomeApps.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (final AppEntry app : pinnedApps) {
            View item = inflater.inflate(R.layout.item_app, appList, false);
            ImageView icon = (ImageView) item.findViewById(R.id.app_icon);
            TextView label = (TextView) item.findViewById(R.id.app_label);
            icon.setImageDrawable(app.icon);
            label.setText(app.label);
            item.setBackground(buildAppItemBackground());

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    launchApp(app);
                }
            });
            item.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View view) {
                    showAppMenu(app, view);
                    return true;
                }
            });

            appList.addView(item);
        }
    }

    private void launchApp(AppEntry app) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setComponent(app.component);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(intent);
        } catch (Exception error) {
            Toast.makeText(this, getString(R.string.toast_launch_failed, app.label), Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Add apps picker
    // ---------------------------------------------------------------------------------------------

    private void openAddAppsDialog() {
        if (allApps.isEmpty()) {
            Toast.makeText(this, R.string.no_apps_to_add, Toast.LENGTH_SHORT).show();
            return;
        }

        final boolean[] checked = new boolean[allApps.size()];
        Set<String> pinnedSet = new HashSet<>(pinnedComponents);
        for (int index = 0; index < allApps.size(); index++) {
            checked[index] = pinnedSet.contains(keyOf(allApps.get(index)));
        }

        final BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return allApps.size();
            }

            @Override
            public Object getItem(int position) {
                return allApps.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView;
                if (row == null) {
                    row = LayoutInflater.from(MainActivity.this)
                            .inflate(R.layout.item_pick_app, parent, false);
                }
                TextView label = (TextView) row.findViewById(R.id.pick_label);
                CheckBox check = (CheckBox) row.findViewById(R.id.pick_check);
                label.setText(allApps.get(position).label);
                check.setChecked(checked[position]);
                check.setButtonTintList(ColorStateList.valueOf(theme.accent));
                return row;
            }
        };

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.add_apps_title)
                .setAdapter(adapter, null)
                .setPositiveButton(R.string.done, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        applyPickerSelection(checked);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        // Tick a row without closing the dialog.
        dialog.getListView().setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                checked[position] = !checked[position];
                adapter.notifyDataSetChanged();
            }
        });
        tintDialog(dialog);
    }

    private void applyPickerSelection(boolean[] checked) {
        Set<String> chosen = new LinkedHashSet<>();
        for (int index = 0; index < allApps.size(); index++) {
            if (checked[index]) {
                chosen.add(keyOf(allApps.get(index)));
            }
        }

        // Keep existing pins in their current order, then append new picks in picker order.
        List<String> next = new ArrayList<>();
        for (String key : pinnedComponents) {
            if (chosen.remove(key)) {
                next.add(key);
            }
        }
        next.addAll(chosen);

        pinnedComponents.clear();
        pinnedComponents.addAll(next);
        savePinned();
        resolvePinnedApps();
        renderPinnedApps();
    }

    // ---------------------------------------------------------------------------------------------
    // Long-press menu on a pinned app
    // ---------------------------------------------------------------------------------------------

    private void showAppMenu(final AppEntry app, View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, MENU_REMOVE, 0, R.string.menu_remove_from_home);
        menu.getMenu().add(0, MENU_APP_INFO, 1, R.string.menu_app_info);
        if (!app.system) {
            menu.getMenu().add(0, MENU_UNINSTALL, 2, R.string.menu_uninstall);
        }
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_REMOVE:
                    removeFromHome(app);
                    return true;
                case MENU_APP_INFO:
                    openAppInfo(app);
                    return true;
                case MENU_UNINSTALL:
                    uninstallApp(app);
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    private void removeFromHome(AppEntry app) {
        String key = keyOf(app);
        pinnedComponents.remove(key);
        pinnedApps.removeIf(pinned -> keyOf(pinned).equals(key));
        savePinned();
        renderPinnedApps();
    }

    private void openAppInfo(AppEntry app) {
        try {
            startActivity(new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", app.component.getPackageName(), null)));
        } catch (Exception error) {
            Toast.makeText(this, getString(R.string.toast_launch_failed, app.label), Toast.LENGTH_SHORT).show();
        }
    }

    private void uninstallApp(AppEntry app) {
        try {
            startActivity(new Intent(
                    Intent.ACTION_DELETE,
                    Uri.fromParts("package", app.component.getPackageName(), null)));
        } catch (Exception error) {
            Toast.makeText(this, getString(R.string.toast_launch_failed, app.label), Toast.LENGTH_SHORT).show();
        }
    }
}
