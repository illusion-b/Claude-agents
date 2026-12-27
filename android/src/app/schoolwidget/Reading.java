package app.schoolwidget;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.regex.Pattern;

/** Homework whose book is not at hand is looked up on the web: literature by its work, other subjects by their topic. */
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

    /** More of what the homework says to do, where that is no literature. */
    private static final Pattern WORK = Pattern.compile("(?:§+|№+|(?<![а-яё])(?:пар(?:аграф[а-яё]*|\\.)?|п(?:ункт[а-яё]*|\\.)|глав[а-яё]*|задач[а-яё]*|рис[а-яё]*\\.?|табл[а-яё]*\\.?))\\s*\\d+(?:[\\d\\s,.–-]*\\d)?"
            + "|(?<![а-яё])(?:задач[а-яё]*|реш(?:ить|ать|и)|вы?полни(?:ть|те)?|параграф[а-яё]*|устно|письменно|в|тетрад[а-яё]*|определени[а-яё]*"
            + "|упражнени[а-яё]*|упр|номер[а-яё]*|стр|пар|контрольн[а-яё]*|самостоятельн[а-яё]*|проверочн[а-яё]*|лабораторн[а-яё]*|практическ[а-яё]*|работ[а-яё]*|тест[а-яё]*"
            + "|подготовиться|доделать|закончить|принести|составить|начертить|нарисовать|чертить|чертеж|чертёж|рисунок|таблиц[а-яё]*|презентаци[а-яё]*|доклад|реферат|эссе|все|всё|кайталоо)(?![а-яёңөү])", FLAGS);

    private static final String SOCIAL = "Человек и общество";

    private Reading() {}

    /** Whether homework in the subject is looked up by its topic, and what to call the subject then; else null. */
    static String topicSubject(String subject) {
        String s = subject.toLowerCase();
        if (s.contains("религи") || s.contains("культур")) return null;
        if (s.contains("чио") || s.contains("человек и") || s.contains("адам жана")) return SOCIAL;
        if (s.contains("черчен") || s.contains("технолог")) return "Черчение";
        for (String known : new String[] {"физика", "химия", "география", "история"}) if (s.contains(known)) return subject;
        return null;
    }

    /** A web search for what the homework is about, or else the lesson it was set in; null if neither is told. */
    static String topicSearch(String subject, String homework, String lesson) {
        String about = about(homework);
        if (about == null) about = about(lesson);
        return about == null ? null : google(topicSubject(subject) + " 9 класс " + about);
    }

    /** Words that name no topic: homework of nothing else is for the book. */
    private static final Pattern GENERIC = Pattern.compile("(?<![\\p{L}])(?:правил[а-яё]*|слов[а-яё]*|перевод[а-яё]*|перевести|списать|рассказ[а-яё]*|прочитанн[а-яё]*"
            + "|unit|lesson|exercises?|ex|page|learn|words?|read|write|text|translate|the|көнүгүү[а-яёңөү]*|бет)(?![\\p{L}])", FLAGS);

    /**
     * A search for homework that no book of the subject has a place for: by its topic, or as it stands if it has
     * a number that the numbered book lacks, or one too great for any book. Null if it says nothing to look for.
     */
    static String missingSearch(String subject, String homework, boolean numbered) {
        String text = homework.trim();
        if (text.toLowerCase().startsWith("не указано")) return null;
        String about = GENERIC.matcher(text).replaceAll(" ").replaceAll("[^\\p{L}]", "").length() < 4 || about(GENERIC.matcher(text).replaceAll(" ")) == null
                ? null : about(text);
        if (about == null && text.matches(numbered ? "(?s).*\\d.*" : "(?s).*\\d{4}.*")) about = text;
        String name = topicSubject(subject) != null ? topicSubject(subject) : subject;
        return about == null ? null : google((name.isEmpty() ? "" : name + " 9 класс ") + about);
    }

    /**
     * A search for the homework as it stands, for when no topic is told: any homework in social studies, which is
     * always looked up on the web, and a paragraph in the other subjects. Else null.
     */
    static String plainSearch(String subject, String homework) {
        String name = topicSubject(subject), text = homework.trim();
        if (name == null || text.isEmpty() || text.toLowerCase().startsWith("не указано")) return null;
        return name.equals(SOCIAL) || Pages.hasSection(text) ? google(name + " 9 класс " + text) : null;
    }

    /** The words of the text without the pages, the numbers and what to do, or null if nothing is left. */
    private static String about(String text) {
        String left = NOISE.matcher(WORK.matcher(text).replaceAll(" ")).replaceAll(" ");
        if (left.replaceAll("[^\\p{L}]", "").length() < 4) return null;
        // The small words left out may belong to the topic, so only what comes with a number goes.
        String said = WORK_PLACE.matcher(text).replaceAll(" ");
        String before;
        do {
            before = said;
            said = LEAD.matcher(said.replaceAll("^[\\s.,:;()-]+|[\\s.,:;(-]+$", "")).replaceFirst("");
        } while (!said.equals(before));
        return said.replaceAll("\\s+", " ").trim();
    }

    private static final Pattern WORK_PLACE = Pattern.compile("(?:§+|№+|(?<![а-яё])(?:стр[а-яё]*\\.?|с\\.|упр[а-яё]*\\.?|вопр[а-яё]*\\.?|пар(?:аграф[а-яё]*|\\.)?|п(?:ункт[а-яё]*|\\.)|глав[а-яё]*|задач[а-яё]*|рис[а-яё]*\\.?|табл[а-яё]*\\.?))"
            + "\\s*\\d+(?:[\\d\\s,.–-]*\\d)?|\\d+(?:\\s*[-–]\\s*\\d+)?\\s*(?:стр|бет)[а-яё]*\\.?", FLAGS);
    private static final Pattern LEAD = Pattern.compile("^(?:(?:про|до|пере)?(?:читать|честь)|(?:вы|по)?учить|повторить|написать|сделать|знать|подготовить(?:ся)?|ответить"
            + "|решить|выполнить|составить|законспектировать|конспект|тема|на тему|по теме|на|по|к|и)(?![а-яё])", FLAGS);

    private static String google(String query) {
        try {
            return "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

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
        return google(query + " читать онлайн");
    }
}
