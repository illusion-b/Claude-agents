package app.schoolwidget;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The textbook of a subject: keeps the link to it, pasted here or shared from the browser. */
public class BookActivity extends Activity {
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"'()\\[\\]]+", Pattern.CASE_INSENSITIVE);

    private Store store;
    private LinearLayout page;
    private EditText link;
    private String subject;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        setTitle("Учебник");
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        final List<String> subjects = store.subjects();
        final String first = Intent.ACTION_SEND.equals(getIntent().getAction()) ? link(getIntent().getStringExtra(Intent.EXTRA_TEXT)) : null;
        subject = b != null ? b.getString("subject") : getIntent().getStringExtra("subject");
        if (subject == null) subject = store.lastSubject();
        if (!subject.isEmpty() && !subjects.contains(subject)) subjects.add(0, subject);
        if (subjects.isEmpty()) {
            text("Сначала нужно расписание: войди в электронный дневник или впиши уроки.");
            return;
        }
        if (subject.isEmpty()) subject = subjects.get(0);

        text("По какому предмету книга?");
        Spinner choice = new Spinner(this);
        choice.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, subjects));
        choice.setSelection(subjects.indexOf(subject));
        page.addView(choice);
        text("\nСсылка на книгу. Скопируй её и вставь сюда. Или в браузере нажми «Поделиться» и выбери «Умный Э-Кундолук».");
        link = new EditText(this);
        link.setHint("https://…");
        link.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        page.addView(link);
        button("Вставить", new View.OnClickListener() {
            @Override public void onClick(View v) {
                ClipData c = getSystemService(ClipboardManager.class).getPrimaryClip();
                String found = c == null || c.getItemCount() == 0 ? null : link(String.valueOf(c.getItemAt(0).coerceToText(BookActivity.this)));
                if (found == null) say("В скопированном нет ссылки");
                else link.setText(found);
            }
        });
        button("Сохранить", new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });
        button("Убрать книгу", new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.setBook(subject, null);
                link.setText("");
                say("Ссылка убрана");
            }
        });
        choice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean started;
            @Override public void onItemSelected(AdapterView<?> a, View v, int i, long id) {
                subject = subjects.get(i);
                store.setLastSubject(subject);
                // A link that has just been shared waits for the right subject.
                if (first == null) {
                    if (started || link.getText().length() == 0) link.setText(store.book(subject));
                }
                started = true;
            }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });
        if (first != null) link.setText(first);
        else if (Intent.ACTION_SEND.equals(getIntent().getAction())) say("Здесь нет ссылки");
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("subject", subject);
    }

    private void save() {
        String url = link(link.getText().toString());
        if (url == null) {
            say("Нужна ссылка, которая начинается с https://");
            return;
        }
        store.setBook(subject, url);
        say("Сохранено: " + subject);
        finish();
    }

    /** The first web address in a text, or null. */
    static String link(String text) {
        Matcher m = LINK.matcher(text == null ? "" : text);
        return m.find() ? m.group().replaceAll("[.,;:!?»*]+$", "") : null;
    }

    private void say(String s) { Toast.makeText(getApplicationContext(), s, Toast.LENGTH_LONG).show(); }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        page.addView(t);
    }

    private void button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(l);
        page.addView(b);
    }
}
