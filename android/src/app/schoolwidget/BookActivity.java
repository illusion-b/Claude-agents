package app.schoolwidget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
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

/** The textbook of a subject: finds its page on the web with the help of an AI app, and keeps the link. */
public class BookActivity extends Activity {
    private static final String GEMINI = "com.google.android.apps.bard";
    private static final Pattern LINK = Pattern.compile("https?://[^\\s<>\"'()\\[\\]]+", Pattern.CASE_INSENSITIVE);
    private static final int CAMERA = 1;
    private static final int GALLERY = 2;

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
        String shared = Intent.ACTION_SEND.equals(getIntent().getAction()) ? link(getIntent().getStringExtra(Intent.EXTRA_TEXT)) : null;
        // The button in the app's browser brings the address of the open page.
        if (shared == null && getIntent().getData() != null) shared = link(getIntent().getDataString());
        if (shared != null && Browser.isGemini(shared)) {
            shared = null;
            say("Это страница Gemini. Сначала открой в нём саму книгу");
        }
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
        text("\n1. Сфотографируй первую страницу, где название, авторы, издательство и год. "
                + "Фото с вопросом уйдёт в приложение Gemini. Или открой ИИ прямо здесь и приложи фото там.");
        button("Сфотографировать и спросить Gemini", new View.OnClickListener() {
            @Override public void onClick(View v) { photo(); }
        });
        button("Спросить ИИ прямо здесь", new View.OnClickListener() {
            @Override public void onClick(View v) {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Вопрос", question(subject)));
                say("Вопрос скопирован. Вставь его и приложи фото");
                Browser.findBook(BookActivity.this, subject);
            }
        });
        button("Выбрать готовое фото", new View.OnClickListener() {
            @Override public void onClick(View v) {
                start(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), GALLERY);
            }
        });
        text("\n2. Открой ссылку из ответа и проверь, та ли это книга. ИИ может ошибиться.");
        text("\n3. На странице книги нажми «+» вверху. Если его нет, нажми «Поделиться» и выбери «Умный Э-Кундолук» "
                + "или вставь ссылку сюда.");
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
        final String first = shared;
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

    private void photo() {
        try {
            // The camera writes into this file, so it has to be there, and empty.
            new java.io.FileOutputStream(PhotoProvider.file(this)).close();
        } catch (java.io.IOException e) {
            say("Нет места для фото");
            return;
        }
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, PhotoProvider.PHOTO);
        i.setClipData(ClipData.newRawUri("", PhotoProvider.PHOTO));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        start(i, CAMERA);
    }

    private void start(Intent i, int code) {
        try {
            startActivityForResult(i, code);
        } catch (ActivityNotFoundException e) {
            say("На телефоне нет подходящего приложения");
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK) return;
        if (code == CAMERA && PhotoProvider.file(this).length() > 0) ask(PhotoProvider.PHOTO);
        if (code == GALLERY && data != null && data.getData() != null) ask(data.getData());
    }

    /** Hands the photo to Gemini; without it, to any app that the person picks. */
    private void ask(Uri photo) {
        String question = question(subject);
        // Some apps take only the picture: then the question can be pasted.
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Вопрос", question));
        Intent i = new Intent(Intent.ACTION_SEND).setType("image/jpeg")
                .putExtra(Intent.EXTRA_STREAM, photo).putExtra(Intent.EXTRA_TEXT, question);
        i.setClipData(ClipData.newRawUri("", photo));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        say("Если вопроса нет, вставь его: он уже скопирован");
        try {
            startActivity(new Intent(i).setPackage(GEMINI));
        } catch (ActivityNotFoundException e) {
            startActivity(Intent.createChooser(i, "Кого спросить?"));
        }
    }

    static String question(String subject) {
        return "На фото первая страница школьного учебника из Кыргызстана, предмет «" + subject + "». "
                + "Прочитай название, класс, авторов, издательство и год. Найди в интернете страницу, где именно это издание "
                + "можно открыть бесплатно и законно, лучше на официальном сайте. Дай прямую ссылку. "
                + "Если нашлось только другое издание или ничего, так и скажи, не придумывай ссылку.";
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
