package com.example.bluestackstvmode;

import android.app.Activity;
import android.app.Application;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Hook-framework independent part of the TV spoof. Both entry points
 * (legacy XposedInit and modern ModernEntry) call into this class, and
 * {@link #claim()} makes sure only one of them installs hooks per process.
 */
final class TvSpoof {
    static final String TAG = "BSTVMode";

    private static boolean claimed;
    private static boolean toastShown;

    private TvSpoof() {}

    /** First caller in this process wins; later callers skip hooking. */
    static synchronized boolean claim() {
        if (claimed) return false;
        claimed = true;
        return true;
    }

    /** Value to return for a system property, or null to leave it alone. */
    static String spoofProp(Object key) {
        return "ro.build.characteristics".equals(key) ? "tv" : null;
    }

    /** Value to return for hasSystemFeature, or null to leave it alone. */
    static Boolean spoofFeature(Object name) {
        if (!(name instanceof String)) return null;
        switch ((String) name) {
            case "android.software.leanback":
            case "android.software.leanback_only":
            case "android.hardware.type.television":
                return Boolean.TRUE;
            case "android.hardware.touchscreen":
            case "android.hardware.touchscreen.multitouch":
            case "android.hardware.touchscreen.multitouch.distinct":
            case "android.hardware.touchscreen.multitouch.jazzhand":
            case "android.hardware.faketouch":
                return Boolean.FALSE;
            default:
                return null;
        }
    }

    /** Make a configuration look like a TV (in place). */
    static void patchInPlace(Configuration c) {
        if (c == null) return;
        c.uiMode = (c.uiMode & ~Configuration.UI_MODE_TYPE_MASK) | Configuration.UI_MODE_TYPE_TELEVISION;
        c.touchscreen = Configuration.TOUCHSCREEN_NOTOUCH;
        c.navigation = Configuration.NAVIGATION_DPAD;
        c.navigationHidden = Configuration.NAVIGATIONHIDDEN_NO;
    }

    /** Patched copy, leaving the caller's object untouched. */
    static Configuration patchedCopy(Configuration c) {
        if (c == null) return null;
        Configuration copy = new Configuration(c);
        patchInPlace(copy);
        return copy;
    }

    /**
     * Build.CHARACTERISTICS (hidden) is a static final field. Android 17 rejects
     * writing static final fields through reflection for apps targeting
     * SDK 37 (IllegalAccessException), which is what broke the original
     * module. Try a normal write first, then clear FINAL on the reflected
     * Field and write again. If both fail the SystemProperties hook still
     * covers apps that read ro.build.characteristics directly.
     */
    static String setBuildCharacteristics() {
        // Build.CHARACTERISTICS is @hide, so it is only reachable by reflection.
        Field f;
        try {
            f = Build.class.getDeclaredField("CHARACTERISTICS");
            f.setAccessible(true);
            if ("tv".equals(f.get(null))) return "already tv";
        } catch (Throwable t) {
            return "field not found: " + t;
        }
        try {
            f.set(null, "tv");
            return "set";
        } catch (Throwable first) {
            try {
                Field flags = Field.class.getDeclaredField("accessFlags");
                flags.setAccessible(true);
                flags.setInt(f, f.getModifiers() & ~Modifier.FINAL);
                f.set(null, "tv");
                return "set (final cleared)";
            } catch (Throwable second) {
                return "not writable (" + first.getClass().getSimpleName() + ", "
                        + second.getClass().getSimpleName() + "); relying on SystemProperties hook";
            }
        }
    }

    /**
     * View.isDefaultFocusHighlightNeeded(Drawable, Drawable) (private). Real
     * TV builds turn the default focus highlight off with
     * config_useDefaultFocusHighlight=false; phones such as Pixel leave it
     * on, so apps forced into TV mode get a yellow-green box around the
     * focused view. Hooking this to return false hides it like on a TV.
     */
    static Method focusHighlightMethod() {
        for (Method m : android.view.View.class.getDeclaredMethods()) {
            if (m.getName().equals("isDefaultFocusHighlightNeeded")
                    && m.getReturnType() == boolean.class) {
                return m;
            }
        }
        return null;
    }

    /**
     * Hide the status bar (clock) and navigation bar, like a TV that has
     * none. Sticky: a swipe from the edge shows them briefly, then they
     * hide again. Called on resume and whenever the window regains focus,
     * because dialogs, the keyboard or the app itself can bring them back.
     */
    @SuppressWarnings("deprecation")
    static void hideSystemBars(Object obj) {
        if (!(obj instanceof Activity)) return;
        try {
            Window w = ((Activity) obj).getWindow();
            if (w == null) return;
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.systemBars());
                    return;
                }
            }
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        } catch (Throwable ignored) {
        }
    }

    /** Small confirmation toast, once per process, main process only. */
    static void toastOnce(final Application app, String processName) {
        if (app == null) return;
        synchronized (TvSpoof.class) {
            if (toastShown) return;
            toastShown = true;
        }
        if (processName != null && !processName.equals(app.getPackageName())) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                CharSequence name = app.getPackageManager().getApplicationLabel(app.getApplicationInfo());
                Toast.makeText(app, "TV Mode Activated for " + name, Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {
            }
        });
    }
}
