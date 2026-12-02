package me.siowu.OplusKeyHook.hooks;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

public class LauncherHook {
    private static final String TAG = "OplusKeyHook";
    public static final String PACKAGE_NAME = "com.android.launcher";
    static final String ACTION_RUN_SHELL = "me.siowu.OplusKeyHook.RUN_SHELL";
    static final String EXTRA_COMMAND = "cmd";
    // Only privileged senders may reach the launcher's root command receiver.
    private static final String SENDER_PERMISSION = "android.permission.DEVICE_POWER";

    private final XposedModule module;
    private boolean registered;

    public LauncherHook(XposedModule module) {
        this.module = module;
    }

    public void hook(ClassLoader classLoader) throws ReflectiveOperationException {
        Class<?> launcherApplication = Class.forName(
                "com.android.common.LauncherApplication", false, classLoader);
        Method onCreate = launcherApplication.getDeclaredMethod("onCreate");
        module.hook(onCreate).intercept(chain -> {
            Object result = chain.proceed();
            if (!registered) {
                registerShellReceiver((Application) chain.getThisObject());
                registered = true;
            }
            return result;
        });
    }

    private void registerShellReceiver(Context context) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                String command = intent.getStringExtra(EXTRA_COMMAND);
                if (command != null && !command.isEmpty()) {
                    new Thread(() -> execShell(command), "OplusKeyHook-shell").start();
                }
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_RUN_SHELL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, SENDER_PERMISSION, null,
                    Context.RECEIVER_EXPORTED);
        } else {
            context.registerReceiver(receiver, filter, SENDER_PERMISSION, null);
        }
        module.log(Log.INFO, TAG, "已在系统桌面注册 Shell 命令接收器");
    }

    private void execShell(String command) {
        Process process = null;
        try {
            process = new ProcessBuilder("su").redirectErrorStream(true).start();
            try (OutputStreamWriter input = new OutputStreamWriter(process.getOutputStream())) {
                input.write(command);
                input.write("\nexit\n");
            }
            try (BufferedReader output = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                while (output.readLine() != null) {
                    // Drain stdout and stderr while the process runs.
                }
            }
            module.log(Log.INFO, TAG, "命令执行结束 exit=" + process.waitFor());
        } catch (IOException e) {
            module.log(Log.ERROR, TAG, "Shell 执行异常", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }
}
