package io.github.error0327.rokidsettings;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.location.LocationManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.text.format.Formatter;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** App-owned pages in the order shown by the Rokid firmware. No service is needed to read them. */
final class GlassesMenu {
    static final String ROOT = "Settings";
    static final String SEARCH = "Search settings";
    static final String RESULTS = "Search results";
    static final String ORIGINAL = "All Android settings";
    static final String ADB_WIFI_ENABLED = "adb_wifi_enabled";
    record Row(String title, String summary, String icon, String target, String key, String parent) {}

    private final Map<String, List<Row>> pages = new LinkedHashMap<>();

    GlassesMenu(Context context) {
        try (InputStream file = context.getAssets().open("settings-menu.json");
             BufferedReader reader = new BufferedReader(new InputStreamReader(file, StandardCharsets.UTF_8))) {
            StringBuilder dataText = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) dataText.append(line);
            JSONObject catalog = new JSONObject(dataText.toString());
            for (var keys = catalog.keys(); keys.hasNext();) {
                String page = keys.next();
                JSONArray data = catalog.getJSONArray(page);
                List<Row> rows = new ArrayList<>();
                for (int i = 0; i < data.length(); i++) {
                    JSONObject row = data.getJSONObject(i);
                    rows.add(new Row(row.getString("title"), row.optString("summary"), row.optString("icon"),
                            row.optString("target"), row.optString("key"), page));
                }
                pages.put(page, List.copyOf(rows));
            }
        } catch (IOException | JSONException invalidMenu) {
            throw new IllegalStateException("Cannot load Settings menu", invalidMenu);
        }
    }

    boolean hasPage(String title) { return pages.containsKey(title); }

    Row parentOf(Row row) {
        for (Row category : pages.get(ROOT)) {
            if (category.title().equals(row.parent())) return category;
        }
        return null;
    }

    private static String searchText(String text) {
        return text.toLowerCase(Locale.ROOT).replace('\u2011', '-').replace("wi-fi", "wifi");
    }

    List<Row> rows(String page, String query) {
        if (!RESULTS.equals(page)) return pages.getOrDefault(page, List.of());
        String match = searchText(query.trim());
        List<Row> matches = new ArrayList<>();
        for (List<Row> group : pages.values()) {
            for (Row row : group) {
                if (SEARCH.equals(row.title())) continue;
                String title = searchText(row.title());
                if (title.equals(match)) matches.add(0, row);
                else if (title.contains(match) || searchText(row.summary()).contains(match)) matches.add(row);
            }
        }
        return matches;
    }

    private static String debuggingStatus(Context context, String setting) {
        try {
            return switch (Settings.Global.getInt(context.getContentResolver(), setting, -1)) {
                case 1 -> "ON";
                case 0 -> "OFF";
                default -> "Status unavailable";
            };
        } catch (SecurityException restricted) {
            return "Status unavailable";
        }
    }

    String summary(Context context, Row row) {
        if ("toggle_adb_wireless".equals(row.key())) return debuggingStatus(context, ADB_WIFI_ENABLED);
        if ("enable_adb".equals(row.key())) return debuggingStatus(context, Settings.Global.ADB_ENABLED);
        if (!ROOT.equals(row.parent())) return row.summary();
        return switch (row.title()) {
            case "Battery" -> {
                Intent status = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int level = status == null ? -1 : status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = status == null ? -1 : status.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                yield level >= 0 && scale > 0 ? Math.round(100f * level / scale) + "%" : row.summary();
            }
            case "Storage" -> {
                StatFs disk = new StatFs(Environment.getDataDirectory().getPath());
                long free = disk.getAvailableBytes(), total = disk.getTotalBytes();
                yield total > 0 ? Math.round(100.0 * (total - free) / total) + "% used - "
                        + Formatter.formatFileSize(context, free) + " free" : row.summary();
            }
            case "Location" -> context.getSystemService(LocationManager.class).isLocationEnabled() ? "On" : "Off";
            case "About phone" -> {
                String name = Settings.Global.getString(context.getContentResolver(), Settings.Global.DEVICE_NAME);
                yield name == null || name.trim().isEmpty() ? Build.MODEL : name;
            }
            default -> row.summary();
        };
    }
}
