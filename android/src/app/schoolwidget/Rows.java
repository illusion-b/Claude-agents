package app.schoolwidget;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.util.TypedValue;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The scrolling list: each lesson with its homework under it. */
public class Rows extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) {
        return new Factory(getApplicationContext(), i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    static final class Factory implements RemoteViewsFactory {
        private static final float MAX_TEXT = 15;
        private static final float MIN_TEXT = 13;
        /** How high a row is, by its type size. */
        private static final float LINE = 1.5f;
        private static final String NONE = "не указано";

        private final Context c;
        private final Store store;
        private final int widgetId;
        /** A lesson, a task, or NONE. */
        private List<Object> rows = new ArrayList<Object>();
        /** From here on the tasks have no lesson above them. */
        private int own;
        private float size = MAX_TEXT;

        Factory(Context c, int widgetId) {
            this.c = c;
            this.widgetId = widgetId;
            store = new Store(c);
        }

        @Override public void onDataSetChanged() {
            Calendar now = Calendar.getInstance();
            Calendar day = Plan.plus(now, store.offset(now));
            List<Store.Task> tasks = new ArrayList<Store.Task>();
            Set<String> given = new HashSet<String>();
            for (Store.Task t : store.tasks()) {
                if (!t.date.equals(Plan.key(day))) continue;
                tasks.add(t);
                given.add(t.subject.toLowerCase());
            }
            boolean known = store.isSynced(Plan.key(day));
            List<Object> out = new ArrayList<Object>();
            for (Plan.Lesson l : Plan.parse(store.lessons(day))) {
                out.add(l);
                for (int i = 0; i < tasks.size(); ) {
                    if (tasks.get(i).subject.equalsIgnoreCase(l.name)) out.add(tasks.remove(i));
                    else i++;
                }
                if (known && !given.contains(l.name.toLowerCase())) out.add(NONE);
            }
            own = out.size();
            out.addAll(tasks);
            rows = out;
            // Large enough to read; it scrolls only when the day does not fit at that size.
            float height = DiaryWidget.rowsHeight(AppWidgetManager.getInstance(c), widgetId);
            size = Math.max(MIN_TEXT, Math.min(MAX_TEXT, height / Math.max(1, out.size()) / LINE));
        }

        @Override public RemoteViews getViewAt(int i) {
            // The launcher reuses rows, so each one sets everything.
            if (i >= rows.size()) return new RemoteViews(c.getPackageName(), R.layout.row);
            Object o = rows.get(i);
            // Only homework can be tapped, so it has a layout of its own.
            RemoteViews v = new RemoteViews(c.getPackageName(), o instanceof Store.Task ? R.layout.row_task : R.layout.row);
            String lead = "";
            String text = NONE;
            boolean done = false;
            if (o instanceof Plan.Lesson) {
                Plan.Lesson l = (Plan.Lesson) o;
                lead = l.time.isEmpty() ? "•" : l.time;
                text = l.name;
            } else if (o instanceof Store.Task) {
                Store.Task t = (Store.Task) o;
                done = t.done;
                lead = done ? "☑" : "☐";
                text = i < own || t.subject.isEmpty() ? t.text : t.subject + ": " + t.text;
                v.setOnClickFillInIntent(R.id.lead, new Intent().putExtra("id", t.id).putExtra("tick", true));
                v.setOnClickFillInIntent(R.id.text, new Intent().putExtra("id", t.id).putExtra("tick", false));
            }
            v.setTextViewText(R.id.lead, lead);
            v.setTextViewText(R.id.text, text);
            v.setTextColor(R.id.lead, store.color(Store.Part.ACCENT));
            v.setTextColor(R.id.text, store.color(o instanceof Plan.Lesson ? Store.Part.TEXT : Store.Part.SOFT));
            v.setTextViewTextSize(R.id.lead, TypedValue.COMPLEX_UNIT_DIP, size);
            v.setTextViewTextSize(R.id.text, TypedValue.COMPLEX_UNIT_DIP, size);
            v.setInt(R.id.text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (done ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
            float dp = c.getResources().getDisplayMetrics().density;
            boolean lesson = o instanceof Plan.Lesson;
            v.setViewPadding(R.id.row, Math.round(6 * dp), Math.round((lesson && i > 0 ? 5 : 1) * dp), Math.round(4 * dp), Math.round(dp));
            return v;
        }

        @Override public void onCreate() {}
        @Override public void onDestroy() {}
        @Override public int getCount() { return rows.size(); }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean hasStableIds() { return false; }
    }
}
