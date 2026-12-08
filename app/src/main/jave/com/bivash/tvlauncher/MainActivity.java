package com.bivash.tvlauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static class AppItem {
        String name;
        String pkg;
    }

    private final List<AppItem> visibleApps = new ArrayList<>();
    private final List<AppItem> allApps = new ArrayList<>();
    private AppGridAdapter adapter;
    private TextView clockView, dateView, countView, sectionTitleView;
    private boolean showingHidden = false;
    private SharedPreferences prefs;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            prefs = getSharedPreferences("BivashOSPrefs", Context.MODE_PRIVATE);

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(Color.parseColor("#0B1120"));
            root.setPadding(36, 28, 36, 24);

            // Header
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(0, 0, 0, 20);

            TextView brand = new TextView(this);
            brand.setText("BIVASH OS");
            brand.setTextColor(Color.WHITE);
            brand.setTextSize(18f);
            brand.setTypeface(null, Typeface.BOLD);
            brand.setBackgroundResource(R.drawable.liquid_glass_card);
            brand.setPadding(28, 12, 28, 12);
            header.addView(brand);

            Button tabInstalled = createGlassButton("Installed Apps");
            Button tabHidden = createGlassButton("Hidden Apps");
            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tabParams.setMargins(20, 0, 0, 0);
            header.addView(tabInstalled, tabParams);
            header.addView(tabHidden, tabParams);

            View spacer = new View(this);
            header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

            LinearLayout clockBox = new LinearLayout(this);
            clockBox.setOrientation(LinearLayout.VERTICAL);
            clockBox.setGravity(Gravity.END);
            clockView = new TextView(this);
            clockView.setTextColor(Color.WHITE);
            clockView.setTextSize(24f);
            clockView.setTypeface(null, Typeface.BOLD);
            dateView = new TextView(this);
            dateView.setTextColor(Color.parseColor("#B3FFFFFF"));
            dateView.setTextSize(12f);
            clockBox.addView(clockView);
            clockBox.addView(dateView);
            header.addView(clockBox);

            root.addView(header);

            // Hero Panel
            LinearLayout hero = new LinearLayout(this);
            hero.setOrientation(LinearLayout.HORIZONTAL);
            hero.setGravity(Gravity.CENTER_VERTICAL);
            hero.setBackgroundResource(R.drawable.liquid_glass_card);
            hero.setPadding(28, 20, 28, 20);

            LinearLayout heroText = new LinearLayout(this);
            heroText.setOrientation(LinearLayout.VERTICAL);
            TextView heroTitle = new TextView(this);
            heroTitle.setText("Bivash TV Dashboard");
            heroTitle.setTextColor(Color.WHITE);
            heroTitle.setTextSize(20f);
            heroTitle.setTypeface(null, Typeface.BOLD);

            countView = new TextView(this);
            countView.setText("Loading installed apps...");
            countView.setTextColor(Color.parseColor("#CCFFFFFF"));
            countView.setTextSize(13f);
            heroText.addView(heroTitle);
            heroText.addView(countView);
            hero.addView(heroText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button btnRefresh = createGlassButton("↻ Refresh");
            Button btnSettings = createGlassButton("⚙ Settings");
            Button btnExit = createGlassButton("✕ Exit");

            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            btnParams.setMargins(14, 0, 0, 0);
            hero.addView(btnRefresh, btnParams);
            hero.addView(btnSettings, btnParams);
            hero.addView(btnExit, btnParams);

            LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            heroParams.setMargins(0, 0, 0, 20);
            root.addView(hero, heroParams);

            sectionTitleView = new TextView(this);
            sectionTitleView.setText("YOUR TV APPLICATIONS (LONG-PRESS OK TO HIDE)");
            sectionTitleView.setTextColor(Color.parseColor("#99FFFFFF"));
            sectionTitleView.setTextSize(12f);
            sectionTitleView.setPadding(4, 0, 0, 12);
            root.addView(sectionTitleView);

            GridView gridView = new GridView(this);
            gridView.setNumColumns(5);
            gridView.setHorizontalSpacing(20);
            gridView.setVerticalSpacing(20);
            gridView.setSelector(android.R.color.transparent);
            adapter = new AppGridAdapter();
            gridView.setAdapter(adapter);
            root.addView(gridView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            setContentView(root);

            tabInstalled.setOnClickListener(v -> {
                showingHidden = false;
                sectionTitleView.setText("YOUR TV APPLICATIONS (LONG-PRESS OK TO HIDE)");
                filterApps();
            });

            tabHidden.setOnClickListener(v -> {
                showingHidden = true;
                sectionTitleView.setText("HIDDEN APPLICATIONS (LONG-PRESS OK TO UNHIDE)");
                filterApps();
            });

            btnRefresh.setOnClickListener(v -> {
                loadInstalledApps();
                Toast.makeText(this, "Apps Refreshed", Toast.LENGTH_SHORT).show();
            });

            btnSettings.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                } catch (Exception e) {
                    Toast.makeText(this, "Cannot open Settings", Toast.LENGTH_SHORT).show();
                }
            });

            btnExit.setOnClickListener(v -> finish());

            gridView.setOnItemClickListener((parent, view, position, id) -> {
                if (position >= 0 && position < visibleApps.size()) {
                    launchApp(visibleApps.get(position));
                }
            });

            gridView.setOnItemLongClickListener((parent, view, position, id) -> {
                if (position >= 0 && position < visibleApps.size()) {
                    toggleHideApp(visibleApps.get(position));
                }
                return true;
            });

            startClock();
            loadInstalledApps();
            gridView.requestFocus();

        } catch (Throwable t) {
            showCrashScreen(t);
        }
    }

    private void showCrashScreen(Throwable t) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#1F0909"));
        TextView tv = new TextView(this);
        tv.setTextColor(Color.parseColor("#FCA5A5"));
        tv.setTextSize(14f);
        tv.setPadding(32, 32, 32, 32);
        tv.setText("CRASH DETECTED:\n\n" + Log.getStackTraceString(t));
        scroll.addView(tv);
        setContentView(scroll);
    }

    private Button createGlassButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setAllCaps(false);
        btn.setTextSize(14f);
        btn.setBackgroundResource(R.drawable.liquid_glass_card);
        btn.setPadding(24, 10, 24, 10);
        btn.setFocusable(true);
        return btn;
    }

    private void loadInstalledApps() {
        try {
            allApps.clear();
            PackageManager pm = getPackageManager();
            Set<String> seen = new HashSet<>();

            String[] categories = {Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER};
            for (String cat : categories) {
                Intent intent = new Intent(Intent.ACTION_MAIN, null);
                intent.addCategory(cat);
                List<ResolveInfo> list = pm.queryIntentActivities(intent, 0);
                if (list == null) continue;

                for (ResolveInfo info : list) {
                    if (info.activityInfo == null) continue;
                    String pkg = info.activityInfo.packageName;
                    if (pkg == null || pkg.equals(getPackageName()) || seen.contains(pkg)) continue;
                    seen.add(pkg);

                    AppItem item = new AppItem();
                    CharSequence label = info.loadLabel(pm);
                    item.name = label != null ? label.toString() : pkg;
                    item.pkg = pkg;
                    allApps.add(item);
                }
            }
            Collections.sort(allApps, (a, b) -> a.name.compareToIgnoreCase(b.name));
            filterApps();
        } catch (Throwable t) {
            showCrashScreen(t);
        }
    }

    private void filterApps() {
        visibleApps.clear();
        Set<String> hiddenSet = prefs.getStringSet("hidden_pkgs", new HashSet<>());
        for (AppItem item : allApps) {
            boolean isHidden = hiddenSet.contains(item.pkg);
            if (showingHidden == isHidden) {
                visibleApps.add(item);
            }
        }
        countView.setText(visibleApps.size() + " Apps Ready • Safe Mode Active");
        adapter.notifyDataSetChanged();
    }

    private void toggleHideApp(AppItem app) {
        Set<String> hiddenSet = new HashSet<>(prefs.getStringSet("hidden_pkgs", new HashSet<>()));
        if (hiddenSet.contains(app.pkg)) {
            hiddenSet.remove(app.pkg);
            Toast.makeText(this, "Unhidden: " + app.name, Toast.LENGTH_SHORT).show();
        } else {
            hiddenSet.add(app.pkg);
            Toast.makeText(this, "Hidden: " + app.name, Toast.LENGTH_SHORT).show();
        }
        prefs.edit().putStringSet("hidden_pkgs", hiddenSet).apply();
        filterApps();
    }

    private void launchApp(AppItem app) {
        try {
            PackageManager pm = getPackageManager();
            Intent launch = pm.getLaunchIntentForPackage(app.pkg);
            if (launch == null && android.os.Build.VERSION.SDK_INT >= 21) {
                launch = pm.getLeanbackLaunchIntentForPackage(app.pkg);
            }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
            } else {
                Toast.makeText(this, "Cannot open " + app.name, Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Launch Error: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void startClock() {
        Runnable ticker = new Runnable() {
            @Override
            public void run() {
                Date now = new Date();
                clockView.setText(new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now));
                dateView.setText(new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(now));
                clockHandler.postDelayed(this, 1000);
            }
        };
        clockHandler.post(ticker);
    }

    @Override
    public void onBackPressed() {
        // Ignore back button
    }

    private class AppGridAdapter extends BaseAdapter {
        @Override
        public int getCount() { return visibleApps.size(); }

        @Override
        public Object getItem(int position) { return visibleApps.get(position); }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            AppItem app = visibleApps.get(position);

            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setBackgroundResource(R.drawable.liquid_glass_card);
            card.setPadding(16, 26, 16, 26);

            TextView badge = new TextView(MainActivity.this);
            String initial = (app.name != null && !app.name.isEmpty())
                    ? app.name.substring(0, 1).toUpperCase() : "?";
            badge.setText(initial);
            badge.setTextColor(Color.parseColor("#7DD3FC"));
            badge.setTextSize(26f);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(84, 84);
            badgeParams.setMargins(0, 0, 0, 10);
            card.addView(badge, badgeParams);

            TextView nameView = new TextView(MainActivity.this);
            nameView.setText(app.name);
            nameView.setTextColor(Color.WHITE);
            nameView.setTextSize(14f);
            nameView.setTypeface(null, Typeface.BOLD);
            nameView.setGravity(Gravity.CENTER);
            nameView.setSingleLine(true);
            nameView.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(nameView);

            return card;
        }
    }
}