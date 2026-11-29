package com.android.calendar.settings

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors

/** Material 3 Expressive look for preference screens: rounded grouped cards, no dividers. */
object ExpressivePrefs {

    fun apply(f: PreferenceFragmentCompat) {
        val list = f.listView ?: return
        if (list.getTag(TAG_KEY) != null) return
        list.setTag(TAG_KEY, true)
        val d = list.resources.displayMetrics.density
        f.setDivider(null)
        list.setPadding((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (32 * d).toInt())
        list.clipToPadding = false
        list.addItemDecoration(GroupCards(list, d))
    }

    private const val TAG_KEY = 0x7f0e5501

    private class GroupCards(list: RecyclerView, private val d: Float) : RecyclerView.ItemDecoration() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MaterialColors.getColor(list, com.google.android.material.R.attr.colorSurfaceContainer)
        }
        private val path = Path()
        private val rect = RectF()
        private val big = 24 * d
        private val small = 4 * d

        private fun adapter(parent: RecyclerView) = parent.adapter as? PreferenceGroupAdapter

        private fun isHeader(a: PreferenceGroupAdapter, pos: Int) =
            pos < 0 || pos >= a.itemCount || a.getItem(pos) is PreferenceCategory

        override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            val a = adapter(parent) ?: return
            val pos = parent.getChildAdapterPosition(view)
            if (pos == RecyclerView.NO_POSITION) return
            if (isHeader(a, pos)) {
                out.top = if (pos == 0) 0 else (8 * d).toInt()
                return
            }
            out.bottom = if (isHeader(a, pos + 1)) (20 * d).toInt() else (2 * d).toInt()
        }

        override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val a = adapter(parent) ?: return
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                val pos = parent.getChildAdapterPosition(child)
                if (pos == RecyclerView.NO_POSITION || isHeader(a, pos)) continue
                val top = if (isHeader(a, pos - 1)) big else small
                val bottom = if (isHeader(a, pos + 1)) big else small
                rect.set(child.left.toFloat(), child.top + child.translationY,
                    child.right.toFloat(), child.bottom + child.translationY)
                path.reset()
                path.addRoundRect(rect, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW)
                c.drawPath(path, paint)
            }
        }
    }
}
