package app.schoolwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class DiaryWidget extends AppWidgetProvider {
    static final String MOVE = "app.schoolwidget.MOVE";
    static final String NEW_DAY = "app.schoolwidget.NEW_DAY";
    static final int IMMUTABLE = 1 << 26;
    private static final int MUTABLE = 1 << 25;
    /** Frame, title and padding above and below the rows, in dp. */
    private static final int AROUND_ROWS = 8 + 32 + 4;

    /** From this height, in dp, there is room for a wide search button under the weather. */
    private static final int TALL = 220;
    /** Below this width, in dp, there is room for the lessons alone. */
    private static final int WIDE = 250;

    @Override public void onReceive(Context c, Intent i) {
        if (MOVE.equals(i.getAction())) {
            new Store(c).move(Calendar.getInstance(), i.getIntExtra("by", 0));
            refresh(c);
        } else if (NEW_DAY.equals(i.getAction()) || Intent.ACTION_TIME_CHANGED.equals(i.getAction())
                || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
            refresh(c);
        } else {
            super.onReceive(c, i);
        }
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.rows);
        if (ids.length > 0) {
            wakeAtMidnight(c);
            Weather.ensure(c);
            DiarySync.ensure(c);
        }
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(id, R.id.rows);
    }

    /** The room for the rows with the phone held upright, in dp. */
    static int rowsHeight(AppWidgetManager m, int id) { return height(m, id) - AROUND_ROWS; }

    private static int height(AppWidgetManager m, int id) {
        int h = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return h > 0 ? h : 180;
    }

    /** The width with the phone held upright; an unknown one is taken for the usual. */
    private static boolean narrow(AppWidgetManager m, int id) {
        int w = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        return w > 0 && w < WIDE;
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = {};
        for (Class<?> size : new Class<?>[] {SmallWidget.class, DiaryWidget.class, TallWidget.class}) {
            int[] more = m.getAppWidgetIds(new ComponentName(c, size));
            int had = ids.length;
            ids = java.util.Arrays.copyOf(ids, had + more.length);
            System.arraycopy(more, 0, ids, had, more.length);
        }
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.rows);
        if (ids.length > 0) {
            wakeAtMidnight(c);
            Weather.ensure(c);
            DiarySync.ensure(c);
        }
    }

    /** Does not wake a sleeping phone: the alarm then comes as soon as the phone wakes up. */
    private static void wakeAtMidnight(Context c) {
        Calendar next = Plan.plus(Calendar.getInstance(), 1);
        next.set(Calendar.HOUR_OF_DAY, 0);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 1);
        c.getSystemService(AlarmManager.class).setWindow(AlarmManager.RTC, next.getTimeInMillis(), 10 * 60 * 1000,
                PendingIntent.getBroadcast(c, 4, new Intent(c, DiaryWidget.class).setAction(NEW_DAY),
                        PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE));
    }

    static RemoteViews build(Context c, int widgetId) {
        Calendar now = Calendar.getInstance();
        Store store = new Store(c);
        int offset = store.offset(now);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        paint(v, store);
        v.setTextViewText(R.id.title, title(Plan.plus(now, offset), offset));
        v.setTextViewText(R.id.weather, Weather.degrees(c));
        v.setTextViewText(R.id.sky, Weather.sky(c, now.getTimeInMillis()));
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE);
        v.setOnClickPendingIntent(R.id.title, open);
        v.setOnClickPendingIntent(R.id.today, open);
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        boolean wide = height(m, widgetId) >= TALL, narrow = narrow(m, widgetId);
        v.setViewVisibility(R.id.left, narrow ? View.GONE : View.VISIBLE);
        if (narrow && offset == 0) v.setTextViewText(R.id.title, "Сегодня");
        v.setTextViewTextSize(R.id.title, android.util.TypedValue.COMPLEX_UNIT_DIP, narrow ? 12 : 14);
        v.setViewVisibility(R.id.search, wide ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.search_wide, wide ? View.VISIBLE : View.GONE);
        PendingIntent search = PendingIntent.getActivity(c, 5, new Intent(c, TapActivity.class).setAction(TapActivity.SEARCH)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE);
        v.setOnClickPendingIntent(R.id.search, search);
        v.setOnClickPendingIntent(R.id.search_wide, search);
        v.setOnClickPendingIntent(R.id.prev, move(c, 1, -1));
        v.setOnClickPendingIntent(R.id.next, move(c, 2, 1));
        v.setRemoteAdapter(R.id.rows, new Intent(c, Rows.class).setData(Uri.parse("widget:" + widgetId))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
        v.setEmptyView(R.id.rows, R.id.empty);
        // Each row fills in the id of its task, so this one has to be mutable.
        v.setPendingIntentTemplate(R.id.rows, PendingIntent.getActivity(c, 3,
                new Intent(c, TapActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? MUTABLE : 0)));
        return v;
    }

    private static void paint(RemoteViews v, Store s) {
        fill(v, R.id.frame, s.color(Store.Part.FRAME));
        int[] panels = {R.id.panel1, R.id.panel2};
        for (int p : panels) {
            boolean own = s.hasColor(Store.Part.PANEL);
            v.setImageViewResource(p, own ? R.drawable.panel_flat : R.drawable.panel);
            // A transparent filter leaves the standard shading as it is.
            if (own) fill(v, p, s.color(Store.Part.PANEL));
            else {
                v.setInt(p, "setColorFilter", 0);
                v.setInt(p, "setImageAlpha", 255);
            }
        }
        int[] accent = {R.id.weekday, R.id.title};
        int[] text = {R.id.number, R.id.clock, R.id.weather, R.id.prev, R.id.next, R.id.search_text};
        int[] soft = {R.id.sky, R.id.empty};
        for (int id : accent) v.setTextColor(id, s.color(Store.Part.ACCENT));
        for (int id : text) v.setTextColor(id, s.color(Store.Part.TEXT));
        fill(v, R.id.search, s.color(Store.Part.TEXT));
        fill(v, R.id.search_icon, s.color(Store.Part.TEXT));
        for (int id : soft) v.setTextColor(id, s.color(Store.Part.SOFT));
    }

    /** The filter paints over the picture, so how see-through it is has to be set apart. */
    private static void fill(RemoteViews v, int id, int color) {
        v.setInt(id, "setColorFilter", color | 0xFF000000);
        v.setInt(id, "setImageAlpha", Color.alpha(color));
    }

    private static PendingIntent move(Context c, int code, int by) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, DiaryWidget.class).setAction(MOVE).putExtra("by", by),
                PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE);
    }

    static String title(Calendar day, int offset) {
        if (offset == 0) return "Сегодня, " + date("EE", day);
        String s = date("EE, d MMM", day);
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    static String date(String pattern, Calendar day) {
        return new SimpleDateFormat(pattern, new Locale("ru")).format(day.getTime());
    }
}
