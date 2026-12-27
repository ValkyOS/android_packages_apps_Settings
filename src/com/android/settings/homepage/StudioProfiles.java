// SPDX-License-Identifier: Apache-2.0
package com.android.settings.homepage;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Color;
import android.provider.Settings.Secure;

import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Versioned visual presets. Never interpret an imported string as an arbitrary Settings key. */
final class StudioProfiles {
    private static final String PREFIX = "android.theme.customization.";
    private static final String THEME = Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES;
    private static final String[] STYLES = {"SPRITZ", "TONAL_SPOT", "VIBRANT", "EXPRESSIVE"};
    private static final float[] SAT = {.22f, .48f, .76f, .92f};
    private static final float[] LIGHT = {.74f, .72f, .65f, .56f};

    static int seed(int degree, int level) {
        return androidx.core.graphics.ColorUtils.HSLToColor(
                new float[]{degree % 360, SAT[level], LIGHT[level]});
    }

    static int wall(Context c) {
        try {
            WallpaperColors colors = c.getSystemService(WallpaperManager.class)
                    .getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
            if (colors != null) return colors.getPrimaryColor().toArgb();
        } catch (RuntimeException ignored) {
            // Use the currently resolved color if the wallpaper is unavailable.
        }
        return c.getColor(android.R.color.system_accent1_400);
    }

    static int[] currentPalette(Context c) {
        int[] state = {220, -1};
        try {
            JSONObject theme = new JSONObject(Secure.getString(c.getContentResolver(), THEME));
            if ("preset".equals(theme.optString(PREFIX + "color_source"))) {
                int rgb = Color.parseColor("#" + theme.getString(PREFIX + "system_palette"));
                float[] hsv = new float[3];
                Color.colorToHSV(rgb, hsv);
                state[0] = Math.round(hsv[0]);
                state[1] = Math.max(0, java.util.Arrays.asList(STYLES)
                        .indexOf(theme.optString(PREFIX + "theme_style")));
            }
        } catch (Exception ignored) {
            // No explicit preset.
        }
        return state;
    }

    static boolean palette(Context c, int degree, int level) {
        try {
            String old = Secure.getString(c.getContentResolver(), THEME);
            JSONObject data = old == null || old.isEmpty() ? new JSONObject() : new JSONObject(old);
            for (String key : new String[]{"system_palette","accent_color","color_index","color_both",
                    "dynamic_color","theme_style"}) data.remove(PREFIX + key);
            data.put(PREFIX + "color_source", level < 0 ? "home_wallpaper" : "preset");
            data.put(PREFIX + "theme_style", level < 0 ? "TONAL_SPOT" : STYLES[level]);
            if (level >= 0) {
                String hex = String.format(Locale.ROOT, "%06X", seed(degree, level) & 0xffffff);
                data.put(PREFIX + "system_palette", hex);
                data.put(PREFIX + "accent_color", hex);
            }
            data.put("_applied_timestamp", System.currentTimeMillis());
            return Secure.putString(c.getContentResolver(), THEME, data.toString());
        } catch (Exception e) {
            return false;
        }
    }

    private static final Map<String,int[]> RULES = new LinkedHashMap<>();
    private static void limits(int min, int max, String names) {
        for (String key : names.split(" ")) RULES.put(key, new int[]{min, max});
    }
    private static void visual(int min, int max, String names) {
        for (String name : names.split(" ")) limits(min, max, "valky_atelier_" + name);
    }
    static {
        visual(0, 8, "theme brightness_pillar volume_pillar prism_shared");
        visual(0, 4, "icons fp_style wire_style");
        visual(0, 3, "priority sleep wake edge volume");
        visual(0, 2, "speed edge_thickness edge_duration alert");
        visual(0, 1, "bar bar_glow music watch record timer motion brightness_percent volume_percent prism_link oled");
        visual(70, 100, "bar_width");
        visual(40, 100, "volume_opacity");
        visual(0, 36, "volume_radius");
        visual(2, 10, "alert_time");
        visual(55, 100, "alert_opacity");
        visual(-16777216, 0, "accent fingerprint charging edge_color brightness_color volume_color alert_color");
        limits(0, 1, "va135_count va135_noseek valky_cursor_slide valky_cursor_fade valky_letter_fade");
        limits(0, 2, "va135_cols va135_cell va136_clock_date");
        limits(0, 3, "va135_shape");
        limits(0, 4, "va135_player");
        limits(60, 100, "va135_intensity");
        limits(75, 100, "va135_opacity");
        limits(-1, 1, "va136_clock_align");
        limits(0, 60, "lock_screen_custom_clock_margin_top");
        limits(50, 150, "lock_screen_custom_clock_size_scale");
        limits(-16777216, 0, "lock_screen_custom_clock_custom_color");
        limits(0, 75, "lock_screen_custom_clock_style");
        RULES.put("lock_screen_custom_clock_color_mode", null);
        RULES.put("valky_atelier_clock_parts", null);
    }

    static JSONObject snapshot(Context c) throws Exception {
        JSONObject values = new JSONObject();
        for (String key : RULES.keySet()) {
            String v = Secure.getString(c.getContentResolver(), key);
            if (v != null) values.put(key, v);
        }
        int[] palette = currentPalette(c);
        return new JSONObject().put("version", 1).put("style", values)
                .put("hue", palette[0]).put("intensity", palette[1]);
    }

    static JSONObject checked(String json) throws Exception {
        if (json.length() > 16384) throw new IllegalArgumentException();
        JSONObject data = new JSONObject(json);
        int h = data.getInt("hue"), level = data.getInt("intensity");
        if (data.length() != 4 || data.getInt("version") != 1 || h < 0 || h > 360
                || level < -1 || level > 3) throw new IllegalArgumentException();
        JSONObject values = data.getJSONObject("style");
        for (String key : values.keySet()) {
            if (!RULES.containsKey(key) || !(values.get(key) instanceof String)) {
                throw new IllegalArgumentException();
            }
            String v = values.getString(key);
            if (v.length() > 36) throw new IllegalArgumentException();
            int[] range = RULES.get(key);
            if (range != null) {
                int n = Integer.parseInt(v);
                if (n < range[0] || n > range[1]) throw new IllegalArgumentException();
            } else if (key.equals("valky_atelier_clock_parts")) {
                String[] parts = v.split(",", -1);
                if (parts.length != 3) throw new IllegalArgumentException();
                for (String x : parts) {
                    int n = Integer.parseInt(x);
                    if (n != 0 && (n >>> 24) != 255) throw new IllegalArgumentException();
                }
            } else if (!v.matches("default|accent|custom|wallpaper")) {
                throw new IllegalArgumentException();
            }
        }
        return data;
    }

    static boolean apply(Context c, String json) {
        Map<String,String> previous = new LinkedHashMap<>();
        try {
            JSONObject data = checked(json);
            JSONObject values = data.getJSONObject("style");
            for (String key : RULES.keySet()) {
                String old = Secure.getString(c.getContentResolver(), key);
                String next = values.has(key) ? values.getString(key) : null;
                if (java.util.Objects.equals(old, next)) continue;
                previous.put(key, old);
                if (!Secure.putString(c.getContentResolver(), key, next)) throw new IllegalStateException();
            }
            if (palette(c, data.getInt("hue"), data.getInt("intensity"))) return true;
        } catch (Exception ignored) {
            // Roll back any successful writes.
        }
        previous.forEach((key, v) -> Secure.putString(c.getContentResolver(), key, v));
        return false;
    }
}
