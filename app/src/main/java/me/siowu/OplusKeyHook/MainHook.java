package me.siowu.OplusKeyHook;

import android.util.Log;

import io.github.libxposed.api.XposedModule;
import me.siowu.OplusKeyHook.hooks.KeyHook;
import me.siowu.OplusKeyHook.hooks.LauncherHook;
import me.siowu.OplusKeyHook.hooks.ShortcutsHook;
import me.siowu.OplusKeyHook.utils.SPUtils;

public class MainHook extends XposedModule {
    @Override
    public void onSystemServerStarting(SystemServerStartingParam param) {
        try {
            new KeyHook(this, getRemotePreferences(SPUtils.GROUP)).hook(param.getClassLoader());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log(Log.ERROR, "OplusKeyHook", "Unable to hook the ColorOS action button", e);
        }
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage()) {
            return;
        }
        try {
            switch (param.getPackageName()) {
                case LauncherHook.PACKAGE_NAME:
                    new LauncherHook(this).hook(param.getClassLoader());
                    break;
                case "com.coloros.shortcuts":
                    new ShortcutsHook().hook(this, param.getClassLoader());
                    break;
                default:
                    break;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log(Log.ERROR, "OplusKeyHook", "Unable to hook " + param.getPackageName(), e);
        }
    }
}
