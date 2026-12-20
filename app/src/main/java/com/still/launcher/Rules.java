package com.still.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * All the rules in one place. Change these numbers to change the app's behaviour.
 *
 * Instagram unlocks at 10:30 pm. From then you have 10 minutes of actual time inside
 * Instagram (it pauses when you leave). At 11:00 pm the window closes either way.
 */
public final class Rules {

    /** Apps that are hidden and blocked outside the allowed window. */
    public static final String[] LIMITED_PACKAGES = {
            "com.instagram.android",
            "com.instagram.lite",
    };

    public static final int WINDOW_START_MINUTE = 22 * 60 + 30; // 10:30 pm
    public static final int WINDOW_END_MINUTE = 23 * 60;        // 11:00 pm
    public static final long DAILY_BUDGET_MS = 10 * 60 * 1000L; // 10 minutes

    private static final String PREFS = "still";

    private Rules() {}

    public static boolean isLimited(String pkg) {
        if (pkg == null) return false;
        for (String p : LIMITED_PACKAGES) {
            if (p.equals(pkg)) return true;
        }
        return false;
    }

    private static int minuteOfDay(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    public static boolean inWindow(long now) {
        int m = minuteOfDay(now);
        return m >= WINDOW_START_MINUTE && m < WINDOW_END_MINUTE;
    }

    public static boolean beforeWindow(long now) {
        return minuteOfDay(now) < WINDOW_START_MINUTE;
    }

    /** Milliseconds from now until the window closes (0 if outside the window). */
    private static long msUntilWindowEnd(long now) {
        if (!inWindow(now)) return 0;
        Calendar end = Calendar.getInstance();
        end.setTimeInMillis(now);
        end.set(Calendar.HOUR_OF_DAY, WINDOW_END_MINUTE / 60);
        end.set(Calendar.MINUTE, WINDOW_END_MINUTE % 60);
        end.set(Calendar.SECOND, 0);
        end.set(Calendar.MILLISECOND, 0);
        return Math.max(0, end.getTimeInMillis() - now);
    }

    private static String dayKey(long now) {
        return "used_" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(now));
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static long usedToday(Context ctx, long now) {
        return prefs(ctx).getLong(dayKey(now), 0);
    }

    public static void addUsed(Context ctx, long now, long ms) {
        if (ms <= 0) return;
        String key = dayKey(now);
        SharedPreferences p = prefs(ctx);
        p.edit().putLong(key, p.getLong(key, 0) + ms).apply();
    }

    /** How long Instagram may stay open from now. 0 means blocked. */
    public static long remainingMs(Context ctx, long now) {
        if (!inWindow(now)) return 0;
        long budgetLeft = Math.max(0, DAILY_BUDGET_MS - usedToday(ctx, now));
        return Math.min(budgetLeft, msUntilWindowEnd(now));
    }

    public static String startTimeLabel() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, WINDOW_START_MINUTE / 60);
        c.set(Calendar.MINUTE, WINDOW_START_MINUTE % 60);
        return new SimpleDateFormat("h:mm a", Locale.getDefault()).format(c.getTime()).toLowerCase(Locale.getDefault());
    }

    /** One quiet line for the home screen. */
    public static String status(Context ctx, long now) {
        long left = remainingMs(ctx, now);
        if (left > 0) {
            long min = (left + 59_999) / 60_000;
            return "instagram · " + min + " min left";
        }
        if (inWindow(now)) return "instagram · done for today";
        if (beforeWindow(now)) return "instagram · opens at " + startTimeLabel();
        return "instagram · opens tomorrow at " + startTimeLabel();
    }

    /** Message shown when you get sent back home. */
    public static String blockedMessage(Context ctx, long now) {
        if (inWindow(now)) return "That's your 10 minutes for today.";
        if (beforeWindow(now)) return "Instagram opens at " + startTimeLabel() + ".";
        return "Instagram opens tomorrow at " + startTimeLabel() + ".";
    }
}
