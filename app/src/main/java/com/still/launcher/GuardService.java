package com.still.launcher;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

/**
 * Hiding the icon isn't enough: Instagram can still be opened from a notification,
 * the recents screen, a shared link or the Play Store. This service notices whenever
 * Instagram comes to the front and sends you home if it isn't allowed right now.
 * It also counts the minutes you spend in it and closes it when they run out.
 */
public class GuardService extends AccessibilityService {

    private final Handler handler = new Handler(Looper.getMainLooper());

    /** When the current Instagram session started, or 0 if Instagram isn't in front. */
    private long sessionStart = 0;
    private String sessionPkg = null;

    private final Runnable timeUp = () -> {
        endSession();
        sendHome(Rules.blockedMessage(this, System.currentTimeMillis()));
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                // Screen off doesn't count as using Instagram.
                endSession();
            } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                // Unlocked: check what's in front again.
                resync();
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, f);
        resync();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = event.getPackageName();
        if (p == null) return;
        onForeground(p.toString());
    }

    private void onForeground(String pkg) {
        if (shouldIgnore(pkg)) return;

        long now = System.currentTimeMillis();
        if (Rules.isLimited(pkg)) {
            if (sessionStart > 0) return; // already counting
            long left = Rules.remainingMs(this, now);
            if (left <= 0) {
                sendHome(Rules.blockedMessage(this, now));
                return;
            }
            sessionStart = now;
            sessionPkg = pkg;
            handler.removeCallbacks(timeUp);
            handler.postDelayed(timeUp, left);
        } else {
            endSession();
        }
    }

    /** Things that pop over an app without really leaving it: the notification shade, the keyboard. */
    private boolean shouldIgnore(String pkg) {
        if (pkg.equals("com.android.systemui") || pkg.equals("android")) return true;
        String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return ime != null && ime.startsWith(pkg + "/");
    }

    private void endSession() {
        handler.removeCallbacks(timeUp);
        if (sessionStart > 0) {
            long now = System.currentTimeMillis();
            Rules.addUsed(this, now, now - sessionStart);
            sessionStart = 0;
            sessionPkg = null;
        }
    }

    private void resync() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null) {
                onForeground(root.getPackageName().toString());
            }
        } catch (RuntimeException ignored) {
            // Window went away while we looked; the next event will catch it.
        }
    }

    private void sendHome(String message) {
        performGlobalAction(GLOBAL_ACTION_HOME);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        endSession();
        try {
            unregisterReceiver(screenReceiver);
        } catch (IllegalArgumentException ignored) {}
        super.onDestroy();
    }
}
