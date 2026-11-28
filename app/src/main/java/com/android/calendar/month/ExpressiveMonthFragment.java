package com.android.calendar.month;

import ws.xsoh.etar.R;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;

import com.android.calendar.CalendarController;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Material 3 Expressive month grid with the selected day's agenda underneath. */
public class ExpressiveMonthFragment extends Fragment implements CalendarController.EventHandler {

    private static final long DAY = 86_400_000L;
    private static final String[] PROJECTION = {
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DISPLAY_COLOR, CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.START_DAY,
            CalendarContract.Instances.END_DAY};

    private static class Ev {
        long id, begin, end; String title, location; int color; boolean allDay; int startDay, endDay;
    }

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final Calendar mMonth = Calendar.getInstance();
    private final Calendar mSelected = Calendar.getInstance();
    private final Map<Integer, List<Ev>> mByDay = new HashMap<>();

    private LinearLayout mGrid, mAgenda;
    private TextView mTitle, mAgendaTitle;
    private float mD;
    private int cSurface, cCell, cOnSurface, cMuted, cPrimary, cOnPrimary, cDim;

    public ExpressiveMonthFragment() { this(System.currentTimeMillis()); }

    public ExpressiveMonthFragment(long timeMillis) {
        mSelected.setTimeInMillis(timeMillis);
        mMonth.setTimeInMillis(timeMillis);
    }

    // ---- colours & helpers ------------------------------------------------------------

    private int attr(int a, int fallback) {
        return MaterialColors.getColor(requireContext(), a, fallback);
    }

    private int dp(float v) { return Math.round(v * mD); }

    private static int julian(Calendar c) {
        final long ms = c.getTimeInMillis();
        return (int) ((ms + c.getTimeZone().getOffset(ms)) / DAY) + 2440588;
    }

    private GradientDrawable round(int color, float radiusDp) {
        final GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        final TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create(t.getTypeface(), Typeface.BOLD));
        return t;
    }

    private int firstDayOfWeek() {
        try {
            // Etar's setting uses Time constants (0 = Sunday); Calendar uses 1 = Sunday.
            return com.android.calendar.Utils.getFirstDayOfWeek(requireContext()) + 1;
        } catch (Throwable t) {
            return Calendar.getInstance().getFirstDayOfWeek();
        }
    }

    // ---- view -------------------------------------------------------------------------

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle saved) {
        final Context c = requireContext();
        mD = c.getResources().getDisplayMetrics().density;
        cSurface = attr(com.google.android.material.R.attr.colorSurface, 0xFF111318);
        cCell = attr(com.google.android.material.R.attr.colorSurfaceContainer, 0xFF1D2024);
        cOnSurface = attr(com.google.android.material.R.attr.colorOnSurface, 0xFFE2E2E9);
        cMuted = attr(com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFFC4C6D0);
        cPrimary = attr(androidx.appcompat.R.attr.colorPrimary, 0xFFADC6FF);
        cOnPrimary = attr(com.google.android.material.R.attr.colorOnPrimary, 0xFF102F60);
        cDim = ColorUtils.setAlphaComponent(cMuted, 0x66);

        final ScrollView scroll = new ScrollView(c);
        scroll.setBackgroundColor(cSurface);
        final LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(120));
        scroll.addView(root);

        // Header: month title + arrows
        final LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        mTitle = text("", 24, cOnSurface, false);
        header.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        header.addView(arrow("‹", -1));
        final View gap = new View(c);
        header.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
        header.addView(arrow("›", 1));
        header.setVisibility(View.GONE);
        root.addView(header);

        // Weekday initials
        final LinearLayout names = new LinearLayout(c);
        names.setPadding(0, dp(12), 0, dp(6));
        final Calendar wd = Calendar.getInstance();
        wd.set(Calendar.DAY_OF_WEEK, firstDayOfWeek());
        for (int i = 0; i < 7; i++) {
            final TextView t = text(wd.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.NARROW_FORMAT,
                    Locale.getDefault()), 12, cMuted, false);
            t.setGravity(Gravity.CENTER);
            names.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            wd.add(Calendar.DAY_OF_MONTH, 1);
        }
        root.addView(names);

        mGrid = new LinearLayout(c) {
            private int flingDir = 0;
            private final android.view.GestureDetector gd = new android.view.GestureDetector(c,
                    new android.view.GestureDetector.SimpleOnGestureListener() {
                        @Override
                        public boolean onDown(android.view.MotionEvent e) { flingDir = 0; return false; }
                        @Override
                        public boolean onFling(android.view.MotionEvent a, android.view.MotionEvent b, float vx, float vy) {
                            if (Math.abs(vx) > Math.abs(vy) * 1.3f && Math.abs(vx) > 600 * mD) {
                                flingDir = vx < 0 ? 1 : -1;
                                return true;
                            }
                            return false;
                        }
                    });
            @Override
            public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
                gd.onTouchEvent(ev);
                if (flingDir != 0 && ev.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                    final android.view.MotionEvent cancel = android.view.MotionEvent.obtain(ev);
                    cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    final int dir = flingDir;
                    flingDir = 0;
                    changeMonth(dir);
                    return true;
                }
                return super.dispatchTouchEvent(ev);
            }
        };
        mGrid.setOrientation(LinearLayout.VERTICAL);
        root.addView(mGrid);

        mAgendaTitle = text("", 15, cPrimary, true);
        mAgendaTitle.setPadding(dp(4), dp(20), 0, dp(8));
        root.addView(mAgendaTitle);
        mAgenda = new LinearLayout(c);
        mAgenda.setOrientation(LinearLayout.VERTICAL);
        root.addView(mAgenda);

        load();
        return scroll;
    }

    private View arrow(String glyph, int delta) {
        final TextView b = text(glyph, 26, cOnSurface, false);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setPadding(0, 0, 0, dp(3));
        b.setBackground(round(cCell, 22));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        b.setContentDescription(delta < 0 ? getString(R.string.expressive_previous_month) : getString(R.string.expressive_next_month));
        b.setOnClickListener(v -> {
            mMonth.add(Calendar.MONTH, delta);
            mSelected.setTimeInMillis(mMonth.getTimeInMillis());
            mSelected.set(Calendar.DAY_OF_MONTH, 1);
            load();
        });
        return b;
    }

    // ---- data -------------------------------------------------------------------------

    private Calendar gridStart() {
        final Calendar s = (Calendar) mMonth.clone();
        s.set(Calendar.DAY_OF_MONTH, 1);
        s.set(Calendar.HOUR_OF_DAY, 0);
        s.set(Calendar.MINUTE, 0);
        s.set(Calendar.SECOND, 0);
        s.set(Calendar.MILLISECOND, 0);
        while (s.get(Calendar.DAY_OF_WEEK) != firstDayOfWeek()) s.add(Calendar.DAY_OF_MONTH, -1);
        return s;
    }

    private void load() {
        if (mGrid == null) return;
        final Context app = requireContext().getApplicationContext();
        final Calendar start = gridStart();
        final long begin = start.getTimeInMillis();
        final long end = begin + 42 * DAY;
        render();
        new Thread(() -> {
            final Map<Integer, List<Ev>> map = new HashMap<>();
            try {
                final Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
                ContentUris.appendId(b, begin);
                ContentUris.appendId(b, end);
                final ContentResolver cr = app.getContentResolver();
                try (Cursor cur = cr.query(b.build(), PROJECTION,
                        CalendarContract.Instances.VISIBLE + "=1", null,
                        CalendarContract.Instances.ALL_DAY + " DESC, " + CalendarContract.Instances.BEGIN)) {
                    while (cur != null && cur.moveToNext()) {
                        final Ev e = new Ev();
                        e.id = cur.getLong(0); e.begin = cur.getLong(1); e.end = cur.getLong(2);
                        e.title = cur.getString(3); e.color = cur.getInt(4); e.allDay = cur.getInt(5) != 0;
                        e.location = cur.getString(6); e.startDay = cur.getInt(7); e.endDay = cur.getInt(8);
                        for (int d = e.startDay; d <= e.endDay; d++) {
                            List<Ev> l = map.get(d);
                            if (l == null) map.put(d, l = new ArrayList<>());
                            l.add(e);
                        }
                    }
                }
            } catch (Exception ignored) { /* no permission or provider issue: show empty */ }
            mMain.post(() -> {
                if (!isAdded()) return;
                mByDay.clear();
                mByDay.putAll(map);
                render();
            });
        }).start();
    }

    // ---- rendering --------------------------------------------------------------------

    private void render() {
        final CharSequence monthTitle = DateFormat.format("MMMM yyyy", mMonth);
        mTitle.setText(monthTitle);
        try {
            requireActivity().setTitle(monthTitle);
            final androidx.appcompat.app.ActionBar ab =
                    ((androidx.appcompat.app.AppCompatActivity) requireActivity()).getSupportActionBar();
            if (ab != null) ab.setTitle(monthTitle);
        } catch (Exception ignored) { }
        mGrid.removeAllViews();
        final Calendar day = gridStart();
        final int month = mMonth.get(Calendar.MONTH);
        final int today = julian(Calendar.getInstance());
        final int selected = julian(mSelected);
        final Calendar first = (Calendar) mMonth.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        final int lead = (first.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek() + 7) % 7;
        final int rows = (lead + first.getActualMaximum(Calendar.DAY_OF_MONTH) + 6) / 7;
        for (int r = 0; r < rows; r++) {
            final LinearLayout row = new LinearLayout(requireContext());
            final LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
            rp.bottomMargin = dp(4);
            for (int col = 0; col < 7; col++) {
                row.addView(cell((Calendar) day.clone(), day.get(Calendar.MONTH) == month, today, selected));
                day.add(Calendar.DAY_OF_MONTH, 1);
            }
            mGrid.addView(row, rp);
        }
        renderAgenda();
    }

    private View cell(Calendar date, boolean inMonth, int today, int selected) {
        final int jd = julian(date);
        final boolean isToday = jd == today;
        final boolean isSel = jd == selected;
        final LinearLayout cell = new LinearLayout(requireContext());
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        final int bg = isToday ? cPrimary : (isSel ? ColorUtils.blendARGB(cCell, cPrimary, 0.25f)
                : (inMonth ? cCell : 0x00000000));
        cell.setBackground(round(bg, 16));
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(dp(2), 0, dp(2), 0);
        cell.setLayoutParams(lp);

        final TextView n = text(String.valueOf(date.get(Calendar.DAY_OF_MONTH)), 15,
                isToday ? cOnPrimary : (inMonth ? cOnSurface : cDim), isToday || isSel);
        n.setGravity(Gravity.CENTER);
        cell.addView(n);

        final LinearLayout dots = new LinearLayout(requireContext());
        dots.setGravity(Gravity.CENTER);
        final LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(9));
        dlp.topMargin = dp(3);
        final List<Ev> evs = mByDay.get(jd);
        if (evs != null && inMonth) {
            for (int i = 0; i < Math.min(3, evs.size()); i++) {
                final View dot = new View(requireContext());
                dot.setBackground(round(isToday ? cOnPrimary : evs.get(i).color, 3));
                final LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(6), dp(6));
                p.setMargins(dp(1.5f), 0, dp(1.5f), 0);
                dots.addView(dot, p);
            }
        }
        cell.addView(dots, dlp);

        cell.setContentDescription(DateFormat.format("EEEE d MMMM", date)
                + (evs == null ? "" : ", " + evs.size() + " events"));
        cell.setOnClickListener(v -> {
            mSelected.setTimeInMillis(date.getTimeInMillis());
            if (!inMonth) mMonth.setTimeInMillis(date.getTimeInMillis());
            if (!inMonth) load(); else render();
        });
        return cell;
    }

    private void renderAgenda() {
        final int today = julian(Calendar.getInstance());
        final int sel = julian(mSelected);
        final String day = DateFormat.format("EEEE d", mSelected).toString();
        mAgendaTitle.setText(sel == today ? "Today · " + day : day);
        mAgenda.removeAllViews();
        final List<Ev> evs = mByDay.get(sel);
        if (evs == null || evs.isEmpty()) {
            final TextView none = text(getString(R.string.expressive_no_events), 15, cMuted, false);
            none.setPadding(dp(4), dp(8), 0, 0);
            mAgenda.addView(none);
            return;
        }
        final boolean h24 = DateFormat.is24HourFormat(requireContext());
        for (Ev e : evs) {
            final LinearLayout card = new LinearLayout(requireContext());
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.setMinimumHeight(dp(60));
            final int fill = ColorUtils.blendARGB(cCell, e.color, 0.35f);
            card.setBackground(round(fill, 20));
            final LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.bottomMargin = dp(8);

            final TextView time = text(e.allDay ? getString(R.string.expressive_all_day)
                    : DateFormat.format(h24 ? "HH:mm" : "h:mm a", e.begin).toString(), 12, cOnSurface, false);
            card.addView(time, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));

            final LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            final TextView title = text(TextUtils.isEmpty(e.title) ? "(No title)" : e.title, 15, cOnSurface, true);
            title.setMaxLines(2);
            col.addView(title);
            String sub = e.location;
            if (TextUtils.isEmpty(sub) && !e.allDay) {
                final long mins = Math.max(0, (e.end - e.begin) / 60000);
                sub = mins >= 60 ? (mins / 60) + " h" + (mins % 60 > 0 ? " " + (mins % 60) + " min" : "")
                        : mins + " min";
            }
            if (!TextUtils.isEmpty(sub)) {
                final TextView s = text(sub, 12, cMuted, false);
                s.setMaxLines(1);
                s.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(s);
            }
            card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            card.setOnClickListener(v -> {
                final Intent i = new Intent(Intent.ACTION_VIEW,
                        ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id));
                i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin);
                i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end);
                i.setPackage(requireContext().getPackageName());
                try { startActivity(i); } catch (Exception ignored) { }
            });
            mAgenda.addView(card, cp);
        }
    }

    // ---- controller -------------------------------------------------------------------

    private static long millisOf(Object t) {
        if (t == null) return -1;
        try { return (Long) t.getClass().getMethod("toMillis").invoke(t); } catch (Exception ignored) { }
        try { return (Long) t.getClass().getMethod("toMillis", boolean.class).invoke(t, false); } catch (Exception ignored) { }
        return -1;
    }

    @Override
    public long getSupportedEventTypes() {
        return CalendarController.EventType.GO_TO | CalendarController.EventType.EVENTS_CHANGED;
    }

    @Override
    public void handleEvent(CalendarController.EventInfo event) {
        if (event.eventType == CalendarController.EventType.GO_TO) {
            long ms = millisOf(event.selectedTime);
            if (ms <= 0) ms = millisOf(event.startTime);
            if (ms <= 0) ms = System.currentTimeMillis();
            mSelected.setTimeInMillis(ms);
            mMonth.setTimeInMillis(ms);
            load();
        } else if (event.eventType == CalendarController.EventType.EVENTS_CHANGED) {
            load();
        }
    }

    public void eventsChanged() { load(); }
    private void changeMonth(int delta) {
        mMonth.add(Calendar.MONTH, delta);
        mSelected.setTimeInMillis(mMonth.getTimeInMillis());
        mSelected.set(Calendar.DAY_OF_MONTH, 1);
        if (mGrid != null) {
            mGrid.setTranslationX(delta * dp(48));
            mGrid.setAlpha(0f);
            mGrid.animate().translationX(0).alpha(1f).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        load();
    }
}
