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
        /** Minutes since midnight, or -1 when the line has no time. */
        final int end;
        Lesson(String time, String name, int end) { this.time = time; this.name = name; this.end = end; }
    }

    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})[:.](\\d{2})\\s*(?:[-–—]\\s*(\\d{1,2})[:.](\\d{2}))?\\s+(.+)$");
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
                int end = m.group(3) == null ? minutes(h, m.group(2)) + LESSON_MINUTES : minutes(m.group(3), m.group(4));
                out.add(new Lesson((h.length() == 1 ? "0" + h : h) + ":" + m.group(2), m.group(5).trim(), end));
            } else {
                out.add(new Lesson("", line, -1));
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
                if (l.end >= 0) end = l.end;
            }
            if (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE) < end) return 0;
        }
        return 0;
    }

    private static int minutes(String h, String m) {
        return Integer.parseInt(h) * 60 + Integer.parseInt(m);
    }
}
