package app.schoolwidget;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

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
        String url = store.book(task.subject);
        String search = Reading.isLiterature(task.subject) ? Reading.search(task.text) : null;
        // A page number is for the textbook, if there is one; a title is for the web.
        if (search != null && (url == null || !Pages.hasPage(task.text))) url = search;
        if (url == null) {
            startActivity(new Intent(this, BookActivity.class).putExtra("subject", task.subject)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        String hint = Pages.hint(url, task.text);
        Browser.openBook(this, Pages.at(url, task.text), task);
        Toast.makeText(getApplicationContext(), hint.isEmpty() ? task.text : task.text + "\n" + hint, Toast.LENGTH_LONG).show();
    }
}
