package com.android.calendar.settings

import android.app.Activity
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.pm.PackageInfoCompat
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ws.xsoh.etar.R

/** "What's new" dialog: shown once per version, and from General settings. */
object ExpressiveChangelog {
    private const val PREF_SEEN = "expressive_changelog_seen_version"
    private const val KEY_ENTRY = "expressive_whats_new"

    @JvmStatic
    fun maybeShow(activity: Activity) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
        val version = try {
            PackageInfoCompat.getLongVersionCode(activity.packageManager.getPackageInfo(activity.packageName, 0))
        } catch (e: Exception) { return }
        if (prefs.getLong(PREF_SEEN, -1L) == version) return
        prefs.edit().putLong(PREF_SEEN, version).apply()
        activity.window.decorView.post { if (!activity.isFinishing) show(activity) }
    }

    @JvmStatic
    fun show(context: Context) {
        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val primary = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, 0xFFADC6FF.toInt())
        val onSurface = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, 0xFFE2E2E9.toInt())
        val muted = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFFC4C6D0.toInt())

        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(4), dp(24), dp(8))
        }
        list.addView(TextView(context).apply {
            setText(R.string.expressive_changelog_subtitle)
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        })
        val sections = listOf(
            R.string.expressive_changelog_views to R.array.expressive_changelog_views_items,
            R.string.expressive_changelog_events to R.array.expressive_changelog_events_items,
            R.string.expressive_changelog_more to R.array.expressive_changelog_more_items
        )
        for ((title, items) in sections) {
            list.addView(TextView(context).apply {
                setText(title)
                setTextColor(primary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, dp(18), 0, dp(6))
            })
            for (item in context.resources.getStringArray(items)) {
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(4), 0, dp(4))
                }
                row.addView(android.view.View(context).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(primary) }
                }, LinearLayout.LayoutParams(dp(6), dp(6)).apply { topMargin = dp(8); marginEnd = dp(12) })
                row.addView(TextView(context).apply {
                    text = item
                    setTextColor(onSurface)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setLineSpacing(0f, 1.15f)
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                list.addView(row)
            }
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.expressive_whats_new)
            .setView(ScrollView(context).apply { addView(list) })
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** Adds a "What's new" entry at the bottom of General settings. */
    @JvmStatic
    fun addSettingsEntry(f: PreferenceFragmentCompat) {
        val screen = f.preferenceScreen ?: return
        if (screen.findPreference<Preference>(KEY_ENTRY) != null) return
        val ctx = f.requireContext()
        val cat = PreferenceCategory(ctx).apply { setTitle(R.string.expressive_about) }
        screen.addPreference(cat)
        cat.addPreference(Preference(ctx).apply {
            key = KEY_ENTRY
            setTitle(R.string.expressive_whats_new)
            setSummary(R.string.expressive_changelog_subtitle)
            setOnPreferenceClickListener { show(ctx); true }
        })
    }
}
