package app.schoolwidget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.net.Uri;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** The whole day at once, with no scrolling: rows share the height, and the type follows it. */
final class Rows {
    private static final float MAX_TEXT = 15;
    private static final float MIN_TEXT = 8;
    private static final float LINE = 1.3f;

    private Rows() {}

    static void fill(Context c, RemoteViews widget, Store store, Calendar day, int heightDp) {
        List<Store.Task> tasks = new ArrayList<Store.Task>();
        for (Store.Task t : store.tasks()) if (t.date.equals(Plan.key(day))) tasks.add(t);
        List<Object> rows = new ArrayList<Object>();
        for (Plan.Lesson l : Plan.parse(store.week()[Plan.weekday(day)])) {
            rows.add(l);
            for (int i = 0; i < tasks.size(); ) {
                if (tasks.get(i).subject.equalsIgnoreCase(l.name)) rows.add(tasks.remove(i));
                else i++;
            }
        }
        int own = rows.size();
        rows.addAll(tasks);

        widget.removeAllViews(R.id.rows);
        widget.setViewVisibility(R.id.empty, rows.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
        if (rows.isEmpty()) return;
        float height = (float) heightDp / rows.size();
        float size = Math.max(MIN_TEXT, Math.min(MAX_TEXT, height / LINE));
        int lines = Math.max(1, (int) (height / (size * LINE)));
        for (int i = 0; i < rows.size(); i++) {
            Object o = rows.get(i);
            if (o instanceof Plan.Lesson) {
                Plan.Lesson l = (Plan.Lesson) o;
                widget.addView(R.id.rows, row(c, l.time.isEmpty() ? "•" : l.time, l.name, size, lines));
            } else {
                Store.Task t = (Store.Task) o;
                String text = i < own || t.subject.isEmpty() ? t.text : t.subject + ": " + t.text;
                RemoteViews v = row(c, t.done ? "☑" : "☐", text.replace('\n', ' '), size, lines);
                v.setTextColor(R.id.text, c.getColor(R.color.soft));
                v.setInt(R.id.text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (t.done ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
                v.setOnClickPendingIntent(R.id.row, PendingIntent.getBroadcast(c, 3,
                        new Intent(c, DiaryWidget.class).setAction(DiaryWidget.TOGGLE)
                                .setData(Uri.parse("task:" + t.id)).putExtra("id", t.id),
                        PendingIntent.FLAG_UPDATE_CURRENT | DiaryWidget.IMMUTABLE));
                widget.addView(R.id.rows, v);
            }
        }
    }

    private static RemoteViews row(Context c, String lead, String text, float size, int lines) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.row);
        v.setTextViewText(R.id.lead, lead);
        v.setTextViewText(R.id.text, text);
        v.setTextViewTextSize(R.id.lead, TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextViewTextSize(R.id.text, TypedValue.COMPLEX_UNIT_DIP, size);
        v.setInt(R.id.text, "setMaxLines", lines);
        return v;
    }
}
