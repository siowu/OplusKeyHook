package me.siowu.OplusKeyHook.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

public final class LegacyConfig {
    private LegacyConfig() {
    }

    public static boolean importInstalledConfig(Context context, SharedPreferences preferences)
            throws IOException, XmlPullParserException, InterruptedException {
        File appConfig = new File(context.getDataDir(), "shared_prefs/key_action.xml");
        if (appConfig.canRead()) {
            try (InputStream input = new FileInputStream(appConfig)) {
                return importXml(input, preferences);
            }
        }

        String command = "app_uid=" + android.os.Process.myUid() + "\n"
                + "app_package='" + context.getPackageName() + "'\n"
                + """
                  newest=
                  for file in /data/misc/*/prefs*/"$app_package"/key_action.xml \\
                              /data/misc/apexdata/*/prefs*/"$app_package"/key_action.xml; do
                      [ -f "$file" ] && [ "$(stat -c '%u' "$file")" = "$app_uid" ] || continue
                      if [ -z "$newest" ] || [ "$file" -nt "$newest" ]; then
                          newest=$file
                      fi
                  done
                  [ -n "$newest" ] && cat "$newest"
                  """;
        Process root = new ProcessBuilder("su", "-c", command)
                .redirectError(ProcessBuilder.Redirect.to(new File("/dev/null")))
                .start();
        try (InputStream input = root.getInputStream()) {
            SharedPreferences.Editor editor = readXml(input, preferences);
            return root.waitFor() == 0 && editor != null && editor.commit();
        } finally {
            root.destroy();
        }
    }

    public static boolean importXml(InputStream input, SharedPreferences preferences)
            throws IOException, XmlPullParserException {
        SharedPreferences.Editor editor = readXml(input, preferences);
        return editor != null && editor.commit();
    }

    private static SharedPreferences.Editor readXml(InputStream input, SharedPreferences preferences)
            throws IOException, XmlPullParserException {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(input, null);
        parser.nextTag();
        parser.require(XmlPullParser.START_TAG, null, "map");

        SharedPreferences.Editor editor = preferences.edit();
        boolean foundSetting = false;
        for (int event = parser.next(); event != XmlPullParser.END_DOCUMENT; event = parser.next()) {
            if (event != XmlPullParser.START_TAG || parser.getDepth() != 2) {
                continue;
            }
            String key = parser.getAttributeValue(null, "name");
            if (key == null || !(key.startsWith("single_") || key.startsWith("double_")
                    || key.startsWith("long_"))) {
                continue;
            }
            String suffix = key.substring(key.indexOf('_') + 1);
            switch (suffix) {
                case "type":
                case "package":
                case "activity":
                case "url":
                case "xiaobu_shortcuts":
                case "shell":
                    parser.require(XmlPullParser.START_TAG, null, "string");
                    editor.putString(key, parser.nextText());
                    break;
                case "common_index":
                    parser.require(XmlPullParser.START_TAG, null, "int");
                    int index = Integer.parseInt(parser.getAttributeValue(null, "value"));
                    if (index < 0) {
                        throw new IOException("Invalid common action index: " + key);
                    }
                    editor.putInt(key, index);
                    break;
                case "screen_off":
                case "vibrate":
                    parser.require(XmlPullParser.START_TAG, null, "boolean");
                    String value = parser.getAttributeValue(null, "value");
                    if (!"true".equals(value) && !"false".equals(value)) {
                        throw new IOException("Invalid boolean setting: " + key);
                    }
                    editor.putBoolean(key, Boolean.parseBoolean(value));
                    break;
                default:
                    continue;
            }
            foundSetting = true;
        }
        return foundSetting ? editor : null;
    }
}
