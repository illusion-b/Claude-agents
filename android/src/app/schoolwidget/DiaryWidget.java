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
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class DiaryWidget extends AppWidgetProvider {
    static final String MOVE = "app.schoolwidget.MOVE";
    static final String TOGGLE = "app.schoolwidget.TOGGLE";
    static final String NEW_DAY = "app.schoolwidget.NEW_DAY";
    private static final int IMMUTABLE = 1 << 26;
    private static final int MUTABLE = 1 << 25;

    @Override public void onReceive(Context c, Intent i) {
        if (MOVE.equals(i.getAction())) {
            new Store(c).move(Calendar.getInstance(), i.getIntExtra("by", 0));
            refresh(c);
        } else if (TOGGLE.equals(i.getAction())) {
            long id = i.getLongExtra("id", 0);
            if (id != 0) new Store(c).toggle(id);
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
        }
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, DiaryWidget.class));
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.rows);
        if (ids.length > 0) {
            wakeAtMidnight(c);
            Weather.ensure(c);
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
        int frame = Store.FRAME_COLORS[store.frame()];
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setViewVisibility(R.id.frame, frame == 0 ? View.GONE : View.VISIBLE);
        v.setInt(R.id.frame, "setColorFilter", frame);
        v.setTextViewText(R.id.title, title(Plan.plus(now, offset), offset));
        v.setRemoteAdapter(R.id.rows, new Intent(c, RowsService.class).setData(Uri.parse("widget:" + widgetId)));
        v.setEmptyView(R.id.rows, R.id.empty);
        v.setTextViewText(R.id.weather, Weather.degrees(c));
        v.setTextViewText(R.id.sky, Weather.sky(c, now.getTimeInMillis()));
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE);
        v.setOnClickPendingIntent(R.id.title, open);
        v.setOnClickPendingIntent(R.id.today, open);
        v.setOnClickPendingIntent(R.id.prev, move(c, 1, -1));
        v.setOnClickPendingIntent(R.id.next, move(c, 2, 1));
        // The rows fill in the task id, so this one has to be mutable.
        v.setPendingIntentTemplate(R.id.rows, PendingIntent.getBroadcast(c, 3,
                new Intent(c, DiaryWidget.class).setAction(TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? MUTABLE : 0)));
        return v;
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
