package app.schoolwidget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.net.Uri;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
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
    /** From this size on, "not given" gets a line of its own; below it, it stands beside the lesson. */
    private static final float ROOMY = 12;
    private static final String NONE = "не указано";
    private static final float NONE_SIZE = 0.75f;

    private Rows() {}

    static void fill(Context c, RemoteViews widget, Store store, Calendar day, int textDp, int heightDp) {
        List<Store.Task> tasks = new ArrayList<Store.Task>();
        for (Store.Task t : store.tasks()) if (t.date.equals(Plan.key(day))) tasks.add(t);
        java.util.Set<String> given = new java.util.HashSet<String>();
        for (Store.Task t : tasks) given.add(t.subject.toLowerCase());
        boolean known = store.isSynced(Plan.key(day));
        int none = 0;
        List<Object> rows = new ArrayList<Object>();
        for (Plan.Lesson l : Plan.parse(store.lessons(day))) {
            rows.add(l);
            if (known && !given.contains(l.name.toLowerCase())) none++;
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
        boolean ownLine = none > 0 && (float) heightDp / (rows.size() + none) / LINE >= ROOMY;
        float height = (float) heightDp / (rows.size() + (ownLine ? none : 0));
        float size = Math.max(MIN_TEXT, Math.min(MAX_TEXT, height / LINE));
        int lines = Math.max(1, (int) (height / (size * LINE)));
        for (int i = 0; i < rows.size(); i++) {
            Object o = rows.get(i);
            if (o instanceof Plan.Lesson) {
                Plan.Lesson l = (Plan.Lesson) o;
                String lead = l.time.isEmpty() ? "•" : l.time;
                if (!known || given.contains(l.name.toLowerCase())) {
                    widget.addView(R.id.rows, row(c, store, lead, l.name, size, lines));
                } else if (ownLine) {
                    widget.addView(R.id.rows, row(c, store, lead, l.name, size, lines));
                    RemoteViews v = row(c, store, "", NONE, size, 1);
                    v.setTextColor(R.id.text, store.color(Store.Part.SOFT));
                    widget.addView(R.id.rows, v);
                } else {
                    widget.addView(R.id.rows, beside(c, store, lead, l.name, size, textDp));
                }
            } else {
                Store.Task t = (Store.Task) o;
                String text = i < own || t.subject.isEmpty() ? t.text : t.subject + ": " + t.text;
                RemoteViews v = row(c, store, t.done ? "☑" : "☐", text.replace('\n', ' '), size, lines);
                v.setTextColor(R.id.text, store.color(Store.Part.SOFT));
                v.setInt(R.id.text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (t.done ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
                v.setOnClickPendingIntent(R.id.row, PendingIntent.getBroadcast(c, 3,
                        new Intent(c, DiaryWidget.class).setAction(DiaryWidget.TOGGLE)
                                .setData(Uri.parse("task:" + t.id)).putExtra("id", t.id),
                        PendingIntent.FLAG_UPDATE_CURRENT | DiaryWidget.IMMUTABLE));
                widget.addView(R.id.rows, v);
            }
        }
    }

    /** "Алгебра  не указано" on one line, with smaller type if the name is long. */
    private static RemoteViews beside(Context c, Store store, String lead, String name, float size, int textDp) {
        SpannableString s = new SpannableString(name + "  " + NONE);
        int from = name.length() + 2;
        s.setSpan(new RelativeSizeSpan(NONE_SIZE), from, s.length(), 0);
        s.setSpan(new ForegroundColorSpan(store.color(Store.Part.SOFT)), from, s.length(), 0);
        Paint p = new Paint();
        p.setTextSize(100);
        float per = (p.measureText(name + "  ") + p.measureText(NONE) * NONE_SIZE) / 100;
        float fit = Math.max(MIN_TEXT, Math.min(size, textDp * 0.96f / per));
        RemoteViews v = row(c, store, lead, s, size, 1);
        v.setTextViewTextSize(R.id.text, TypedValue.COMPLEX_UNIT_DIP, fit);
        return v;
    }

    private static RemoteViews row(Context c, Store store, String lead, CharSequence text, float size, int lines) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.row);
        v.setTextViewText(R.id.lead, lead);
        v.setTextColor(R.id.lead, store.color(Store.Part.ACCENT));
        v.setTextColor(R.id.text, store.color(Store.Part.TEXT));
        v.setTextViewText(R.id.text, text);
        v.setTextViewTextSize(R.id.lead, TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextViewTextSize(R.id.text, TypedValue.COMPLEX_UNIT_DIP, size);
        v.setInt(R.id.text, "setMaxLines", lines);
        return v;
    }
}
