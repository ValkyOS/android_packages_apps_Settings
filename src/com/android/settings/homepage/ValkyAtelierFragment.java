/*
 * Copyright (C) 2026 The ValkyOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.homepage;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.settings.SettingsEnums;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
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
import androidx.fragment.app.DialogFragment;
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
    private static final String MOTION = "atelier_motion";
    private TextView mClock;
    private TextView mTheme;
    private LinearLayout mWallpaper;

    private static final String THEME = "valky_atelier_theme";
    private static final String PACK = "valky_atelier_icons";
    private static final String BAR = "valky_atelier_bar";
    private static final String MUSIC = "valky_atelier_music";
    private static final String FP = "valky_atelier_fingerprint";
    private static final String POWER = "valky_atelier_charging";
    private static final String BOOT = "persist.sys.valky.atelier_boot";
    private static final String EFFECTS = "effects";
    private static final int[] COLORS = {0, 0xFF7DADFF, 0xFF56D6B5, 0xFFC9A0FF, 0xFFFFB86A};
    private static final int[] DARK_INK = {0, 0xFF184B95, 0xFF00634D, 0xFF702C92, 0xFF854000};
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
        TypedArray icons = getResources().obtainTypedArray(array);
        try {
            return icons.getResourceId(mPack, R.drawable.atelier_screen);
        } finally {
            icons.recycle();
        }
    }

    private String[] options(String key) {
        if (PACK.equals(key)) return labels(R.string.va_glass, R.string.va_solid,
                R.string.va_line, R.string.va_soft, R.string.va_dots);
        if (BAR.equals(key)) return labels(R.string.atelier_off, R.string.atelier_on);
        if (BOOT.equals(key)) return labels(R.string.va_original, R.string.va_pulse,
                R.string.va_glide);
        return labels(R.string.va_system, R.string.va_glacier, R.string.va_mint,
                R.string.va_orchid, R.string.va_amber);
    }

    private String[] labels(int... ids) {
        String[] result = new String[ids.length];
        for (int i = 0; i < ids.length; i++) result[i] = getString(ids[i]);
        return result;
    }

    private int selection(String key) {
        int value = read(key);
        if (FP.equals(key) || POWER.equals(key)) {
            for (int i = 1; i < COLORS.length; i++) if (value == COLORS[i]) return i;
            return 0;
        }
        return value >= 0 && value < options(key).length ? value : 0;
    }

    private void choose(String key, int title) {
        if (getChildFragmentManager().isStateSaved()
                || getChildFragmentManager().findFragmentByTag("choice") != null) return;
        ChoiceDialog dialog = new ChoiceDialog();
        Bundle args = new Bundle();
        args.putString("key", key);
        args.putInt("title", title);
        dialog.setArguments(args);
        dialog.showNow(getChildFragmentManager(), "choice");
    }

    private void save(String key, int index) {
        boolean saved;
        int value = FP.equals(key) || POWER.equals(key) ? COLORS[index] : index;
        try {
            if (BOOT.equals(key)) {
                if (UserHandle.myUserId() != 0) return;
                SystemProperties.set(BOOT, Integer.toString(index));
                saved = read(BOOT) == index;
            } else {
                saved = Settings.Secure.putInt(requireContext().getContentResolver(), key, value);
            }
        } catch (RuntimeException e) {
            saved = false;
        }
        if (!saved) {
            Toast.makeText(requireContext(), R.string.atelier_unavailable, Toast.LENGTH_SHORT).show();
        } else if (getView() instanceof NestedScrollView scroll) {
            int offset = scroll.getScrollY();
            scroll.removeAllViews();
            populate(scroll);
            refresh();
            scroll.post(() -> scroll.scrollTo(0, offset));
        }
    }

    public static final class ChoiceDialog extends DialogFragment {
        @Override public Dialog onCreateDialog(Bundle state) {
            ValkyAtelierFragment host = (ValkyAtelierFragment) requireParentFragment();
            String key = requireArguments().getString("key");
            AlertDialog.Builder builder = new AlertDialog.Builder(requireContext())
                    .setTitle(requireArguments().getInt("title"))
                    .setNegativeButton(android.R.string.cancel, null);
            if (EFFECTS.equals(key)) {
                String[] keys = { FP, POWER, BOOT };
                int[] titles = { R.string.va_fingerprint, R.string.va_charging, R.string.va_boot };
                String[] items = new String[UserHandle.myUserId() == 0 ? 3 : 2];
                for (int i = 0; i < items.length; i++) {
                    items[i] = getString(titles[i]) + " · " + host.options(keys[i])[host.selection(keys[i])];
                }
                return builder.setItems(items, (dialog, which) -> {
                    dismiss();
                    if (host.getView() != null) host.requireView().post(() -> {
                        if (host.isResumed()) host.choose(keys[which], titles[which]);
                    });
                }).create();
            }
            if (BAR.equals(key)) {
                String[] keys = {BAR, MUSIC};
                TextView note = host.text(getString(R.string.va_info), 14,
                        requireContext().getColor(R.color.atelier_subtle), false);
                note.setPadding(host.dp(24), host.dp(8), host.dp(24), host.dp(8));
                builder.setView(note);
                return builder.setMultiChoiceItems(host.labels(R.string.va_capsule, R.string.va_music),
                        new boolean[]{host.read(BAR) == 1, host.read(MUSIC) == 1},
                        (dialog, which, enabled) -> {
                            host.save(keys[which], enabled ? 1 : 0);
                            ((AlertDialog) dialog).getListView().setItemChecked(which,
                                    host.read(keys[which]) == 1);
                        }).setNegativeButton(android.R.string.ok, null).create();
            }
            if (PACK.equals(key) || THEME.equals(key) || BOOT.equals(key)) {
                TextView note = host.text(getString(BOOT.equals(key) ? R.string.va_note : R.string.va_local),
                        14, requireContext().getColor(R.color.atelier_subtle), false);
                note.setPadding(host.dp(24), host.dp(8), host.dp(24), host.dp(8));
                builder.setView(note);
            }
            return builder.setSingleChoiceItems(host.options(key), host.selection(key),
                    (dialog, which) -> {
                        dismiss();
                        host.save(key, which);
                    }).create();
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
        if (medium) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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
        decorate(frame, () -> launch(c, LockscreenDashboardFragment.class, R.string.atelier_lock));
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
        art.setImageResource(R.drawable.atelier_ember_dunes);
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
        populate(scroll);
        return scroll;
    }

    private void populate(NestedScrollView scroll) {
        Context c = requireContext();
        Configuration config = getResources().getConfiguration();
        boolean compact = config.screenWidthDp < 340 || config.fontScale > 1.25f;
        int theme = selection(THEME);
        mPack = selection(PACK);
        mAccent = theme == 0 ? c.getColor(R.color.atelier_accent)
                : config.isNightModeActive() ? COLORS[theme] : DARK_INK[theme];
        mSurface = c.getColor(R.color.atelier_surface);
        mDisc = c.getColor(R.color.atelier_disc);
        if (theme != 0) {
            mSurface = androidx.core.graphics.ColorUtils.blendARGB(mSurface, COLORS[theme], 0.09f);
            mDisc = androidx.core.graphics.ColorUtils.blendARGB(mSurface, COLORS[theme], 0.23f);
        }
        LinearLayout root = stack(false);
        root.setPadding(dp(16), dp(12), dp(16), dp(48));
        scroll.addView(root, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout side = stack(false);
        side.addView(tile(R.array.va_dark, R.string.atelier_dark, "",
                () -> launch(c, DarkModeSettingsFragment.class, R.string.atelier_dark)),
                new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, compact ? 0 : 1));
        LinearLayout.LayoutParams below = new LinearLayout.LayoutParams(
                MATCH_PARENT, WRAP_CONTENT, compact ? 0 : 1);
        below.topMargin = dp(12);
        side.addView(tile(R.array.va_system, R.string.atelier_controls,
                getString(R.string.atelier_spread), () -> {
                    if (!getChildFragmentManager().isStateSaved()
                            && getChildFragmentManager().findFragmentByTag(MOTION) == null) {
                        new MotionDialog().showNow(getChildFragmentManager(), MOTION);
                    }
                }), below);
        pair(root, lockCard(), side, compact);
        TopLevelWallpaperPreferenceController picker =
                new TopLevelWallpaperPreferenceController(c, WALLPAPER);
        mWallpaper = tile(R.array.va_wallpaper, R.string.atelier_wallpaper,
                picker.getTitle(), () -> {
                    if (!canPick(picker)) {
                        Toast.makeText(c, R.string.atelier_unavailable, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Preference preference = new Preference(c);
                    preference.setKey(WALLPAPER);
                    try {
                        picker.handlePreferenceTreeClick(preference);
                    } catch (ActivityNotFoundException | SecurityException e) {
                        Toast.makeText(c, R.string.atelier_unavailable, Toast.LENGTH_SHORT).show();
                    }
                });
        pair(root, mWallpaper, tile(R.array.va_refresh, R.string.atelier_clock, "",
                () -> launch(c, ClockPickerFragment.class, R.string.atelier_clock)), compact);
        pair(root, choiceTile(R.array.va_sun, R.string.va_theme, THEME),
                choiceTile(R.array.va_apps, R.string.va_icons, PACK), compact);
        Intent status = new Intent("org.lineageos.lineageparts.STATUS_BAR_SETTINGS")
                .setPackage("org.lineageos.lineageparts");
        View bar = choiceTile(R.array.va_battery, R.string.va_bar, BAR);
        if (status.resolveActivity(c.getPackageManager()) != null) {
            pair(root, tile(R.array.va_data, R.string.va_status, getString(R.string.va_stats),
                    () -> {
                        try {
                            startActivity(status);
                        } catch (ActivityNotFoundException | SecurityException e) {
                            Toast.makeText(c, R.string.atelier_unavailable, Toast.LENGTH_SHORT).show();
                        }
                    }), bar, compact);
        } else {
            root.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        }
        root.addView(tile(R.array.va_gestures, R.string.va_anim,
                getString(UserHandle.myUserId() == 0 ? R.string.va_effects : R.string.va_secondary),
                () -> choose(EFFECTS, R.string.va_anim)), MATCH_PARENT, WRAP_CONTENT);
    }

    private View choiceTile(int icon, int title, String key) {
        String summary = options(key)[selection(key)];
        if (BAR.equals(key) && read(MUSIC) == 1) {
            summary = getString(read(BAR) == 1 ? R.string.va_both : R.string.va_music_only);
        } else if (BAR.equals(key) && read(BAR) == 1) {
            summary = getString(R.string.va_capsule);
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
        refresh();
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

    public static final class MotionDialog extends DialogFragment {
        @Override
        public Dialog onCreateDialog(Bundle state) {
            Context c = requireContext();
            ValkyOsCornerSpreadPreferenceController[] toggles = {
                new ValkyOsCornerSpreadPreferenceController(c, "valkyos_qs_corner_spread"),
                new ValkyOsCornerSpreadPreferenceController(c, "valkyos_qs_corner_spread_dual")
            };
            return new AlertDialog.Builder(c).setTitle(R.string.atelier_spread)
                    .setMultiChoiceItems(new String[]{getString(R.string.atelier_combined),
                            getString(R.string.atelier_separate)},
                            new boolean[]{toggles[0].isChecked(), toggles[1].isChecked()},
                            (dialog, which, enabled) -> {
                                if (!toggles[which].setChecked(enabled)) {
                                    ((AlertDialog) dialog).getListView().setItemChecked(which,
                                            toggles[which].isChecked());
                                    Toast.makeText(c, R.string.atelier_unavailable,
                                            Toast.LENGTH_SHORT).show();
                                }
                            })
                    .setPositiveButton(android.R.string.ok, null).create();
        }
    }
}
