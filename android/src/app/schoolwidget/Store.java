package app.schoolwidget;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything is kept on the phone, in the app's private preferences. */
final class Store {
    static final class Task {
        long id;
        String date;
        String subject;
        String text;
        boolean done;
    }

    /** Shown until the person edits that day. */
    private static final String[] PRESET = {
        "14:40-15:20 Алгебра\n"
                + "15:25-16:05 Алгебра\n"
                + "16:10-16:50 Русский язык\n"
                + "16:55-17:35 ЧИО\n"
                + "17:40-18:20 Физика\n"
                + "18:25-19:00 Русская литература",
        "14:40-15:20 Русская литература\n"
                + "15:25-16:05 Английский язык\n"
                + "16:10-16:50 Английский язык\n"
                + "16:55-17:35 История\n"
                + "17:40-18:20 Русский язык\n"
                + "18:25-19:00 Биология",
        "07:40-07:59 Классный час\n"
                + "14:40-15:20 География\n"
                + "15:25-16:05 География\n"
                + "16:10-16:50 Биология\n"
                + "16:55-17:35 Физическая культура\n"
                + "17:40-18:20 Информатика\n"
                + "18:25-19:00 История",
        "14:40-15:20 Кыргызский язык\n"
                + "15:25-16:05 Кыргызский язык\n"
                + "16:10-16:50 Физика\n"
                + "16:55-17:35 Химия\n"
                + "17:40-18:20 Химия\n"
                + "18:25-19:00 Технология",
        "14:40-15:20 Алгебра\n"
                + "15:25-16:05 Геометрия\n"
                + "16:10-16:50 Кыргызский язык\n"
                + "16:55-17:35 Кыргызская литература\n"
                + "17:40-18:20 Физическая культура\n"
                + "18:25-19:00 ИРР",
        "", ""};

    static final String[] FRAME_NAMES = {"Без фона", "Белый", "Серый", "Чёрный", "Зелёный", "Синий", "Голубой",
        "Фиолетовый", "Розовый", "Красный", "Оранжевый", "Жёлтый"};
    /** 0 is no frame. */
    static final int[] FRAME_COLORS = {0, 0xFFD5DADF, 0xFF6B7278, 0xFF000000, 0xFF7CB518, 0xFF1F5FD0, 0xFF4CC3F0,
        0xFF7A3FD0, 0xFFF06AA8, 0xFFD22F2F, 0xFFF27A1A, 0xFFF5CB2E};

    private final SharedPreferences prefs;

    Store(Context c) { prefs = c.getSharedPreferences("diary", Context.MODE_PRIVATE); }

    String[] week() {
        String[] w = new String[7];
        for (int i = 0; i < 7; i++) w[i] = prefs.getString("day" + i, PRESET[i]);
        return w;
    }

    int frame() { return prefs.getInt("frame", 1); }

    void setFrame(int index) { prefs.edit().putInt("frame", index).commit(); }

    void setDay(int day, String text) { prefs.edit().putString("day" + day, text).commit(); }

    List<Task> tasks() {
        List<Task> out = new ArrayList<Task>();
        try {
            JSONArray a = new JSONArray(prefs.getString("tasks", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Task t = new Task();
                t.id = o.getLong("id");
                t.date = o.getString("date");
                t.subject = o.getString("subject");
                t.text = o.getString("text");
                t.done = o.getBoolean("done");
                out.add(t);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        Collections.sort(out, new Comparator<Task>() {
            @Override public int compare(Task a, Task b) { return a.date.compareTo(b.date); }
        });
        return out;
    }

    private void save(List<Task> tasks) {
        JSONArray a = new JSONArray();
        try {
            for (Task t : tasks) {
                a.put(new JSONObject().put("id", t.id).put("date", t.date)
                        .put("subject", t.subject).put("text", t.text).put("done", t.done));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("tasks", a.toString()).commit();
    }

    void add(String date, String subject, String text) {
        List<Task> all = tasks();
        Task t = new Task();
        t.id = System.currentTimeMillis();
        t.date = date;
        t.subject = subject;
        t.text = text;
        all.add(t);
        save(all);
    }

    void toggle(long id) {
        List<Task> all = tasks();
        for (Task t : all) if (t.id == id) t.done = !t.done;
        save(all);
    }

    void remove(long id) {
        List<Task> all = tasks();
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id == id) all.remove(i);
        save(all);
    }

    /** The widget shows today. A day picked with its arrows holds only until midnight. */
    int offset(java.util.Calendar now) {
        if (Plan.key(now).equals(prefs.getString("pickedOn", ""))) return prefs.getInt("offset", 0);
        return 0;
    }

    void move(java.util.Calendar now, int by) {
        prefs.edit().putInt("offset", offset(now) + by).putString("pickedOn", Plan.key(now)).commit();
    }
}
