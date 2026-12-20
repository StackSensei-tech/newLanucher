# Still: a quiet home screen

A black screen with the time, the date and a plain list of your apps. Instagram is
hidden all day. At **10:30 pm** it appears and you get **10 minutes** in it (the timer
pauses when you leave). At **11:00 pm** it disappears again, used or not.

## Get the APK (pick one)

**A. Android Studio**
1. Open this folder in Android Studio (File → Open).
2. Let it sync, plug in your phone with USB debugging on, and press Run ▶.

**B. GitHub, no Android Studio needed**
1. Push this folder to a new GitHub repo.
2. Open the repo's **Actions** tab. The "Build APK" run starts by itself.
3. When it turns green, download **Still-apk** at the bottom of the run, unzip it, and
   copy `app-debug.apk` to your phone. Open it there (allow "install unknown apps").

## Set up on the phone (2 steps, both matter)

1. **Make it your home app:** press Home and choose Still → Always.
   Or go to Settings → Apps → Default apps → Home app.
2. **Turn on Focus Guard:** Settings → Accessibility → Installed apps → *Still · Focus Guard* → On.
   The home screen shows a reminder until this is done.

Step 2 is what actually blocks Instagram. Without it, the icon is hidden, but
Instagram still opens from notifications, shared links or the Play Store. With it on,
Instagram sends you straight back home outside your 10 minutes.

## Use

- Tap an app name to open it.
- Long-press an app name for its App info page (uninstall, notifications, etc.).
- The grey line under the date shows Instagram's state, for example "opens at 10:30 pm" or "7 min left".

## Change the rules

Everything is in `app/src/main/java/com/still/launcher/Rules.java`:

```java
WINDOW_START_MINUTE = 22 * 60 + 30;  // 10:30 pm
WINDOW_END_MINUTE   = 23 * 60;       // 11:00 pm
DAILY_BUDGET_MS     = 10 * 60 * 1000L;
LIMITED_PACKAGES    = { "com.instagram.android", "com.instagram.lite" };
```

To limit another app, add its package name to `LIMITED_PACKAGES`. You can find the
package name in the app's Play Store link, after `id=`.

## Honest limits

- You can always turn Focus Guard off or switch back to your old home app. Nothing
  here locks you out of your own phone. It just adds friction.
- Instagram in a web browser (instagram.com) isn't blocked.
- Some phones (Xiaomi, Oppo, Vivo, Realme, Samsung battery savers) stop accessibility
  services in the background. If blocking stops working, set Still's battery setting to
  "Unrestricted"/"No restrictions".
