package app.schoolwidget;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the page of a known online textbook that a piece of homework is on. */
final class Pages {
    /** Algebra for the 9th form, Makarychev and others, 2001, 276 pages with its cover. */
    private static final String ALGEBRA = "anyflip.com/qmwb/guup";
    /** The cover and its back come before the book's own first page. */
    private static final int COVER = 2;
    private static final int LAST_PAGE = 272;
    private static final int LAST_EXERCISE = 1192;
    /** The first exercise that starts on a page, and that page as the site counts it. */
    private static final int[] EXERCISES = {
            1,6, 2,7, 4,8, 6,9, 14,10, 17,11, 21,12, 24,16, 27,17, 32,18, 43,21, 48,22, 60,25, 65,26, 73,32,
            84,33, 87,36, 89,37, 96,38, 101,41, 105,42, 114,46, 120,47, 131,51, 137,52, 145,53, 153,54, 161,55,
            172,56, 186,57, 193,58, 203,64, 214,65, 220,67, 229,68, 230,70, 232,71, 243,72, 244,73, 245,74,
            254,75, 265,76, 268,77, 282,78, 289,79, 301,80, 308,81, 319,82, 329,85, 338,86, 343,89, 354,90,
            368,91, 369,94, 383,95, 387,98, 393,99, 404,100, 408,102, 411,103, 420,107, 430,108, 437,109,
            446,110, 457,111, 467,112, 475,113, 483,116, 486,117, 494,120, 496,121, 507,122, 518,125, 520,126,
            528,127, 539,128, 542,131, 550,132, 559,133, 570,135, 572,136, 582,137, 586,139, 589,140, 597,141,
            608,142, 611,143, 615,144, 622,145, 629,146, 635,147, 645,148, 657,149, 669,150, 680,151, 689,152,
            697,158, 699,159, 704,160, 719,161, 721,163, 731,164, 736,166, 743,167, 749,168, 755,172, 764,173,
            773,174, 775,175, 785,176, 791,177, 793,181, 802,182, 811,183, 816,187, 827,188, 840,189, 850,191,
            860,192, 868,193, 875,194, 879,196, 883,197, 895,198, 903,199, 915,200, 923,201, 935,202, 946,203,
            953,204, 964,205, 973,206, 984,207, 988,208, 1000,209, 1007,210, 1011,211, 1019,212, 1027,213,
            1037,214, 1045,215, 1054,216, 1064,217, 1071,218, 1082,219, 1091,220, 1097,221, 1105,222, 1110,223,
            1118,224, 1124,225, 1127,226, 1129,227, 1139,228, 1153,229, 1164,230, 1178,231,
    };

    /** Take Off with English 9 in the ministry's library: the part's id, its first page, and the pages before it. */
    private static final int[][] ENGLISH_BOOK = {{24, 1, 1}, {294, 34, 33}, {425, 62, 61}};
    private static final int[][] ENGLISH_WORKBOOK = {{26, 1, 0}, {292, 30, 29}, {423, 58, 57}};

    /** Geometry by Pogorelov for the 7th to 11th forms, 1997: four pages of cover come before the book's own first page. */
    private static final String GEOMETRY = "anyflip.com/qmwb/zyre";
    private static final int GEOMETRY_COVER = 4;
    private static final int GEOMETRY_LAST = 383;
    /** The pages where the paragraphs 1 to 14 begin, and where their exercises do: each paragraph numbers its own from 1. */
    private static final int[] GEOMETRY_SECTIONS = {3, 24, 32, 49, 65, 81, 102, 120, 137, 155, 173, 191, 200, 215};
    private static final int[] GEOMETRY_TASKS = {19, 30, 43, 61, 76, 96, 114, 134, 152, 169, 186, 198, 212, 226};
    /** The pages of the points 62 to 129, the course of the 8th form from Pythagoras on and all of the 9th. */
    private static final int FIRST_POINT = 62;
    private static final int[] GEOMETRY_POINTS = {
            102, 103, 104, 105, 106, 107, 109, 111, 112, 120, 122, 123, 124, 125, 126, 127, 128, 130, 130, 132,
            137, 138, 140, 141, 143, 144, 147, 148, 149, 155, 156, 157, 158, 160, 161, 163, 164, 167,
            173, 175, 175, 176, 177, 179, 180, 182, 184, 191, 193, 195, 196, 200, 202, 204, 205, 206, 207, 209, 210,
            215, 216, 218, 219, 220, 221, 222, 222, 223,
    };

    /** Books of the ministry's library in one piece: their ids there, last pages, and pages where the paragraphs begin. */
    private static final int BIOLOGY = 197, RELIGIONS = 196, KYRGYZ_LITERATURE = 199, INFORMATICS = 117;
    private static final int[] BIOLOGY_SECTIONS = {
            5, 11, 16, 21, 36, 42, 45, 51, 57, 65, 72, 76, 79, 81, 87, 94, 98, 105, 111, 115, 122, 127, 132, 138, 143,
            149, 154, 158, 162, 166, 170, 175, 182, 186, 191, 197, 203, 210, 214, 219, 225,
    };
    private static final int[] RELIGIONS_SECTIONS = {8, 15, 23, 32, 38, 47, 54, 58, 66, 74, 80, 87, 94, 99, 103, 109};
    private static final int[] NONE = {};

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern LIBRARY = Pattern.compile("kitep\\.edu\\.kg/books/(\\d{1,6})(?!\\d)", FLAGS);
    private static final Pattern WORKBOOK = Pattern.compile("work\\s*book|(?<![a-z])w\\.?b(?![a-z])|воркбук|раб[а-яё]*\\.?\\s*тет", FLAGS);
    private static final Pattern PAGE = Pattern.compile("(?<![а-яёa-z])(?:стр[а-яё]*\\.?|с\\.|page|p\\.?|pp\\.?|pb|wb)\\s*(\\d{1,3})(?!\\d)"
            + "|(?<![\\d.,])(\\d{1,3})\\s*-?\\s*(?:стр|бет)(?![а-яё]*\\.?\\s*\\d)", FLAGS);
    private static final Pattern EXERCISE = Pattern.compile(
            "(?:№|(?<![а-яё])(?:упр|номер|ном|зад)[а-яё]*)[^\\d§]{0,6}(\\d{1,4})(?!\\d)", FLAGS);
    private static final Pattern SECTION = Pattern.compile(
            "(?:§+|(?<![а-яё])пар(?:аграф[а-яё]*|\\.)?)\\s*(\\d{1,2})(?!\\d)|(?<!\\d)(\\d{1,2})\\s*-?\\s*(?:§|параграф)(?!\\s*\\d)", FLAGS);
    private static final Pattern POINT = Pattern.compile("(?<![а-яё])п(?:ункт[а-яё]*|\\.)?\\s*(\\d{2,3})(?!\\d)", FLAGS);
    private static final Pattern TASK = Pattern.compile("№|(?<![а-яё])(?:упр|номер|зад)", FLAGS);
    /** Homework that is nothing but numbers: "7, 8 (а, б)". */
    private static final Pattern BARE = Pattern.compile("\\s*(\\d{1,4})(?:[\\s\\d,;.()–-]|(?<![а-яё])[а-е](?![а-яё]))*", FLAGS);
    /** Any other number of two digits or more, but not a paragraph, a page, a date or a form: "сделать 356". */
    private static final Pattern LOOSE = Pattern.compile(
            "(?<![\\d.,/§])(?<!§\\s)(?<!(?:пар|параграф|п|пункт|глава|стр|с)\\.?\\s{0,2})(\\d{2,4})(?![\\d/]|[.,]\\d|\\s*(?:класс|кл|мин|раз|тем|дек|янв|фев|мар|апр|ма[йя]))", FLAGS);

    private Pages() {}

    /** The book's address, at the page of the homework if both the book and the page are known. */
    static String at(String url, String homework) {
        int[] part = part(url, homework);
        if (part != null) return "https://kitep.edu.kg/books/" + part[0] + "/read";
        if (isGeometry(url)) {
            int page = geometryPage(homework);
            return page == 0 ? url : "https://online.anyflip.com/qmwb/zyre/mobile/index.html#p=" + (page + GEOMETRY_COVER);
        }
        if (!url.toLowerCase().contains(ALGEBRA)) return url;
        int page = page(homework);
        return page == 0 ? url : "https://online.anyflip.com/qmwb/guup/mobile/index.html#p=" + page;
    }

    /** The books that the homework may be in. Links to parts of one book count once if its page tells the part. */
    static List<String> choices(List<String> books, String homework) {
        List<String> urls = new ArrayList<String>(), targets = new ArrayList<String>();
        for (String url : books) {
            String target = hint(url, homework).isEmpty() ? url : at(url, homework);
            if (targets.contains(target)) continue;
            targets.add(target);
            urls.add(url);
        }
        return urls;
    }

    /** What to call a book in a list: its title if it is a known one, else the site and the end of the address. */
    static String name(String url) {
        if (BookFile.is(url)) return BookFile.name(url);
        if (isGeometry(url)) return "Геометрия, Погорелов";
        if (url.toLowerCase().contains(ALGEBRA)) return "Алгебра, Макарычев";
        int book = libraryBook(url);
        for (int[][] parts : new int[][][] {ENGLISH_BOOK, ENGLISH_WORKBOOK}) {
            for (int i = 0; i < parts.length; i++) {
                if (parts[i][0] == book) {
                    return (parts == ENGLISH_BOOK ? "Pupil’s Book" : "Workbook") + ", с. " + parts[i][1]
                            + (i + 1 < parts.length ? "–" + (parts[i + 1][1] - 1) : " и дальше");
                }
            }
        }
        if (book == BIOLOGY) return "Биология, Доолоткелдиева";
        if (book == RELIGIONS) return "История развития религий";
        if (book == KYRGYZ_LITERATURE) return "Кыргыз адабияты, Оморова";
        if (book == INFORMATICS) return "Информатика 7–9";
        String plain = url.replaceFirst("(?i)^https?://(?:www\\.)?", "").replaceAll("[?#].*$|/+$", "");
        return plain.length() <= 40 ? plain : plain.substring(0, 18) + "…" + plain.substring(plain.length() - 20);
    }

    /** What to say about the page as the book opens, or "". */
    static String hint(String url, String homework) {
        if (BookFile.is(url)) return "";
        if (isGeometry(url)) {
            int page = geometryPage(homework);
            return page == 0 ? "" : "Страница " + page;
        }
        int book = libraryBook(url);
        int[] part = part(url, homework);
        if (part == null && book > 0) return libraryHint(book, homework);
        int page = part != null ? printedPage(homework) : url.toLowerCase().contains(ALGEBRA) ? page(homework) - COVER : 0;
        if (page <= 0) return "";
        // The library always opens a part at its beginning, but one can type the page there.
        return "Страница " + page + (part != null && page - part[2] > 1 ? ": введи внизу " + (page - part[2]) : "");
    }

    private static String libraryHint(int book, String homework) {
        int[] sections = book == BIOLOGY ? BIOLOGY_SECTIONS : book == RELIGIONS ? RELIGIONS_SECTIONS : NONE;
        int last = book == BIOLOGY ? 253 : book == RELIGIONS ? 124 : book == KYRGYZ_LITERATURE ? 133 : book == INFORMATICS ? 205 : 0;
        int page = printedPage(homework);
        if (page == 0) page = nth(sections, number(SECTION.matcher(homework)), 1);
        if (page <= 0 || page > last) return "";
        int screen = screen(book, page);
        if (screen <= 1) return "Страница " + page;
        return "Страница " + page + ": введи внизу " + screen
                + (book == BIOLOGY && page / 2 == 40 ? " (страниц 80–81 на сайте нет, это следующая)" : "");
    }

    /** The number to type in the library's reader. Two of the books are scans with two pages on each screen. */
    private static int screen(int book, int page) {
        if (book == KYRGYZ_LITERATURE) return page / 2 + 2;
        if (book != BIOLOGY) return page;
        // The scan has no pages 80 and 81, and has 244 and 245 twice.
        if (page / 2 == 40) return 43;
        return page / 2 + (page > 81 && page < 246 ? 2 : 3);
    }

    private static boolean isGeometry(String url) { return url.toLowerCase().contains(GEOMETRY); }

    /** The printed page of geometry homework: "стр 180", "п. 110", "§ 11" or "§ 11 № 5", else 0. */
    private static int geometryPage(String homework) {
        int page = printedPage(homework);
        if (page > 0) return page <= GEOMETRY_LAST ? page : 0;
        int section = number(SECTION.matcher(homework));
        if (section > 0 && TASK.matcher(homework).find()) return nth(GEOMETRY_TASKS, section, 1);
        page = nth(GEOMETRY_POINTS, number(POINT.matcher(homework)), FIRST_POINT);
        return page > 0 ? page : nth(GEOMETRY_SECTIONS, section, 1);
    }

    /** The page of the numbered piece of a book, or 0 if the list does not have it. */
    private static int nth(int[] pages, int number, int first) {
        int i = number - first;
        return i >= 0 && i < pages.length ? pages[i] : 0;
    }

    private static int libraryBook(String url) {
        Matcher m = LIBRARY.matcher(url);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** The part of the English book that has the page of the homework, or null for any other book. */
    private static int[] part(String url, String homework) {
        int book = libraryBook(url);
        boolean work = has(ENGLISH_WORKBOOK, book);
        if (!work && !has(ENGLISH_BOOK, book)) return null;
        int[][] parts = work || WORKBOOK.matcher(homework).find() ? ENGLISH_WORKBOOK : ENGLISH_BOOK;
        int page = printedPage(homework);
        int[] found = parts[0];
        for (int[] p : parts) if (page >= p[1]) found = p;
        return found;
    }

    private static boolean has(int[][] parts, int book) {
        for (int[] p : parts) if (p[0] == book) return true;
        return false;
    }

    static boolean hasPage(String homework) { return printedPage(homework) > 0; }

    /** The page that the homework names, as it is printed in the book, or 0. */
    static int printedPage(String homework) { return number(PAGE.matcher(homework)); }

    private static int page(String homework) {
        int page = printedPage(homework);
        if (page > COVER && page <= LAST_PAGE) return page + COVER;
        int exercise = number(EXERCISE.matcher(homework));
        if (exercise == 0) {
            Matcher bare = BARE.matcher(homework);
            exercise = bare.matches() ? Integer.parseInt(bare.group(1)) : number(LOOSE.matcher(homework));
        }
        if (exercise == 0 || exercise > LAST_EXERCISE) return 0;
        int found = 0;
        for (int i = 0; i < EXERCISES.length && EXERCISES[i] <= exercise; i += 2) found = EXERCISES[i + 1];
        return found;
    }

    private static int number(Matcher m) {
        if (!m.find()) return 0;
        return Integer.parseInt(m.group(1) != null || m.groupCount() < 2 ? m.group(1) : m.group(2));
    }
}
