package me.siowu.OplusKeyHook.hooks;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

public class ShortcutsHook {

    private static final String TAG = "ShortcutsHook";

    private static Context mContext = null;

    public void hook(XposedModule module, ClassLoader classLoader) {
        try {
            // 直接 hook 指定的 MainActivity
            Class<?> mainActivityClass = Class.forName(
                    "com.coloros.shortcuts.ui.MainActivity",
                    false,
                    classLoader
            );
            Method onCreateMethod = mainActivityClass.getDeclaredMethod("onCreate", Bundle.class);

            module.hook(onCreateMethod).intercept(chain -> {
                Object result = chain.proceed();
                mContext = (Context) chain.getThisObject();
                module.log(Log.INFO, TAG, "Successfully obtained Context from MainActivity");
                return result;
            });

            // 目标类 = k8.a
            Class<?> targetClass = Class.forName("k8.a", false, classLoader);
            Class<?> shortcutClass = Class.forName(
                    "com.coloros.shortcuts.framework.db.entity.Shortcut",
                    false,
                    classLoader
            );

            // 目标方法 = i(Shortcut shortcut, boolean z, int i)
            Method targetMethod = targetClass.getDeclaredMethod(
                    "i",
                    shortcutClass,
                    boolean.class,
                    int.class
            );

            module.hook(targetMethod).intercept(chain -> {
                Object shortcutObj = chain.getArg(0);

                if (shortcutObj != null) {
                    try {
                        Field tagField = shortcutClass.getDeclaredField("tag");
                        tagField.setAccessible(true);
                        String tag = (String) tagField.get(shortcutObj);

                        Field desField = shortcutClass.getDeclaredField("des");
                        desField.setAccessible(true);
                        String des = (String) desField.get(shortcutObj);

                        module.log(Log.INFO, TAG, "成功获取到快捷方式信息 DES: " + des);
                        module.log(Log.INFO, TAG, "成功获取到快捷方式信息 ID: " + tag);

                        // 复制到剪贴板并显示Toast
                        if (tag != null) {
                            copyToClipboardAndToast(tag, module);
                        } else {
                            module.log(Log.WARN, TAG, "快捷方式ID为空");
                        }
                    } catch (Throwable e) {
                        module.log(Log.ERROR, TAG, "failed to read shortcut tag", e);
                    }
                } else {
                    module.log(Log.WARN, TAG, "shortcut is null");
                }

                return chain.proceed();
            });
        } catch (Throwable t) {
            module.log(Log.ERROR, TAG, "ShortcutsHook failed", t);
        }
    }

    private void copyToClipboardAndToast(final String tag, final XposedModule module) {
        if (mContext == null) {
            module.log(Log.WARN, TAG, "Context is still null, cannot copy to clipboard");
            return;
        }

        try {
            // 确保在UI线程中执行
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    try {
                        // 复制到剪贴板
                        ClipboardManager clipboard = (ClipboardManager) mContext.getSystemService(Context.CLIPBOARD_SERVICE);
                        ClipData clip = ClipData.newPlainText("Shortcut Tag", tag);
                        clipboard.setPrimaryClip(clip);

                        // 显示Toast
                        String toastMessage = "快捷方式ID已复制到剪贴板";
                        Toast.makeText(mContext, toastMessage, Toast.LENGTH_LONG).show();

                        module.log(Log.INFO, TAG, "快捷方式ID复制成功");
                    } catch (Throwable e) {
                        module.log(Log.ERROR, TAG, "快捷方式ID复制失败", e);
                    }
                }
            });
        } catch (Throwable e) {
            module.log(Log.ERROR, TAG, "Error setting up clipboard operation", e);
        }
    }
}
