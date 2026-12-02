package me.siowu.OplusKeyHook;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.*;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;

import me.siowu.OplusKeyHook.utils.LegacyConfig;
import me.siowu.OplusKeyHook.utils.SPUtils;

public class MainActivity extends AppCompatActivity {

    private Spinner spinnerGesture, spinnerType, spinnerCommon;
    private EditText editPackage, editActivity, editUrlScheme, editxiaobuShortcuts, editShell;
    private LinearLayout layoutCommon, layoutCustomActivity, layoutUrlScheme, layoutxiaobuShortcuts, layoutShell;
    private Button btnSave, btnImport, btnImportBackup, btnDonate;
    private TextView serviceStatus;
    private CheckBox checkboxVibrate, checkboxExecuteWhenScreenOff;
    private boolean importing;

    private final ActivityResultLauncher<String[]> selectLegacyConfig =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    confirmBackupImport(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        spinnerGesture = findViewById(R.id.spinnerGesture); // ⬅ 新增手势选择控件
        spinnerType = findViewById(R.id.spinnerType);
        spinnerCommon = findViewById(R.id.spinnerCommon);
        editPackage = findViewById(R.id.editPackage);
        editActivity = findViewById(R.id.editActivity);
        editUrlScheme = findViewById(R.id.editUrlScheme);
        editxiaobuShortcuts = findViewById(R.id.editxiaobuShortcuts);
        editShell = findViewById(R.id.editShell);
        layoutCommon = findViewById(R.id.layoutCommon);
        layoutCustomActivity = findViewById(R.id.layoutCustomActivity);
        layoutUrlScheme = findViewById(R.id.layoutUrlScheme);
        layoutxiaobuShortcuts = findViewById(R.id.layoutxiaobuShortcuts);
        layoutShell = findViewById(R.id.layoutShell);
        checkboxVibrate = findViewById(R.id.checkboxVibrate);
        checkboxExecuteWhenScreenOff = findViewById(R.id.checkboxExecuteWhenScreenOff);
        btnSave = findViewById(R.id.btnSave);
        btnImport = findViewById(R.id.btnImport);
        btnImportBackup = findViewById(R.id.btnImportBackup);
        serviceStatus = findViewById(R.id.serviceStatus);
        btnDonate = findViewById(R.id.btnDonate);

        // 手势选择
        ArrayAdapter<String> adapterGesture = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item,
                new String[]{"短按", "双击", "长按"}
        );
        adapterGesture.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGesture.setAdapter(adapterGesture);

        // 类型选择
        ArrayAdapter<String> adapterType = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item,
                new String[]{"无", "常用功能", "执行小布快捷指令", "自定义Activity", "自定义UrlScheme", "自定义Shell命令"}
        );
        adapterType.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(adapterType);

        ArrayAdapter<String> adapterCommon = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item,
                new String[]{"微信付款码", "微信扫一扫", "支付宝付款码", "支付宝扫一扫", "一键闪记", "小布记忆"}
        );
        adapterCommon.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCommon.setAdapter(adapterCommon);

        // 当选择不同手势时加载不同配置
        spinnerGesture.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                loadGestureConfig(pos);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spinnerType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int pos, long id) {
                updateLayout(pos);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        btnSave.setOnClickListener(v -> saveConfig());
        btnImport.setOnClickListener(v -> importFromDevice());
        btnImportBackup.setOnClickListener(v -> selectBackup());
        btnDonate.setOnClickListener(v -> showDonateDialog());

        loadGestureConfig(0); // 默认加载【短按】
    }

    @Override
    protected void onStart() {
        super.onStart();
        SPUtils.observeConnection(this::refreshConnection);
    }

    @Override
    protected void onStop() {
        SPUtils.observeConnection(null);
        super.onStop();
    }

    private void refreshConnection() {
        boolean connected = SPUtils.getPreferences() != null;
        updateActionButtons(connected);
        serviceStatus.setVisibility(connected ? View.GONE : View.VISIBLE);
        if (connected) {
            loadGestureConfig(spinnerGesture.getSelectedItemPosition());
        }
    }

    private void updateActionButtons(boolean connected) {
        btnSave.setEnabled(connected && !importing);
        btnImport.setEnabled(connected && !importing);
        btnImportBackup.setEnabled(connected && !importing);
        btnImport.setText(importing ? R.string.import_legacy_progress : R.string.import_legacy);
    }

    private void loadGestureConfig(int gesture) {
        SharedPreferences preferences = SPUtils.getPreferences();
        if (preferences == null) {
            return;
        }
        String prefix = getPrefix(gesture);

        spinnerType.setSelection(getTypeIndex(preferences.getString(prefix + "type", "无")));
        spinnerCommon.setSelection(preferences.getInt(prefix + "common_index", 0));

        editPackage.setText(preferences.getString(prefix + "package", ""));
        editActivity.setText(preferences.getString(prefix + "activity", ""));
        editUrlScheme.setText(preferences.getString(prefix + "url", ""));
        editxiaobuShortcuts.setText(preferences.getString(prefix + "xiaobu_shortcuts", ""));
        editShell.setText(preferences.getString(prefix + "shell", ""));

        checkboxVibrate.setChecked(preferences.getBoolean(prefix + "vibrate", true));
        checkboxExecuteWhenScreenOff.setChecked(preferences.getBoolean(prefix + "screen_off", true));

        updateLayout(spinnerType.getSelectedItemPosition());
    }

    private void saveConfig() {
        SharedPreferences preferences = SPUtils.getPreferences();
        if (preferences == null) {
            return;
        }
        String prefix = getPrefix(spinnerGesture.getSelectedItemPosition());
        String type = (String) spinnerType.getSelectedItem();

        boolean saved = preferences.edit()
                .putString(prefix + "type", type)
                .putInt(prefix + "common_index", spinnerCommon.getSelectedItemPosition())
                .putString(prefix + "package", editPackage.getText().toString().trim())
                .putString(prefix + "activity", editActivity.getText().toString().trim())
                .putString(prefix + "url", editUrlScheme.getText().toString().trim())
                .putString(prefix + "xiaobu_shortcuts", editxiaobuShortcuts.getText().toString().trim())
                .putString(prefix + "shell", editShell.getText().toString().trim())
                .putBoolean(prefix + "vibrate", checkboxVibrate.isChecked())
                .putBoolean(prefix + "screen_off", checkboxExecuteWhenScreenOff.isChecked())
                .commit();
        Toast.makeText(this, saved ? R.string.settings_saved : R.string.settings_save_failed,
                Toast.LENGTH_SHORT).show();

        if (saved && "自定义Shell命令".equals(type)) {
            showShellPermissionDialog();
        }
    }

    private void importFromDevice() {
        SharedPreferences preferences = SPUtils.getPreferences();
        if (preferences == null) {
            return;
        }
        if (preferences.getAll().isEmpty()) {
            importLegacy(null);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.import_legacy)
                .setMessage(R.string.import_legacy_overwrite)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> importLegacy(null))
                .show();
    }

    private void selectBackup() {
        selectLegacyConfig.launch(new String[]{"application/xml", "text/xml", "application/octet-stream"});
    }

    private void confirmBackupImport(Uri uri) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.import_legacy_backup)
                .setMessage(R.string.import_legacy_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> importLegacy(uri))
                .show();
    }

    private void importLegacy(Uri backup) {
        if (importing) {
            return;
        }
        SharedPreferences preferences = SPUtils.getPreferences();
        if (preferences == null) {
            Toast.makeText(this, R.string.settings_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        importing = true;
        updateActionButtons(true);
        new Thread(() -> {
            boolean imported = readLegacyConfig(backup, preferences);
            runOnUiThread(() -> finishImport(imported, backup == null));
        }, "OplusKeyHook-legacy-import").start();
    }

    private boolean readLegacyConfig(Uri backup, SharedPreferences preferences) {
        try {
            if (backup == null) {
                return LegacyConfig.importInstalledConfig(getApplicationContext(), preferences);
            }
            try (InputStream input = getContentResolver().openInputStream(backup)) {
                return input != null && LegacyConfig.importXml(input, preferences);
            }
        } catch (IOException | XmlPullParserException | RuntimeException e) {
            Log.w("OplusKeyHook", "Unable to import legacy preferences: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private void finishImport(boolean imported, boolean fromDevice) {
        importing = false;
        if (isFinishing() || isDestroyed()) {
            return;
        }
        updateActionButtons(SPUtils.getPreferences() != null);
        if (imported) {
            loadGestureConfig(spinnerGesture.getSelectedItemPosition());
            Toast.makeText(this, R.string.import_legacy_success, Toast.LENGTH_SHORT).show();
        } else if (fromDevice) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.import_legacy_auto_failed)
                    .setMessage(R.string.import_legacy_auto_failed_hint)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.import_legacy_backup, (dialog, which) -> selectBackup())
                    .show();
        } else {
            Toast.makeText(this, R.string.import_legacy_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private String getPrefix(int gesture) {
        switch (gesture) {
            case 0:
                return "single_"; // 短按
            case 1:
                return "double_"; // 双击
            case 2:
                return "long_";   // 长按
        }
        return "single_";
    }

    private int getTypeIndex(String type) {
        switch (type) {
            case "无":
                return 0;
            case "常用功能":
                return 1;
            case "执行小布快捷指令":
                return 2;
            case "自定义Activity":
                return 3;
            case "自定义UrlScheme":
                return 4;
            case "自定义Shell命令":
                return 5;
            default:
                return 0;
        }
    }

    private void updateLayout(int pos) {
        layoutCommon.setVisibility(View.GONE);
        layoutCustomActivity.setVisibility(View.GONE);
        layoutUrlScheme.setVisibility(View.GONE);
        layoutxiaobuShortcuts.setVisibility(View.GONE);
        layoutShell.setVisibility(View.GONE);

        switch (pos) {
            case 1:
                layoutCommon.setVisibility(View.VISIBLE);
                break;
            case 2:
                layoutxiaobuShortcuts.setVisibility(View.VISIBLE);
                break;
            case 3:
                layoutCustomActivity.setVisibility(View.VISIBLE);
                break;
            case 4:
                layoutUrlScheme.setVisibility(View.VISIBLE);
                break;
            case 5:
                layoutShell.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void showShellPermissionDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.shell_permission)
                .setMessage(R.string.shell_permission_message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void showDonateDialog() {
        ImageView imageView = new ImageView(this);
        try {
            java.io.InputStream is = getAssets().open("wechat.png");
            Drawable drawable = Drawable.createFromStream(is, null);
            imageView.setImageDrawable(drawable);
            is.close();
        } catch (Exception e) {
            Log.e("OplusKeyHook", "加载微信付款码图片失败: " + e.getMessage());
            return;
        }
        int dp240 = (int) (240 * getResources().getDisplayMetrics().density);
        imageView.setLayoutParams(new LinearLayout.LayoutParams(dp240, dp240));

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(
                (int) (32 * getResources().getDisplayMetrics().density),
                (int) (24 * getResources().getDisplayMetrics().density),
                (int) (32 * getResources().getDisplayMetrics().density),
                0
        );
        layout.addView(imageView);

        new AlertDialog.Builder(this)
                .setTitle("投喂我~")
                .setView(layout)
                .setPositiveButton("关闭", null)
                .show();
    }

}
