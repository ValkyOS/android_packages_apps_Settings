/*
 * Based on GrapheneOS AppExecSpawning and ValkyOS per-app controls.
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.applications

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.GosPackageState
import android.ext.settings.app.AswUseExecSpawning
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.preference.SwitchPreferenceCompat
import com.android.settings.R
import com.android.settings.spa.app.appinfo.AswPreference
import com.android.settingslib.spaprivileged.model.app.userId
import com.android.settingslib.widget.FooterPreference

object AswAdapterUseExecSpawning : AswAdapter<AswUseExecSpawning>() {
    override fun getAppSwitch() = AswUseExecSpawning.I
    override fun getAswTitle(ctx: Context) = ctx.getText(R.string.valkyos_secure_app_spawning)
    override fun getDetailFragmentClass() = AppExecSpawningFragment::class
}

@Composable
fun AppExecSpawningPreference(app: ApplicationInfo) {
    if (android.os.UserHandle.getAppId(app.uid) >= android.os.Process.FIRST_APPLICATION_UID) {
        AswPreference(LocalContext.current, app, AswAdapterUseExecSpawning)
    }
}

// Keep the control available when the classic app-info screen is used.
fun addSecureAppSpawningPreference(screen: androidx.preference.PreferenceScreen, app: ApplicationInfo) {
    if (android.os.UserHandle.getAppId(app.uid) < android.os.Process.FIRST_APPLICATION_UID) return
    val key = "valkyos_secure_app_spawning"
    val preference = screen.findPreference<androidx.preference.Preference>(key)
        ?: androidx.preference.Preference(screen.context).also {
            it.key = key
            screen.addPreference(it)
        }
    preference.title = screen.context.getText(R.string.valkyos_secure_app_spawning)
    preference.summary = AswAdapterUseExecSpawning.getPreferenceSummary(screen.context, app)
    preference.setOnPreferenceClickListener {
        AswAdapterUseExecSpawning.openAppPage(screen.context, app)
        true
    }
}

class AppExecSpawningFragment : AppInfoWithHeader() {
    override fun getMetricsCategory() = METRICS_CATEGORY_UNKNOWN

    private lateinit var enabledSwitch: SwitchPreferenceCompat

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        requireActivity().setTitle(R.string.valkyos_secure_app_spawning)
        val screen = preferenceManager.createPreferenceScreen(prefContext)
        enabledSwitch = SwitchPreferenceCompat(prefContext).apply {
            setTitle(R.string.valkyos_secure_app_spawning_enable)
            setSummary(R.string.valkyos_secure_app_spawning_restart)
            setOnPreferenceChangeListener { _, value ->
                val app = mPackageInfo?.applicationInfo ?: return@setOnPreferenceChangeListener false
                val state = GosPackageState.get(mPackageName, mUserId)
                val setting = AswUseExecSpawning.I
                if (setting.isImmutable(requireContext(), mUserId, app, state)) {
                    return@setOnPreferenceChangeListener false
                }
                val editor = GosPackageState.edit(mPackageName, mUserId)
                setting.set(editor, value as Boolean)
                editor.killUidAfterApply().apply()
            }
        }
        screen.addPreference(enabledSwitch)
        FooterPreference(prefContext).apply {
            setTitle(R.string.valkyos_secure_app_spawning_footer)
            screen.addPreference(this)
        }
        preferenceScreen = screen
    }

    override fun refreshUi(): Boolean {
        val app = mPackageInfo?.applicationInfo ?: return false
        val state = GosPackageState.get(mPackageName, mUserId)
        val setting = AswUseExecSpawning.I
        enabledSwitch.isChecked = setting.get(requireContext(), mUserId, app, state)
        enabledSwitch.isEnabled = !setting.isImmutable(requireContext(), mUserId, app, state)
        return true
    }

    override fun createDialog(id: Int, errorCode: Int): androidx.appcompat.app.AlertDialog? = null
}
