package me.siowu.OplusKeyHook.utils;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class SPUtils {
    public static final String GROUP = "key_action";

    private static boolean initialized;
    private static XposedService service;
    private static SharedPreferences preferences;
    private static Runnable onConnectionChanged;

    private SPUtils() {
    }

    // The activity and service callbacks use the main thread to share connection state.
    public static void observeConnection(Runnable listener) {
        onConnectionChanged = listener;
        if (!initialized) {
            initialized = true;
            Handler main = new Handler(Looper.getMainLooper());
            XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
                @Override
                public void onServiceBind(XposedService connected) {
                    main.post(() -> connect(connected));
                }

                @Override
                public void onServiceDied(XposedService disconnected) {
                    main.post(() -> {
                        if (service == disconnected) {
                            service = null;
                            preferences = null;
                            notifyConnectionChanged();
                        }
                    });
                }
            });
        }
        notifyConnectionChanged();
    }

    public static SharedPreferences getPreferences() {
        return preferences;
    }

    private static void connect(XposedService connected) {
        try {
            preferences = connected.getRemotePreferences(GROUP);
            service = connected;
            notifyConnectionChanged();
        } catch (XposedService.ServiceException e) {
            Log.e("OplusKeyHook", "Unable to read remote preferences", e);
        }
    }

    private static void notifyConnectionChanged() {
        if (onConnectionChanged != null) {
            onConnectionChanged.run();
        }
    }
}
