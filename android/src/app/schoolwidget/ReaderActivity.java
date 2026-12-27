package app.schoolwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

/** The app's own reader of PDF books: it opens the page of the homework, which other readers cannot be told. */
public class ReaderActivity extends Activity implements PageView.Listener {
    private static final int GO = 1, MATCH = 2, ASK = 3, OTHER = 4;

    /** Opens the file; the tests put a book of their own here. */
    interface Opener { PageView.Book open(Activity a, Uri file) throws Exception; }

    static Opener opener = new Opener() {
        @Override public PageView.Book open(Activity a, Uri file) throws Exception { return new Pdf(a, file); }
    };

    private Store store;
    private String book;
    private Store.Place place;
    private PageView view;
    private Button number;
    private int pages;
    /** The page on the screen, from 1, and whether it is a scan of two pages side by side. */
    private int page;
    private boolean wide;
    /** The printed page of the homework, until its place on a scan of two pages is known. */
    private int wanted;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        book = getIntent().getStringExtra("book");
        PageView.Book opened;
        try {
            opened = opener.open(this, BookFile.address(book));
            pages = opened.pages();
        } catch (Exception e) {
            // A book with a password, or a damaged one: another app may do better.
            other();
            return;
        }
        setTitle(BookFile.name(book));
        place = store.place(book);
        view = new PageView(this, opened, this);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.addView(view, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout bar = new LinearLayout(this);
        button(bar, "‹", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { turn(-1); }
        });
        number = button(bar, "", 2, new View.OnClickListener() {
            @Override public void onClick(View v) { askPage(); }
        });
        button(bar, "›", 1, new View.OnClickListener() {
            @Override public void onClick(View v) { turn(1); }
        });
        all.addView(bar);
        setContentView(all);

        wanted = b == null ? getIntent().getIntExtra("page", 0) : 0;
        if (b != null) go(b.getInt("page"));
        else if (wanted > 0) go(place.screen(wanted));
        else go(place.last);
    }

    private Button button(LinearLayout bar, String label, float weight, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        bar.addView(b, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight));
        return b;
    }

    private void go(int to) {
        page = Math.max(1, Math.min(pages, to));
        view.show(page - 1);
        label();
    }

    private void label() {
        String printed = place.printed(page);
        number.setText(printed == null ? page + " из " + pages : "стр. " + printed);
    }

    @Override public void shown(int index, boolean wide) {
        this.wide = wide;
        int printed = wanted;
        wanted = 0;
        // Until the numbers are matched, a scan of two pages is taken to begin with the first pair.
        if (printed > 0 && wide && !place.matched) go(printed / 2 + 1);
    }

    @Override public void turn(int by) {
        wanted = 0;
        if (page + by >= 1 && page + by <= pages) go(page + by);
    }

    @Override public void failed() {
        if (isFinishing() || isDestroyed()) return;
        other();
    }

    private void askPage() {
        ask("Какую страницу открыть?", new Answer() {
            @Override public void got(int n) {
                wanted = 0;
                go(place.screen(n));
            }
        });
    }

    private void match() {
        ask(wide ? "Какой номер напечатан на левой странице?" : "Какой номер напечатан на этой странице?", new Answer() {
            @Override public void got(int n) {
                place = new Store.Place(page - (wide ? n / 2 : n), wide, true, page);
                store.setPlace(book, place);
                label();
                Toast.makeText(ReaderActivity.this, "Готово: теперь страницы из домашки откроются точно", Toast.LENGTH_LONG).show();
            }
        });
    }

    private interface Answer { void got(int n); }

    private void ask(String question, final Answer answer) {
        final EditText edit = new EditText(this);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this).setTitle(question).setView(edit)
                .setPositiveButton("Готово", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String typed = edit.getText().toString();
                        if (!typed.isEmpty() && typed.length() < 6) answer.got(Integer.parseInt(typed));
                    }
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, MATCH, 0, "Сверить").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        if (getIntent().hasExtra("id")) m.add(0, ASK, 0, "ИИ").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        m.add(0, GO, 0, "Перейти к странице");
        m.add(0, OTHER, 0, "Открыть в другой программе");
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem i) {
        if (i.getItemId() == GO) askPage();
        else if (i.getItemId() == MATCH) match();
        else if (i.getItemId() == OTHER) BookFile.openElsewhere(this, book);
        else if (i.getItemId() == ASK) {
            startActivity(new Intent(this, TapActivity.class).putExtra("id", getIntent().getLongExtra("id", 0)).putExtra("ask", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        return true;
    }

    private void other() {
        Toast.makeText(getApplicationContext(), "Не получилось открыть здесь, пробую другую программу", Toast.LENGTH_LONG).show();
        BookFile.openElsewhere(this, book);
        finish();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("page", page);
    }

    @Override protected void onPause() {
        super.onPause();
        if (view == null) return;
        place = new Store.Place(place.shift, place.wide, place.matched, page);
        store.setPlace(book, place);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (view != null) view.close();
    }

    /** A PDF drawn by Android itself. */
    private static final class Pdf implements PageView.Book {
        private final ParcelFileDescriptor file;
        private final PdfRenderer pdf;
        private PdfRenderer.Page open;
        private int number = -1;

        Pdf(Activity a, Uri address) throws Exception {
            file = a.getContentResolver().openFileDescriptor(address, "r");
            if (file == null) throw new java.io.FileNotFoundException();
            try {
                pdf = new PdfRenderer(file);
            } catch (Exception e) {
                file.close();
                throw e;
            }
        }

        @Override public int pages() { return pdf.getPageCount(); }

        private PdfRenderer.Page page(int n) {
            if (number == n) return open;
            // Android allows one open page at a time.
            if (open != null) open.close();
            open = null;
            number = -1;
            open = pdf.openPage(n);
            number = n;
            return open;
        }

        @Override public int[] size(int n) { return new int[] {page(n).getWidth(), page(n).getHeight()}; }

        @Override public void draw(int n, Bitmap into, Matrix m) { page(n).render(into, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); }

        @Override public void close() {
            if (open != null) open.close();
            // This closes the file too.
            pdf.close();
        }
    }
}
