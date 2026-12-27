package app.schoolwidget;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.regex.Pattern;

/** Literature homework names a work rather than a page, so it is looked up on the web. */
final class Reading {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    /** What the homework says to do, and where in the book: neither helps to find the work. */
    private static final Pattern NOISE = Pattern.compile("(?:стр[а-яё]*\\.?|с\\.|§+|№+|упр[а-яё]*\\.?|вопр[а-яё]*\\.?)\\s*\\d+(?:\\s*[-–,]\\s*\\d+)*"
            + "|\\d+(?:\\s*[-–]\\s*\\d+)?\\s*(?:стр|бет)[а-яё]*\\.?"
            + "|(?<![а-яё])(?:про|до|пере)?(?:чита[а-яё]*|честь)(?![а-яё])"
            + "|(?<![а-яё])(?:вы|по|за)?уч(?:ить|и|ите)(?![а-яё])"
            + "|(?<![а-яё])(?:наизусть|пересказ[а-яё]*|ответить|ответы|вопросы|вопрос|подготовить[а-яё]*|подготовка|повторить|написать|сочинение"
            + "|конспект|законспектировать|анализ|сделать|знать|дома|домашн[а-яё]*|задани[а-яё]*|учебник[а-яё]*|текст[а-яё]*|тем[аыуе]|страниц[а-яё]*"
            + "|окуу|окуп|келүү|жаттоо|на|по|к|и|из|в|до|конца|не|указано|нет)(?![а-яёңөү])", FLAGS);

    private Reading() {}

    static boolean isLiterature(String subject) {
        String s = subject.toLowerCase();
        return s.contains("литератур") || s.contains("адабият");
    }

    /** A web search for the work that the homework names, or null if it names none. */
    static String search(String homework) {
        String work = NOISE.matcher(homework).replaceAll(" ").replaceAll("[^\\p{L}\\p{N}\\s-]", " ").replaceAll("\\s+", " ").trim();
        if (work.replaceAll("[^\\p{L}]", "").length() < 4) return null;
        // The words left out may have belonged to the title, so the search gets all but the page.
        String query = Pattern.compile("(?<![а-яё])(?:прочитать|читать|выучить|учить|наизусть|дочитать|прочесть)(?![а-яё])"
                + "|(?:стр[а-яё]*\\.?|с\\.)\\s*\\d+(?:\\s*[-–,]\\s*\\d+)*|\\d+(?:\\s*[-–]\\s*\\d+)?\\s*(?:стр|бет)[а-яё]*\\.?", FLAGS)
                .matcher(homework).replaceAll(" ").replaceAll("\\s+", " ").replaceAll("^[\\s.,:;-]+|[\\s.,:;-]+$", "");
        try {
            return "https://www.google.com/search?q=" + URLEncoder.encode(query + " читать онлайн", "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
