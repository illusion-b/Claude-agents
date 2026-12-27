package app.schoolwidget;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import java.util.List;

/** A tap on homework in the widget. It shows nothing itself: a widget's list may only start one kind of thing. */
public class TapActivity extends Activity {
    static final String SEARCH = "app.schoolwidget.SEARCH";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (SEARCH.equals(getIntent().getAction())) {
            Browser.search(this);
            finish();
            return;
        }
        Store store = new Store(this);
        Store.Task task = store.task(getIntent().getLongExtra("id", 0));
        if (task != null && getIntent().getBooleanExtra("tick", false)) {
            store.toggle(task.id);
            DiaryWidget.refresh(this);
        } else if (task != null && getIntent().getBooleanExtra("ask", false)) {
            Browser.ask(this, "Помоги разобраться с домашним заданием. Предмет: " + task.subject + ". Задание: " + task.text
                    + ". Объясни по шагам, как это делать. Если нужно условие из учебника, попроси у меня фото.");
        } else if (task != null && !task.done) {
            open(store, task);
        }
        finish();
    }

    private void open(Store store, Store.Task task) {
        List<String> books = store.books(task.subject);
        boolean paged = Pages.hasPage(task.text), kyrgyz = task.subject.toLowerCase().matches(".*(?:кырг|адабият).*"), attached = false, own = false, placed = false, numbered = Pages.isTooGreat(task.text);
        String found = null;
        for (String book : books) {
            attached |= BookFile.is(book);
            numbered |= Pages.isNumbered(book, task.text);
            placed |= BookFile.is(book) ? Pages.filePage(book, task.text) > 0 : !Pages.hint(book, task.text).isEmpty() && Pages.printedPage(task.text) <= 400;
            own |= BookFile.is(book) || Pages.inUshinsky(book);
            if (BookFile.is(book) && Pages.filePage(book, task.text) > 0) {
                paged = true;
                found = found == null ? book : "";
            } else if (!Pages.hint(book, task.text).isEmpty()) {
                found = "";
            }
        }
        // One file has the place, and no link does: there is nothing to choose or to look up.
        if (found != null && !found.isEmpty()) {
            show(this, found, task);
            return;
        }
        String search = null;
        if (Reading.isLiterature(task.subject)) {
            search = Reading.search(task.text);
            if (search == null && !kyrgyz) search = Reading.search(task.topic);
        } else if (Reading.topicSubject(task.subject) != null) {
            search = Reading.topicSearch(task.subject, task.text, task.topic);
            // A file is there without the net, so a paragraph alone opens it.
            if (search == null && !attached) search = Reading.plainSearch(task.subject, task.text);
        }
        boolean missing = !placed && (numbered || !paged);
        if (search == null && missing && (numbered || !Reading.isLiterature(task.subject))) search = Reading.missingSearch(task.subject, task.text, numbered);
        // A page is for a book of one's own: the Kyrgyz one, a file, or one from the Ushinsky library. The other links are to books that differ from the school's.
        if (search != null && (books.isEmpty() || missing || !paged || !(kyrgyz || own))) {
            show(this, search, task);
            return;
        }
        if (books.isEmpty()) {
            startActivity(new Intent(this, BookActivity.class).putExtra("subject", task.subject)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        List<String> choices = Pages.choices(books, task.text);
        if (choices.size() == 1) show(this, choices.get(0), task);
        else startActivity(new Intent(this, PickActivity.class).putExtra("id", task.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Opens a book at the page of the homework, and says which page it is. */
    static void show(Activity a, String url, Store.Task task) {
        String hint = Pages.hint(url, task.text);
        if (BookFile.is(url)) {
            Toast.makeText(a.getApplicationContext(), task.text, Toast.LENGTH_LONG).show();
            BookFile.open(a, url, task);
            return;
        }
        Browser.openBook(a, Pages.at(url, task.text), task);
        Toast.makeText(a.getApplicationContext(), hint.isEmpty() ? task.text : task.text + "\n" + hint, Toast.LENGTH_LONG).show();
    }
}
