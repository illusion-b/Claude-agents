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
        /** What the lesson was about that this was set in, as the diary has it, or "". */
        String topic = "";
        boolean done;
        /** Loaded from the online diary. */
        boolean remote;
    }

    /** The first owner's own schedule: earlier versions showed it, so an update keeps it. New installs start empty. */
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

    /** The parts of the widget that have a color of their own. */
    enum Part {
        FRAME("Фон", 0xFFD5DADF, true),
        PANEL("Плитки", 0xFF1C1D1F, true),
        ACCENT("День недели и время уроков", 0xFFB6E84A, false),
        TEXT("Число, часы и уроки", 0xFFFFFFFF, false),
        SOFT("Домашка и подписи", 0xFFB4BAC0, false);

        final String label;
        final int standard;
        final boolean seeThrough;

        Part(String label, int standard, boolean seeThrough) {
            this.label = label;
            this.standard = standard;
            this.seeThrough = seeThrough;
        }
    }

    /** What earlier versions offered for the frame, by index. 0 is no frame. */
    private static final int[] FRAME_COLORS = {0, 0xFFD5DADF, 0xFF6B7278, 0xFF000000, 0xFF7CB518, 0xFF1F5FD0, 0xFF4CC3F0,
        0xFF7A3FD0, 0xFFF06AA8, 0xFFD22F2F, 0xFFF27A1A, 0xFFF5CB2E};

    private final SharedPreferences prefs;

    Store(Context c) {
        prefs = c.getSharedPreferences("diary", Context.MODE_PRIVATE);
        if (prefs.contains("v2")) return;
        SharedPreferences.Editor e = prefs.edit().putBoolean("v2", true);
        if (!prefs.getAll().isEmpty() || updated(c)) {
            for (int i = 0; i < 7; i++) if (!prefs.contains("day" + i)) e.putString("day" + i, PRESET[i]);
            e.putBoolean("swap", true);
        }
        e.commit();
    }

    private static boolean updated(Context c) {
        try {
            android.content.pm.PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return p.firstInstallTime != p.lastUpdateTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether the diary has given us a schedule. */
    boolean hasDiaryWeek() { return prefs.contains("diaryWeek"); }

    boolean useDiaryWeek() { return prefs.getBoolean("useDiaryWeek", true); }

    void setUseDiaryWeek(boolean on) { prefs.edit().putBoolean("useDiaryWeek", on).commit(); }

    /** ИРР and ЧИО are taught in each other's place, while the diary has them the other way round. */
    boolean swap() { return prefs.getBoolean("swap", false); }

    void setSwap(boolean on) { prefs.edit().putBoolean("swap", on).commit(); }

    /** The lessons of one day, one per line: the diary's own for that date, else its usual week, else by hand. */
    String lessons(java.util.Calendar day) {
        if (!hasDiaryWeek() || !useDiaryWeek()) return ownWeek()[Plan.weekday(day)];
        String key = Plan.key(day);
        return swapped(isSynced(key) ? read("diaryDays").optString(key, "") : read("diaryWeek").optString("" + Plan.weekday(day), ""));
    }

    /** The day of the subject's next lesson: today's counts until it begins. Null if there is none in three weeks. */
    java.util.Calendar nextLesson(java.util.Calendar now, String subject) {
        String clock = String.format(java.util.Locale.ROOT, "%02d:%02d",
                now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE));
        for (int i = 0; i <= 21; i++) {
            java.util.Calendar day = Plan.plus(now, i);
            for (Plan.Lesson l : Plan.parse(lessons(day))) {
                if (!l.name.equalsIgnoreCase(subject.trim())) continue;
                if (i > 0 || l.time.compareTo(clock) > 0) return day;
                // The second of two lessons in a row is no next one.
                break;
            }
        }
        return null;
    }

    /** The usual week, from the same source. */
    String[] week() {
        if (!hasDiaryWeek() || !useDiaryWeek()) return ownWeek();
        String[] w = new String[7];
        for (int i = 0; i < 7; i++) w[i] = swapped(read("diaryWeek").optString("" + i, ""));
        return w;
    }

    private String swapped(String lessons) {
        if (!swap()) return lessons;
        StringBuilder b = new StringBuilder();
        for (String l : lessons.split("\n")) {
            if (l.endsWith(" ИРР")) l = l.substring(0, l.length() - 3) + "ЧИО";
            else if (l.endsWith(" ЧИО")) l = l.substring(0, l.length() - 3) + "ИРР";
            b.append(l).append('\n');
        }
        return b.toString().trim();
    }

    private JSONObject read(String key) {
        try {
            return new JSONObject(prefs.getString(key, "{}"));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Days by date. A later date with lessons becomes the usual one for its day of the week. */
    void setDiaryDays(java.util.SortedMap<String, String> days) {
        if (days.isEmpty()) return;
        JSONObject week = read("diaryWeek");
        try {
            for (java.util.Map.Entry<String, String> d : days.entrySet()) {
                String[] p = d.getKey().split("-");
                java.util.Calendar c = new java.util.GregorianCalendar(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
                week.put("" + Plan.weekday(c), d.getValue());
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("diaryDays", new JSONObject(days).toString()).putString("diaryWeek", week.toString()).commit();
    }

    /** The schedule typed in by hand. */
    String[] ownWeek() {
        String[] w = new String[7];
        for (int i = 0; i < 7; i++) w[i] = prefs.getString("day" + i, "");
        return w;
    }

    boolean hasColor(Part p) { return prefs.contains("color" + p); }

    int color(Part p) {
        return prefs.getInt("color" + p, p == Part.FRAME ? FRAME_COLORS[prefs.getInt("frame", 1)] : p.standard);
    }

    void setColor(Part p, int color) { prefs.edit().putInt("color" + p, color).commit(); }

    void resetColor(Part p) {
        SharedPreferences.Editor e = prefs.edit().remove("color" + p);
        if (p == Part.FRAME) e.remove("frame");
        e.commit();
    }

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
                t.remote = o.optBoolean("remote");
                t.topic = o.optString("topic");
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
                        .put("subject", t.subject).put("text", t.text).put("done", t.done)
                        .put("remote", t.remote).put("topic", t.topic));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("tasks", a.toString()).commit();
    }

    /** When homework was last loaded, 0 for never. */
    long syncedAt() { return prefs.contains("syncedTo") && prefs.contains("diaryRead") ? prefs.getLong("syncedAt", 0) : 0; }

    /** Whether the diary was read for this day, so that no homework means that none is written there. */
    boolean isSynced(String date) {
        return date.compareTo(prefs.getString("syncedFrom", "9")) >= 0 && date.compareTo(prefs.getString("syncedTo", "")) <= 0;
    }

    /** Swaps the loaded homework of these days for the new one. Ticks and the person's own tasks stay. */
    void replaceRemote(List<Task> fresh, String from, String to) {
        synchronized (Store.class) {
            List<Task> all = new ArrayList<Task>();
            java.util.Set<Long> done = new java.util.HashSet<Long>();
            for (Task t : tasks()) {
                if (!t.remote) all.add(t);
                else if (t.done) done.add(t.id);
                if (t.remote && t.date.compareTo(to) > 0) all.add(t);
            }
            for (Task t : fresh) {
                t.done = done.contains(t.id);
                if (t.date.compareTo(from) >= 0 && t.date.compareTo(to) <= 0) all.add(t);
            }
            save(all);
            prefs.edit().putLong("syncedAt", System.currentTimeMillis())
                    .putBoolean("diaryRead", true).putString("syncedFrom", from).putString("syncedTo", to).commit();
        }
    }

    void forgetRemote() {
        synchronized (Store.class) {
            List<Task> all = tasks();
            for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).remote) all.remove(i);
            save(all);
            prefs.edit().remove("syncedAt").remove("syncedFrom").remove("syncedTo")
                    .remove("diaryDays").remove("diaryWeek").commit();
        }
    }

    void add(String date, String subject, String text) {
        synchronized (Store.class) {
            List<Task> all = tasks();
            Task t = new Task();
            t.id = System.currentTimeMillis();
            for (Task other : all) if (!other.remote && other.id >= t.id) t.id = other.id + 1;
            t.date = date;
            t.subject = subject;
            t.text = text;
            all.add(t);
            save(all);
        }
    }

    Task task(long id) {
        for (Task t : tasks()) if (t.id == id) return t;
        return null;
    }

    /** Every subject of the week and of the homework, once. */
    List<String> subjects() {
        java.util.TreeSet<String> out = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (String day : week()) for (Plan.Lesson l : Plan.parse(day)) out.add(l.name);
        for (Task t : tasks()) if (!t.subject.isEmpty()) out.add(t.subject);
        return new ArrayList<String>(out);
    }

    /** The web addresses of the subject's books, kept as lines of one text; earlier versions kept a single one. */
    List<String> books(String subject) {
        List<String> urls = new ArrayList<String>();
        for (String url : read("books").optString(subject.toLowerCase()).split("\n")) if (!url.isEmpty()) urls.add(url);
        return urls;
    }

    void setBooks(String subject, List<String> urls) {
        try {
            // Putting null removes the subject.
            String all = urls.isEmpty() ? null : android.text.TextUtils.join("\n", urls);
            prefs.edit().putString("books", read("books").put(subject.toLowerCase(), all).toString()).commit();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Where a file's printed pages are on the screen, and which screen was read last. Screens count from 1. */
    static final class Place {
        final int shift, last;
        /** Each screen is a scan of two pages, the left one even. */
        final boolean wide;
        /** The person has told a page's number, so the shift is known. */
        final boolean matched;

        Place(int shift, boolean wide, boolean matched, int last) {
            this.shift = shift;
            this.wide = wide;
            this.matched = matched;
            this.last = last;
        }

        int screen(int printed) { return (wide ? printed / 2 : printed) + shift; }

        /** What is printed on the screen's page or pages, or null if that is not known. */
        String printed(int screen) {
            int n = (screen - shift) * (wide ? 2 : 1);
            return !matched || n < 1 ? null : wide ? n + "–" + (n + 1) : "" + n;
        }
    }

    Place place(String book) {
        JSONObject o = read("places").optJSONObject(book);
        if (o == null) o = new JSONObject();
        // The cover of these books is known to be one page, so there is nothing to ask.
        if (!o.optBoolean("matched") && Pages.isKnownFile(book)) return new Place(1, false, true, o.optInt("last", 1));
        return new Place(o.optInt("shift"), o.optBoolean("wide"), o.optBoolean("matched"), o.optInt("last", 1));
    }

    void setPlace(String book, Place p) {
        try {
            JSONObject o = new JSONObject().put("shift", p.shift).put("wide", p.wide).put("matched", p.matched).put("last", p.last);
            prefs.edit().putString("places", read("places").put(book, o).toString()).commit();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The subject whose book was looked for last: a link shared from the browser is most likely for it. */
    String lastSubject() { return prefs.getString("lastSubject", ""); }

    void setLastSubject(String subject) { prefs.edit().putString("lastSubject", subject).commit(); }

    void toggle(long id) {
        synchronized (Store.class) {
            List<Task> all = tasks();
            for (Task t : all) if (t.id == id) t.done = !t.done;
            save(all);
        }
    }

    void remove(long id) {
        synchronized (Store.class) {
            List<Task> all = tasks();
            for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id == id) all.remove(i);
            save(all);
        }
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
