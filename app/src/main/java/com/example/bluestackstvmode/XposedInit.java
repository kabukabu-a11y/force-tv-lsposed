package com.example.bluestackstvmode;

import android.app.Activity;
import android.app.Application;
import android.app.UiModeManager;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

/**
 * Legacy entry (rovo89 Xposed API 82): LSPosed 1.x (e.g. BlueStacks) and
 * frameworks that still run legacy modules. Modern frameworks use
 * {@link ModernEntry}. Must not reference io.github.libxposed classes.
 */
public class XposedInit implements IXposedHookLoadPackage {

    private static void log(String msg) {
        XposedBridge.log(TvSpoof.TAG + ": " + msg);
    }

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        if (!lpparam.isFirstApplication) return;
        if (!TvSpoof.claim()) return;
        final String process = lpparam.processName;
        log("injecting into " + lpparam.packageName + " (" + process + ")");

        // 1. Build.CHARACTERISTICS (Android 17-safe attempt)
        log("Build.CHARACTERISTICS: " + TvSpoof.setBuildCharacteristics());

        // 2. SystemProperties.get(...)
        try {
            Class<?> sp = XposedHelpers.findClass("android.os.SystemProperties", null);
            XC_MethodHook h = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    String v = TvSpoof.spoofProp(p.args[0]);
                    if (v != null) p.setResult(v);
                }
            };
            XposedHelpers.findAndHookMethod(sp, "get", String.class, h);
            XposedHelpers.findAndHookMethod(sp, "get", String.class, String.class, h);
        } catch (Throwable t) {
            log("SystemProperties hook error: " + t);
        }

        // 3. UiModeManager.getCurrentModeType()
        try {
            XposedHelpers.findAndHookMethod(UiModeManager.class, "getCurrentModeType", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    p.setResult(Configuration.UI_MODE_TYPE_TELEVISION);
                }
            });
        } catch (Throwable t) {
            log("UiModeManager hook error: " + t);
        }

        // 4. ResourcesImpl.updateConfiguration: makes resource selection use
        //    -television qualifiers, not only what getConfiguration reports.
        try {
            Class<?> impl = XposedHelpers.findClass("android.content.res.ResourcesImpl", null);
            int n = 0;
            for (Method m : impl.getDeclaredMethods()) {
                if (!m.getName().equals("updateConfiguration")) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 0 || pt[0] != Configuration.class) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        if (p.args[0] != null) p.args[0] = TvSpoof.patchedCopy((Configuration) p.args[0]);
                    }
                });
                n++;
            }
            log("ResourcesImpl.updateConfiguration hooks: " + n);
        } catch (Throwable t) {
            log("ResourcesImpl hook error: " + t);
        }

        // 5. Resources.getConfiguration() (safety net)
        try {
            XposedHelpers.findAndHookMethod(Resources.class, "getConfiguration", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    TvSpoof.patchInPlace((Configuration) p.getResult());
                }
            });
        } catch (Throwable t) {
            log("Resources hook error: " + t);
        }

        // 6. PackageManager features
        try {
            Class<?> apm = XposedHelpers.findClass("android.app.ApplicationPackageManager", null);
            XC_MethodHook h = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    Boolean v = TvSpoof.spoofFeature(p.args[0]);
                    if (v != null) p.setResult(v);
                }
            };
            XposedHelpers.findAndHookMethod(apm, "hasSystemFeature", String.class, h);
            XposedHelpers.findAndHookMethod(apm, "hasSystemFeature", String.class, int.class, h);
        } catch (Throwable t) {
            log("PackageManager hook error: " + t);
        }

        // 7. No default focus highlight (as on real TV builds)
        try {
            Method m = TvSpoof.focusHighlightMethod();
            if (m != null) {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        p.setResult(Boolean.FALSE);
                    }
                });
                log("focus highlight hook: ok");
            } else {
                log("focus highlight hook: method not found");
            }
        } catch (Throwable t) {
            log("focus highlight hook error: " + t);
        }

        // 8. Fullscreen: hide the status bar and navigation bar (TVs have none)
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    TvSpoof.hideSystemBars(p.thisObject);
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class, "onWindowFocusChanged", boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (Boolean.TRUE.equals(p.args[0])) TvSpoof.hideSystemBars(p.thisObject);
                }
            });
            log("fullscreen hooks: ok");
        } catch (Throwable t) {
            log("fullscreen hook error: " + t);
        }

        // 9. Confirmation toast
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    TvSpoof.toastOnce((Application) p.thisObject, process);
                }
            });
        } catch (Throwable t) {
            log("toast hook error: " + t);
        }
    }
}
