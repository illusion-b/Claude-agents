package app.schoolwidget;

import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class RowsService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new Rows(getApplicationContext()); }

    static final class Rows implements RemoteViewsFactory {
        private final Context c;
        private List<Object> rows = new ArrayList<Object>();

        Rows(Context c) { this.c = c; }

        @Override public void onDataSetChanged() {
            Store store = new Store(c);
            Calendar now = Calendar.getInstance();
            Calendar day = Plan.plus(now, store.offset(now));
            List<Store.Task> tasks = new ArrayList<Store.Task>();
            for (Store.Task t : store.tasks()) if (t.date.equals(Plan.key(day))) tasks.add(t);
            List<Object> out = new ArrayList<Object>();
            for (Plan.Lesson l : Plan.parse(store.week()[Plan.weekday(day)])) {
                out.add(l);
                for (int i = 0; i < tasks.size(); ) {
                    if (tasks.get(i).subject.equalsIgnoreCase(l.name)) out.add(tasks.remove(i));
                    else i++;
                }
            }
            out.addAll(tasks);
            rows = out;
        }

        @Override public RemoteViews getViewAt(int i) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.row);
            if (i >= rows.size()) return v;
            Object o = rows.get(i);
            Intent fill = new Intent();
            boolean done = false;
            if (o instanceof Plan.Lesson) {
                Plan.Lesson l = (Plan.Lesson) o;
                v.setTextViewText(R.id.lead, l.time.isEmpty() ? "•" : l.time);
                v.setTextViewText(R.id.text, l.name);
                v.setTextColor(R.id.text, c.getColor(R.color.ink));
            } else {
                Store.Task t = (Store.Task) o;
                done = t.done;
                boolean shown = i > 0 && belongs(i);
                v.setTextViewText(R.id.lead, done ? "☑" : "☐");
                v.setTextViewText(R.id.text, shown || t.subject.isEmpty() ? t.text : t.subject + ": " + t.text);
                v.setTextColor(R.id.text, c.getColor(R.color.soft));
                fill.putExtra("id", t.id);
            }
            v.setInt(R.id.text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | (done ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
            v.setOnClickFillInIntent(R.id.row, fill);
            return v;
        }

        /** True when the task stands right under its own lesson. */
        private boolean belongs(int i) {
            String subject = ((Store.Task) rows.get(i)).subject;
            for (int k = i - 1; k >= 0; k--) {
                if (rows.get(k) instanceof Plan.Lesson) return ((Plan.Lesson) rows.get(k)).name.equalsIgnoreCase(subject);
            }
            return false;
        }

        @Override public void onCreate() {}
        @Override public void onDestroy() {}
        @Override public int getCount() { return rows.size(); }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean hasStableIds() { return false; }
    }
}
