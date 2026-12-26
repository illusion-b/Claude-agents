package app.schoolwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class DiaryWidget extends AppWidgetProvider {
    static final String MOVE = "app.schoolwidget.MOVE";
    static final String TOGGLE = "app.schoolwidget.TOGGLE";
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
        } else {
            super.onReceive(c, i);
        }
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.rows);
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, DiaryWidget.class));
        for (int id : ids) m.updateAppWidget(id, build(c, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.rows);
    }

    static RemoteViews build(Context c, int widgetId) {
        Calendar now = Calendar.getInstance();
        int offset = new Store(c).offset(now);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.title, title(Plan.plus(now, offset), offset));
        v.setRemoteAdapter(R.id.rows, new Intent(c, RowsService.class).setData(Uri.parse("widget:" + widgetId)));
        v.setEmptyView(R.id.rows, R.id.empty);
        v.setOnClickPendingIntent(R.id.title, PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | IMMUTABLE));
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
        String date = new SimpleDateFormat("EE, d MMM", new Locale("ru")).format(day.getTime());
        return offset == 0 ? "Сегодня, " + date : offset == 1 ? "Завтра, " + date : date;
    }
}
