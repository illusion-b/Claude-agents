package app.schoolwidget;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;

public class PlanTest {
    static void eq(Object want, Object got) {
        if (!want.equals(got)) throw new AssertionError("want " + want + ", got " + got);
    }

    public static void main(String[] a) {
        List<Plan.Lesson> l = Plan.parse("8:00 Алгебра\n\n 08.50 - 09:35  Кыргыз тили \nФизика\n99:00 Химия");
        eq(4, l.size());
        eq("08:00", l.get(0).time);
        eq("08:50", l.get(1).time);
        eq("Кыргыз тили", l.get(1).name);
        eq(9 * 60 + 35, l.get(1).end);
        String[] late = {"18:25-19:00 Литература", "14:40 Химия", "", "", "", "", ""};
        eq(0, Plan.defaultOffset(new GregorianCalendar(2027, Calendar.JANUARY, 11, 18, 59), late));
        eq(1, Plan.defaultOffset(new GregorianCalendar(2027, Calendar.JANUARY, 11, 19, 0), late));
        eq("", l.get(2).time);
        eq("99:00 Химия", l.get(3).name);

        String[] week = {"08:00 Алгебра\n08:50 Физика", "Химия", "", "", "09:00 История", "", ""};
        Calendar mon = new GregorianCalendar(2026, Calendar.DECEMBER, 28, 9, 0);
        eq(0, Plan.weekday(mon));
        eq(0, Plan.defaultOffset(mon, week));
        eq(1, Plan.defaultOffset(new GregorianCalendar(2026, Calendar.DECEMBER, 28, 9, 35), week));
        eq(2, Plan.defaultOffset(new GregorianCalendar(2026, Calendar.DECEMBER, 26, 15, 4), week));
        eq(3, Plan.defaultOffset(new GregorianCalendar(2026, Calendar.DECEMBER, 29, 16, 0), week));
        eq(0, Plan.defaultOffset(mon, new String[] {"", "", "", "", "", "", ""}));
        eq("2027-01-01", Plan.key(Plan.plus(mon, 4)));
        System.out.println("PlanTest: ok");
    }
}
