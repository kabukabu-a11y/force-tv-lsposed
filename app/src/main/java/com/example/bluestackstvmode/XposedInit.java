package com.example.bluestackstvmode;

import android.app.Application;
import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class XposedInit implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) throws Throwable {
        XposedBridge.log("BlueStacks TV Mode injecting into: " + lpparam.packageName);

        // 1. Toast Notification Hook (Fires right as the app finishes inflating its context)
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    final Application app = (Application) param.thisObject;

                    // Safely run on the main UI thread to prevent layout thread crashes
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            CharSequence appName = app.getPackageManager().getApplicationLabel(app.getApplicationInfo());
                            Toast.makeText(app, "TV Mode Activated for " + appName, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Notification toast hook error: " + t.getMessage());
        }

        // 2. Android 11+ Field - Safely wrapped so it won't crash on Android Pie (API 28)
        try {
            XposedHelpers.setStaticObjectField(Build.class, "CHARACTERISTICS", "tv");
        } catch (Throwable t) {
            XposedBridge.log("Skipping Build.CHARACTERISTICS (Not supported on Pie)");
        }

        // 3. Intercept SystemProperties.get() matching "ro.build.characteristics"
        try {
            Class<?> systemProperties = XposedHelpers.findClass("android.os.SystemProperties", lpparam.classLoader);
            XC_MethodHook propHook = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if ("ro.build.characteristics".equals(param.args[0])) {
                        param.setResult("tv");
                    }
                }
            };
            XposedHelpers.findAndHookMethod(systemProperties, "get", String.class, propHook);
            XposedHelpers.findAndHookMethod(systemProperties, "get", String.class, String.class, propHook);
        } catch (Throwable t) {
            XposedBridge.log("SystemProperties hook error: " + t.getMessage());
        }

        // 4. Intercept UiModeManager system configuration service calls
        try {
            XposedHelpers.findAndHookMethod(UiModeManager.class, "getCurrentModeType", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    param.setResult(Configuration.UI_MODE_TYPE_TELEVISION);
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("UiModeManager hook error: " + t.getMessage());
        }

        // 5. Override active configuration layout blocks
        try {
            XposedHelpers.findAndHookMethod(Resources.class, "getConfiguration", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Configuration config = (Configuration) param.getResult();
                    if (config != null) {
                        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_TYPE_MASK) | Configuration.UI_MODE_TYPE_TELEVISION;
                        config.touchscreen = Configuration.TOUCHSCREEN_NOTOUCH;
                        config.navigation = Configuration.NAVIGATION_DPAD;
                        param.setResult(config);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("Resources Configuration hook error: " + t.getMessage());
        }

        // 6. Spoof System Package Manager features
        try {
            Class<?> packageManagerClass = XposedHelpers.findClass("android.app.ApplicationPackageManager", lpparam.classLoader);
            XposedHelpers.findAndHookMethod(packageManagerClass, "hasSystemFeature", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    String featureName = (String) param.args[0];
                    if ("android.software.leanback".equals(featureName) ||
                            "android.software.leanback_only".equals(featureName) ||
                            "android.hardware.type.television".equals(featureName)) {
                        param.setResult(true);
                    }
                    if ("android.hardware.touchscreen".equals(featureName)) {
                        param.setResult(false);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("PackageManager hook error: " + t.getMessage());
        }
    }
}
