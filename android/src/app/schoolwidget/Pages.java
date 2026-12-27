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

    /** Russian for the 9th form, Barkhudarov and others, 2011, as a file: one page of cover, 418 exercises, 21 paragraphs. */
    private static final int RUSSIAN_LAST = 206, RUSSIAN_LAST_EXERCISE = 418;
    /** The first exercise that starts on a page, and that page as it is printed. */
    private static final int[] RUSSIAN_EXERCISES = {
            1,3, 2,4, 5,5, 10,6, 14,7, 18,8, 22,9, 27,10, 32,11, 36,12, 38,13, 41,14, 43,15, 45,16, 47,17, 49,18,
            51,20, 52,22, 54,23, 55,24, 56,25, 57,26, 58,27, 59,28, 60,29, 62,30, 65,31, 68,32, 69,33, 72,34,
            73,35, 74,36, 77,37, 78,38, 79,39, 81,40, 84,41, 86,42, 88,43, 89,44, 91,45, 93,46, 98,47, 100,48,
            103,49, 105,50, 109,51, 110,52, 114,53, 116,54, 119,55, 121,56, 124,57, 125,59, 126,60, 128,61,
            130,62, 132,63, 135,64, 139,65, 142,66, 146,67, 148,68, 151,69, 153,70, 157,71, 159,72, 163,73,
            165,74, 169,75, 172,76, 175,77, 177,78, 181,79, 184,80, 187,81, 190,82, 193,83, 196,84, 198,85,
            200,88, 202,89, 205,90, 207,91, 209,93, 212,94, 214,95, 216,96, 218,97, 220,98, 221,99, 225,100,
            228,101, 230,102, 232,103, 234,104, 238,105, 240,106, 242,107, 243,108, 245,110, 246,111, 249,112,
            252,113, 254,114, 257,115, 259,116, 260,117, 261,121, 265,123, 267,124, 272,125, 275,126, 276,129,
            278,130, 280,132, 283,133, 285,134, 287,135, 289,136, 293,137, 296,138, 298,139, 300,140, 302,141,
            304,142, 306,143, 309,144, 311,145, 314,146, 315,147, 320,148, 321,149, 325,150, 326,151, 329,152,
            332,153, 335,154, 338,155, 342,156, 344,157, 345,158, 347,159, 351,160, 354,161, 357,162, 360,163,
            363,164, 366,165, 369,166, 372,167, 375,168, 378,169, 379,170, 381,171, 383,172, 385,173, 387,174,
            389,175, 391,176, 393,177, 394,178, 395,179, 397,180, 398,181, 400,182, 402,183, 403,184, 405,185,
            407,186, 409,187, 411,188, 413,189, 417,190,
    };
    private static final int[] RUSSIAN_SECTIONS = {3, 4, 6, 8, 10, 13, 20, 27, 37, 44, 50, 57, 80, 85, 96, 98, 101, 108, 114, 117, 126};

    /** Technical drawing for the 9th form, Botvinnikov and others, 2018, as a file with one page of cover. */
    private static final int DRAWING_LAST = 224, DRAWING_LAST_TASK = 73, DRAWING_LAST_FIGURE = 267;
    private static final int[] DRAWING_SECTIONS = {
            10, 15, 32, 35, 40, 46, 48, 52, 57, 59, 62, 69, 80, 92, 98, 108, 111, 119, 125, 128,
            130, 132, 137, 139, 147, 151, 152, 155, 158, 161, 164, 167, 173, 178, 185, 190, 200, 211, 214, 217,
    };
    /** The graphic and practical works, which are numbered together. */
    private static final int[] DRAWING_WORKS = {
            21, 30, 44, 79, 92, 107, 115, 117, 123, 123, 125, 136, 154, 154, 159, 160, 173, 192, 208, 208, 218, 218,
    };
    /** The first task, or figure, on a page, and the page. */
    private static final int[] DRAWING_TASKS = {
            2,20, 3,25, 5,29, 7,40, 8,44, 10,52, 12,53, 13,56, 14,57, 16,58, 19,62, 20,68, 21,72, 23,73, 26,78,
            29,79, 30,82, 31,86, 33,88, 34,92, 36,96, 40,103, 41,106, 42,114, 43,122, 44,127, 46,135, 47,136,
            48,140, 49,143, 51,144, 55,149, 57,151, 58,167, 59,170, 60,176, 62,178, 63,182, 64,183, 65,184,
            69,188, 70,192,
    };
    private static final int[] DRAWING_FIGURES = {
            1,4, 4,6, 5,7, 6,8, 9,9, 11,10, 12,11, 15,12, 17,13, 18,16, 19,17, 21,18, 22,19, 23,20, 24,21, 25,23,
            26,24, 28,25, 29,26, 30,27, 33,28, 35,30, 36,31, 37,32, 38,33, 40,34, 43,35, 44,36, 46,37, 48,38,
            50,39, 51,40, 52,42, 55,43, 57,45, 59,46, 60,47, 61,49, 62,52, 64,53, 65,54, 67,55, 69,56, 70,57,
            71,58, 72,59, 73,60, 74,61, 76,63, 78,64, 79,65, 80,66, 81,67, 83,68, 84,69, 85,70, 87,72, 88,73,
            90,74, 91,75, 92,76, 93,77, 95,78, 98,79, 100,80, 101,81, 102,82, 103,83, 104,85, 107,86, 109,87,
            110,88, 111,89, 113,90, 114,91, 115,92, 116,93, 117,95, 119,97, 120,98, 123,99, 124,100, 125,101,
            127,102, 130,103, 132,104, 133,105, 135,106, 136,107, 139,108, 140,109, 142,110, 143,112, 144,113,
            145,114, 146,115, 147,116, 149,117, 150,118, 152,119, 153,120, 154,121, 155,122, 156,123, 158,124,
            161,126, 163,128, 164,129, 166,130, 168,131, 170,132, 171,133, 174,134, 176,135, 177,136, 178,138,
            179,139, 180,140, 181,141, 183,142, 184,143, 185,144, 186,145, 188,146, 191,147, 192,148, 193,150,
            195,151, 196,152, 198,153, 200,154, 202,156, 203,157, 204,158, 206,159, 207,160, 208,161, 209,162,
            210,164, 212,165, 214,166, 216,168, 217,169, 218,171, 219,172, 220,173, 222,174, 224,175, 226,176,
            227,177, 230,178, 231,179, 232,180, 233,181, 234,182, 235,183, 236,184, 237,185, 238,187, 239,188,
            240,189, 241,190, 242,191, 244,193, 245,194, 246,195, 247,196, 248,197, 249,198, 250,201, 251,202,
            253,204, 254,205, 255,206, 257,207, 258,208, 259,209, 260,212, 261,213, 262,214, 263,215, 264,216,
            266,219, 267,221,
    };

    /** Books of the ministry's library in one piece: their ids there, last pages, and pages where the paragraphs begin. */
    private static final int BIOLOGY = 197, RELIGIONS = 196, KYRGYZ_LITERATURE = 199, INFORMATICS = 117, KYRGYZ = 198;
    private static final int[] BIOLOGY_SECTIONS = {
            5, 11, 16, 21, 36, 42, 45, 51, 57, 65, 72, 76, 79, 81, 87, 94, 98, 105, 111, 115, 122, 127, 132, 138, 143,
            149, 154, 158, 162, 166, 170, 175, 182, 186, 191, 197, 203, 210, 214, 219, 225,
    };
    private static final int[] RELIGIONS_SECTIONS = {8, 15, 23, 32, 38, 47, 54, 58, 66, 74, 80, 87, 94, 99, 103, 109};
    /** Kyrgyz for the 9th form of Russian schools, Abduvaliev, 2012: the first exercise that starts on a page, and the page. */
    private static final int KYRGYZ_LAST_EXERCISE = 145;
    private static final int[] KYRGYZ_EXERCISES = {
            1,4, 4,5, 5,6, 7,8, 10,9, 12,10, 13,11, 15,12, 17,14, 19,15, 20,16, 21,17, 23,18, 24,19, 26,20,
            28,21, 30,22, 31,23, 32,24, 34,26, 35,27, 37,28, 38,29, 39,30, 40,31, 41,32, 43,33, 44,34, 47,35,
            49,37, 50,38, 52,39, 53,40, 54,41, 56,42, 58,43, 60,44, 62,45, 64,46, 66,48, 68,49, 70,50, 71,51,
            74,52, 75,53, 76,55, 77,56, 79,57, 81,58, 83,59, 85,60, 86,61, 88,62, 90,63, 93,65, 94,66, 96,67,
            98,68, 100,69, 101,70, 104,71, 105,72, 108,73, 109,75, 110,76, 112,77, 115,78, 118,80, 120,81,
            121,82, 123,84, 124,85, 127,87, 128,88, 130,90, 132,91, 133,92, 135,93, 137,94, 138,95, 139,96,
            140,97, 141,98, 142,99, 144,100,
    };
    private static final int[] KYRGYZ_SECTIONS = {
            3, 5, 7, 10, 14, 16, 20, 24, 32, 37, 40, 43, 47, 55, 62, 64, 67, 71, 73, 78, 79, 84, 87, 87, 89, 94, 98,
    };
    private static final int[] NONE = {};

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern LIBRARY = Pattern.compile("kitep\\.edu\\.kg/books/(\\d{1,6})(?!\\d)", FLAGS);
    /** A book in the Ushinsky library, whose address ends with the page. */
    private static final Pattern USHINSKY = Pattern.compile("^https?://sbooks\\.gnpbu\\.ru/text/([^/?#]+)", FLAGS);
    private static final Pattern WORKBOOK = Pattern.compile("work\\s*book|(?<![a-z])w\\.?b(?![a-z])|воркбук|раб[а-яё]*\\.?\\s*тет", FLAGS);
    private static final Pattern PAGE = Pattern.compile("(?<![а-яёa-z])(?:стр[а-яё]*\\.?|с\\.|page|p\\.?|pp\\.?|pb|wb)\\s*(\\d{1,3})(?!\\d)"
            + "|(?<![\\d.,])(\\d{1,3})\\s*-?\\s*(?:стр|бет)(?![а-яё]*\\.?\\s*\\d)", FLAGS);
    private static final Pattern EXERCISE = Pattern.compile(
            "(?:№|(?<![а-яё])(?:упр|номер|ном|зад|көн|кон[үу]г)[а-яёңөү]*)[^\\d§]{0,6}(\\d{1,4})(?!\\d)"
            + "|(?<![\\d.,])(\\d{1,4})\\s*-?\\s*(?:көн[үу]|кон[үу]г)", FLAGS);
    private static final Pattern SECTION = Pattern.compile(
            "(?:§+|(?<![а-яё])пар(?:аграф[а-яё]*|\\.)?)\\s*(\\d{1,2})(?!\\d)|(?<!\\d)(\\d{1,2})\\s*-?\\s*(?:§|параграф)(?!\\s*\\d)", FLAGS);
    private static final Pattern FIGURE = Pattern.compile("(?<![а-яё])рис(?:ун[а-яё]*|\\.)?\\s*№?\\s*(\\d{1,3})(?!\\d)", FLAGS);
    private static final Pattern DRAWING_WORK = Pattern.compile(
            "(?<![а-яё])(?:(?:граф|практ)[а-яё]*\\.?\\s*раб[а-яё]*\\.?|г\\s*/?\\s*р|п\\s*/\\s*р)\\s*№?\\s*(\\d{1,2})(?!\\d)", FLAGS);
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
        if (inUshinsky(url)) {
            Matcher m = USHINSKY.matcher(url);
            int page = printedPage(homework);
            return page == 0 || !m.find() ? url : m.group() + "/p" + page + "/";
        }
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
        if (inUshinsky(url) && url.toLowerCase().contains("feldman_rudzitis")) return "Химия, Фельдман и Рудзитис";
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
        if (book == KYRGYZ) return "Кыргыз тили, Абдувалиев";
        String plain = url.replaceFirst("(?i)^https?://(?:www\\.)?", "").replaceAll("[?#].*$|/+$", "");
        return plain.length() <= 40 ? plain : plain.substring(0, 18) + "…" + plain.substring(plain.length() - 20);
    }

    /** What to say about the page as the book opens, or "". */
    static String hint(String url, String homework) {
        if (BookFile.is(url)) return "";
        if (inUshinsky(url)) return hasPage(homework) ? "Страница " + printedPage(homework) : "";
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
        int[] sections = book == BIOLOGY ? BIOLOGY_SECTIONS : book == RELIGIONS ? RELIGIONS_SECTIONS : book == KYRGYZ ? KYRGYZ_SECTIONS : NONE;
        int last = book == BIOLOGY ? 253 : book == RELIGIONS ? 124 : book == KYRGYZ_LITERATURE ? 133 : book == INFORMATICS ? 205 : book == KYRGYZ ? 144 : 0;
        int page = printedPage(homework);
        if (page == 0 && book == KYRGYZ) page = exercisePage(KYRGYZ_EXERCISES, KYRGYZ_LAST_EXERCISE, homework);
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
        if (book == KYRGYZ) return page + 3;
        if (book != BIOLOGY) return page;
        // The scan has no pages 80 and 81, and has 244 and 245 twice.
        if (page / 2 == 40) return 43;
        return page / 2 + (page > 81 && page < 246 ? 2 : 3);
    }

    static boolean inUshinsky(String url) { return USHINSKY.matcher(url).find(); }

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

    /** Whether the homework has a number that no school book reaches: a page over 400, or any number of four digits. */
    static boolean isTooGreat(String homework) {
        int page = printedPage(homework);
        return page > 400 || page == 0 && homework.matches("(?s).*\\d{4}.*");
    }

    /** Whether the app knows where the book's exercises, paragraphs or pages are, so that one it does not find is not there. */
    static boolean isNumbered(String book, String homework) {
        int id = libraryBook(book);
        return isKnownFile(book) || isGeometry(book) || book.toLowerCase().contains(ALGEBRA) || id == BIOLOGY || id == RELIGIONS || id == KYRGYZ
                || (id == KYRGYZ_LITERATURE || id == INFORMATICS) && hasPage(homework);
    }

    static boolean hasSection(String homework) { return number(SECTION.matcher(homework)) > 0; }

    static boolean hasPage(String homework) { return printedPage(homework) > 0; }

    /** Whether the file is the Russian textbook, told by its name: the author and the form. */
    static boolean isRussian(String book) {
        String name = BookFile.is(book) ? BookFile.name(book).toLowerCase() : "";
        return (name.contains("barhudarov") || name.contains("barkhudarov") || name.contains("бархударов")) && name.contains("9");
    }

    static boolean isDrawing(String book) {
        String name = BookFile.is(book) ? BookFile.name(book).toLowerCase() : "";
        return (name.contains("botvinnikov") || name.contains("ботвинников")) && name.contains("9");
    }

    /** A file whose cover is known to be one page. */
    static boolean isKnownFile(String book) { return isRussian(book) || isDrawing(book); }

    private static int drawingPage(String homework) {
        int page = printedPage(homework);
        if (page > 0) return page <= DRAWING_LAST ? page : 0;
        page = nth(DRAWING_WORKS, number(DRAWING_WORK.matcher(homework)), 1);
        if (page > 0) return page;
        int figure = number(FIGURE.matcher(homework));
        if (figure > 0) return figure <= DRAWING_LAST_FIGURE ? find(DRAWING_FIGURES, figure) : 0;
        page = exercisePage(DRAWING_TASKS, DRAWING_LAST_TASK, homework);
        return page > 0 ? page : nth(DRAWING_SECTIONS, number(SECTION.matcher(homework)), 1);
    }

    /** The printed page of the homework in a book that is a file, or 0. */
    static int filePage(String book, String homework) {
        if (isDrawing(book)) return drawingPage(homework);
        int page = printedPage(homework);
        if (!isRussian(book)) return page;
        if (page > 0) return page <= RUSSIAN_LAST ? page : 0;
        page = exercisePage(RUSSIAN_EXERCISES, RUSSIAN_LAST_EXERCISE, homework);
        return page > 0 ? page : nth(RUSSIAN_SECTIONS, number(SECTION.matcher(homework)), 1);
    }

    /** The page that the homework names, as it is printed in the book, or 0. */
    static int printedPage(String homework) { return number(PAGE.matcher(homework)); }

    private static int page(String homework) {
        int page = printedPage(homework);
        if (page > COVER && page <= LAST_PAGE) return page + COVER;
        return exercisePage(EXERCISES, LAST_EXERCISE, homework);
    }

    /** The page of the exercise that the homework names, by a list of exercises and pages, or 0. */
    private static int exercisePage(int[] list, int last, String homework) {
        int exercise = number(EXERCISE.matcher(homework));
        if (exercise == 0) {
            Matcher bare = BARE.matcher(homework);
            exercise = bare.matches() ? Integer.parseInt(bare.group(1)) : number(LOOSE.matcher(homework));
        }
        if (exercise == 0 || exercise > last) return 0;
        return find(list, exercise);
    }

    private static int find(int[] list, int number) {
        int found = 0;
        for (int i = 0; i < list.length && list[i] <= number; i += 2) found = list[i + 1];
        return found;
    }

    private static int number(Matcher m) {
        if (!m.find()) return 0;
        return Integer.parseInt(m.group(1) != null || m.groupCount() < 2 ? m.group(1) : m.group(2));
    }
}
