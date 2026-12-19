package com.android.settings.security;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.security.VscProbe.Result;
import com.android.settings.security.VscRebootReference.State;
import com.android.settingslib.utils.ThreadUtils;

public class ValkySecureCore extends SettingsPreferenceFragment {
    private ValkyEmergencyDialog emergency;

    public static class TestState extends ViewModel {
        final MutableLiveData<Result[]> results = new MutableLiveData<>();

        final MutableLiveData<State> reference = new MutableLiveData<>();

        boolean checkReference(Context context, byte[] approved) {
            if (reference.getValue() == State.BUSY) return false;
            reference.setValue(State.BUSY);
            Context app = context.getApplicationContext();
            ThreadUtils.postOnBackgroundThread(() ->
                    reference.postValue(VscRebootReference.check(app, approved)));
            return true;
        }

        void runTest() {
            if (results.getValue() != null && results.getValue().length == 0) return;
            results.setValue(new Result[0]);
            ThreadUtils.postOnBackgroundThread(() -> {
                Result normal = VscProbe.test(false);
                Result strong = VscProbe.test(true);
                results.postValue(new Result[]{normal, strong});
            });
        }
    }

    @Override
    public int getMetricsCategory() {
        return 0;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addPreferencesFromResource(R.xml.valky_secure_core);
        emergency = new ValkyEmergencyDialog(this, findPreference("vsc_reset"));
        TestState state = new ViewModelProvider(this).get(TestState.class);
        Preference reference = findPreference("vsc_reference");
        Preference save = findPreference("vsc_save");
        reference.setOnPreferenceClickListener(pref -> {
            state.checkReference(requireContext(), null);
            return true;
        });
        save.setOnPreferenceClickListener(pref -> {
            byte[] expected = VscRebootReference.current(requireContext());
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.vsc_save)
                    .setMessage(R.string.vsc_confirm)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, (dialog, which) ->
                            VscRebootAuth.request(this, getString(R.string.vsc_save), expected,
                                    () -> state.checkReference(requireContext(), expected)))
                    .show();
            return true;
        });
        state.reference.observe(this, result -> {
            save.setEnabled(result != State.BUSY);
            reference.setEnabled(result != State.BUSY);
            switch (result) {
                case BUSY: reference.setSummary(R.string.vsc_busy); break;
                case EMPTY: reference.setSummary(R.string.vsc_empty); break;
                case MATCH: reference.setSummary(R.string.vsc_match); break;
                case DIFFERENT: reference.setSummary(R.string.vsc_changed); break;
                case INVALID: reference.setSummary(R.string.vsc_invalid); break;
                case MISSING: reference.setSummary(R.string.vsc_missing); break;
                default: reference.setSummary(R.string.vsc_failed);
            }
        });
        Preference run = findPreference("vsc_run");
        Preference best = findPreference("vsc_result");
        Preference normal = findPreference("vsc_normal");
        Preference strong = findPreference("vsc_strong");
        run.setOnPreferenceClickListener(pref -> {
            state.runTest();
            return true;
        });
        state.results.observe(this, values -> {
            boolean busy = values.length == 0;
            run.setEnabled(!busy);
            if (busy) {
                best.setSummary(R.string.vsc_busy);
                normal.setSummary(R.string.vsc_busy);
                strong.setSummary(R.string.vsc_busy);
            } else {
                best.setSummary(level(Result.best(values[0], values[1])));
                normal.setSummary(describe(values[0]));
                strong.setSummary(describe(values[1]));
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        emergency.refresh();
        new ViewModelProvider(this).get(TestState.class).checkReference(requireContext(), null);
    }

    @Override
    public void onPause() {
        emergency.close();
        super.onPause();
    }

    private int level(Result result) {
        switch (result) {
            case STRONGBOX: return R.string.vsc_box;
            case TEE: return R.string.vsc_tee;
            case SOFTWARE: return R.string.vsc_software;
            default: return R.string.vsc_none;
        }
    }

    private String describe(Result result) {
        switch (result) {
            case ERROR: return getString(R.string.vsc_failed);
            case UNAVAILABLE: return getString(R.string.vsc_unavailable);
            case CLEANUP: return getString(R.string.vsc_cleanup);
            case UNKNOWN: return getString(R.string.vsc_unknown);
            default: return getString(R.string.vsc_ok, getString(level(result)));
        }
    }
}
