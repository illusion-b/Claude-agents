package app.schoolwidget;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Schedule logic with no Android classes, so it can be tested on a plain JVM. */
final class Plan {
    static final class Lesson {
        final String time;
        final String name;
        Lesson(String time, String name) { this.time = time; this.name = name; }
    }

    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})[:.](\\d{2})\\s*(?:[-–—]\\s*\\d{1,2}[:.]\\d{2})?\\s+(.+)$");
    private static final int LESSON_MINUTES = 45;

    private Plan() {}

    /** One lesson per line, with an optional start time: "08:00 Алгебра". */
    static List<Lesson> parse(String text) {
        List<Lesson> out = new ArrayList<Lesson>();
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            Matcher m = TIME.matcher(line);
            if (m.matches() && Integer.parseInt(m.group(1)) < 24 && Integer.parseInt(m.group(2)) < 60) {
                String h = m.group(1);
                out.add(new Lesson((h.length() == 1 ? "0" + h : h) + ":" + m.group(2), m.group(3).trim()));
            } else {
                out.add(new Lesson("", line));
            }
        }
        return out;
    }

    /** Monday is 0, Sunday is 6. */
    static int weekday(Calendar c) { return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; }

    static String key(Calendar c) {
        return String.format(java.util.Locale.ROOT, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    static Calendar plus(Calendar c, int days) {
        Calendar r = (Calendar) c.clone();
        r.add(Calendar.DAY_OF_MONTH, days);
        return r;
    }

    /** Days from now to the day worth showing: today until its lessons end, then the next school day. */
    static int defaultOffset(Calendar now, String[] week) {
        for (int i = 0; i < 7; i++) {
            List<Lesson> lessons = parse(week[weekday(plus(now, i))]);
            if (lessons.isEmpty()) continue;
            if (i > 0) return i;
            int end = 15 * 60;
            for (Lesson l : lessons) {
                if (!l.time.isEmpty()) end = minutes(l.time) + LESSON_MINUTES;
            }
            if (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE) < end) return 0;
        }
        return 0;
    }

    private static int minutes(String t) {
        return Integer.parseInt(t.substring(0, 2)) * 60 + Integer.parseInt(t.substring(3));
    }
}
