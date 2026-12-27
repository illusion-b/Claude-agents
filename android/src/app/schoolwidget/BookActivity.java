package app.schoolwidget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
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
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The books of a subject, up to ten: links pasted here or shared from the browser, and files on the phone. */
public class BookActivity extends Activity {
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"'()\\[\\]]+", Pattern.CASE_INSENSITIVE);

    static final int MOST = 10;
    private static final int PICK = 1;

    private Store store;
    private LinearLayout page;
    private LinearLayout rows;
    private Button more;
    private final List<EditText> links = new ArrayList<EditText>();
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
        text("\nСсылки и файлы, вместе до " + MOST + ". Скопируй ссылку и вставь сюда. Или в браузере нажми «Поделиться» и выбери «Умный Э-Кундолук».");
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        page.addView(rows);
        more = button("+ Ещё ссылка", new View.OnClickListener() {
            @Override public void onClick(View v) { row("").requestFocus(); }
        });
        button("+ Файл с телефона", new View.OnClickListener() {
            @Override public void onClick(View v) { pick(); }
        });
        button("Сохранить", new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });
        final List<String> typed = b != null ? b.getStringArrayList("links") : null;
        fill(typed != null ? typed : store.books(subject), typed != null ? null : first);
        choice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int i, long id) {
                store.setLastSubject(subjects.get(i));
                // The first call only repeats the subject that is shown already.
                if (subject.equals(subjects.get(i))) return;
                subject = subjects.get(i);
                fill(store.books(subject), first);
            }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });
        if (first == null && Intent.ACTION_SEND.equals(getIntent().getAction())) say("Здесь нет ссылки");
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("subject", subject);
        if (rows != null) b.putStringArrayList("links", books());
    }

    /** What stands in the rows now: links as typed, and files. */
    private ArrayList<String> books() {
        ArrayList<String> all = new ArrayList<String>();
        for (EditText e : links) all.add(e.getTag() != null ? (String) e.getTag() : e.getText().toString().trim());
        return all;
    }

    private void pick() {
        List<String> now = books();
        now.removeAll(java.util.Collections.singleton(""));
        if (now.size() >= MOST) {
            say("Здесь уже " + MOST + ". Убери что-нибудь.");
            return;
        }
        try {
            // Any type: phones know DjVu and some other books only as unknown files.
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true).putExtra(Intent.EXTRA_LOCAL_ONLY, true), PICK);
        } catch (ActivityNotFoundException e) {
            say("На телефоне нет приложения «Файлы»");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || result != RESULT_OK || data == null || rows == null) return;
        List<Uri> picked = new ArrayList<Uri>();
        ClipData many = data.getClipData();
        for (int i = 0; many != null && i < many.getItemCount(); i++) picked.add(many.getItemAt(i).getUri());
        if (picked.isEmpty() && data.getData() != null) picked.add(data.getData());
        List<String> all = books();
        all.removeAll(java.util.Collections.singleton(""));
        for (Uri file : picked) {
            if (all.size() >= MOST) {
                say("Поместилось только " + MOST);
                break;
            }
            String book = BookFile.keep(this, file);
            if (book == null) say("Этот файл прикрепить нельзя. Сохрани его в «Загрузки» и выбери оттуда.");
            else if (!all.contains(book)) all.add(book);
        }
        fill(all, null);
        say("Нажми «Сохранить»");
    }

    /** Shows the subject's links, then the one that has just been shared, if any, or an empty field. */
    private void fill(List<String> urls, String shared) {
        rows.removeAllViews();
        links.clear();
        for (String url : urls) row(url);
        if (shared != null && urls.contains(shared)) say("Эта ссылка здесь уже есть");
        else if (shared != null && urls.size() >= MOST) say("Здесь уже " + MOST + ". Убери что-нибудь и добавь снова.");
        else if (links.size() < MOST && (shared != null || links.isEmpty() || links.get(links.size() - 1).getText().length() > 0)) row(shared == null ? "" : shared);
    }

    private EditText row(String url) {
        LinearLayout line = new LinearLayout(this);
        final EditText link = new EditText(this);
        link.setHint((links.size() + 1) + ". https://…");
        link.setSingleLine(true);
        link.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        final boolean file = BookFile.is(url);
        link.setText(file ? BookFile.name(url) : url);
        if (file) {
            link.setTag(url);
            link.setKeyListener(null);
            link.setFocusable(false);
        }
        line.addView(link, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button paste = new Button(this);
        paste.setText(file ? "Убрать" : "Вставить");
        paste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!file) {
                    paste(link);
                    return;
                }
                List<String> rest = books();
                rest.remove(links.indexOf(link));
                fill(rest, null);
            }
        });
        line.addView(paste);
        rows.addView(line);
        links.add(link);
        more.setVisibility(links.size() < MOST ? View.VISIBLE : View.GONE);
        return link;
    }

    /** Puts the copied link into the field; if several were copied, the rest go to the empty and new ones. */
    private void paste(EditText into) {
        ClipData c = getSystemService(ClipboardManager.class).getPrimaryClip();
        List<String> found = c == null || c.getItemCount() == 0 ? new ArrayList<String>() : links(String.valueOf(c.getItemAt(0).coerceToText(this)));
        if (found.isEmpty()) {
            say("В скопированном нет ссылки");
            return;
        }
        into.setText(found.remove(0));
        for (EditText e : links) if (!found.isEmpty() && e.getText().toString().trim().isEmpty()) e.setText(found.remove(0));
        while (!found.isEmpty() && links.size() < MOST) row(found.remove(0));
        if (!found.isEmpty()) say("Поместилось только " + MOST + " ссылок");
    }

    private void save() {
        List<String> urls = new ArrayList<String>();
        for (int i = 0; i < links.size(); i++) {
            String typed = books().get(i);
            if (typed.isEmpty()) continue;
            String url = BookFile.is(typed) ? typed : link(typed);
            if (url == null) {
                say("Ссылка " + (i + 1) + " должна начинаться с https://");
                return;
            }
            if (!urls.contains(url)) urls.add(url);
        }
        store.setBooks(subject, urls);
        say(urls.isEmpty() ? "Книг нет: " + subject : "Сохранено: " + subject + ", книг: " + urls.size());
        finish();
    }

    /** The first web address in a text, or null. */
    static String link(String text) {
        List<String> all = links(text);
        return all.isEmpty() ? null : all.get(0);
    }

    static List<String> links(String text) {
        List<String> all = new ArrayList<String>();
        Matcher m = LINK.matcher(text == null ? "" : text);
        while (m.find()) all.add(m.group().replaceAll("[.,;:!?»*]+$", ""));
        return all;
    }

    private void say(String s) { Toast.makeText(getApplicationContext(), s, Toast.LENGTH_LONG).show(); }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        page.addView(t);
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(l);
        page.addView(b);
        return b;
    }
}
