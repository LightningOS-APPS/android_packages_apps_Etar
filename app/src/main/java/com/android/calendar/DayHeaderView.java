package com.android.calendar;

import ws.xsoh.etar.R;


import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;

import java.util.Calendar;

/** Expressive header for the single-day view: scalloped date badge, title and day pills. */
public class DayHeaderView extends LinearLayout {

    public interface OnDayPicked { void onDayPicked(long millis); }

    private final OnDayPicked mListener;
    private final float mD;
    private final int cPrimary, cOnPrimary, cOnSurface, cMuted, cPill;
    private final TextView mBadgeNum, mTitle, mSubtitle;
    private final LinearLayout mPills;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private int mShownJulian = -1;

    public DayHeaderView(Context c, OnDayPicked listener) {
        super(c);
        mListener = listener;
        mD = c.getResources().getDisplayMetrics().density;
        cPrimary = MaterialColors.getColor(c, androidx.appcompat.R.attr.colorPrimary, 0xFFADC6FF);
        cOnPrimary = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimary, 0xFF102F60);
        cOnSurface = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, 0xFFE2E2E9);
        cMuted = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFFC4C6D0);
        cPill = MaterialColors.getColor(c, com.google.android.material.R.attr.colorSurfaceContainer, 0xFF1D2024);
        setOrientation(VERTICAL);
        setPadding(dp(16), dp(8), dp(16), dp(8));

        // Row 1: badge + titles
        final LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        final FrameLayout badge = new FrameLayout(c);
        badge.setBackground(new ScallopDrawable(cPrimary));
        mBadgeNum = text("", 22, cOnPrimary, true);
        mBadgeNum.setGravity(Gravity.CENTER);
        badge.addView(mBadgeNum, new FrameLayout.LayoutParams(dp(56), dp(56)));
        top.addView(badge, new LayoutParams(dp(56), dp(56)));
        final LinearLayout titles = new LinearLayout(c);
        titles.setOrientation(VERTICAL);
        titles.setPadding(dp(14), 0, 0, 0);
        mTitle = text("", 26, cOnSurface, false);
        mSubtitle = text("", 13, cMuted, false);
        titles.addView(mTitle);
        titles.addView(mSubtitle);
        top.addView(titles, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        addView(top);

        // Row 2: day pills
        mPills = new LinearLayout(c);
        mPills.setPadding(0, dp(12), 0, dp(4));
        addView(mPills, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Follow the controller's current day (swipes, Today button, pills)
        getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() { refreshIfNeeded(); return true; }
        });
    }

    private int dp(float v) { return Math.round(v * mD); }

    private TextView text(String s, float sp, int color, boolean bold) {
        final TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.create(t.getTypeface(), Typeface.BOLD));
        return t;
    }

    private static int julian(Calendar c) {
        final long ms = c.getTimeInMillis();
        return (int) ((ms + c.getTimeZone().getOffset(ms)) / 86_400_000L) + 2440588;
    }

    private long controllerTime() {
        try {
            return CalendarController.getInstance(getContext()).getTime();
        } catch (Throwable t) {
            return System.currentTimeMillis();
        }
    }

    private void refreshIfNeeded() {
        final Calendar sel = Calendar.getInstance();
        sel.setTimeInMillis(controllerTime());
        final int jd = julian(sel);
        if (jd == mShownJulian) return;
        mShownJulian = jd;
        bind(sel);
    }

    private void bind(Calendar sel) {
        final int today = julian(Calendar.getInstance());
        final int jd = julian(sel);
        mBadgeNum.setText(String.valueOf(sel.get(Calendar.DAY_OF_MONTH)));
        mTitle.setText(jd == today ? getContext().getString(R.string.expressive_today) : DateFormat.format("EEEE", sel));
        mSubtitle.setText(DateFormat.format("EEEE d MMMM yyyy", sel));
        loadCount(sel, jd == today);

        // Pills: the week around the selected day
        mPills.removeAllViews();
        final Calendar d = (Calendar) sel.clone();
        d.add(Calendar.DAY_OF_MONTH, -3);
        for (int i = 0; i < 7; i++) {
            final Calendar day = (Calendar) d.clone();
            final boolean isSel = julian(day) == jd;
            final boolean isToday = julian(day) == today;
            final LinearLayout pill = new LinearLayout(getContext());
            pill.setOrientation(VERTICAL);
            pill.setGravity(Gravity.CENTER);
            final GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(24));
            bg.setColor(isSel ? cPrimary : cPill);
            pill.setBackground(bg);
            final TextView name = text(DateFormat.format("EEE", day).toString(), 11,
                    isSel ? cOnPrimary : (isToday ? cPrimary : cMuted), isToday && !isSel);
            name.setGravity(Gravity.CENTER);
            final TextView num = text(String.valueOf(day.get(Calendar.DAY_OF_MONTH)), 17,
                    isSel ? cOnPrimary : cOnSurface, isSel || isToday);
            num.setGravity(Gravity.CENTER);
            num.setPadding(0, dp(4), 0, 0);
            pill.addView(name);
            pill.addView(num);
            final LayoutParams lp = new LayoutParams(0, dp(64), 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            pill.setContentDescription(DateFormat.format("EEEE d MMMM", day));
            pill.setOnClickListener(v -> {
                if (mListener != null) mListener.onDayPicked(day.getTimeInMillis());
            });
            mPills.addView(pill, lp);
            d.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private void loadCount(Calendar sel, boolean isToday) {
        final Calendar start = (Calendar) sel.clone();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        final long begin = start.getTimeInMillis();
        final long end = begin + 86_400_000L;
        final long now = System.currentTimeMillis();
        final CharSequence base = DateFormat.format("MMMM yyyy", sel);
        final Context app = getContext().getApplicationContext();
        new Thread(() -> {
            int n = 0, total = 0;
            try {
                final Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
                ContentUris.appendId(b, begin);
                ContentUris.appendId(b, end);
                try (Cursor c = app.getContentResolver().query(b.build(),
                        new String[] {CalendarContract.Instances.END},
                        CalendarContract.Instances.VISIBLE + "=1", null, null)) {
                    while (c != null && c.moveToNext()) {
                        total++;
                        if (!isToday || c.getLong(0) > now) n++;
                    }
                }
            } catch (Exception ignored) { }
            final int count = n, all = total;
            final android.content.res.Resources res = app.getResources();
            final String tail = count == 0
                    ? res.getString(isToday && all > 0 ? R.string.expressive_all_done_today : R.string.expressive_no_events)
                    : res.getQuantityString(isToday ? R.plurals.expressive_events_left : R.plurals.expressive_events_count, count, count);
            mMain.post(() -> mSubtitle.setText(base + " · " + tail));
        }).start();
    }

    /** 10-scallop "cookie" shape, as on the DeskClock dial. */
    private static class ScallopDrawable extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mPath = new Path();
        ScallopDrawable(int color) { mPaint.setColor(color); }
        @Override public void draw(Canvas canvas) {
            final float w = getBounds().width(), h = getBounds().height();
            final float cx = getBounds().left + w / 2f, cy = getBounds().top + h / 2f;
            final float r = Math.min(w, h) / 2f * 0.9f, amp = r * 0.09f;
            mPath.reset();
            for (int i = 0; i <= 120; i++) {
                final double a = 2 * Math.PI * i / 120;
                final double rr = r - amp + amp * Math.cos(10 * a);
                final float x = (float) (cx + rr * Math.sin(a)), y = (float) (cy - rr * Math.cos(a));
                if (i == 0) mPath.moveTo(x, y); else mPath.lineTo(x, y);
            }
            mPath.close();
            canvas.drawPath(mPath, mPaint);
        }
        @Override public void setAlpha(int a) { mPaint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { mPaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
