package app.schoolwidget;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import java.util.ArrayList;
import java.util.List;

/** Asks which of a subject's books to open, when the homework does not tell. */
public class PickActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store store = new Store(this);
        final Store.Task task = store.task(getIntent().getLongExtra("id", 0));
        if (task == null) {
            finish();
            return;
        }
        final List<String> urls = Pages.choices(store.books(task.subject), task.text);
        List<String> names = new ArrayList<String>();
        for (String url : urls) {
            String hint = Pages.hint(url, task.text);
            names.add((names.size() + 1) + ". " + Pages.name(hint.isEmpty() ? url : Pages.at(url, task.text)) + (hint.isEmpty() ? "" : "\n" + hint));
        }
        setTitle(task.subject + ": какую открыть?");
        ListView list = new ListView(this);
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, names));
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> a, View v, int i, long id) {
                TapActivity.show(PickActivity.this, urls.get(i), task);
                finish();
            }
        });
        setContentView(list);
    }
}
