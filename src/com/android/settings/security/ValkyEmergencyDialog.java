/* SPDX-License-Identifier: Apache-2.0 */
package com.android.settings.security;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.preference.Preference;

import com.android.internal.widget.ILockSettings;
import com.android.internal.widget.LockPatternUtils;
import com.android.internal.widget.LockscreenCredential;
import com.android.settings.R;
import com.android.settingslib.utils.ThreadUtils;

final class ValkyEmergencyDialog {
    private final ValkySecureCore host;
    private final Preference entry;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LockPatternUtils utils;
    private AlertDialog dialog;
    private int generation;
    private boolean busy;

    ValkyEmergencyDialog(ValkySecureCore host, Preference entry) {
        this.host = host;
        this.entry = entry;
        utils = new LockPatternUtils(host.requireContext().getApplicationContext());
        entry.setVisible(UserHandle.myUserId() == UserHandle.USER_SYSTEM);
        entry.setEnabled(false);
    }

    void close() {
        generation++;
        if (dialog != null) dialog.dismiss();
    }

    void refresh() {
        if (!entry.isVisible() || busy) return;
        int token = ++generation;
        entry.setEnabled(false);
        ThreadUtils.postOnBackgroundThread(() -> {
            int state;
            try {
                ILockSettings service = utils.getLockSettings();
                state = service.getCredentialType(0) == LockPatternUtils.CREDENTIAL_TYPE_PIN
                        ? service.valkyEmergencyStatus() : -1;
            } catch (Exception e) {
                state = -2;
            }
            int status = state;
            main.post(() -> {
                if (token != generation || !host.isResumed()) return;
                entry.setSummary(status == -2 ? R.string.vsc_reset_error
                        : status == -1 ? R.string.vsc_reset_need_pin
                        : status == 1 ? R.string.vsc_reset_ready : R.string.vsc_reset_off);
                entry.setEnabled(status >= 0);
                entry.setOnPreferenceClickListener(pref -> {
                    show(status > 0);
                    return true;
                });
            });
        });
    }

    private EditText field(LinearLayout parent, int hint) {
        EditText pin = new EditText(parent.getContext());
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        pin.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        pin.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        pin.setSaveEnabled(false);
        pin.setHint(hint);
        parent.addView(pin);
        return pin;
    }

    private void show(boolean configured) {
        if (busy || !host.isResumed()) return;
        Context context = host.requireContext();
        ScrollView scroll = new ScrollView(context);
        LinearLayout fields = new LinearLayout(context);
        fields.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        fields.setPadding(pad, 0, pad, 0);
        scroll.addView(fields);
        android.widget.TextView warning = new android.widget.TextView(context);
        warning.setText(R.string.vsc_reset_message);
        fields.addView(warning);
        EditText owner = field(fields, R.string.vsc_reset_owner);
        EditText next = field(fields, R.string.vsc_reset_new);
        EditText confirm = field(fields, R.string.vsc_reset_repeat);
        android.widget.CheckBox consent = new android.widget.CheckBox(context);
        consent.setText(R.string.vsc_reset_consent);
        consent.setSaveEnabled(false);
        consent.setFilterTouchesWhenObscured(true);
        fields.addView(consent);
        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(R.string.vsc_reset_title)
                .setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.vsc_reset_enable, null);
        if (configured) builder.setNeutralButton(R.string.vsc_reset_off_action, null);
        AlertDialog window = builder.create();
        dialog = window;
        window.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.getWindow().setHideOverlayWindows(true);
        window.setOnDismissListener(d -> {
            owner.getText().clear();
            next.getText().clear();
            confirm.getText().clear();
            if (dialog == window) dialog = null;
        });
        window.show();
        android.widget.Button enable = window.getButton(AlertDialog.BUTTON_POSITIVE);
        enable.setFilterTouchesWhenObscured(true);
        enable.setEnabled(false);
        consent.setOnCheckedChangeListener((button, checked) -> enable.setEnabled(checked));
        window.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!consent.isChecked()) return;
            if (owner.length() < 4 || owner.length() > 16 || next.length() != owner.length()
                    || !TextUtils.equals(next.getText(), confirm.getText())) {
                next.setError(context.getString(R.string.vsc_reset_invalid));
                return;
            }
            int diff = 0;
            for (int i = 0; i < owner.length(); i++) {
                if (owner.getText().charAt(i) != next.getText().charAt(i)) diff++;
            }
            if (diff < 2) {
                next.setError(context.getString(R.string.vsc_reset_invalid));
                return;
            }
            submit(window, owner, LockscreenCredential.createPin(next.getText()));
        });
        if (configured) {
            window.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                if (owner.length() < 4) {
                    owner.setError(context.getString(R.string.vsc_reset_owner));
                    return;
                }
                submit(window, owner, LockscreenCredential.createNone());
            });
        }
    }

    private void submit(AlertDialog window, EditText current, LockscreenCredential next) {
        if (busy || !host.isResumed()) {
            next.zeroize();
            return;
        }
        LockscreenCredential owner = LockscreenCredential.createPin(current.getText());
        busy = true;
        entry.setEnabled(false);
        window.dismiss();
        ThreadUtils.postOnBackgroundThread(() -> {
            boolean success = false;
            try (owner; next) {
                success = utils.getLockSettings().configureValkyResetPin(owner, next);
            } catch (Exception ignored) {
                // Never include credentials in errors.
            }
            boolean ok = success;
            main.post(() -> {
                busy = false;
                if (!host.isResumed()) return;
                if (!ok) Toast.makeText(host.requireContext(), R.string.vsc_reset_error,
                        Toast.LENGTH_LONG).show();
                refresh();
            });
        });
    }
}
