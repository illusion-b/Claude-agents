package app.schoolwidget;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import java.util.List;

/** A tap on homework in the widget. It shows nothing itself: a widget's list may only start one kind of thing. */
public class TapActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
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
        String search = Reading.isLiterature(task.subject) ? Reading.search(task.text) : null;
        // A page number is for the textbook, if there is one; a title is for the web.
        if (search != null && (books.isEmpty() || !Pages.hasPage(task.text))) {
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
