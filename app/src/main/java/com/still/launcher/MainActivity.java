package com.still.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

/** The home screen: a clock, one quiet status line and a plain list of app names. */
public class MainActivity extends Activity {

    private static final int WHITE = Color.parseColor("#EDEDED");
    private static final int GREY = Color.parseColor("#6E6E6E");

    private LinearLayout appList;
    private TextView status;
    private TextView setupHint;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            handler.postDelayed(this, 30_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        int pad = dp(32);
        root.setPadding(pad, dp(72), pad, dp(24));

        TextClock time = new TextClock(this);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        styleText(time, 64, WHITE, "sans-serif-thin");
        root.addView(time);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        styleText(date, 16, GREY, "sans-serif-light");
        root.addView(date);

        status = new TextView(this);
        styleText(status, 13, GREY, "sans-serif-light");
        status.setPadding(0, dp(12), 0, 0);
        root.addView(status);

        setupHint = new TextView(this);
        styleText(setupHint, 13, WHITE, "sans-serif");
        setupHint.setPadding(0, dp(16), 0, 0);
        setupHint.setVisibility(View.GONE);
        root.addView(setupHint);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout.LayoutParams scrollLp =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = dp(40);
        root.addView(scroll, scrollLp);

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(appList);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        refreshSetupHint();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        // This is the home screen: there is nothing to go back to.
    }

    private void loadApps() {
        appList.removeAllViews();
        long now = System.currentTimeMillis();
        boolean limitedAllowed = Rules.remainingMs(this, now) > 0;
        lastAllowed = limitedAllowed;

        LauncherApps la = getSystemService(LauncherApps.class);
        List<LauncherActivityInfo> all = new ArrayList<>(la.getActivityList(null, Process.myUserHandle()));
        Collator collator = Collator.getInstance();
        all.sort((a, b) -> collator.compare(a.getLabel().toString(), b.getLabel().toString()));

        for (LauncherActivityInfo info : all) {
            String pkg = info.getComponentName().getPackageName();
            if (pkg.equals(getPackageName())) continue;
            if (Rules.isLimited(pkg) && !limitedAllowed) continue; // hidden, not even greyed out
            appList.addView(appRow(info));
        }
    }

    private TextView appRow(LauncherActivityInfo info) {
        TextView row = new TextView(this);
        row.setText(info.getLabel().toString().toLowerCase());
        styleText(row, 20, WHITE, "sans-serif-light");
        row.setPadding(0, dp(11), 0, dp(11));
        row.setOnClickListener(v -> launch(info.getComponentName()));
        row.setOnLongClickListener(v -> {
            // Long press: app info (to uninstall, clear data, etc.).
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + info.getComponentName().getPackageName()));
            startActivity(i);
            return true;
        });
        return row;
    }

    private void launch(ComponentName component) {
        try {
            getSystemService(LauncherApps.class)
                    .startMainActivity(component, Process.myUserHandle(), null, null);
        } catch (RuntimeException e) {
            loadApps(); // app was probably uninstalled
        }
    }

    private void refreshStatus() {
        long now = System.currentTimeMillis();
        status.setText(Rules.status(this, now));
        // The list changes at 10:30 pm and when time runs out, so rebuild it then.
        boolean allowed = Rules.remainingMs(this, now) > 0;
        if (allowed != lastAllowed) loadApps();
    }

    /** Whether Instagram was shown the last time the list was built. */
    private boolean lastAllowed = false;

    private void refreshSetupHint() {
        String hint = null;
        Intent openSettings = null;
        if (!isGuardEnabled()) {
            hint = "tap to turn on Focus Guard. Without it, Instagram can still open from notifications and links.";
            openSettings = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        } else if (!isDefaultHome()) {
            hint = "tap to make Still your home app.";
            openSettings = new Intent(Settings.ACTION_HOME_SETTINGS);
        }
        if (hint == null) {
            setupHint.setVisibility(View.GONE);
            return;
        }
        setupHint.setText(hint);
        setupHint.setVisibility(View.VISIBLE);
        final Intent target = openSettings;
        setupHint.setOnClickListener(v -> startActivity(target));
    }

    private boolean isGuardEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName me = new ComponentName(this, GuardService.class);
        for (String s : enabled.split(":")) {
            ComponentName c = ComponentName.unflattenFromString(s);
            if (me.equals(c)) return true;
        }
        return false;
    }

    private boolean isDefaultHome() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo r = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
    }

    private void styleText(TextView t, int sp, int color, String family) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(family, Typeface.NORMAL));
        t.setGravity(Gravity.START);
        t.setIncludeFontPadding(false);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
