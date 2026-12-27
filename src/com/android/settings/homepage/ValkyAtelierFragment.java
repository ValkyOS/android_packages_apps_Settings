/*
 * Copyright (C) 2026 The ValkyOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.homepage;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.settings.SettingsEnums;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.app.UiModeManager;
import com.android.settings.display.clock.ClockUtils;
import com.android.settings.display.TwilightLocationDialog;
import lineageos.providers.LineageSettings;
import android.content.res.TypedArray;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.UserManager;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.display.ClockStylePreferenceController;
import com.android.settings.display.TopLevelWallpaperPreferenceController;
import com.android.settings.display.clock.ClockPickerFragment;
import com.android.settings.display.darkmode.DarkModeSettingsFragment;
import com.android.settings.notification.ValkyOsCornerSpreadPreferenceController;
import com.android.settings.security.LockscreenDashboardFragment;

/** Personalization shortcuts. All state remains owned by the existing Settings controllers. */
public final class ValkyAtelierFragment extends Fragment {
    private static final String WALLPAPER = "top_level_wallpaper";
    private static final String SIDE_PANELS = "valky_atelier_side_panels";
    private static final String SWAP_SIDES = "valky_atelier_swap_sides";
    private static final String MOTION = "atelier_motion";
    private TextView mClock;
    private TextView mTheme;
    private LinearLayout mWallpaper;

    private static final String THEME = "valky_atelier_theme";
    private static final String PACK = "valky_atelier_icons";
    private static final String BAR = "valky_atelier_bar";
    private static final String MUSIC = "valky_atelier_music";
    private static final String TIMER = "valky_atelier_timer";
    private static final String WATCH = "valky_atelier_watch";
    private static final String RECORD = "valky_atelier_record";
    private static final String EXPAND = "valky_atelier_motion";
    private static final String PRIORITY = "valky_atelier_priority";
    private static final String ACCENT = "valky_atelier_accent";
    private static final String FP_STYLE = "valky_atelier_fp_style";
    private static final String WIRE_STYLE = "valky_atelier_wire_style";
    private static final String FP = "valky_atelier_fingerprint";
    private static final String POWER = "valky_atelier_charging";
    private static final String BOOT = "persist.sys.valky.atelier_boot";
    private static final String EFFECTS = "effects";
    private static final int[] COLORS = {0, 0xFF7DADFF, 0xFF56D6B5, 0xFFC9A0FF, 0xFFFFB86A,
            0xFFFF9CC4, 0xFF67DBF2, 0xFFBDDF71, 0xFFFF9982};
    private static final int[] DARK_INK = {0, 0xFF184B95, 0xFF00634D, 0xFF702C92, 0xFF854000,
            0xFF972553, 0xFF006274, 0xFF426000, 0xFF913426};
    private int mAccent;
    private int mSurface;
    private int mDisc;
    private int mPack;

    private int read(String key) {
        if (BOOT.equals(key)) return UserHandle.myUserId() == 0
                ? SystemProperties.getInt(BOOT, 0) : 0;
        return Settings.Secure.getInt(requireContext().getContentResolver(), key, 0);
    }

    private int icon(int array) {
        return icon(array, mPack);
    }

    private int icon(int array, int pack) {
        TypedArray icons = getResources().obtainTypedArray(array);
        try {
            return icons.getResourceId(pack, R.drawable.atelier_screen);
        } finally {
            icons.recycle();
        }
    }

    private String[] options(String key) {
        if (PRIORITY.equals(key)) return labels(R.string.va_record, R.string.va_timer,
                R.string.va_watch, R.string.va_music_only);
        if (FP_STYLE.equals(key)) return labels(R.string.va_original, R.string.va_imprint,
                R.string.va_filament, R.string.va_vector, R.string.atelier_off);
        if (WIRE_STYLE.equals(key)) return labels(R.string.va_original, R.string.va_lumen,
                R.string.va_cell, R.string.va_ribbon, R.string.atelier_off);
        if (PACK.equals(key)) return labels(R.string.va_glass, R.string.va_solid,
                R.string.va_line, R.string.va_soft, R.string.va_dots);
        if (BAR.equals(key)) return labels(R.string.atelier_off, R.string.atelier_on);
        if (BOOT.equals(key)) return labels(R.string.va_original, R.string.va_pulse,
                R.string.va_glide);
        return labels(R.string.va_system, R.string.va_glacier, R.string.va_mint,
                R.string.va_orchid, R.string.va_amber, R.string.va_rose,
                R.string.va_lagoon, R.string.va_lime, R.string.va_coral);
    }

    private String[] labels(int... ids) {
        String[] result = new String[ids.length];
        for (int i = 0; i < ids.length; i++) result[i] = getString(ids[i]);
        return result;
    }

    private int selection(String key) {
        int value = read(key);
        if (isTint(key)) {
            for (int i = 1; i < COLORS.length; i++) if (value == COLORS[i]) return i;
            return 0;
        }
        return value >= 0 && value < options(key).length ? value : 0;
    }

    // Use the same Settings toolbar, back stack and insets as the Atelier dashboard.
    private static final String PAGE = "atelier_page";
    private String mPage;
    private boolean mResumedOnce;
    private int mDraft = -1;

    @Override
    public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("atelier_draft", mDraft);
        out.putString("va136_export", exportData);
    }

    private void choose(String key, int title) {
        Bundle args = new Bundle();
        args.putString(PAGE, key);
        new SubSettingLauncher(requireContext())
                .setDestination(ValkyAtelierFragment.class.getName())
                .setSourceMetricsCategory(SettingsEnums.SETTINGS_HOMEPAGE)
                .setArguments(args).setTitleRes(title).launch();
    }

    private void redraw() {
        if (!(getView() instanceof NestedScrollView scroll)) return;
        int offset = scroll.getScrollY();
        scroll.removeAllViews();
        populate(scroll);
        scroll.post(() -> {
            if (getView() == scroll) scroll.scrollTo(0, offset);
        });
    }

    private boolean save(String key, int index) {
        int value = isTint(key) ? COLORS[index] : index;
        try {
            if (BOOT.equals(key)) {
                if (UserHandle.myUserId() != 0) return false;
                SystemProperties.set(BOOT, Integer.toString(index));
            } else if (!Settings.Secure.putInt(requireContext().getContentResolver(), key, value)) {
                return unavailable();
            }
            if (read(key) == value) return true;
        } catch (RuntimeException e) {
            return unavailable();
        }
        return unavailable();
    }

    private boolean unavailable() {
        Toast.makeText(requireContext(), R.string.atelier_unavailable, Toast.LENGTH_SHORT).show();
        return false;
    }

    private static boolean isTint(String key) {
        return ACCENT.equals(key) || POWER.equals(key) || FP.equals(key);
    }

    public static int galleryAccent(Context context) {
        int id = Settings.Secure.getInt(context.getContentResolver(), THEME, 0);
        if (id <= 0 || id >= COLORS.length) return context.getColor(R.color.atelier_accent);
        return context.getResources().getConfiguration().isNightModeActive()
                ? COLORS[id] : DARK_INK[id];
    }

    public static boolean oledActive(Context context) {
        return context.getResources().getConfiguration().isNightModeActive()
                && Settings.Secure.getInt(context.getContentResolver(), OLED, 0) == 1;
    }

    private int ink() {
        return requireContext().getColor(R.color.atelier_text);
    }

    private int accent(int i) {
        if (i == 0) return requireContext().getColor(R.color.atelier_accent);
        return getResources().getConfiguration().isNightModeActive() ? COLORS[i] : DARK_INK[i];
    }

    private void append(LinearLayout parent, View view) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        parent.addView(view, lp);
    }

    private void caption(LinearLayout root, int label) {
        TextView note = text(getString(label), 14, requireContext().getColor(R.color.atelier_subtle),
                false);
        note.setPadding(dp(10), dp(6), dp(10), dp(8));
        append(root, note);
    }

    private LinearLayout row(LinearLayout root) {
        LinearLayout line = stack(true);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPaddingRelative(dp(16), dp(14), dp(16), dp(14));
        line.setMinimumHeight(dp(68));
        line.setBackground(shape(mSurface, 24));
        append(root, line);
        return line;
    }

    private void badge(LinearLayout line, int array, int pack, int color) {
        ImageView image = new ImageView(requireContext());
        image.setImageResource(icon(array, pack));
        image.setImageTintList(ColorStateList.valueOf(color));
        image.setBackground(shape(androidx.core.graphics.ColorUtils.blendARGB(
                mSurface, color, .14f), 20));
        image.setPadding(dp(7), dp(7), dp(7), dp(7));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(38), dp(38));
        lp.setMarginEnd(dp(10));
        line.addView(image, lp);
    }

    private void link(LinearLayout root, int array, int title, String key) {
        LinearLayout line = row(root);
        decorate(line, () -> choose(key, title));
        badge(line, array, mPack, mAccent);
        LinearLayout copy = stack(false);
        copy.addView(text(getString(title), 16, ink(), true));
        copy.addView(text(options(key)[selection(key)], 14, mAccent, false));
        line.addView(copy, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        if (isTint(key)) swatch(line, selection(key));
        TextView arrow = text("›", 25, mAccent, false);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arrow.setScaleX(getResources().getConfiguration().getLayoutDirection()
                == View.LAYOUT_DIRECTION_RTL ? -1 : 1);
        line.addView(arrow);
    }

    private void swatch(LinearLayout line, int index) {
        View dot = new View(requireContext());
        GradientDrawable fill = shape(index == 0 ? accent(0) : COLORS[index], 16);
        fill.setStroke(dp(1), requireContext().getColor(R.color.atelier_edge));
        dot.setBackground(fill);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(28), dp(28));
        lp.setMarginEnd(dp(12));
        line.addView(dot, lp);
    }

    private interface Toggle {
        boolean write(boolean value);
    }

    private void toggle(LinearLayout root, int title, boolean initial, Toggle action) {
        LinearLayout line = row(root);
        android.widget.Switch control = new android.widget.Switch(requireContext());
        control.setText(title);
        control.setTextColor(ink());
        control.setTextSize(16);
        control.setSwitchPadding(dp(12));
        control.setMinHeight(dp(48));
        control.setChecked(initial);
        control.setOnClickListener(v -> {
            if (!action.write(control.isChecked())) control.toggle();
        });
        line.addView(control, MATCH_PARENT, WRAP_CONTENT);
        line.setOnClickListener(v -> control.performClick());
        line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static final String LOCK_PAGE = "atelier_lock_page";
    private static final String PAPER_PAGE = "atelier_paper_page";
    private static final String NIGHT_PAGE = "atelier_night_page";
    private static final String STATUS_PAGE = "atelier_status_page";
    private static final String OLED = "valky_atelier_oled";

    private void shortcut(LinearLayout root, int image, int name, Runnable action) {
        LinearLayout line = row(root);
        decorate(line, action);
        badge(line, image, mPack, mAccent);
        line.addView(text(getString(name), 16, ink(), true),
                new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView arrow = text("›", 24, mAccent, true);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(arrow);
    }

    private void openActivity(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            unavailable();
        }
    }

    // Load only a sampled copy of the current user's wallpaper. Never persist the preview.
    private void loadPaper(ImageView target, int which) {
        Context app = requireContext().getApplicationContext();
        target.setBackgroundColor(0xff192234);
        java.lang.ref.WeakReference<ImageView> ref = new java.lang.ref.WeakReference<>(target);
        android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
            try {
                android.app.WallpaperManager wm = android.app.WallpaperManager.getInstance(app);
                android.graphics.drawable.Drawable preview = paper(app, wm, which);
                if (preview == null && which == android.app.WallpaperManager.FLAG_LOCK) {
                    preview = paper(app, wm, android.app.WallpaperManager.FLAG_SYSTEM);
                }
                final android.graphics.drawable.Drawable result = preview;
                app.getMainExecutor().execute(() -> {
                    ImageView view = ref.get();
                    if (view != null && result != null) view.setImageDrawable(result);
                });
            } catch (java.io.IOException | RuntimeException ignored) {
                // An unavailable wallpaper keeps the neutral background.
            }
        });
    }

    private static android.graphics.drawable.Drawable paper(Context context,
            android.app.WallpaperManager wm, int which) throws java.io.IOException {
        android.app.WallpaperInfo live = wm.getWallpaperInfo(which);
        if (live != null) {
            android.graphics.drawable.Drawable thumb = live.loadThumbnail(context.getPackageManager());
            return thumb != null ? thumb : new android.graphics.drawable.ColorDrawable(0xff192234);
        }
        try (android.os.ParcelFileDescriptor file = wm.getWallpaperFile(which)) {
            if (file == null) return null;
            android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFileDescriptor(file.getFileDescriptor(), null, options);
            options.inSampleSize = 1;
            while (Math.max(options.outHeight, options.outWidth) / options.inSampleSize > 1200) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeFileDescriptor(
                    file.getFileDescriptor(), null, options);
            return bitmap == null ? null :
                    new android.graphics.drawable.BitmapDrawable(context.getResources(), bitmap);
        }
    }

    private void tintClock(View child, int tint) {
        if (child instanceof TextView text) text.setTextColor(tint);
        if (child instanceof ViewGroup children) {
            for (int i = 0; i < children.getChildCount(); i++) tintClock(children.getChildAt(i), tint);
        }
    }

    private void clockOnPaper(FrameLayout preview) {
        Context c = requireContext();
        ClockUtils utils = ClockUtils.INSTANCE;
        int id = read(ClockUtils.SETTING_CLOCK_STYLE);
        int[] layouts = utils.getCLOCK_LAYOUTS();
        if (id < 0 || id >= layouts.length) id = 0;
        FrameLayout face = new FrameLayout(c);
        LayoutInflater.from(c).inflate(layouts[id], face, true);
        face.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (id != 0 && !utils.getNO_COLOR_CLOCKS().contains(id)) {
            String mode = Settings.Secure.getString(c.getContentResolver(),
                    ClockUtils.SETTING_CLOCK_COLOR_MODE);
            int color = Color.WHITE;
            if (ClockUtils.COLOR_MODE_CUSTOM.equals(mode)) {
                color = Settings.Secure.getInt(c.getContentResolver(),
                        ClockUtils.SETTING_CLOCK_CUSTOM_COLOR, Color.WHITE);
            } else if (ClockUtils.COLOR_MODE_ACCENT.equals(mode)) {
                color = c.getColor(android.R.color.system_accent1_100);
            }
            if (id >= 68 && id <= 75) {
                com.android.settings.display.clock.AtelierClock.applyParts(face,
                        Settings.Secure.getString(c.getContentResolver(),
                                com.android.settings.display.clock.AtelierClock.COLORS),
                        ClockUtils.COLOR_MODE_DEFAULT.equals(mode) || mode == null ? 0 : color, false);
            } else {
                tintClock(face, color);
            }
        }
        int size = Settings.Secure.getInt(c.getContentResolver(), ClockUtils.SETTING_CLOCK_SIZE,
                ClockUtils.DEFAULT_CLOCK_SIZE);
        float scale = id == 0 ? .70f : .52f * Math.max(50, Math.min(150, size)) / 100f;
        face.setScaleX(scale);
        face.setScaleY(scale);
        preview.addView(face, new FrameLayout.LayoutParams(dp(380), WRAP_CONTENT, Gravity.CENTER));
    }

    private void wallpaperPage(LinearLayout root, boolean lock) {
        Context c = requireContext();
        FrameLayout panel = new FrameLayout(c);
        panel.setBackground(shape(mSurface, 30));
        panel.setClipToOutline(true);
        ImageView art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        panel.addView(art, MATCH_PARENT, MATCH_PARENT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(lock ? 320 : 270));
        lp.bottomMargin = dp(14);
        root.addView(panel, lp);
        if (lock) {
            loadPaper(art, android.app.WallpaperManager.FLAG_LOCK);
            art.setForeground(new android.graphics.drawable.ColorDrawable(0x44000000));
            clockOnPaper(panel);
            shortcut(root, R.array.va_refresh, R.string.atelier_clock,
                    () -> launch(c, ClockPickerFragment.class, R.string.atelier_clock));
            shortcut(root, R.array.va_gestures, R.string.va_fp_style,
                    () -> choose(FP_STYLE, R.string.va_fp_style));
            shortcut(root, R.array.va_lock, R.string.va_more,
                    () -> launch(c, LockscreenDashboardFragment.class, R.string.atelier_lock));
        } else {
            radioList(root, labels(R.string.va_home, R.string.atelier_lock), 0, index -> {
                ImageView next = new ImageView(c);
                next.setScaleType(ImageView.ScaleType.CENTER_CROP);
                panel.removeAllViews();
                panel.addView(next, MATCH_PARENT, MATCH_PARENT);
                loadPaper(next, index == 0 ? android.app.WallpaperManager.FLAG_SYSTEM
                        : android.app.WallpaperManager.FLAG_LOCK);
            });
            loadPaper(art, android.app.WallpaperManager.FLAG_SYSTEM);
        }
        TopLevelWallpaperPreferenceController picker =
                new TopLevelWallpaperPreferenceController(c, WALLPAPER);
        if (canPick(picker)) {
            shortcut(root, R.array.va_wallpaper, R.string.atelier_wallpaper, () -> {
                if (lock) {
                    choose(PAPER_PAGE, R.string.atelier_wallpaper);
                    return;
                }
                try {
                    if (!canPick(picker)) { unavailable(); return; }
                    Preference preference = new Preference(c);
                    preference.setKey(WALLPAPER);
                    picker.handlePreferenceTreeClick(preference);
                } catch (ActivityNotFoundException | SecurityException e) {
                    unavailable();
                }
            });
        }
    }

    private void radioList(LinearLayout root, String[] names, int selected,
            java.util.function.IntConsumer select) {
        android.widget.RadioGroup list = new android.widget.RadioGroup(requireContext());
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackground(shape(mSurface, 24));
        list.setPadding(dp(14), dp(6), dp(14), dp(6));
        for (int i = 0; i < names.length; i++) {
            android.widget.RadioButton button = new android.widget.RadioButton(requireContext());
            button.setId(View.generateViewId());
            button.setText(names[i]);
            button.setTextSize(16);
            button.setTextColor(ink());
            button.setButtonTintList(ColorStateList.valueOf(mAccent));
            button.setMinHeight(dp(50));
            list.addView(button, MATCH_PARENT, WRAP_CONTENT);
            if (i == selected) list.check(button.getId());
        }
        list.setOnCheckedChangeListener((group, id) -> {
            int index = group.indexOfChild(group.findViewById(id));
            if (index >= 0) select.accept(index);
        });
        append(root, list);
    }

    private void nightPage(LinearLayout root) {
        Context c = requireContext();
        UiModeManager ui = c.getSystemService(UiModeManager.class);
        int[] modes = {UiModeManager.MODE_NIGHT_NO, UiModeManager.MODE_NIGHT_YES,
                UiModeManager.MODE_NIGHT_AUTO};
        String[] labels = labels(R.string.va_light, R.string.atelier_dark, R.string.va_auto);
        boolean saver = c.getSystemService(android.os.PowerManager.class).isPowerSaveMode();
        for (int i = 0; i < modes.length; i++) {
            int mode = modes[i];
            boolean selected = ui.getNightMode() == mode;
            LinearLayout line = row(root);
            decorate(line, () -> {
                if (saver) { unavailable(); return; }
                if (mode == UiModeManager.MODE_NIGHT_AUTO) {
                    android.location.LocationManager location =
                            c.getSystemService(android.location.LocationManager.class);
                    if (!location.isLocationEnabled()) {
                        TwilightLocationDialog.showLocationOff(c);
                        return;
                    }
                    if (location.getLastLocation() == null) TwilightLocationDialog.showLocationPending(c);
                }
                ui.setNightMode(mode);
                redraw();
            });
            if (saver) line.setAlpha(.55f);
            line.setSelected(selected);
            View chip = new View(c);
            GradientDrawable chipBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{i == 1 ? 0xff141522 : 0xfff5f5ff, i == 0 ? 0xfff5f5ff : 0xff141522});
            chipBg.setCornerRadius(dp(24));
            chipBg.setStroke(dp(1), mAccent);
            chip.setBackground(chipBg);
            line.addView(chip, dp(44), dp(44));
            TextView title = text(labels[i], 16, ink(), true);
            title.setPaddingRelative(dp(16), 0, 0, 0);
            line.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            if (selected) line.addView(text("✓", 20, mAccent, true));
        }
        shortcut(root, R.array.va_dark, R.string.va_schedule,
                () -> launch(c, DarkModeSettingsFragment.class, R.string.atelier_dark));
    }

    private void statusPage(LinearLayout root) {
        Context c = requireContext();
        android.content.ContentResolver cr = c.getContentResolver();
        String hidden = Settings.Secure.getString(cr, "icon_blacklist");
        if (!android.text.TextUtils.delimitedStringContains(hidden, ',', "clock")) {
            caption(root, R.string.va_position);
            boolean rtl = getResources().getConfiguration().getLayoutDirection()
                    == View.LAYOUT_DIRECTION_RTL;
            lineageOptions(root, LineageSettings.System.STATUS_BAR_CLOCK,
                    labels(R.string.va_left, R.string.va_right), rtl ? new int[]{0, 2} : new int[]{2, 0});
            toggle(root, R.string.va_seconds, read("clock_seconds") != 0,
                    on -> save("clock_seconds", on ? 1 : 0));
            String auto = LineageSettings.System.STATUS_BAR_CLOCK_AUTO_HIDE;
            toggle(root, R.string.va_hide_clock, LineageSettings.System.getInt(cr, auto, 0) != 0,
                    on -> writeLineage(auto, on ? 1 : 0));
        }
        Intent battery = c.registerReceiver(null, new android.content.IntentFilter(
                Intent.ACTION_BATTERY_CHANGED));
        if (!android.text.TextUtils.delimitedStringContains(hidden, ',', "battery")
                && (battery == null || battery.getBooleanExtra(android.os.BatteryManager.EXTRA_PRESENT, true))) {
            String style = LineageSettings.System.STATUS_BAR_BATTERY_STYLE;
            caption(root, R.string.va_battery_shape);
            lineageOptions(root, style, labels(R.string.va_horizontal, R.string.va_circle,
                    R.string.va_dotted, R.string.va_text), new int[]{0, 1, 3, 2});
            if (LineageSettings.System.getInt(cr, style, 0) == 0) {
                section(root, R.string.va135_cell);
                chooseValue(root, "va135_cell", labels(R.string.va_original,
                        R.string.va135_shell, R.string.va135_capsule));
            }
            if (LineageSettings.System.getInt(cr, style, 0) != 2) {
                caption(root, R.string.va_percentage);
                lineageOptions(root, LineageSettings.System.STATUS_BAR_SHOW_BATTERY_PERCENT,
                        labels(R.string.va_hidden, R.string.va_inside, R.string.va_beside),
                        new int[]{0, 1, 2});
            }
        }
        toggle(root, R.string.va135_count, read("va135_count") == 1,
                on -> save("va135_count", on ? 1 : 0));
        Intent icons = new Intent("com.android.settings.action.STATUS_BAR_TUNER").setPackage("com.android.systemui");
        if (icons.resolveActivity(c.getPackageManager()) != null) {
            shortcut(root, R.array.va_apps, R.string.va_system_icons, () -> openActivity(icons));
        }
        shortcut(root, R.array.va_data, R.string.va_more, () -> openActivity(
                new Intent("org.lineageos.lineageparts.STATUS_BAR_SETTINGS")
                        .setPackage("org.lineageos.lineageparts")));
    }

    private boolean writeLineage(String key, int value) {
        try {
            android.content.ContentResolver cr = requireContext().getContentResolver();
            if (LineageSettings.System.putInt(cr, key, value)
                    && LineageSettings.System.getInt(cr, key, -1) == value) return true;
        } catch (RuntimeException e) {
            return unavailable();
        }
        return unavailable();
    }

    private void lineageOptions(LinearLayout root, String key, String[] names, int[] values) {
        int value = LineageSettings.System.getInt(requireContext().getContentResolver(), key, 0);
        int current = -1;
        for (int i = 0; i < values.length; i++) if (values[i] == value) current = i;
        radioList(root, names, current, i -> {
            writeLineage(key, values[i]);
            redraw();
        });
    }

    // Local demonstration. Never requests media sessions or notification access.
    private void barSample(LinearLayout root) {
        LinearLayout stage = stack(false);
        stage.setGravity(Gravity.CENTER);
        stage.setBackground(shape(mSurface, 28));
        stage.setPadding(dp(12), dp(24), dp(12), dp(12));
        int color = read(ACCENT);
        TextView pill = text("", 17, color == 0 ? 0xff85ffcc : color, true);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(24), dp(12), dp(24), dp(12));
        pill.setBackground(shape(0xff070b11, 30));
        int width = Math.max(70, Math.min(100, value(BAR + "_width", 92)));
        pill.setSingleLine();
        pill.setAutoSizeTextTypeUniformWithConfiguration(9, 17, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        if (read(BAR + "_glow") == 1) {
            int accent = color == 0 ? 0xff85ffcc : color;
            GradientDrawable outline = shape(0xff070b11, 30);
            outline.setStroke(dp(1), accent);
            pill.setBackground(outline);
            pill.setOutlineAmbientShadowColor(accent);
            pill.setOutlineSpotShadowColor(accent);
            pill.setElevation(dp(8));
        }
        TextView sampleLabel = text(getString(R.string.va_sample), 13, mAccent, true);
        sampleLabel.setPadding(0, 0, 0, dp(12));
        stage.addView(sampleLabel);
        stage.addView(pill, new LinearLayout.LayoutParams(dp(172), dp(48)));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int room = r - l - stage.getPaddingLeft() - stage.getPaddingRight();
            int target = Math.round(room * width / 100f);
            if (target > 0 && pill.getLayoutParams().width != target) {
                pill.getLayoutParams().width = target;
                pill.requestLayout();
            }
        });
        TextView name = text("", 14, ink(), true);
        name.setPadding(0, dp(12), 0, dp(4));
        stage.addView(name);
        int[] titles = {R.string.va_music_only, R.string.va_capsule, R.string.va_timer,
                R.string.va_watch, R.string.va_record};
        class Demo implements Runnable {
            int mode;
            int tick;
            @Override public void run() {
                pill.removeCallbacks(this);
                int seconds = tick % 60;
                String time = String.format(java.util.Locale.ROOT, "%02d:%02d",
                        mode == 2 ? 0 : 1, mode == 2 ? 59 - seconds : seconds);
                pill.setTextColor(mode == 4 ? 0xffff686b : color == 0 ? 0xff85ffcc : color);
                pill.setText(switch (mode) {
                    case 0 -> "♫   ValkyOS    " + (tick % 2 == 0 ? "▂▅▃▇" : "▆▂▇▃");
                    case 1 -> "⚡    " + (65 + tick % 36) + "%";
                    case 2 -> "◷    " + time;
                    case 3 -> "◴    " + time;
                    default -> "●    " + time;
                });
                name.setText("‹    " + getString(titles[mode]) + "    ›");
                tick++;
                if (pill.isAttachedToWindow() && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                    pill.postDelayed(this, mode == 0 ? 450 : 1000);
                }
            }
            void next() {
                mode = (mode + 1) % titles.length;
                tick = 0;
                run();
            }
        }
        Demo player = new Demo();
        stage.setOnClickListener(v -> player.next());
        stage.setContentDescription(getString(R.string.va_next_sample));
        stage.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View view) { player.run(); }
            public void onViewDetachedFromWindow(View view) { pill.removeCallbacks(player); }
        });
        append(root, stage);
    }

    private void barPage(LinearLayout root) {
        barSample(root);
        toggle(root, R.string.va133_glow, read(BAR + "_glow") == 1, on -> {
            boolean ok = save(BAR + "_glow", on ? 1 : 0);
            if (ok) redraw();
            return ok;
        });
        range(root, BAR + "_width", R.string.va133_width, 70, 100, 92);
        String[] keys = {BAR, MUSIC, TIMER, WATCH, RECORD, EXPAND};
        int[] names = {R.string.va_capsule, R.string.va_music, R.string.va_timer,
                R.string.va_watch, R.string.va_record, R.string.va_expand};
        link(root, R.array.va_battery, R.string.va_color, ACCENT);
        link(root, R.array.va_data, R.string.va_priority, PRIORITY);
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            int enabled = EXPAND.equals(key) ? 0 : 1;
            toggle(root, names[i], read(key) == enabled,
                    checked -> save(key, checked ? enabled : 1 - enabled));
        }
        caption(root, R.string.va_info);
    }

    // Small simulation of the SystemUI corner transform. Never opens the real shade.
    private void panelSample(LinearLayout root) {
        LinearLayout panel = stack(false);
        panel.setBackground(shape(mSurface, 28));
        panel.setPadding(dp(18), dp(16), dp(18), dp(16));
        int[] icons = {R.array.va_system, R.array.va_dark, R.array.va_data, R.array.va_sun};
        for (int i = 0; i < 2; i++) {
            LinearLayout strip = stack(true);
            for (int j = 0; j < 2; j++) {
                LinearLayout chip = stack(true);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setPaddingRelative(dp(8), 0, dp(12), 0);
                chip.setBackground(shape(i == j ? mDisc : mSurface, 26));
                badge(chip, icons[i * 2 + j], mPack, mAccent);
                View track = new View(requireContext());
                track.setBackground(shape(i == j ? mAccent
                        : requireContext().getColor(R.color.atelier_edge), 4));
                chip.addView(track, new LinearLayout.LayoutParams(0, dp(6), 1));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1);
                if (j == 1) lp.setMarginStart(dp(8));
                strip.addView(chip, lp);
            }
            append(panel, strip);
        }
        panel.setContentDescription(getString(R.string.va_preview));
        panel.setOnClickListener(v -> {
            if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
            boolean left = !v.isActivated();
            v.setActivated(left);
            for (int i = 0; i < 2; i++) {
                View strip = panel.getChildAt(i);
                strip.animate().cancel();
                strip.setPivotX(left ? 0 : strip.getWidth());
                strip.setPivotY(0);
                strip.setScaleX(.82f);
                strip.setScaleY(.82f);
                strip.setTranslationX(strip.getWidth() * (left ? -.12f : .12f));
                strip.animate().scaleX(1f).scaleY(1f).translationX(0)
                        .setStartDelay(i * 55L).setDuration(420).start();
            }
        });
        append(root, panel);
    }

    private void panel135(LinearLayout root) {
        LinearLayout demo = stack(false);
        demo.setPadding(dp(12), dp(12), dp(12), dp(12));
        demo.setBackground(shape(androidx.core.graphics.ColorUtils.setAlphaComponent(
                mDisc, Math.max(75, Math.min(100, value("va135_opacity", 100))) * 255 / 100), 26));
        int cols = read("va135_cols") == 2 ? 5 : 4;
        int radius = switch (read("va135_shape")) {
            case 1 -> 32;
            case 2 -> 18;
            case 3 -> 9;
            default -> 15;
        };
        int tint = androidx.core.graphics.ColorUtils.blendARGB(mSurface, mAccent,
                value("va135_intensity", 100) / 100f);
        int[] icons = {R.array.va_data, R.array.va_apps, R.array.va_sun,
                R.array.va_system, R.array.va_gestures};
        for (int r = 0; r < 2; r++) {
            LinearLayout line = stack(true);
            demo.addView(line, MATCH_PARENT, dp(56));
            for (int i = 0; i < cols; i++) {
                ImageView b = new ImageView(requireContext());
                b.setImageResource(icon(icons[(i + 2*r) % icons.length]));
                b.setPadding(dp(11), dp(11), dp(11), dp(11));
                b.setContentDescription(getString(R.string.va135_demo) + " " + (1 + i + r*cols));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                line.addView(b, lp);
                b.setSelected((i + r) % 3 != 0);
                View.OnClickListener flip = v -> {
                    b.setSelected(!b.isSelected());
                    b.setBackground(shape(b.isSelected() ? tint : mSurface, radius));
                    b.setColorFilter(b.isSelected() ? contrast135(tint) : ink());
                };
                flip.onClick(b);
                b.setOnClickListener(flip);
            }
        }
        append(root, demo);
        section(root, R.string.va135_shape);
        chooseValue(root, "va135_shape", labels(R.string.va_original, R.string.va135_round,
                R.string.va135_squircle, R.string.va135_soft));
        section(root, R.string.va135_columns);
        chooseValue(root, "va135_cols", new String[]{getString(R.string.va_original), "4", "5"});
        range(root, "va135_intensity", R.string.va135_intensity, 60, 100, 100);
        range(root, "va135_opacity", R.string.va135_opacity, 75, 100, 100);
        toggle(root, R.string.va135_haptic, read("va135_mute") == 0,
                on -> save("va135_mute", on ? 0 : 1));
    }

    private int contrast135(int c) {
        return androidx.core.graphics.ColorUtils.calculateLuminance(c) > .18 ? Color.BLACK : Color.WHITE;
    }

    private void player135(LinearLayout root) {
        int style = read("va135_player");
        String[] names = labels(R.string.va_original, R.string.va135_album,
                R.string.va135_wave, R.string.at125_min, R.string.va135_pill);
        LinearLayout card = stack(false);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{style == 3 ? 0xff242430 : androidx.core.graphics.ColorUtils.blendARGB(
                        0xff131322, mAccent, .44f), 0xff171625});
        bg.setCornerRadius(dp(style == 4 ? 42 : 24));
        card.setBackground(bg);
        LinearLayout line = stack(true);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView note = text("♫", 22, Color.WHITE, true);
        note.setGravity(Gravity.CENTER);
        note.setBackground(shape(0x33ffffff, 14));
        line.addView(note, dp(42), dp(42));
        TextView title = text("Valky Atelier", 16, Color.WHITE, true);
        title.setPadding(dp(12), 0, 0, 0);
        line.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView play = text("▶", 20, Color.WHITE, true);
        play.setGravity(Gravity.CENTER);
        play.setContentDescription(getString(R.string.va135_play));
        line.addView(play, dp(48), dp(48));
        card.addView(line, MATCH_PARENT, WRAP_CONTENT);
        View wave = new View(requireContext()) {
            final android.graphics.Paint pen = new android.graphics.Paint(1);
            final android.graphics.Path path = new android.graphics.Path();
            @Override protected void onDraw(android.graphics.Canvas c) {
                float y = getHeight()/2f;
                pen.setStrokeWidth(dp(3));
                pen.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                pen.setColor(0x55ffffff);
                c.drawLine(0, y, getWidth(), y, pen);
                pen.setColor(Color.WHITE);
                pen.setStyle(android.graphics.Paint.Style.STROKE);
                path.rewind();
                float phase = isSelected() ? android.os.SystemClock.uptimeMillis()/115f : 0;
                path.moveTo(0,y);
                for (int i=0; i<getWidth()*.6f; i+=2) {
                    float h = style == 2 || style == 0 ? dp(style == 2 ? 5 : 3) : 0;
                    path.lineTo(i, y + h*(float)Math.sin(i*6.28/dp(26) - phase));
                }
                c.drawPath(path, pen);
                if (isSelected() && (style == 2 || style == 0)) postInvalidateOnAnimation();
            }
        };
        if (read("va135_noseek") == 0 && style != 4) card.addView(wave, MATCH_PARENT, dp(32));
        play.setOnClickListener(v -> {
            wave.setSelected(!wave.isSelected());
            play.setText(wave.isSelected() ? "Ⅱ" : "▶");
            wave.invalidate();
        });
        append(root, card);
        chooseValue(root, "va135_player", names);
        if (style != 4) toggle(root, R.string.va135_seek, read("va135_noseek") == 0,
                on -> {
                    if (!save("va135_noseek", on ? 0 : 1)) return false;
                    redraw();
                    return true;
                });
    }

    private void gestureCard(LinearLayout root, int kind) {
        boolean back = kind == 1;
        String clock = android.text.format.DateFormat.getTimeFormat(requireContext())
                .format(new java.util.Date());
        View sample = new View(requireContext()) {
            final android.graphics.Paint paint = new android.graphics.Paint(1);
            final android.animation.ValueAnimator motion = android.animation.ValueAnimator.ofFloat(0,1);
            {
                setBackground(shape(mDisc,24));
                setContentDescription(getString(kind == 2 ? R.string.va135_power : kind == 3 ? R.string.va135_music : back ? R.string.va135_back : R.string.va135_three));
                motion.setDuration(1450);
                motion.addUpdateListener(a -> invalidate());
                setOnClickListener(v -> motion.start());
            }
            @Override protected void onDetachedFromWindow() {
                motion.cancel();
                super.onDetachedFromWindow();
            }
            @Override protected void onDraw(android.graphics.Canvas c) {
                float x = getWidth()/2f, y = getHeight()/2f;
                float t = motion.isRunning() ? (float) motion.getAnimatedValue() : .46f;
                paint.setColor(mSurface);
                c.drawRoundRect(x-dp(41),y-dp(74),x+dp(41),y+dp(74),dp(16),dp(16),paint);
                paint.setColor(mAccent);
                if (back) {
                    c.drawCircle(x-dp(24), y-dp(55),dp(8),paint);
                    c.drawCircle(x-dp(24), y-dp(36),dp(8),paint);
                    float r = t*2 % 1;
                    c.drawCircle(x,y,dp(8),paint);
                    paint.setAlpha((int)((1-r)*190));
                    c.drawCircle(x,y,dp(9)+dp(24)*r,paint);
                } else if (kind >= 2) {
                    float line = y - dp(kind == 2 ? 3 : 31);
                    c.drawRoundRect(x+dp(40),line-dp(11),x+dp(44),line+dp(11),dp(2),dp(2),paint);
                    float ring = kind == 2 ? t*2 % 1 : t;
                    paint.setAlpha((int)(170*(1-ring)));
                    c.drawCircle(x+dp(42),line,dp(8)+dp(22)*ring,paint);
                    paint.setAlpha(255);
                    paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                    paint.setTextSize(dp(21));
                    c.drawText(kind == 2 ? "×2" : "♫",x,y+dp(8),paint);
                } else {
                    paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                    paint.setTextSize(dp(11));
                    c.drawText(clock, x, y-dp(51), paint);
                    for (int i=-1;i<=1;i++) {
                        paint.setAlpha(65);
                        c.drawRoundRect(x+i*dp(21)-dp(6),y-dp(39),x+i*dp(21)+dp(6),
                                y-dp(26)+dp(76)*t,dp(6),dp(6),paint);
                        paint.setAlpha(255);
                        c.drawCircle(x+i*dp(21), y-dp(33)+dp(76)*t,dp(7),paint);
                    }
                }
            }
        };
        root.addView(sample, MATCH_PARENT, dp(174));
        TextView replay = text(getString(R.string.va_replay),15,mAccent,true);
        replay.setGravity(Gravity.CENTER);
        replay.setMinHeight(dp(48));
        replay.setOnClickListener(v -> sample.performClick());
        append(root,replay);
    }

    private void chooseApp135() {
        Context c = requireContext();
        android.content.pm.LauncherApps apps = c.getSystemService(android.content.pm.LauncherApps.class);
        java.util.List<android.content.pm.LauncherActivityInfo> list =
                new java.util.ArrayList<>(apps.getActivityList(null, android.os.Process.myUserHandle()));
        list.sort(java.util.Comparator.comparing(i -> i.getLabel().toString(), String.CASE_INSENSITIVE_ORDER));
        CharSequence[] names = new CharSequence[list.size()];
        for (int i=0; i<list.size(); i++) names[i]=list.get(i).getLabel();
        new android.app.AlertDialog.Builder(c).setTitle(R.string.va135_app)
                .setItems(names, (dialog, index) -> {
                    if (Settings.Secure.putString(c.getContentResolver(), "va135_app",
                            list.get(index).getComponentName().flattenToString())) save("va135_back",8);
                }).setOnDismissListener(d -> redraw()).show();
    }

    private void gestures135(LinearLayout root) {
        Context c = requireContext();
        android.content.pm.PackageManager pm = c.getPackageManager();
        boolean flash = pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_FLASH);
        android.hardware.SensorManager sm = c.getSystemService(android.hardware.SensorManager.class);
        boolean back = false;
        try {
            if (sm != null) for (android.hardware.Sensor s : sm.getSensorList(android.hardware.Sensor.TYPE_ALL)) {
                if (s.getType() == 65581 && "com.motorola.sensor.tap".equals(s.getStringType())) back = true;
            }
        } catch (RuntimeException ignored) { back = false; }
        if (back) {
            section(root, R.string.va135_back);
            gestureCard(root,1);
            int[] labels = {R.string.atelier_off, R.string.va135_shot, R.string.va135_torch,
                    R.string.va135_camera, R.string.va135_play, R.string.va135_next,
                    R.string.va135_notifications, R.string.va135_quick, R.string.va135_app,
                    R.string.va135_lock};
            java.util.ArrayList<Integer> actions = new java.util.ArrayList<>();
            java.util.ArrayList<String> titles = new java.util.ArrayList<>();
            for (int i=0; i<labels.length; i++) {
                if (i==2 && !flash || i==3 && !pm.hasSystemFeature(
                        android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) continue;
                actions.add(i);
                titles.add(getString(labels[i]));
            }
            int active = read("va135_back");
            radioList(root,titles.toArray(new String[0]),actions.indexOf(active),index -> {
                int action = actions.get(index);
                if (action == 8) chooseApp135();
                else if (save("va135_back", action)) redraw();
            });
            if (active == 8) shortcut(root,R.array.va_apps,R.string.va135_app,this::chooseApp135);
        }
        if (pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT)
                || pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND)) {
            gestureCard(root,0);
            toggle(root,R.string.va135_three,read("va135_three")==1,on -> save("va135_three",on?1:0));
        }
        if (new com.android.settings.gestures.DoubleTapPowerPreferenceController(c,
                "gesture_double_tap_power_input_summary").isAvailable()) {
            section(root,R.string.va135_power);
            gestureCard(root,2);
            if (flash) toggle(root,R.string.va135_torch_override,read("va135_power")==1,on -> {
                if (!save("va135_power",on?1:0)) return false;
                redraw();
                return true;
            });
            if (read("va135_power")==0 || !flash) shortcut(root,R.array.va_system,
                    R.string.va135_power_default, () -> new SubSettingLauncher(c)
                    .setDestination(com.android.settings.gestures.DoubleTapPowerSettings.class.getName())
                    .setSourceMetricsCategory(SettingsEnums.SETTINGS_HOMEPAGE).launch());
        }
        section(root,R.string.va135_vol);
        gestureCard(root,3);
        String music = LineageSettings.System.VOLBTN_MUSIC_CONTROLS;
        toggle(root,R.string.va135_music,LineageSettings.System.getInt(c.getContentResolver(),
                music,1)==1,on -> writeLineage(music,on?1:0));
    }

    private void controlsPage(LinearLayout root) {
        shortcut(root, R.array.va_system, R.string.va135_center,
                () -> choose("va135_center", R.string.va135_center));
        shortcut(root, R.array.va_data, R.string.va135_player,
                () -> choose("va135_player", R.string.va135_player));
        boolean separate = read(SIDE_PANELS) == 1;
        boolean swapped = read(SWAP_SIDES) == 1;
        panelSample(root);
        if (separate) {
            LinearLayout halves = stack(true);
            halves.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            for (int i = 0; i < 2; i++) {
                boolean qs = (i == 0) == swapped;
                TextView name = text(getString(qs ? R.string.atelier_controls
                        : R.string.notifications_title), 14, mAccent, true);
                name.setBackground(shape(mDisc, 18));
                name.setGravity(Gravity.CENTER);
                name.setPadding(dp(6), dp(10), dp(6), dp(10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
                if (i == 1) lp.leftMargin = dp(8);
                halves.addView(name, lp);
            }
            append(root, halves);
        }
        android.widget.RadioGroup modes = new android.widget.RadioGroup(requireContext());
        modes.setOrientation(LinearLayout.VERTICAL);
        modes.setBackground(shape(mSurface, 24));
        modes.setPadding(dp(16), dp(6), dp(16), dp(6));
        int[] names = {R.string.atelier_combined, R.string.atelier_separate};
        for (int i = 0; i < names.length; i++) {
            android.widget.RadioButton mode = new android.widget.RadioButton(requireContext());
            mode.setId(View.generateViewId());
            mode.setText(names[i]);
            mode.setTextSize(16);
            mode.setTextColor(ink());
            mode.setMinHeight(dp(56));
            mode.setButtonTintList(ColorStateList.valueOf(mAccent));
            modes.addView(mode, MATCH_PARENT, WRAP_CONTENT);
        }
        modes.check(modes.getChildAt(separate ? 1 : 0).getId());
        modes.setOnCheckedChangeListener((group, id) -> {
            int index = group.indexOfChild(group.findViewById(id));
            if (index == 0 || index == 1) {
                save(SIDE_PANELS, index);
                redraw();
            }
        });
        append(root, modes);
        if (separate) {
            toggle(root, R.string.atelier_swap_sides, swapped, checked -> {
                if (!save(SWAP_SIDES, checked ? 1 : 0)) return false;
                redraw();
                return true;
            });
        }
        ValkyOsCornerSpreadPreferenceController controller =
                new ValkyOsCornerSpreadPreferenceController(requireContext(),
                        "valkyos_qs_corner_spread");
        toggle(root, R.string.atelier_spread, controller.isChecked(), checked -> {
            try {
                if (controller.setChecked(checked) && controller.isChecked() == checked) {
                    return true;
                }
            } catch (RuntimeException e) {
                return unavailable();
            }
            return unavailable();
        });
    }

    private static final String EDGE = "valky_atelier_edge";
    private static final String VOLUME = "valky_atelier_volume";
    private static final String SLEEP = "valky_atelier_sleep";
    private static final String WAKE = "valky_atelier_wake";
    private static final String SPEED = "valky_atelier_speed";
    private static final String FONTS = "atelier_fonts";
    private static final String FONT_CATEGORY = "android.theme.customization.font";

    private void section(LinearLayout root, int title) {
        TextView label = text(getString(title), 15, mAccent, true);
        label.setPaddingRelative(dp(8), dp(6), dp(8), 0);
        append(root, label);
    }

    private void chooseValue(LinearLayout root, String key, String[] names) {
        radioList(root, names, read(key), index -> {
            save(key, index);
            redraw();
        });
    }

    private int value(String key, int fallback) {
        return Settings.Secure.getInt(requireContext().getContentResolver(), key, fallback);
    }

    private void range(LinearLayout root, String key, int title, int min, int max, int fallback) {
        int unit = "volume_dialog_dismiss_timeout".equals(key) ? 1000 : 1;
        int initial = Math.max(min, Math.min(max, value(key, fallback * unit) / unit));
        LinearLayout card = stack(false);
        card.setPadding(dp(16), dp(12), dp(16), dp(4));
        card.setBackground(shape(mSurface, 22));
        TextView label = text(getString(title, initial), 16, ink(), true);
        card.addView(label);
        android.widget.SeekBar seek = new android.widget.SeekBar(requireContext());
        seek.setMax(max - min);
        seek.setProgress(initial - min);
        seek.setMinHeight(dp(48));
        seek.setThumbTintList(ColorStateList.valueOf(mAccent));
        seek.setProgressTintList(ColorStateList.valueOf(mAccent));
        seek.setContentDescription(label.getText());
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            private boolean dragging;
            @Override public void onStartTrackingTouch(android.widget.SeekBar bar) {
                dragging = true;
            }
            @Override public void onProgressChanged(android.widget.SeekBar bar, int v, boolean user) {
                label.setText(getString(title, min + v));
                bar.setContentDescription(label.getText());
                if (user && !dragging) {
                    save(key, (min + v) * unit);
                    redraw();
                }
            }
            @Override public void onStopTrackingTouch(android.widget.SeekBar bar) {
                dragging = false;
                save(key, (min + bar.getProgress()) * unit);
                redraw();
            }
        });
        card.addView(seek, MATCH_PARENT, WRAP_CONTENT);
        append(root, card);
    }

    private void palette(LinearLayout root, String key, boolean automatic) {
        section(root, R.string.at125_color);
        int current = value(key, automatic ? 0 : 0xffadcaff);
        if (automatic) {
            toggle(root, R.string.at125_app, current == 0, enabled -> {
                boolean ok = save(key, enabled ? 0 : mAccent);
                if (ok) redraw();
                return ok;
            });
        }
        android.widget.HorizontalScrollView strip =
                new android.widget.HorizontalScrollView(requireContext());
        LinearLayout swatches = stack(true);
        String[] names = options(THEME);
        for (int i = 1; i < COLORS.length; i++) {
            int color = COLORS[i];
            ImageView circle = new ImageView(requireContext());
            GradientDrawable dot = shape(color, 20);
            if (current == color) dot.setStroke(dp(3), ink());
            circle.setBackground(dot);
            circle.setSelected(current == color);
            circle.setContentDescription(names[i]);
            circle.setOnClickListener(v -> {
                if (save(key, color)) redraw();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
            lp.setMarginEnd(dp(10));
            swatches.addView(circle, lp);
        }
        strip.addView(swatches);
        append(root, strip);
        android.widget.Button custom = new android.widget.Button(requireContext());
        custom.setText(R.string.valkyos_clock_choose_color);
        custom.setAllCaps(false);
        custom.setOnClickListener(v -> {
            android.widget.EditText edit = new android.widget.EditText(requireContext());
            edit.setSingleLine();
            edit.setText(String.format(java.util.Locale.ROOT, "#%06X",
                    (current == 0 ? mAccent : current) & 0xffffff));
            edit.selectAll();
            android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(requireContext())
                    .setTitle(R.string.valkyos_clock_color_hex_label).setView(edit)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, null).show();
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
                String hex = edit.getText().toString().trim();
                if (!hex.matches("#[0-9a-fA-F]{6}")) {
                    edit.setError(getString(R.string.valkyos_clock_color_invalid));
                    return;
                }
                if (save(key, Color.parseColor(hex))) {
                    dialog.dismiss();
                    redraw();
                }
            });
        });
        append(root, custom);
    }

    private void edgePage(LinearLayout root) {
        int mode = read(EDGE);
        if (mode > 0) {
            int color = read(EDGE + "_color");
            sample125(root, mode, color == 0 ? 0xff8fbcff : color,
                    3 + 2 * read(EDGE + "_thickness"), 1500 + 1000 * read(EDGE + "_duration"));
        }
        chooseValue(root, EDGE, labels(R.string.atelier_off, R.string.va_pulse,
                R.string.at125_travel, R.string.at125_breathe));
        if (mode == 0) return;
        section(root, R.string.at125_thickness);
        chooseValue(root, EDGE + "_thickness", labels(R.string.at125_thin, R.string.at125_medium,
                R.string.at125_wide));
        section(root, R.string.at125_time);
        chooseValue(root, EDGE + "_duration", getResources().getStringArray(R.array.at125_times));
        palette(root, EDGE + "_color", true);
    }

    private void transitionPage(LinearLayout root) {
        String[] modes = labels(R.string.va_original, R.string.at125_fade,
                R.string.at125_vertical, R.string.at125_horizontal);
        section(root, R.string.at125_off);
        displayPreview(root, SLEEP, modes);
        section(root, R.string.at125_on);
        displayPreview(root, WAKE, modes);
        section(root, R.string.at125_speed);
        chooseValue(root, SPEED, labels(R.string.at125_normal, R.string.at125_fast,
                R.string.at125_instant));
    }

    private void sample125(LinearLayout root, int mode, int color, int thickness, int duration) {
        View stage = new View(requireContext()) {
            final android.graphics.Paint paint = new android.graphics.Paint(1);
            final android.graphics.Path outline = new android.graphics.Path();
            final android.graphics.Path trail = new android.graphics.Path();
            final android.graphics.PathMeasure path = new android.graphics.PathMeasure();
            final android.animation.ValueAnimator motion = android.animation.ValueAnimator.ofFloat(0, 1);
            {
                setBackground(shape(0xff111520, 20));
                setClipToOutline(true);
                setContentDescription(getString(R.string.va_replay));
                motion.setDuration(Math.max(100, Math.min(3500, duration)));
                motion.setInterpolator(new android.view.animation.LinearInterpolator());
                motion.addUpdateListener(anim -> invalidate());
                setOnClickListener(v -> motion.start());
            }
            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                motion.start();
            }
            @Override protected void onDetachedFromWindow() {
                motion.cancel();
                super.onDetachedFromWindow();
            }
            @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
                outline.rewind();
                outline.addRoundRect(dp(5), dp(5), w - dp(5), h - dp(5),
                        dp(16), dp(16), android.graphics.Path.Direction.CW);
                path.setPath(outline, true);
            }
            private void glow(android.graphics.Canvas c, android.graphics.Path path,
                android.graphics.Paint p) {
            float width = p.getStrokeWidth();
            int alpha = p.getAlpha();
            float d = getResources().getDisplayMetrics().density;
            for (int i = 7; i > 0; i--) {
                p.setStrokeWidth(width + i * 8f * d);
                p.setAlpha(Math.round(alpha * .19f * (8 - i) / 7f));
                c.drawPath(path, p);
            }
            p.setAlpha(alpha);
            p.setStrokeWidth(width);
            c.drawPath(path, p);
        }

            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float p = motion.isRunning() ? motion.getAnimatedFraction() : .32f;
                float w = getWidth(), h = getHeight();
                paint.setColor(color);
                paint.setStrokeWidth(thickness * .5f * getResources().getDisplayMetrics().density);
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                if (mode == 2) {
                    float len = path.getLength(), end = (p * 2 % 1) * len, start = end - len * .28f;
                    trail.rewind();
                    if (start < 0) path.getSegment(len + start, len, trail, true);
                    path.getSegment(Math.max(0, start), end, trail, true);
                    paint.setAlpha((int) (255 * Math.min(1, (1 - p) * 8)));
                    glow(canvas, trail, paint);
                } else {
                    double wave = Math.sin(Math.PI * p * (mode == 1 ? 3 : 1));
                    paint.setAlpha(motion.isRunning() ? (int) (255 * wave * wave) : 255);
                    glow(canvas, outline, paint);
                }
            }
        };
        root.addView(stage, MATCH_PARENT, dp(126));
        TextView replay = text(getString(R.string.va_replay), 15, mAccent, true);
        replay.setGravity(Gravity.CENTER);
        replay.setMinHeight(dp(48));
        replay.setOnClickListener(v -> stage.performClick());
        append(root, replay);
    }

    private static final String BRIGHT = "valky_atelier_brightness";
    private static final String LINK = "valky_atelier_prism_link";
    private static final String SHARED = "valky_atelier_prism_shared";

    private String designKey(String source) {
        return read(LINK) == 1 ? SHARED : source + "_pillar";
    }

    private int design(String source) {
        String key = designKey(source);
        int id = value(key, SHARED.equals(key) ? 1 : 0);
        return id > 0 && id <= 8 ? id : 0;
    }

    private void linkStyles(LinearLayout root, String source) {
        toggle(root, R.string.va133_link, read(LINK) == 1, enabled -> {
            if (enabled && value(SHARED, -1) < 0) {
                int initial = design(source);
                if (initial == 0) initial = design(BRIGHT.equals(source) ? VOLUME : BRIGHT);
                if (!save(SHARED, initial == 0 ? 1 : initial)) return false;
            }
            boolean ok = save(LINK, enabled ? 1 : 0);
            if (ok) redraw();
            return ok;
        });
    }

    private View sunSample(int kind, int accent, boolean percent) {
        return new View(requireContext()) {
            final PrismTrack renderer = new PrismTrack();
            @Override protected void onDraw(android.graphics.Canvas c) {
                renderer.drawBrightness(c, getWidth(), getHeight(), kind, mPrismLevel / 100f,
                        accent, percent, getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
            }
        };
    }

    private void brightnessPage(LinearLayout root) {
        int selected = design(BRIGHT);
        int color = value(BRIGHT + "_color", 0xffadcaff);
        boolean percent = value(BRIGHT + "_percent", 1) != 0;
        int shown = selected == 0 ? 4 : selected;
        String[] names = {"Line", "Radio", "Wheel", "Capsule", "Steps", "Beads", "Wave", "Matrix"};
        LinearLayout demo = stack(false);
        demo.setBackground(shape(mDisc, 28));
        demo.setPadding(dp(14), dp(14), dp(14), dp(6));
        demo.addView(text(getString(R.string.prism_preview) + " · " + names[shown - 1],
                14, ink(), true));
        View[] samples = new View[9];
        samples[8] = sunSample(shown, color, percent);
        LinearLayout.LayoutParams frame = new LinearLayout.LayoutParams(MATCH_PARENT, dp(52));
        frame.topMargin = dp(10);
        demo.addView(samples[8], frame);
        android.widget.SeekBar level = new android.widget.SeekBar(requireContext());
        level.setContentDescription(getString(R.string.prism_preview));
        level.setProgress(mPrismLevel);
        level.setMinHeight(dp(48));
        level.setProgressTintList(ColorStateList.valueOf(mAccent));
        level.setThumbTintList(ColorStateList.valueOf(mAccent));
        demo.addView(level, MATCH_PARENT, WRAP_CONTENT);
        append(root, demo);
        linkStyles(root, BRIGHT);
        toggle(root, R.string.va133_enable, selected != 0, on -> {
            boolean ok = save(designKey(BRIGHT), on ? 4 : 0);
            if (ok) redraw();
            return ok;
        });
        toggle(root, R.string.va133_percent, percent, on -> {
            boolean ok = save(BRIGHT + "_percent", on ? 1 : 0);
            if (ok) redraw();
            return ok;
        });
        section(root, read(LINK) == 1 ? R.string.va133_shared : R.string.prism_design);
        int cols = getResources().getConfiguration().screenWidthDp < 360 ||
                getResources().getConfiguration().fontScale > 1.25f ? 1 : 2;
        for (int i = 0; i < 8; i += cols) {
            LinearLayout strip = stack(true);
            for (int j = i; j < i + cols; j++) {
                final int kind = j + 1;
                LinearLayout card = stack(false);
                decorate(card, () -> {
                    if (save(designKey(BRIGHT), kind)) redraw();
                });
                card.setPadding(dp(9), dp(12), dp(9), dp(10));
                card.setSelected(selected == kind);
                card.setContentDescription(names[j]);
                if (selected == kind) {
                    GradientDrawable bg = shape(mSurface, 24);
                    bg.setStroke(dp(2), mAccent);
                    card.setBackground(bg);
                }
                TextView title = text(names[j], 14, selected == kind ? mAccent : ink(), true);
                title.setPadding(dp(5), 0, 0, dp(6));
                card.addView(title);
                samples[j] = sunSample(kind, color, percent);
                card.addView(samples[j], MATCH_PARENT, dp(44));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
                if (j > i) lp.setMarginStart(dp(8));
                strip.addView(card, lp);
            }
            append(root, strip);
        }
        level.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(android.widget.SeekBar v) {}
            public void onStopTrackingTouch(android.widget.SeekBar v) {}
            public void onProgressChanged(android.widget.SeekBar v, int i, boolean user) {
                mPrismLevel = i;
                for (View sample : samples) sample.invalidate();
            }
        });
        palette(root, BRIGHT + "_color", false);
    }

    // A local lock-screen mock-up. Never send power events or capture the screen.
    private void displayPreview(LinearLayout root, String key, String[] modes) {
        boolean opening = WAKE.equals(key);
        FrameLayout backdrop = new FrameLayout(requireContext());
        backdrop.setBackground(shape(mDisc, 28));
        class PreviewPhone extends FrameLayout {
            final FrameLayout screen = new FrameLayout(requireContext());
            final android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(0f, 1f);
            int mode = read(key);

            PreviewPhone(Context context) {
                super(context);
                setBackground(shape(Color.BLACK, 22));
                setClipToOutline(true);
                addView(screen, MATCH_PARENT, MATCH_PARENT);
                setContentDescription(getString(R.string.va_replay));
                setOnClickListener(v -> play());
                anim.setInterpolator(new android.view.animation.LinearInterpolator());
                anim.addUpdateListener(a -> {
                    float phase = (float) a.getAnimatedValue();
                    // Hold the closed screen before restoring the thumbnail.
                    float visible = opening ? Math.min(1f, phase / .72f)
                            : phase < .65f ? 1f - phase / .65f : 0f;
                    if (!opening && phase >= .85f) {
                        screen.setClipBounds(null);
                        screen.setAlpha(Math.min(1f, (phase - .85f) / .15f));
                    } else if (mode == 1) {
                        screen.setAlpha(visible);
                    } else {
                        int w = screen.getWidth(), h = screen.getHeight();
                        int dx = mode == 3 ? Math.round((1f - visible) * w / 2f) : 0;
                        int dy = mode == 2 ? Math.round((1f - visible) * h / 2f) : 0;
                        screen.setClipBounds(new android.graphics.Rect(dx, dy, w - dx, h - dy));
                    }
                });
            }

            void play() {
                if (mode == 0 || !isAttachedToWindow()) return;
                anim.cancel();
                screen.setClipBounds(null);
                screen.setAlpha(1f);
                int speed = read(SPEED);
                // Slow down the demonstration only, so the direction is visible.
                anim.setDuration(speed == 1 ? 1050 : speed == 2 ? 750 : 1450);
                anim.start();
            }

            @Override protected void onDetachedFromWindow() {
                anim.cancel();
                super.onDetachedFromWindow();
            }
        }
        PreviewPhone phone = new PreviewPhone(requireContext());
        ImageView paper = new ImageView(requireContext());
        paper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        loadPaper(paper, android.app.WallpaperManager.FLAG_LOCK);
        phone.screen.addView(paper, MATCH_PARENT, MATCH_PARENT);
        View dim = new View(requireContext());
        dim.setBackgroundColor(0x41000000);
        phone.screen.addView(dim, MATCH_PARENT, MATCH_PARENT);
        android.widget.TextClock clock = new android.widget.TextClock(requireContext());
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(25);
        clock.setSingleLine();
        clock.setGravity(Gravity.CENTER);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setAutoSizeTextTypeUniformWithConfiguration(10, 25, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        FrameLayout.LayoutParams time = new FrameLayout.LayoutParams(MATCH_PARENT, dp(42));
        time.setMargins(dp(6), dp(23), dp(6), 0);
        phone.screen.addView(clock, time);
        View lens = new View(requireContext());
        lens.setBackground(shape(Color.BLACK, 6));
        FrameLayout.LayoutParams cut = new FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        cut.topMargin = dp(6);
        phone.screen.addView(lens, cut);
        View handle = new View(requireContext());
        handle.setBackground(shape(Color.WHITE, 2));
        FrameLayout.LayoutParams bottom = new FrameLayout.LayoutParams(dp(34), dp(3), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bottom.bottomMargin = dp(7);
        phone.screen.addView(handle, bottom);
        backdrop.addView(phone, new FrameLayout.LayoutParams(dp(112), dp(222), Gravity.CENTER));
        root.addView(backdrop, MATCH_PARENT, dp(246));
        TextView replay = text(getString(R.string.va_replay), 15, mAccent, true);
        replay.setGravity(Gravity.CENTER);
        replay.setMinHeight(dp(48));
        replay.setOnClickListener(v -> phone.performClick());
        append(root, replay);
        backdrop.setVisibility(phone.mode == 0 ? View.GONE : View.VISIBLE);
        replay.setVisibility(backdrop.getVisibility());
        radioList(root, modes, phone.mode, index -> {
            if (!save(key, index)) {
                redraw();
                return;
            }
            phone.anim.cancel();
            phone.mode = index;
            backdrop.setVisibility(index == 0 ? View.GONE : View.VISIBLE);
            replay.setVisibility(backdrop.getVisibility());
            if (index != 0) {
                phone.postOnAnimation(() -> {
                    if (!phone.isAttachedToWindow() || phone.mode != index) return;
                    phone.requestRectangleOnScreen(
                            new android.graphics.Rect(0, 0, phone.getWidth(), phone.getHeight()), true);
                    phone.play();
                });
            }
        });
    }

    private int mPrismLevel = 62;

    private View prismSample(int kind, int accent, boolean percent) {
        return new View(requireContext()) {
            private final PrismTrack renderer = new PrismTrack();
            private final android.graphics.Paint speaker =
                    new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                float progress = mPrismLevel / 100f;
                renderer.draw(c, getWidth(), getHeight(), kind, progress, accent, percent, true, false);
                c.save();
                float scale = Math.min(getWidth() / 66f, getHeight() / 130f);
                c.translate(getWidth()/2f, getHeight() - 18 * scale);
                c.scale(scale, scale);
                speaker.setColor(PrismTrack.iconColor(kind, progress, true));
                speaker.setStrokeWidth(2);
                speaker.setStyle(android.graphics.Paint.Style.FILL);
                c.drawRect(-9, -3, -4, 3, speaker);
                for (int i = 0; i < 5; i++) c.drawLine(-5+i,-3-i,-5+i,3+i,speaker);
                speaker.setStyle(android.graphics.Paint.Style.STROKE);
                c.drawArc(-5,-6,7,6,-55,110,false,speaker);
                c.restore();
            }
        };
    }

    private void prismGallery(LinearLayout root, int selected, int color, boolean percent,
            View preview) {
        linkStyles(root, VOLUME);
        section(root, read(LINK) == 1 ? R.string.va133_shared : R.string.prism_design);
        String[] names = {"Line", "Radio", "Wheel", "Capsule", "Steps", "Beads", "Wave", "Matrix"};
        View[] samples = new View[8];
        int columns = getResources().getConfiguration().fontScale > 1.15f
                || getResources().getConfiguration().screenWidthDp < 360 ? 2 : 4;
        for (int start = 0; start < 8; start += columns) {
            LinearLayout line = stack(true);
            for (int j = start; j < start + columns; j++) {
                final int kind = j+1;
                LinearLayout card = stack(false);
                card.setGravity(Gravity.CENTER);
                card.setPadding(0, dp(9), 0, dp(9));
                decorate(card, () -> {
                    if (save(designKey(VOLUME), kind)) redraw();
                });
                card.setSelected(selected == kind);
                card.setContentDescription(names[j]);
                if (kind == selected) {
                    GradientDrawable frame = shape(mSurface, 25);
                    frame.setStroke(dp(2), mAccent);
                    card.setBackground(frame);
                }
                samples[j] = prismSample(kind, color, percent);
                card.addView(samples[j], dp(44), dp(98));
                TextView name = text(names[j], 12, ink(), true);
                name.setGravity(Gravity.CENTER);
                name.setPadding(0, dp(6), 0, 0);
                card.addView(name);
                LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
                layout.setMargins(dp(2), 0, dp(2), 0);
                line.addView(card, layout);
            }
            append(root, line);
        }
        android.widget.SeekBar level = new android.widget.SeekBar(requireContext());
        level.setContentDescription(getString(R.string.prism_preview));
        level.setProgress(mPrismLevel);
        level.setMinHeight(dp(48));
        level.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(android.widget.SeekBar v) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar v) {}
            @Override public void onProgressChanged(android.widget.SeekBar v,int i,boolean user) {
                mPrismLevel = i;
                for (View sample : samples) sample.invalidate();
                preview.invalidate();
            }
        });
        append(root, level);
        toggle(root, R.string.prism_enable, selected != 0, enabled -> {
            boolean ok = save(designKey(VOLUME), enabled ? 2 : 0);
            if (ok) redraw();
            return ok;
        });
        if (selected != 0) {
            toggle(root, R.string.prism_percent, percent, enabled -> {
                boolean ok = save(VOLUME + "_percent", enabled ? 1 : 0);
                if (ok) redraw();
                return ok;
            });
        }
        range(root, "volume_dialog_dismiss_timeout", R.string.prism_timeout, 1, 8, 3);
    }

    private void volumePage(LinearLayout root) {
        int saved = design(VOLUME);
        int pillar = saved >= 1 && saved <= 8 ? saved : 0;
        boolean percent = value(VOLUME + "_percent", 1) != 0;
        int mode = read(VOLUME);
        int opacity = value(VOLUME + "_opacity", mode == 2 ? 65 : 95);
        int radius = value(VOLUME + "_radius", mode == 1 ? 12 : 30);
        int color = value(VOLUME + "_color", 0xffadcaff);
        boolean left = LineageSettings.Secure.getInt(requireContext().getContentResolver(),
                LineageSettings.Secure.VOLUME_PANEL_ON_LEFT, 0) != 0;
        FrameLayout stage = new FrameLayout(requireContext());
        stage.setBackground(shape(mDisc, 24));
        LinearLayout surface = stack(false);
        surface.setGravity(Gravity.CENTER);
        int bg = mode == 1 ? 0xff101219 : mode == 2 ? 0xff34445d : mode == 3
                ? Color.rgb(Color.red(color)/4, Color.green(color)/4, Color.blue(color)/4) : mSurface;
        GradientDrawable panel = shape(bg, mode == 0 ? 30 : radius);
        if (mode != 0) panel.setAlpha(255 * opacity / 100);
        if (mode == 3 || mode == 2) panel.setStroke(dp(1), mode == 3 ? color : 0x80ffffff);
        surface.setBackground(panel);
        View track = pillar == 0 ? new View(requireContext()) : prismSample(pillar, color, percent);
        if (pillar == 0) track.setBackground(shape(mode == 1 ? Color.WHITE : mode == 2 ? 0xffbbddff
                : mode == 3 ? color : mAccent, 16));
        if (pillar == 0) surface.addView(track, dp(mode == 1 ? 20 : 32), dp(84));
        else surface.addView(track, dp(48), dp(120));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(58), dp(132),
                Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
        lp.setMargins(dp(16), 0, dp(16), 0);
        stage.addView(surface, lp);
        root.addView(stage, MATCH_PARENT, dp(158));
        prismGallery(root, pillar, color, percent, track);
        section(root, R.string.at125_style);
        chooseValue(root, VOLUME, labels(R.string.va_original, R.string.at125_min,
                R.string.at125_glass, R.string.atelier_title));
        toggle(root, R.string.va130_keys, value("valky_volume_key_haptics", 1) != 0,
                checked -> save("valky_volume_key_haptics", checked ? 1 : 0));
        toggle(root, R.string.at125_left, left, enabled -> {
            boolean ok = LineageSettings.Secure.putInt(requireContext().getContentResolver(),
                    LineageSettings.Secure.VOLUME_PANEL_ON_LEFT, enabled ? 1 : 0);
            if (ok) redraw();
            return ok;
        });
        if (mode != 0) {
            range(root, VOLUME + "_opacity", R.string.at125_opacity, 40, 100, opacity);
            range(root, VOLUME + "_radius", R.string.at125_radius, 0, 36, radius);
        }
        if (mode == 3 || pillar == 2 || pillar == 3 || pillar == 7)
            palette(root, VOLUME + "_color", false);
    }

    private void fontsPage(LinearLayout root) {
        String[] packages = {"", "org.lineageos.overlay.font.lato",
                "org.lineageos.overlay.font.rubik", "com.android.theme.font.notoserifsource"};
        String[] families = {"google-sans-flex", "lato", "rubik", "serif"};
        String[] names = {getString(R.string.at125_default_font), "Lato", "Rubik",
                "Noto Serif / Source Sans Pro"};
        String active;
        try {
            active = themeData().optString(FONT_CATEGORY);
        } catch (org.json.JSONException e) {
            unavailable();
            return;
        }
        for (int i = 0; i < packages.length; i++) {
            String name = packages[i];
            boolean current = name.equals(active);
            LinearLayout card = stack(false);
            card.setPadding(dp(20), dp(16), dp(20), dp(16));
            decorate(card, () -> {
                try {
                    org.json.JSONObject latest = themeData();
                    if (name.isEmpty()) latest.remove(FONT_CATEGORY);
                    else latest.put(FONT_CATEGORY, name);
                    if (Settings.Secure.putString(requireContext().getContentResolver(),
                            Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                            latest.toString())) redraw();
                    else unavailable();
                } catch (org.json.JSONException | SecurityException e) {
                    unavailable();
                }
            });
            TextView title = text((current ? "✓  " : "") + names[i], 19, ink(), true);
            title.setTypeface(Typeface.create(families[i], Typeface.NORMAL));
            TextView sample = text(getString(R.string.at125_sample), 17, ink(), false);
            sample.setTypeface(Typeface.create(i == 3 ? "source-sans-pro" : families[i],
                    Typeface.NORMAL));
            card.addView(title);
            card.addView(sample);
            card.setSelected(current);
            if (current) card.setBackground(shape(mDisc, 24));
            append(root, card);
        }
    }

    private org.json.JSONObject themeData() throws org.json.JSONException {
        String json = Settings.Secure.getString(requireContext().getContentResolver(),
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES);
        return json == null || json.isEmpty() ? new org.json.JSONObject()
                : new org.json.JSONObject(json);
    }

    private static final String ALERT = "valky_atelier_alert";

    private void alertsPage(LinearLayout root) {
        String[] modes = getResources().getStringArray(R.array.va131_modes);
        int style = Math.max(0, Math.min(2, read(ALERT)));
        int color = value(ALERT + "_color", 0xffadcaff) | 0xff000000;
        int opacity = Math.max(55, Math.min(100, value(ALERT + "_opacity", 95)));
        int secs = Math.max(2, Math.min(10, value(ALERT + "_time", 5)));
        FrameLayout stage = new FrameLayout(requireContext());
        stage.setBackground(shape(mDisc, 26));
        stage.setClipToOutline(true);
        ImageView wall = new ImageView(requireContext());
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wall.setImageResource(R.drawable.atelier_ember_dunes);
        stage.addView(wall, MATCH_PARENT, MATCH_PARENT);
        LinearLayout banner = stack(true);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(dp(12), dp(7), dp(12), dp(7));
        boolean island = style == 2;
        GradientDrawable bg = shape(style == 0 ? mSurface
                : android.graphics.Color.argb(opacity * 255 / 100, 12, 12, 18), 26);
        if (style != 0) bg.setStroke(dp(1), color);
        banner.setBackground(bg);
        int iconSize = dp(island ? 26 : style == 1 ? 34 : 40);
        ImageView icon = new ImageView(requireContext());
        icon.setImageResource(android.R.drawable.ic_dialog_email);
        icon.setImageTintList(ColorStateList.valueOf(0xff13131a));
        icon.setBackground(shape(color, 24));
        icon.setPadding(dp(4), dp(4), dp(4), dp(4));
        banner.addView(icon, iconSize, iconSize);
        LinearLayout labels = stack(false);
        labels.setPadding(dp(8), 0, dp(4), 0);
        TextView name = text("ValkyOS", 14, style == 0 ? ink() : android.graphics.Color.WHITE, true);
        name.setSingleLine();
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(name);
        if (!island) {
            TextView msg = text(getString(R.string.va131_example), 13,
                    style == 0 ? ink() : 0xffdfdfe8, false);
            msg.setMaxLines(style == 0 ? 2 : 1);
            msg.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(msg);
        }
        banner.addView(labels, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        if (island) {
            View lens = new View(requireContext());
            lens.setBackground(shape(android.graphics.Color.BLACK, 15));
            banner.addView(lens, dp(22), dp(22));
        }
        TextView now = text(getString(R.string.va131_now), 12, style == 0 ? ink() : android.graphics.Color.WHITE, false);
        now.setGravity(Gravity.END);
        banner.addView(now, new LinearLayout.LayoutParams(island ? 0 : WRAP_CONTENT,
                WRAP_CONTENT, island ? 1 : 0));
        if (island) banner.addView(new View(requireContext()), iconSize, 1);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(island ? 12 : 30);
        lp.leftMargin = lp.rightMargin = dp(island ? 28 : style == 1 ? 20 : 10);
        banner.setMinimumHeight(dp(island ? 44 : style == 1 ? 58 : 80));
        stage.addView(banner, lp);
        stage.setMinimumHeight(dp(148));
        TextView replay = text(getString(R.string.va131_replay), 13, android.graphics.Color.WHITE, true);
        replay.setBackground(shape(0xb0000000, 16));
        replay.setPadding(dp(10), dp(4), dp(10), dp(4));
        FrameLayout.LayoutParams foot = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        foot.bottomMargin = dp(6);
        stage.addView(replay, foot);
        Runnable hide = () -> banner.animate().alpha(0f).setDuration(170).start();
        stage.setOnClickListener(v -> {
            banner.removeCallbacks(hide);
            banner.animate().cancel();
            banner.setTranslationY(-dp(24));
            banner.setAlpha(0f);
            banner.animate().translationY(0).alpha(1f).setDuration(200).start();
            banner.postDelayed(hide, secs * 1000L);
        });
        append(root, stage);
        section(root, R.string.va131_style);
        chooseValue(root, ALERT, modes);
        range(root, ALERT + "_time", R.string.va131_time, 2, 10, 5);
        toggle(root, R.string.va131_quiet, read(ALERT + "_quiet") == 1,
                checked -> save(ALERT + "_quiet", checked ? 1 : 0));
        if (style != 0) {
            range(root, ALERT + "_opacity", R.string.va131_opacity, 55, 100, 95);
            palette(root, ALERT + "_color", false);
        }
    }

    private void effectsPage(LinearLayout root) {
        link(root, R.array.va_gestures, R.string.va_fp_style, FP_STYLE);
        link(root, R.array.va_sun, R.string.va_fingerprint, FP);
        link(root, R.array.va_battery, R.string.va_wire_style, WIRE_STYLE);
        link(root, R.array.va_sun, R.string.va_charging, POWER);
        if (UserHandle.myUserId() == 0) {
            link(root, R.array.va_system, R.string.va_boot, BOOT);
            caption(root, R.string.va_note);
        } else {
            caption(root, R.string.va_boot_owner);
        }
        section(root, R.string.va130_typing);
        toggle(root, R.string.va130_slide, read("valky_cursor_slide") == 1,
                checked -> save("valky_cursor_slide", checked ? 1 : 0));
        toggle(root, R.string.va130_letter, read("valky_letter_fade") == 1,
                checked -> save("valky_letter_fade", checked ? 1 : 0));
        toggle(root, R.string.va130_blink, read("valky_cursor_fade") == 1,
                checked -> save("valky_cursor_fade", checked ? 1 : 0));
    }

    // The page name comes from fragment arguments. Only these fixed keys may be written.
    private TextView studioButton(String label, Runnable action) {
        TextView b = text(label, 14, ink(), true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        b.setMinHeight(dp(48));
        b.setBackground(shape(mDisc, 24));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void systemColors(LinearLayout root) {
        Context c = requireContext();
        int[] draft = StudioProfiles.currentPalette(c);
        section(root, R.string.va136_preview);
        LinearLayout sample = stack(false);
        sample.setPadding(dp(16), dp(16), dp(16), dp(16));
        append(root, sample);
        TextView title = text("", 18, ink(), true);
        sample.addView(title);
        LinearLayout tiles = stack(true);
        tiles.setPadding(0, dp(12), 0, dp(12));
        sample.addView(tiles);
        TextView wifi = studioButton("Wi-Fi", () -> {});
        TextView bt = studioButton("Bluetooth", () -> {});
        wifi.setClickable(false);
        bt.setClickable(false);
        tiles.addView(wifi, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        lp.setMarginStart(dp(8));
        tiles.addView(bt, lp);
        android.widget.Switch example = new android.widget.Switch(c);
        example.setText(R.string.atelier_dark);
        example.setTextColor(ink());
        example.setChecked(true);
        example.setClickable(false);
        example.setFocusable(false);
        sample.addView(example, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout palette = stack(false);
        palette.setPadding(dp(12), dp(10), dp(12), dp(12));
        palette.setBackground(shape(mSurface, 24));
        append(root, palette);
        android.widget.SeekBar slider = new android.widget.SeekBar(c);
        slider.setContentDescription(getString(R.string.va136_colors));
        slider.setMax(360);
        slider.setProgress(draft[0]);
        slider.setSplitTrack(false);
        GradientDrawable spectrum = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED});
        spectrum.setCornerRadius(dp(16));
        slider.setProgressTintList(null);
        slider.setProgressDrawable(spectrum);
        palette.addView(slider, MATCH_PARENT, dp(54));
        String[] names = labels(R.string.va136_neutral, R.string.va136_soft,
                R.string.va136_bright, R.string.va136_bold);
        TextView[] chips = new TextView[4];
        TextView auto = studioButton(getString(R.string.va136_paper), () -> {});
        palette.addView(auto, MATCH_PARENT, WRAP_CONTENT);
        Runnable paint = () -> {
            int color = draft[1] < 0 ? StudioProfiles.wall(c)
                    : StudioProfiles.seed(draft[0], draft[1]);
            title.setText(draft[1] < 0 ? getString(R.string.va136_paper)
                    : String.format(java.util.Locale.ROOT, "%d°   #%06X", draft[0], color & 0xffffff));
            title.setTextColor(ink());
            sample.setBackground(shape(androidx.core.graphics.ColorUtils.blendARGB(mSurface, color, .13f), 26));
            wifi.setBackground(shape(color, 26));
            wifi.setTextColor(Color.luminance(color) > .18f ? Color.BLACK : Color.WHITE);
            example.setThumbTintList(ColorStateList.valueOf(color));
            example.setTrackTintList(ColorStateList.valueOf(mDisc));
            slider.setThumbTintList(ColorStateList.valueOf(color));
            auto.setSelected(draft[1] < 0);
            auto.setText((draft[1] < 0 ? "✓  " : "") + getString(R.string.va136_paper));
            for (int i = 0; i < 4; ++i) {
                boolean on = i == draft[1];
                int seed = StudioProfiles.seed(draft[0], i);
                chips[i].setSelected(on);
                chips[i].setTextColor(on ? (Color.luminance(seed) > .18f ? Color.BLACK : Color.WHITE) : ink());
                GradientDrawable g = shape(on ? seed : mSurface, 22);
                g.setStroke(dp(2), seed);
                chips[i].setBackground(g);
            }
        };
        int columns = getResources().getConfiguration().screenWidthDp < 400
                || getResources().getConfiguration().fontScale > 1.1f ? 2 : 4;
        LinearLayout line = null;
        for (int i = 0; i < 4; i++) {
            if (i % columns == 0) {
                line = stack(true);
                palette.addView(line, MATCH_PARENT, WRAP_CONTENT);
            }
            final int n = i;
            chips[i] = studioButton(names[i], () -> { draft[1] = n; paint.run(); });
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            cell.setMargins(dp(3), dp(6), dp(3), 0);
            line.addView(chips[i], cell);
        }
        slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int progress, boolean byUser) {
                if (!byUser) return;
                draft[0] = progress;
                if (draft[1] < 0) draft[1] = 2;
                paint.run();
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) {}
            public void onStopTrackingTouch(android.widget.SeekBar s) {}
        });
        auto.setOnClickListener(v -> { draft[1] = -1; paint.run(); });
        paint.run();
        append(root, studioButton(getString(R.string.apply), () ->
                studioResult(StudioProfiles.palette(c, draft[0], draft[1]))));
    }

    private void studioResult(boolean ok) {
        if (isAdded()) Toast.makeText(requireContext(), ok ? R.string.va136_ok
                : R.string.va136_failed, Toast.LENGTH_SHORT).show();
    }

    private void haptics(LinearLayout root) {
        Context c = requireContext();
        android.os.Vibrator motor = c.getSystemService(android.os.Vibrator.class);
        boolean available = motor != null && motor.hasVibrator();
        section(root, R.string.va136_charge);
        boolean sound = value(Settings.Secure.CHARGING_SOUNDS_ENABLED, 1) != 0;
        boolean separate = read("va136_independent_charge") != 0;
        boolean buzz = value(Settings.Secure.CHARGING_VIBRATION_ENABLED, 1) != 0 && (sound || separate);
        toggle(root, R.string.va136_chime, sound, on -> {
            if (available && !separate && (!save(Settings.Secure.CHARGING_VIBRATION_ENABLED,
                    value(Settings.Secure.CHARGING_VIBRATION_ENABLED, 1) != 0 && sound ? 1 : 0)
                    || !save("va136_independent_charge", 1))) return false;
            boolean ok = save(Settings.Secure.CHARGING_SOUNDS_ENABLED, on ? 1 : 0);
            redraw();
            return ok;
        });
        if (!available) return;
        toggle(root, R.string.va136_buzz, buzz, on -> {
            boolean ok = save(Settings.Secure.CHARGING_VIBRATION_ENABLED, on ? 1 : 0)
                    && save("va136_independent_charge", 1);
            redraw();
            return ok;
        });
        if (c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT)) {
            section(root, R.string.atelier_lock);
            toggle(root, R.string.va136_unlock, read("va135_fp_silent") == 0,
                    on -> save("va135_fp_silent", on ? 0 : 1));
        }
        int max = Math.min(3, getResources().getInteger(R.integer.config_vibration_supported_intensity_levels));
        if (max < 1) return;
        section(root, R.string.va136_touch);
        android.content.ContentResolver cr = c.getContentResolver();
        int fallback = motor.getDefaultVibrationIntensity(android.os.VibrationAttributes.USAGE_TOUCH);
        int current = Settings.System.getInt(cr, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0
                ? 0 : Settings.System.getInt(cr, Settings.System.HAPTIC_FEEDBACK_INTENSITY, fallback);
        String[] levels = max == 1 ? labels(R.string.atelier_off, R.string.atelier_on)
                : max == 2 ? labels(R.string.atelier_off, R.string.va136_low, R.string.va136_high)
                : labels(R.string.atelier_off, R.string.va136_low, R.string.at125_medium, R.string.va136_high);
        radioList(root, levels, Math.min(max, current), n -> {
            int selected = max == 1 && n != 0 ? Math.max(1, fallback) : n;
            boolean ok = Settings.System.putInt(cr, Settings.System.HAPTIC_FEEDBACK_INTENSITY, selected)
                    && Settings.System.putInt(cr, Settings.System.HARDWARE_HAPTIC_FEEDBACK_INTENSITY,
                            selected == 0 ? fallback : selected)
                    && Settings.System.putInt(cr, Settings.System.HAPTIC_FEEDBACK_ENABLED, selected == 0 ? 0 : 1);
            if (!ok) unavailable();
            else if (selected != 0) root.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            redraw();
        });
    }

    private String exportData;
    private final androidx.activity.result.ActivityResultLauncher<String> exportStyle =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .CreateDocument("application/json"), uri -> {
                String json = exportData;
                exportData = null;
                if (uri == null) return;
                if (json == null || !"content".equals(uri.getScheme())) { studioResult(false); return; }
                Context c = requireContext().getApplicationContext();
                android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
                    try (java.io.OutputStream out = c.getContentResolver().openOutputStream(uri, "wt")) {
                        out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    } catch (Exception e) {
                        c.getMainExecutor().execute(() -> studioResult(false));
                        return;
                    }
                    c.getMainExecutor().execute(() -> studioResult(true));
                });
            });

    private final androidx.activity.result.ActivityResultLauncher<String[]> importStyle =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .OpenDocument(), uri -> {
                if (uri == null) return;
                if (!"content".equals(uri.getScheme())) { studioResult(false); return; }
                Context c = requireContext().getApplicationContext();
                android.os.AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
                    try (java.io.InputStream in = c.getContentResolver().openInputStream(uri)) {
                        byte[] bytes = in.readNBytes(16385);
                        if (bytes.length > 16384) throw new java.io.IOException();
                        String json = StudioProfiles.checked(new String(bytes,
                                java.nio.charset.StandardCharsets.UTF_8)).toString();
                        c.getMainExecutor().execute(() -> {
                            if (isAdded() && getView() != null) nameStyle(json);
                        });
                    } catch (Exception e) {
                        c.getMainExecutor().execute(() -> studioResult(false));
                    }
                });
            });

    private android.content.SharedPreferences styles() {
        return requireContext().getSharedPreferences("atelier_visual_v1", Context.MODE_PRIVATE);
    }

    private void nameStyle(String json) {
        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setHint(R.string.va136_name);
        input.setSingleLine();
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(36)});
        new android.app.AlertDialog.Builder(requireContext()).setTitle(R.string.va136_profiles)
                .setView(input).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d,w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty() || styles().contains(name)) { studioResult(false); return; }
                    styles().edit().putString(name, json).apply();
                    redraw();
                }).show();
    }

    private void visualProfiles(LinearLayout root) {
        section(root, R.string.va136_profiles);
        append(root, studioButton(getString(R.string.va136_save), () -> {
            try {
                nameStyle(StudioProfiles.checked(StudioProfiles.snapshot(requireContext()).toString()).toString());
            } catch (Exception e) { studioResult(false); }
        }));
        append(root, studioButton(getString(R.string.va136_import), () ->
                importStyle.launch(new String[]{"application/json", "text/plain"})));
        for (String name : new java.util.TreeSet<>(styles().getAll().keySet())) {
            String json = styles().getString(name, "");
            LinearLayout card = stack(false);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(shape(mSurface, 24));
            append(root, card);
            card.addView(text(name, 17, ink(), true));
            TextView apply = studioButton(getString(R.string.apply), () ->
                    studioResult(StudioProfiles.apply(requireContext(), json)));
            apply.setBackground(shape(mAccent, 24));
            apply.setTextColor(Color.luminance(mAccent) > .18f ? Color.BLACK : Color.WHITE);
            card.addView(apply, MATCH_PARENT, WRAP_CONTENT);
            LinearLayout actions = stack(true);
            card.addView(actions);
            actions.addView(studioButton(getString(R.string.va136_export), () -> {
                exportData = json;
                exportStyle.launch("Valky-Atelier.json");
            }), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            actions.addView(studioButton(getString(R.string.va136_delete), () ->
                    new android.app.AlertDialog.Builder(requireContext()).setTitle(R.string.va136_delete)
                            .setMessage(name).setNegativeButton(android.R.string.cancel, null)
                            .setPositiveButton(android.R.string.ok, (d,w) -> {
                                styles().edit().remove(name).apply();
                                redraw();
                            }).show()), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        }
        append(root, studioButton(getString(R.string.va136_reset), () ->
                new android.app.AlertDialog.Builder(requireContext()).setMessage(R.string.va136_confirm)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok, (d,w) -> studioResult(
                                StudioProfiles.apply(requireContext(),
                                        "{\"version\":1,\"style\":{},\"hue\":220,\"intensity\":-1}")))
                        .show()));
    }

    private boolean renderPage(LinearLayout root) {
        if (mPage == null) return false;
        switch (mPage) {
            case "va136_colors" -> systemColors(root);
            case "va136_sound" -> haptics(root);
            case "va136_profiles" -> visualProfiles(root);
            case "va135_center" -> panel135(root);
            case "va135_player" -> player135(root);
            case "va135_gestures" -> gestures135(root);
            case EDGE -> edgePage(root);
            case SLEEP -> transitionPage(root);
            case FONTS -> fontsPage(root);
            case BRIGHT -> brightnessPage(root);
            case VOLUME -> volumePage(root);
            case ALERT -> alertsPage(root);
            case BAR -> barPage(root);
            case LOCK_PAGE -> wallpaperPage(root, true);
            case PAPER_PAGE -> wallpaperPage(root, false);
            case NIGHT_PAGE -> nightPage(root);
            case STATUS_PAGE -> statusPage(root);
            case MOTION -> controlsPage(root);
            case EFFECTS -> effectsPage(root);
            case THEME, PACK, FP_STYLE, WIRE_STYLE, PRIORITY, ACCENT, FP, POWER ->
                    choices(root, mPage);
            case BOOT -> {
                if (UserHandle.myUserId() != 0) return false;
                bootPage(root);
            }
            default -> { return false; }
        }
        return true;
    }

    private void bootPage(LinearLayout root) {
        Context context = requireContext();
        String[] names = options(BOOT);
        int saved = selection(BOOT);
        if (mDraft < 0 || mDraft >= names.length) mDraft = saved;
        append(root, text(getString(R.string.va_boot_saved, names[saved]), 15, mAccent, true));

        android.widget.RadioGroup list = new android.widget.RadioGroup(context);
        list.setOrientation(LinearLayout.VERTICAL);
        append(root, list);
        android.widget.RadioButton[] rows = new android.widget.RadioButton[names.length];
        for (int i = 0; i < names.length; i++) {
            android.widget.RadioButton item = new android.widget.RadioButton(context);
            rows[i] = item;
            item.setId(View.generateViewId());
            item.setSaveEnabled(false); // Restore the draft by style, not by generated view ID.
            item.setText(names[i]);
            item.setTextSize(17);
            item.setTextColor(ink());
            item.setButtonTintList(ColorStateList.valueOf(mAccent));
            item.setMinHeight(dp(56));
            item.setPaddingRelative(dp(10), dp(8), dp(12), dp(8));
            android.widget.RadioGroup.LayoutParams lp =
                    new android.widget.RadioGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            list.addView(item, lp);
        }

        // A fixed viewport leaves the choices reachable even on short screens.
        FrameLayout stage = new FrameLayout(context);
        stage.setBackground(shape(0xff070a11, 24));
        ImageView logo = new ImageView(context);
        logo.setImageResource(R.drawable.atelier_mark);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        stage.addView(logo, new FrameLayout.LayoutParams(dp(112), dp(74), Gravity.CENTER));
        int height = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE ? 110 : 156;
        root.addView(stage, new LinearLayout.LayoutParams(MATCH_PARENT, dp(height)));

        android.widget.Button replay = new android.widget.Button(context);
        replay.setText(R.string.va_replay);
        replay.setAllCaps(false);
        replay.setTextColor(mAccent);
        replay.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33628FE9),
                shape(mSurface, 24), null));
        replay.setMinHeight(dp(48));
        android.widget.Button apply = new android.widget.Button(context);
        apply.setAllCaps(false);
        apply.setMinHeight(dp(54));
        apply.setTextColor(ink());
        apply.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33628FE9),
                shape(mDisc, 26), null));
        for (android.widget.Button button : new android.widget.Button[]{replay, apply}) {
            button.setBackgroundTintList(null);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.topMargin = dp(10);
            root.addView(button, lp);
        }

        android.animation.ValueAnimator motion = android.animation.ValueAnimator.ofFloat(0f, 1f);
        motion.setDuration(2400);
        motion.setInterpolator(new android.view.animation.LinearInterpolator());
        motion.addUpdateListener(anim -> {
            double phase = anim.getAnimatedFraction() * 2 * Math.PI;
            float scale = mDraft == 1 ? (float) (.95 + .05 * Math.cos(phase)) : 1f;
            logo.setScaleX(scale);
            logo.setScaleY(scale);
            logo.setTranslationY(mDraft == 2 ? dp(12) * (float) Math.sin(phase) : 0f);
        });
        stage.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { motion.cancel(); }
        });
        Runnable preview = () -> {
            motion.cancel();
            logo.setScaleX(1f);
            logo.setScaleY(1f);
            logo.setTranslationY(0f);
            if (mDraft != 0 && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                motion.start();
            }
        };
        replay.setOnClickListener(v -> preview.run());
        apply.setOnClickListener(v -> {
            if (save(BOOT, mDraft)) requireActivity().finish();
        });
        list.setOnCheckedChangeListener((group, id) -> {
            int index = group.indexOfChild(group.findViewById(id));
            if (index < 0 || index >= rows.length) return;
            mDraft = index;
            for (int i = 0; i < rows.length; i++) {
                GradientDrawable bg = shape(i == index ? mDisc : mSurface, 22);
                if (i == index) bg.setStroke(dp(2), mAccent);
                rows[i].setBackground(bg);
            }
            apply.setText(getString(R.string.va_boot_apply, names[index]));
            replay.setVisibility(index == 0 ? View.GONE : View.VISIBLE);
            preview.run();
        });
        list.check(rows[mDraft].getId());
    }


    private void choices(LinearLayout root, String key) {
        boolean pack = PACK.equals(key);
        boolean theme = THEME.equals(key);
        boolean effect = FP_STYLE.equals(key) || WIRE_STYLE.equals(key);
        boolean tint = isTint(key);
        String[] names = options(key);
        int current = selection(key);
        Preview sample;
        boolean disabled = (FP.equals(key) && selection(FP_STYLE) == 4)
                || (POWER.equals(key) && selection(WIRE_STYLE) == 4);
        if (effect || (tint && !ACCENT.equals(key) && !disabled)) {
            boolean fp = FP_STYLE.equals(key) || FP.equals(key);
            int color = read(fp ? FP : POWER);
            sample = new Preview(requireContext(), fp, color == 0 ? 0xff98c5ff : color);
            sample.setMinimumHeight(dp(getResources().getConfiguration().orientation
                    == Configuration.ORIENTATION_LANDSCAPE ? 124 : 202));
            sample.play(effect ? current : selection(fp ? FP_STYLE : WIRE_STYLE));
            append(root, sample);
            TextView play = text(getString(R.string.va_replay), 15, mAccent, true);
            play.setGravity(Gravity.CENTER);
            play.setMinimumHeight(dp(48));
            play.setBackground(shape(mDisc, 24));
            play.setOnClickListener(v -> sample.performClick());
            append(root, play);
        } else {
            sample = null;
        }
        if (theme) {
            toggle(root, R.string.va_oled, read(OLED) == 1, checked -> {
                if (!save(OLED, checked ? 1 : 0)) return false;
                redraw();
                return true;
            });
        }
        if (pack) caption(root, R.string.va_local);
        TextView pill = null;
        if (ACCENT.equals(key)) {
            FrameLayout stage = new FrameLayout(requireContext());
            stage.setBackground(shape(mSurface, 28));
            stage.setMinimumHeight(dp(106));
            pill = text("●    03:15", 18, Color.WHITE, true);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(24), dp(10), dp(24), dp(10));
            pill.setBackground(shape(0xff0c1018, 28));
            stage.addView(pill, new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT,
                    Gravity.CENTER));
            append(root, stage);
        }
        final TextView capsule = pill;
        LinearLayout group = stack(false);
        append(root, group);
        LinearLayout[] cards = new LinearLayout[names.length];
        android.widget.RadioButton[] radios = new android.widget.RadioButton[names.length];
        boolean narrow = getResources().getConfiguration().screenWidthDp < 370
                || getResources().getConfiguration().fontScale > 1.15f;
        for (int i = 0; i < names.length; i++) {
            LinearLayout line = row(group);
            cards[i] = line;
            if (pack) {
                badge(line, R.array.va_dark, i, mAccent);
                if (!narrow) badge(line, R.array.va_refresh, i, mAccent);
            } else if (theme) {
                badge(line, R.array.va_sun, mPack, accent(i));
            } else if (tint) {
                swatch(line, i);
            }
            android.widget.RadioButton radio = new android.widget.RadioButton(requireContext());
            radios[i] = radio;
            radio.setText(names[i]);
            radio.setTextSize(16);
            radio.setTextColor(ink());
            radio.setMinHeight(dp(48));
            radio.setButtonTintList(ColorStateList.valueOf(theme ? accent(i) : mAccent));
            line.addView(radio, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            line.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            line.setOnClickListener(v -> radio.performClick());
        }
        // Keep the cards and their accessible checked states in sync.
        java.util.function.IntConsumer select = index -> {
            for (int i = 0; i < cards.length; i++) {
                boolean active = i == index;
                int color = theme ? accent(i) : mAccent;
                GradientDrawable bg = shape(active ? androidx.core.graphics.ColorUtils.blendARGB(
                        mSurface, color, .09f) : mSurface, 24);
                if (active) bg.setStroke(dp(2), color);
                cards[i].setBackground(bg);
                radios[i].setChecked(active);
            }
            if (sample != null) {
                if (effect) sample.play(index);
                else sample.recolor(index == 0 ? 0xff98c5ff : COLORS[index]);
            }
            if (capsule != null) capsule.setTextColor(index == 0 ? 0xff85ffcc : COLORS[index]);
        };
        select.accept((effect || tint) && mDraft >= 0 && mDraft < names.length
                ? mDraft : current);
        for (int i = 0; i < names.length; i++) {
            int index = i;
            radios[i].setOnClickListener(v -> {
                if (effect || tint) {
                    mDraft = index;
                    select.accept(index);
                    if (getView() instanceof NestedScrollView scroll && (sample != null || capsule != null)) {
                        scroll.smoothScrollTo(0, 0);
                    }
                } else if (save(key, index)) {
                    if (theme || pack) redraw();
                    else select.accept(index);
                } else {
                    select.accept(selection(key));
                }
            });
        }
        if (effect || tint) {
            android.widget.Button apply = new android.widget.Button(requireContext());
            apply.setAllCaps(false);
            apply.setText(R.string.va_apply);
            apply.setTextSize(16);
            apply.setTextColor(ink());
            apply.setBackgroundTintList(null);
            apply.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33628FE9),
                    shape(mDisc, 26), null));
            apply.setGravity(Gravity.CENTER);
            apply.setMinimumHeight(dp(54));
            apply.setOnClickListener(v -> {
                for (int i = 0; i < radios.length; i++) {
                    if (radios[i].isChecked() && save(key, i)) {
                        requireActivity().finish();
                        return;
                    }
                }
            });
            int position = root.indexOfChild(group);
            root.addView(apply, position, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            group.setPadding(0, dp(10), 0, 0);
        }
    }

    private static final class Preview extends View {
        private final AtelierMotion art = new AtelierMotion();
        private final android.animation.ValueAnimator animation =
                android.animation.ValueAnimator.ofFloat(0f, 1f);
        private final boolean fp;
        private int tint;
        private int style;
        private float progress;

        Preview(Context context, boolean fingerprint, int color) {
            super(context);
            fp = fingerprint;
            tint = color;
            GradientDrawable background = new GradientDrawable();
            background.setColor(0xff111520);
            background.setCornerRadius(20 * getResources().getDisplayMetrics().density);
            setBackground(background);
            setContentDescription(context.getString(R.string.va_preview));
            setOnClickListener(v -> play(style));
            animation.setDuration(fp ? 850 : 1700);
            animation.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                if (progress >= 1f) progress = .42f;
                invalidate();
            });
        }

        void recolor(int color) {
            tint = color;
            play(style);
        }

        void play(int index) {
            animation.cancel();
            style = index;
            progress = .42f;
            invalidate();
            if (isAttachedToWindow() && style != 4
                    && android.animation.ValueAnimator.areAnimatorsEnabled()) animation.start();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            play(style);
        }

        @Override protected void onDetachedFromWindow() {
            animation.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            float h = getHeight(), w = getWidth();
            if (style == 4) {
                android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                paint.setColor(Color.WHITE);
                paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                paint.setTextSize(16 * getResources().getDisplayMetrics().scaledDensity);
                canvas.drawText(getContext().getString(R.string.atelier_off), w / 2, h / 2, paint);
                return;
            }
            art.draw(canvas, fp, style, tint, progress, w / 2, h * (fp ? .5f : .9f),
                    Math.min(w * .44f, h * (fp ? .46f : .68f)), 0);
        }
    }

    static void open(Context context) {
        launch(context, ValkyAtelierFragment.class, R.string.atelier_title);
    }

    private static void launch(Context context, Class<?> destination, int title) {
        new SubSettingLauncher(context).setDestination(destination.getName())
                .setSourceMetricsCategory(SettingsEnums.SETTINGS_HOMEPAGE)
                .setTitleRes(title).launch();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout stack(boolean horizontal) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        return layout;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private void decorate(View view, Runnable action) {
        GradientDrawable bg = shape(mSurface, 30);
        bg.setStroke(dp(1), requireContext().getColor(R.color.atelier_edge));
        view.setBackground(bg);
        view.setClipToOutline(true);
        view.setForeground(new RippleDrawable(ColorStateList.valueOf(0x44628FE9), null,
                shape(Color.WHITE, 30)));
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
    }

    private TextView text(CharSequence label, int sp, int color, boolean medium) {
        TextView v = new TextView(requireContext());
        v.setText(label);
        v.setTextColor(color);
        v.setTextSize(sp);
        int family = medium ? com.android.internal.R.string.config_headlineFontFamilyMedium
                : com.android.internal.R.string.config_bodyFontFamily;
        v.setTypeface(Typeface.create(getString(family), Typeface.NORMAL));
        return v;
    }

    private LinearLayout tile(int icon, int title, CharSequence summary, Runnable action) {
        Context c = requireContext();
        LinearLayout card = stack(false);
        decorate(card, action);
        card.setMinimumHeight(dp(148));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        ImageView badge = new ImageView(c);
        badge.setImageResource(icon(icon));
        badge.setImageTintList(ColorStateList.valueOf(mAccent));
        badge.setBackground(shape(mDisc, 22));
        badge.setPadding(dp(8), dp(8), dp(8), dp(8));
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(badge, dp(44), dp(44));
        TextView name = text(getString(title), 16, c.getColor(R.color.atelier_text), true);
        name.setGravity(Gravity.BOTTOM);
        name.setPadding(0, dp(12), 0, 0);
        card.addView(name, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1));
        TextView sub = text(summary, 13, c.getColor(R.color.atelier_subtle), false);
        card.addView(sub);
        if (title == R.string.atelier_clock) mClock = sub;
        if (title == R.string.atelier_dark) mTheme = sub;
        return card;
    }

    private View lockCard() {
        Context c = requireContext();
        FrameLayout frame = new FrameLayout(c);
        decorate(frame, () -> choose(LOCK_PAGE, R.string.atelier_lock));
        frame.setMinimumHeight(dp(246));
        // A drawable in drawable-nodpi must not set the row height. Let the content and
        // the right column measure first. FrameLayout then gives this view the final size.
        ImageView art = new ImageView(c) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(MeasureSpec.getSize(widthSpec),
                        MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                                ? MeasureSpec.getSize(heightSpec) : 0);
            }
        };
        loadPaper(art, android.app.WallpaperManager.FLAG_LOCK);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(art, MATCH_PARENT, MATCH_PARENT);
        LinearLayout overlay = stack(false);
        overlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x88070618, 0x16070618, 0xCA070618}));
        overlay.setPadding(dp(16), dp(24), dp(16), dp(20));
        TextClock time = new TextClock(c);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextColor(Color.WHITE);
        time.setTextSize(36);
        time.setGravity(Gravity.CENTER_HORIZONTAL);
        time.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        time.setAutoSizeTextTypeUniformWithConfiguration(14, 38, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        time.setMaxLines(1);
        overlay.addView(time, MATCH_PARENT, dp(64));
        ImageView icon = new ImageView(c);
        icon.setImageResource(icon(R.array.va_lock));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        icon.setScaleType(ImageView.ScaleType.FIT_END);
        overlay.addView(icon, new LinearLayout.LayoutParams(dp(25), dp(32), 1));
        TextView title = text(getString(R.string.atelier_lock), 17, Color.WHITE, true);
        title.setPadding(0, dp(6), 0, 0);
        overlay.addView(title);
        frame.addView(overlay, MATCH_PARENT, MATCH_PARENT);
        return frame;
    }

    private void pair(LinearLayout root, View first, View second, boolean compact) {
        LinearLayout row = stack(!compact);
        row.setPadding(0, 0, 0, dp(12));
        if (compact) {
            row.addView(first, MATCH_PARENT, WRAP_CONTENT);
            LinearLayout.LayoutParams next = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            next.topMargin = dp(12);
            row.addView(second, next);
        } else {
            row.addView(first, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
            LinearLayout.LayoutParams next = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
            next.setMarginStart(dp(12));
            row.addView(second, next);
        }
        root.addView(row, MATCH_PARENT, WRAP_CONTENT);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        NestedScrollView scroll = new NestedScrollView(requireContext());
        scroll.setId(R.id.atelier_scroll);
        mPage = getArguments() == null ? null : getArguments().getString(PAGE);
        mDraft = state == null ? -1 : state.getInt("atelier_draft", -1);
        if (state != null) exportData = state.getString("va136_export");
        mResumedOnce = false;
        populate(scroll);
        return scroll;
    }

    private void populate(NestedScrollView scroll) {
        Context c = requireContext();
        Configuration config = getResources().getConfiguration();
        boolean compact = config.screenWidthDp < 340 || config.fontScale > 1.25f;
        int theme = selection(THEME);
        mPack = selection(PACK);
        mAccent = accent(theme);
        mSurface = c.getColor(R.color.atelier_surface);
        mDisc = c.getColor(R.color.atelier_disc);
        if (theme != 0) {
            mSurface = androidx.core.graphics.ColorUtils.blendARGB(mSurface, COLORS[theme], 0.09f);
            mDisc = androidx.core.graphics.ColorUtils.blendARGB(mSurface, COLORS[theme], 0.23f);
        }
        boolean black = oledActive(c);
        if (black) {
            mSurface = Color.BLACK;
            mDisc = androidx.core.graphics.ColorUtils.blendARGB(Color.BLACK, mAccent, .20f);
        }
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(black ? Color.BLACK : Color.TRANSPARENT);
        LinearLayout root = stack(false);
        root.setPadding(dp(16), dp(12), dp(16), dp(48));
        scroll.addView(root, MATCH_PARENT, WRAP_CONTENT);
        if (renderPage(root)) return;
        mPage = null;
        LinearLayout side = stack(false);
        side.addView(tile(R.array.va_dark, R.string.atelier_dark, "",
                () -> choose(NIGHT_PAGE, R.string.atelier_dark)),
                new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, compact ? 0 : 1));
        LinearLayout.LayoutParams below = new LinearLayout.LayoutParams(
                MATCH_PARENT, WRAP_CONTENT, compact ? 0 : 1);
        below.topMargin = dp(12);
        side.addView(tile(R.array.va_system, R.string.atelier_controls,
                getString(read(SIDE_PANELS) == 1 ? R.string.atelier_separate
                        : R.string.atelier_combined),
                () -> choose(MOTION, R.string.atelier_controls)), below);
        pair(root, lockCard(), side, compact);
        TopLevelWallpaperPreferenceController picker =
                new TopLevelWallpaperPreferenceController(c, WALLPAPER);
        mWallpaper = tile(R.array.va_wallpaper, R.string.atelier_wallpaper,
                picker.getTitle(), () -> choose(PAPER_PAGE, R.string.atelier_wallpaper));
        pair(root, mWallpaper, tile(R.array.va_refresh, R.string.atelier_clock, "",
                () -> launch(c, ClockPickerFragment.class, R.string.atelier_clock)), compact);
        pair(root, tile(R.array.va_sun, R.string.va136_colors, "",
                () -> choose("va136_colors", R.string.va136_colors)),
                tile(R.array.va_data, R.string.va136_sound, "",
                () -> choose("va136_sound", R.string.va136_sound)), compact);
        pair(root, choiceTile(R.array.va_sun, R.string.va_theme, THEME),
                choiceTile(R.array.va_apps, R.string.va_icons, PACK), compact);
        Intent status = new Intent("org.lineageos.lineageparts.STATUS_BAR_SETTINGS")
                .setPackage("org.lineageos.lineageparts");
        View bar = choiceTile(R.array.va_battery, R.string.va_bar, BAR);
        if (status.resolveActivity(c.getPackageManager()) != null) {
            pair(root, tile(R.array.va_data, R.string.va_status, getString(R.string.va_stats),
                    () -> choose(STATUS_PAGE, R.string.va_status)), bar, compact);
        } else {
            root.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        }
        pair(root, tile(R.array.va_sun, R.string.at125_edge,
                getString(R.string.at125_edge_sub), () -> choose(EDGE, R.string.at125_edge)),
                tile(R.array.va_apps, R.string.at125_font,
                getString(R.string.at125_font_sub), () -> choose(FONTS, R.string.at125_font)), compact);
        pair(root, tile(R.array.va_system, R.string.at125_screen,
                getString(R.string.at125_screen_sub), () -> choose(SLEEP, R.string.at125_screen)),
                tile(R.array.va_data, R.string.at125_volume,
                getString(R.string.at125_volume_sub), () -> choose(VOLUME, R.string.at125_volume)), compact);
        pair(root, tile(R.array.va_apps, R.string.va131_alerts,
                getString(R.string.va131_summary), () -> choose(ALERT, R.string.va131_alerts)),
                tile(R.array.va_sun, R.string.va133_title, getString(R.string.va133_sub),
                () -> choose(BRIGHT, R.string.va133_title)), compact);
        pair(root, tile(R.array.va_gestures, R.string.va135_gestures,
                getString(R.string.va135_gestures_sub), () -> choose("va135_gestures", R.string.va135_gestures)),
                tile(R.array.va_data, R.string.va135_player, getString(R.string.va135_player_sub),
                () -> choose("va135_player", R.string.va135_player)), compact);
        append(root, tile(R.array.va_apps, R.string.va136_profiles, "",
                () -> choose("va136_profiles", R.string.va136_profiles)));
        root.addView(tile(R.array.va_gestures, R.string.va_anim,
                getString(UserHandle.myUserId() == 0 ? R.string.va_effects : R.string.va_secondary),
                () -> choose(EFFECTS, R.string.va_anim)), MATCH_PARENT, WRAP_CONTENT);
    }

    private View choiceTile(int icon, int title, String key) {
        String summary = options(key)[selection(key)];
        if (BAR.equals(key)) {
            int count = 0;
            for (String activity : new String[]{BAR, MUSIC, TIMER, WATCH, RECORD}) {
                if (read(activity) == 1) count++;
            }
            summary = count == 0 ? getString(R.string.atelier_off)
                    : getString(R.string.va_count, count);
        }
        return tile(icon, title, summary, () -> choose(key, title));
    }

    private boolean canPick(TopLevelWallpaperPreferenceController picker) {
        return picker.isAvailable() && !requireContext().getSystemService(UserManager.class)
                .hasUserRestriction(UserManager.DISALLOW_SET_WALLPAPER);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mResumedOnce && (mPage == null || EFFECTS.equals(mPage) || BAR.equals(mPage)
                || BRIGHT.equals(mPage) || VOLUME.equals(mPage)
                || LOCK_PAGE.equals(mPage) || PAPER_PAGE.equals(mPage)
                || STATUS_PAGE.equals(mPage) || NIGHT_PAGE.equals(mPage))) {
            redraw();
        }
        mResumedOnce = true;
        if (mPage == null) refresh();
    }

    private void refresh() {
        Context c = requireContext();
        mClock.setText(new ClockStylePreferenceController(c,
                "valkyos_lockscreen_clock_style").getSummary());
        mTheme.setText(getResources().getConfiguration().isNightModeActive()
                ? R.string.atelier_on : R.string.atelier_off);
        mWallpaper.setVisibility(canPick(new TopLevelWallpaperPreferenceController(c, WALLPAPER))
                ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        mClock = null;
        mTheme = null;
        mWallpaper = null;
        super.onDestroyView();
    }

}
