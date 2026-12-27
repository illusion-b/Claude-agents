package app.schoolwidget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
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
        } else if (task != null && !task.done) {
            open(store, task);
        }
        finish();
    }

    private void open(Store store, Store.Task task) {
        String url = store.book(task.subject);
        if (url == null) {
            startActivity(new Intent(this, BookActivity.class).putExtra("subject", task.subject)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Toast.makeText(getApplicationContext(), task.text, Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException e) {
            Toast.makeText(getApplicationContext(), "Не нашёл браузер", Toast.LENGTH_LONG).show();
        }
    }
}
