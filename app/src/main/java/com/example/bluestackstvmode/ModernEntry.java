package com.example.bluestackstvmode;

import android.app.Activity;
import android.app.Application;
import android.app.UiModeManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.Log;

import androidx.annotation.NonNull;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

/**
 * Modern entry (libxposed API 101/102): Vector 2.1+ and LSPosed 2.x,
 * which is what runs on Android 17.
 */
public class ModernEntry extends XposedModule {

    private String processName;

    private void info(String msg) {
        log(Log.INFO, TvSpoof.TAG, msg);
    }

    private void warn(String msg, Throwable t) {
        log(Log.WARN, TvSpoof.TAG, msg, t);
    }

    @Override
    public void onModuleLoaded(@NonNull ModuleLoadedParam param) {
        processName = param.getProcessName();
    }

    @Override
    public void onPackageLoaded(@NonNull PackageLoadedParam param) {
        if (!param.isFirstPackage()) return;
        if (!TvSpoof.claim()) return;
        info("injecting into " + param.getPackageName() + " (" + processName + ") via "
                + getFrameworkName() + " " + getFrameworkVersion() + ", API " + getApiVersion());

        // 1. Build.CHARACTERISTICS (Android 17-safe attempt)
        info("Build.CHARACTERISTICS: " + TvSpoof.setBuildCharacteristics());

        // 2. SystemProperties.get(...)
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            for (Method m : new Method[]{
                    sp.getDeclaredMethod("get", String.class),
                    sp.getDeclaredMethod("get", String.class, String.class)}) {
                hook(m).intercept(chain -> {
                    String v = TvSpoof.spoofProp(chain.getArg(0));
                    return v != null ? v : chain.proceed();
                });
            }
        } catch (Throwable t) {
            warn("SystemProperties hook error", t);
        }

        // 3. UiModeManager.getCurrentModeType()
        try {
            hook(UiModeManager.class.getDeclaredMethod("getCurrentModeType"))
                    .intercept(chain -> Configuration.UI_MODE_TYPE_TELEVISION);
        } catch (Throwable t) {
            warn("UiModeManager hook error", t);
        }

        // 4. ResourcesImpl.updateConfiguration (resource selection)
        try {
            Class<?> impl = Class.forName("android.content.res.ResourcesImpl");
            int n = 0;
            for (Method m : impl.getDeclaredMethods()) {
                if (!m.getName().equals("updateConfiguration")) continue;
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length == 0 || pt[0] != Configuration.class) continue;
                hook(m).intercept(chain -> {
                    Object cfg = chain.getArg(0);
                    if (cfg == null) return chain.proceed();
                    Object[] args = chain.getArgs().toArray();
                    args[0] = TvSpoof.patchedCopy((Configuration) cfg);
                    return chain.proceed(args);
                });
                n++;
            }
            info("ResourcesImpl.updateConfiguration hooks: " + n);
        } catch (Throwable t) {
            warn("ResourcesImpl hook error", t);
        }

        // 5. Resources.getConfiguration() (safety net)
        try {
            hook(Resources.class.getDeclaredMethod("getConfiguration")).intercept(chain -> {
                Object r = chain.proceed();
                TvSpoof.patchInPlace((Configuration) r);
                return r;
            });
        } catch (Throwable t) {
            warn("Resources hook error", t);
        }

        // 6. PackageManager features
        try {
            Class<?> apm = Class.forName("android.app.ApplicationPackageManager");
            for (Method m : new Method[]{
                    apm.getDeclaredMethod("hasSystemFeature", String.class),
                    apm.getDeclaredMethod("hasSystemFeature", String.class, int.class)}) {
                hook(m).intercept(chain -> {
                    Boolean v = TvSpoof.spoofFeature(chain.getArg(0));
                    return v != null ? v : chain.proceed();
                });
            }
        } catch (Throwable t) {
            warn("PackageManager hook error", t);
        }

        // 7. No default focus highlight (as on real TV builds)
        try {
            Method m = TvSpoof.focusHighlightMethod();
            if (m != null) {
                hook(m).intercept(chain -> Boolean.FALSE);
                info("focus highlight hook: ok");
            } else {
                info("focus highlight hook: method not found");
            }
        } catch (Throwable t) {
            warn("focus highlight hook error", t);
        }

        // 8. Fullscreen: hide the status bar and navigation bar (TVs have none)
        try {
            hook(Activity.class.getDeclaredMethod("onResume")).intercept(chain -> {
                Object r = chain.proceed();
                TvSpoof.hideSystemBars(chain.getThisObject());
                return r;
            });
            hook(Activity.class.getDeclaredMethod("onWindowFocusChanged", boolean.class)).intercept(chain -> {
                Object r = chain.proceed();
                if (Boolean.TRUE.equals(chain.getArg(0))) TvSpoof.hideSystemBars(chain.getThisObject());
                return r;
            });
            info("fullscreen hooks: ok");
        } catch (Throwable t) {
            warn("fullscreen hook error", t);
        }

        // 9. Confirmation toast
        try {
            hook(Application.class.getDeclaredMethod("onCreate")).intercept(chain -> {
                Object r = chain.proceed();
                TvSpoof.toastOnce((Application) chain.getThisObject(), processName);
                return r;
            });
        } catch (Throwable t) {
            warn("toast hook error", t);
        }
    }
}
