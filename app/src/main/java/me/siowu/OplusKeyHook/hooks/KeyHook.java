package me.siowu.OplusKeyHook.hooks;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

public class KeyHook {

    private static final String TAG = "OplusKeyHook";
    private static final int ACTION_BUTTON_KEYCODE = 780;
    private static final long DOUBLE_CLICK_DELAY = 300;
    private static final long LONG_PRESS_TIME = 495;

    private final XposedModule module;
    private final SharedPreferences preferences;
    private long lastDownTime;
    private long lastUpTime;
    private int clickCount;
    private boolean isLongPress;

    public KeyHook(XposedModule module, SharedPreferences preferences) {
        this.module = module;
        this.preferences = preferences;
    }

    public void hook(ClassLoader classLoader) throws ReflectiveOperationException {
        Class<?> strategy = Class.forName(
                "com.android.server.policy.StrategyActionButtonKeyLaunchApp", false, classLoader);
        Method intercept = strategy.getDeclaredMethod("actionInterceptKeyBeforeQueueing",
                KeyEvent.class, int.class, int.class, boolean.class, boolean.class);
        module.hook(intercept).intercept(chain -> {
            KeyEvent event = (KeyEvent) chain.getArg(0);
            boolean down = (boolean) chain.getArg(3);
            boolean interactive = (boolean) chain.getArg(4);
            if (event.getKeyCode() == ACTION_BUTTON_KEYCODE
                    && (preferences.contains("single_type") || preferences.contains("double_type")
                    || preferences.contains("long_type"))
                    && handleKeyEvent(event, down, interactive, chain.getThisObject())) {
                return null;
            }
            return chain.proceed();
        });
    }

    private boolean handleKeyEvent(KeyEvent event, boolean down, boolean interactive, Object strategy) {
        long now = System.currentTimeMillis();
        if (event.getAction() == KeyEvent.ACTION_DOWN && down) {
            lastDownTime = now;
            isLongPress = false;
            new Thread(() -> {
                try {
                    Thread.sleep(LONG_PRESS_TIME);
                    if (lastUpTime < lastDownTime && !isLongPress) {
                        isLongPress = true;
                        log("触发长按事件");
                        handleClick("long_", interactive, strategy);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }).start();
            return true;
        }

        if (event.getAction() != KeyEvent.ACTION_UP || down) {
            return false;
        }
        lastUpTime = now;
        if (isLongPress) {
            return true;
        }
        clickCount++;
        if (clickCount == 2 && (now - lastDownTime) < DOUBLE_CLICK_DELAY) {
            log("触发双击事件");
            handleClick("double_", interactive, strategy);
            clickCount = 0;
            return true;
        }

        new Thread(() -> {
            try {
                Thread.sleep(DOUBLE_CLICK_DELAY);
                if (clickCount == 1 && !isLongPress) {
                    log("触发短按事件");
                    handleClick("single_", interactive, strategy);
                }
                clickCount = 0;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
        return true;
    }

    private void log(String message) {
        module.log(Log.INFO, TAG, message);
    }

    private static void callStrategyMethod(Object strategy, String name)
            throws ReflectiveOperationException {
        for (Class<?> type = strategy.getClass(); type != null; type = type.getSuperclass()) {
            Method method;
            try {
                method = type.getDeclaredMethod(name);
            } catch (NoSuchMethodException e) {
                continue;
            }
            method.setAccessible(true);
            method.invoke(strategy);
            return;
        }
        throw new NoSuchMethodException(name);
    }

    private static Context getSystemContext() throws ReflectiveOperationException {
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        return (Context) activityThread.getDeclaredMethod("currentApplication").invoke(null);
    }

    private void handleClick(String prefix, boolean interactive, Object strategy) {
        try {
            if (!interactive) {
                if (!preferences.getBoolean(prefix + "screen_off", true)) {
                    return;
                }
                callStrategyMethod(strategy, "wakeup");
            }
            doAction(prefix, strategy);
        } catch (ReflectiveOperationException | RuntimeException e) {
            module.log(Log.ERROR, TAG, "执行快捷键失败", e);
        }
    }

    private void doAction(String prefix, Object currentStrategy) throws ReflectiveOperationException {
        log("开始执行快捷键操作");
        if (preferences.getBoolean(prefix + "vibrate", true)) {
            log("根据配置需要震动反馈");
            callStrategyMethod(currentStrategy, "longPressStartVibrate");
        } else {
            log("根据配置不需要震动反馈");
        }
        String type = preferences.getString(prefix + "type", "");
        log("当前快捷键类型: " + type);
        switch (type) {
            case "无":
                log("不执行任何操作");
                break;
            case "常用功能":
                doCommonAction(prefix);
                break;
            case "自定义Activity":
                doCustomActivity(prefix);
                break;
            case "自定义UrlScheme":
                doCustomUrlScheme(prefix);
                break;
            case "执行小布快捷指令":
                doXiaobuShortcuts(prefix);
                break;
            case "自定义Shell命令":
                doCustomShell(prefix);
                break;
            default:
                log("未获取到配置");
                break;
        }
    }

    private void doCommonAction(String prefix) {
        int index = preferences.getInt(prefix + "common_index", 0);
        log("当前常用操作索引: " + index);
        switch (index) {
            case 0:
                startWechatActivity("launch_type_offline_wallet");
                break;
            case 1:
                startWechatActivity("launch_type_scan_qrcode");
                break;
            case 2:
                startSchemeAsBrowser("alipays://platformapi/startapp?saId=20000056");
                break;
            case 3:
                startSchemeAsBrowser("alipays://platformapi/startapp?saId=10000007");
                break;
            case 4:
                startFlashMemoryService();
                break;
            case 5:
                startActivity("com.oplus.aimemory", "com.oplus.aimemory.MainActivity");
                break;
        }
    }

    private void doCustomActivity(String prefix) {
        String activity = preferences.getString(prefix + "activity", "");
        String packageName = preferences.getString(prefix + "package", "");
        if (activity.isEmpty() || packageName.isEmpty()) {
            log("自定义Activity为空");
            return;
        }
        startActivity(packageName, activity);
    }

    private void doCustomUrlScheme(String prefix) {
        String scheme = preferences.getString(prefix + "url", "");
        if (scheme.isEmpty()) {
            log("自定义UrlScheme为空");
            return;
        }
        startSchemeAsBrowser(scheme);
    }

    private void doXiaobuShortcuts(String prefix) {
        String scheme = preferences.getString(prefix + "xiaobu_shortcuts", "");
        if (scheme.isEmpty()) {
            log("小布快捷指令ID为空");
            return;
        }
        log("小布快捷指令ID: " + scheme);
        executeXiaoBuShortcut(scheme, "");
    }


    //启动自定义Activity
    private void startActivity(String pkgName, String targetActivity) {
        try {
            // 1. 获取系统上下文（Hook系统进程可直接拿到）
            Context systemContext = getSystemContext();
            // 2. 构造启动微信的Intent
            Intent intent = new Intent();
            // 设置微信包名和目标Activity
            intent.setComponent(new ComponentName(pkgName, targetActivity));
            // 关键Flag：新建任务栈，避免和其他页面冲突
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

            // 3. 启动Activity（和负一屏的核心步骤完全一致）
            systemContext.startActivity(intent);
            log("成功启动指定Activity: " + targetActivity);
        } catch (Throwable t) {
            log("启动指定Activity失败: " + t.getMessage());
        }
    }

    //通过微信官方的分发接口打开微信的界面
    private void startWechatActivity(String targetActivity) {
        try {
            // 1. 获取系统上下文（ActivityThread.currentApplication() 返回 Application）
            Context systemContext = getSystemContext();
            if (systemContext == null) {
                log("startWechatPayCode: systemContext == null");
                return;
            }

            // 2. 构造 Intent —— 与负一屏发送的一致：action + target ShortCutDispatchActivity + extras
            Intent intent = new Intent();
            intent.setAction("com.tencent.mm.ui.ShortCutDispatchAction"); // 与日志与源码相符
            intent.setComponent(new ComponentName("com.tencent.mm", "com.tencent.mm.ui.ShortCutDispatchActivity"));
            intent.setPackage("com.tencent.mm"); // 限定发给微信
            // 关键 extras（来源反编译代码表明微信读取这些字段来分发）
            intent.putExtra("LauncherUI.Shortcut.LaunchType", targetActivity); // 付款码
            intent.putExtra("LauncherUI.From.Scaner.Shortcut", false);
            // 模拟系统启动行为
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

            // 3. 启动（以 systemContext 发起，确保调用者是系统）
            systemContext.startActivity(intent);
            log("startWechatPayCode: started ShortCutDispatchAction -> offline wallet");
        } catch (Throwable t) {
            log("startWechatPayCode: failed: " + t);
        }
    }

    //以系统上下文模拟浏览器打开任意 scheme
    private boolean startSchemeAsBrowser(String schemeUri) {
        try {
            // 获取系统 Application Context（必须在系统进程里调用才可靠）
            Context systemContext = getSystemContext();
            if (systemContext == null) {
                log("startSchemeAsBrowser: systemContext == null");
                return false;
            }

            // 构造 Intent：ACTION_VIEW + Uri + BROWSABLE 类别
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(android.net.Uri.parse(schemeUri));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            // 不设置 setPackage 或 setComponent，让系统解析哪个 app 处理 scheme
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

            // 启动
            systemContext.startActivity(intent);
            log("startSchemeAsBrowser: started scheme -> " + schemeUri);
            return true;
        } catch (Throwable t) {
            log("startSchemeAsBrowser: failed to start scheme: " + t);
            return false;
        }
    }

    private void executeXiaoBuShortcut(String tag, String widgetCode) {

        try {
            Context systemContext = getSystemContext();
            if (systemContext == null) {
                log("executeXiaoBuShortcut: systemContext == null");
                return;
            }
            Uri uri = Uri.parse("content://com.coloros.shortcuts.basecard.provider.FunctionSpecProvider");

            Bundle params = new Bundle();
            params.putString("tag", tag);
            params.putString("widgetCode", widgetCode);

            // method = execute_one_shortcut
            Bundle result = systemContext.getContentResolver().call(
                    uri,
                    "execute_one_shortcut",
                    null,
                    params
            );

            Log.d("MyApp", "execute_one_shortcut result = " + result);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void startFlashMemoryService() {
        try {
            // 获取系统上下文
            Context systemContext = getSystemContext();

            if (systemContext == null) {
                log("triggerFlashMemoryService: systemContext is null");
                return;
            }

            // 构造Intent
            Intent intent = new Intent();
            intent.setPackage("com.coloros.colordirectservice");
            intent.putExtra("triggerType", 1);
            intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);

            // 兼容低版本系统
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                systemContext.startForegroundService(intent);
            } else {
                systemContext.startService(intent);
            }

            log("成功触发一键闪记服务");
        } catch (Throwable t) {
            log("triggerFlashMemoryService error: " + t.getMessage());
        }
    }

    private void doCustomShell(String prefix) {
        String cmd = preferences.getString(prefix + "shell", "");
        if (cmd.isEmpty()) {
            log("自定义Shell为空");
            return;
        }

        try {
            // 获取系统上下文
            Context systemContext = getSystemContext();

            if (systemContext == null) {
                log("systemContext 为 null，无法发送广播");
                return;
            }

            Intent intent = new Intent(LauncherHook.ACTION_RUN_SHELL)
                    .setPackage(LauncherHook.PACKAGE_NAME)
                    .putExtra(LauncherHook.EXTRA_COMMAND, cmd);
            systemContext.sendBroadcast(intent);

        } catch (Throwable t) {
            log("发送广播失败: " + Log.getStackTraceString(t));
        }
    }

}
