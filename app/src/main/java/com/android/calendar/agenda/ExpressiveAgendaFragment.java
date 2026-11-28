package com.android.calendar.agenda;

import ws.xsoh.etar.R;


import android.app.Activity;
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
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;

import com.android.calendar.CalendarController;
import com.google.android.material.color.MaterialColors;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.TreeMap;

/** Expressive schedule: month headings, date column, tinted rounded event cards. */
public class ExpressiveAgendaFragment extends Fragment implements CalendarController.EventHandler {

    private static final int DAYS = 180;
    private static final long DAY_MS = 86_400_000L;

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final TreeMap<Integer, View> mDayViews = new TreeMap<>();
    private final List<View> mMonthViews = new ArrayList<>();
    private final List<String> mMonthTitles = new ArrayList<>();
    private ScrollView mScroll;
    private LinearLayout mList;
    private ViewTreeObserver.OnScrollChangedListener mScrollListener;
    private float mD = 1f;
    private int cPrimary, cOnPrimary, cOnSurface, cMuted, cCard;
    private String mShownTitle;
    private int mPendingJulian = -1;

    public ExpressiveAgendaFragment() { }

    public ExpressiveAgendaFragment(long timeMillis) { }

    private static class Item {
        long id, begin, end;
        boolean allDay;
        int color, jd;
        String title, loc;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        final Context c = inflater.getContext();
        mD = c.getResources().getDisplayMetrics().density;
        cPrimary = MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, 0xFFADC6FF);
        cOnPrimary = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimary, 0xFF102F60);
        cOnSurface = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, 0xFFE2E2E9);
        cMuted = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFFC4C6D0);
        cCard = MaterialColors.getColor(c, com.google.android.material.R.attr.colorSurfaceContainerHigh, 0xFF282A2F);

        mScroll = new ScrollView(c);
        mScroll.setClipToPadding(false);
        mScroll.setVerticalScrollBarEnabled(false);
        mList = new LinearLayout(c);
        mList.setOrientation(LinearLayout.VERTICAL);
        mList.setPadding(dp(16), dp(4), dp(16), dp(140));
        mScroll.addView(mList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mScrollListener = this::updateTitle;
        mScroll.getViewTreeObserver().addOnScrollChangedListener(mScrollListener);
        return mScroll;
    }

    @Override
    public void onDestroyView() {
        if (mScroll != null && mScrollListener != null) {
            mScroll.getViewTreeObserver().removeOnScrollChangedListener(mScrollListener);
        }
        super.onDestroyView();
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    private int dp(float v) { return Math.round(v * mD); }

    private static int julian(long ms) {
        return (int) ((ms + TimeZone.getDefault().getOffset(ms)) / DAY_MS) + 2440588;
    }

    private static int utcJulian(long ms) {
        return (int) Math.floorDiv(ms, DAY_MS) + 2440588;
    }

    private TextView text(CharSequence s, float sp, int color, boolean bold) {
        final TextView t = new TextView(mList.getContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.create(t.getTypeface(), Typeface.BOLD));
        return t;
    }

    private void load() {
        final Activity a = getActivity();
        if (a == null) return;
        final Context app = a.getApplicationContext();
        final Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        final long begin = start.getTimeInMillis();
        final long end = begin + DAYS * DAY_MS;
        final int today = julian(begin);
        new Thread(() -> {
            final TreeMap<Integer, List<Item>> days = new TreeMap<>();
            days.put(today, new ArrayList<>());
            try {
                final Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
                ContentUris.appendId(b, begin);
                ContentUris.appendId(b, end);
                final String[] proj = {
                        CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                        CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR,
                        CalendarContract.Instances.EVENT_LOCATION};
                try (Cursor cur = app.getContentResolver().query(b.build(), proj,
                        CalendarContract.Instances.VISIBLE + "=1", null,
                        CalendarContract.Instances.BEGIN + " ASC")) {
                    while (cur != null && cur.moveToNext()) {
                        final Item it = new Item();
                        it.id = cur.getLong(0);
                        it.title = cur.getString(1);
                        it.begin = cur.getLong(2);
                        it.end = cur.getLong(3);
                        it.allDay = cur.getInt(4) != 0;
                        it.color = cur.getInt(5) | 0xFF000000;
                        it.loc = cur.getString(6);
                        if (it.allDay && utcJulian(it.end) <= today) continue;
                        it.jd = Math.max(today, it.allDay ? utcJulian(it.begin) : julian(it.begin));
                        List<Item> l = days.get(it.jd);
                        if (l == null) { l = new ArrayList<>(); days.put(it.jd, l); }
                        l.add(it);
                    }
                }
            } catch (Exception ignored) { }
            mMain.post(() -> build(days, today));
        }).start();
    }

    private void build(TreeMap<Integer, List<Item>> days, int today) {
        final Activity a = getActivity();
        if (mList == null || a == null) return;
        mList.removeAllViews();
        mDayViews.clear();
        mMonthViews.clear();
        mMonthTitles.clear();
        final long now = System.currentTimeMillis();
        final java.text.DateFormat tf = DateFormat.getTimeFormat(a);
        int lastMonth = -1;
        for (Map.Entry<Integer, List<Item>> e : days.entrySet()) {
            final int jd = e.getKey();
            final boolean isToday = jd == today;
            final Calendar day = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            day.setTimeInMillis((jd - 2440588L) * DAY_MS);

            final int monthKey = day.get(Calendar.YEAR) * 12 + day.get(Calendar.MONTH);
            if (monthKey != lastMonth) {
                lastMonth = monthKey;
                final String title = DateFormat.format("MMMM yyyy", day).toString();
                final TextView h = text(title, 22, cOnSurface, false);
                h.setPadding(dp(4), mMonthViews.isEmpty() ? dp(8) : dp(28), 0, dp(14));
                mList.addView(h);
                mMonthViews.add(h);
                mMonthTitles.add(title);
            }

            final LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 0, 0, dp(6));

            final LinearLayout dc = new LinearLayout(a);
            dc.setOrientation(LinearLayout.VERTICAL);
            dc.setGravity(Gravity.CENTER_HORIZONTAL);
            dc.setPadding(0, dp(6), 0, 0);
            final TextView dow = text(DateFormat.format("EEE", day).toString().toUpperCase(),
                    12, isToday ? cPrimary : cMuted, isToday);
            final TextView num = text(String.valueOf(day.get(Calendar.DAY_OF_MONTH)),
                    22, isToday ? cOnPrimary : cOnSurface, isToday);
            num.setGravity(Gravity.CENTER);
            final LinearLayout.LayoutParams nlp;
            if (isToday) {
                final GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(cPrimary);
                num.setBackground(dot);
                nlp = new LinearLayout.LayoutParams(dp(40), dp(40));
            } else {
                nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            nlp.topMargin = dp(4);
            dow.setGravity(Gravity.CENTER);
            dc.addView(dow);
            dc.addView(num, nlp);
            row.addView(dc, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));

            final LinearLayout cards = new LinearLayout(a);
            cards.setOrientation(LinearLayout.VERTICAL);
            row.addView(cards, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final List<Item> items = e.getValue();
            Collections.sort(items, (x, y) -> x.allDay != y.allDay ? (x.allDay ? -1 : 1)
                    : Long.compare(x.begin, y.begin));
            if (items.isEmpty()) {
                cards.addView(card(null, tf, now));
            } else {
                for (Item it : items) cards.addView(card(it, tf, now));
            }
            mList.addView(row);
            mDayViews.put(jd, row);
        }
        mShownTitle = null;
        mList.post(this::updateTitle);
        if (mPendingJulian != -1) {
            scrollToJulian(mPendingJulian);
            mPendingJulian = -1;
        }
    }

    private View card(Item it, java.text.DateFormat tf, long now) {
        final Context c = mList.getContext();
        final LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setColor(it == null ? cCard : ColorUtils.blendARGB(cCard, it.color, 0.35f));
        card.setBackground(bg);
        card.setPadding(dp(14), dp(14), dp(16), dp(14));

        if (it != null) {
            final View bar = new View(c);
            final GradientDrawable bb = new GradientDrawable();
            bb.setCornerRadius(dp(2));
            bb.setColor(it.color);
            bar.setBackground(bb);
            final LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(4),
                    ViewGroup.LayoutParams.MATCH_PARENT);
            blp.setMarginEnd(dp(12));
            card.addView(bar, blp);
        }

        final LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        final String title = it == null ? getString(R.string.expressive_nothing_planned)
                : (TextUtils.isEmpty(it.title) ? getString(R.string.expressive_no_title) : it.title);
        texts.addView(text(title, 16, it == null ? cMuted : cOnSurface, it != null));
        if (it != null) {
            String sub = it.allDay ? getString(R.string.expressive_all_day)
                    : tf.format(new java.util.Date(it.begin)) + " – " + tf.format(new java.util.Date(it.end));
            if (!TextUtils.isEmpty(it.loc)) sub += " · " + it.loc;
            final TextView st = text(sub, 13, cMuted, false);
            st.setPadding(0, dp(4), 0, 0);
            texts.addView(st);
            if (it.end < now) card.setAlpha(0.55f);
            card.setOnClickListener(v -> open(it));
        }
        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        return card;
    }

    private void open(Item it) {
        final Activity a = getActivity();
        if (a == null) return;
        final Intent i = new Intent(Intent.ACTION_VIEW,
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, it.id));
        i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it.begin);
        i.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it.end);
        i.putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, it.allDay);
        i.setPackage(a.getPackageName());
        try { startActivity(i); } catch (Exception ignored) { }
    }

    private void updateTitle() {
        if (mScroll == null || mMonthViews.isEmpty()) return;
        final int y = mScroll.getScrollY() + dp(8);
        String t = mMonthTitles.get(0);
        for (int i = 1; i < mMonthViews.size(); i++) {
            final View v = mMonthViews.get(i);
            if (v.getTop() > 0 && v.getTop() <= y) t = mMonthTitles.get(i);
        }
        if (t.equals(mShownTitle)) return;
        mShownTitle = t;
        final Activity a = getActivity();
        if (a == null) return;
        a.setTitle(t);
        if (a instanceof AppCompatActivity && ((AppCompatActivity) a).getSupportActionBar() != null) {
            ((AppCompatActivity) a).getSupportActionBar().setTitle(t);
        }
    }

    private void scrollToJulian(int jd) {
        if (mDayViews.isEmpty() || mScroll == null) { mPendingJulian = jd; return; }
        Map.Entry<Integer, View> e = mDayViews.ceilingEntry(jd);
        if (e == null) e = mDayViews.lastEntry();
        final View v = e.getValue();
        mScroll.post(() -> mScroll.smoothScrollTo(0, Math.max(0, v.getTop() - dp(56))));
    }

    private static long millisOf(Object ev) {
        for (String name : new String[] {"selectedTime", "startTime"}) {
            try {
                final Field f = ev.getClass().getDeclaredField(name);
                f.setAccessible(true);
                final Object t = f.get(ev);
                if (t == null) continue;
                try {
                    return (Long) t.getClass().getMethod("toMillis").invoke(t);
                } catch (NoSuchMethodException nm) {
                    return (Long) t.getClass().getMethod("toMillis", boolean.class).invoke(t, false);
                }
            } catch (Exception ignored) { }
        }
        return -1;
    }

    public long getSupportedEventTypes() {
        return CalendarController.EventType.GO_TO | CalendarController.EventType.EVENTS_CHANGED;
    }

    public void handleEvent(CalendarController.EventInfo event) {
        if (event.eventType == CalendarController.EventType.EVENTS_CHANGED) {
            load();
        } else if (event.eventType == CalendarController.EventType.GO_TO) {
            final long ms = millisOf(event);
            if (ms > 0) scrollToJulian(julian(ms));
        }
    }

    public void eventsChanged() {
        load();
    }
}
