package app.schoolwidget;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Sign-in to the online diary. */
public class DiaryActivity extends Activity {
    private LinearLayout page;
    private String message = "";
    private boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Электронный дневник");
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
        show();
    }

    private void show() {
        page.removeAllViews();
        if (new Account(this).exists()) {
            long at = new Store(this).syncedAt();
            text("Вход выполнен. Расписание и домашка загружаются сами примерно раз в час."
                    + (at == 0 ? "" : "\nПоследний раз: " + new SimpleDateFormat("d.MM HH:mm", Locale.ROOT).format(new Date(at))));
            button("Обновить сейчас", new View.OnClickListener() {
                @Override public void onClick(View v) { run(null, null); }
            });
            button("Выйти", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new Account(DiaryActivity.this).clear();
                    new Store(DiaryActivity.this).forgetRemote();
                    message = "Логин, пароль и всё загруженное удалены с телефона";
                    DiaryWidget.refresh(DiaryActivity.this);
                    show();
                }
            });
        } else {
            text("Логин и пароль ученика от e-Күндөлүк. Они отправляются только на сервер дневника "
                    + "kundoluk.edu.gov.kg и хранятся на этом телефоне в зашифрованном виде, "
                    + "чтобы расписание и домашка обновлялись сами.");
            final EditText user = field("Логин", InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            final EditText password = field("Пароль", InputType.TYPE_TEXT_VARIATION_PASSWORD);
            button("Войти", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String u = user.getText().toString().trim();
                    String p = password.getText().toString();
                    if (!u.isEmpty() && !p.isEmpty()) run(u, p);
                }
            });
        }
        text(message);
    }

    /** Signs in first when there is a login, then loads. */
    private void run(final String user, final String password) {
        if (busy) return;
        busy = true;
        text("Загружаю…");
        new Thread() {
            @Override public void run() {
                String m;
                try {
                    if (user != null) new Account(DiaryActivity.this).save(user, password, Diary.login(user, password));
                    m = "Готово. Заданий загружено: " + DiarySync.sync(DiaryActivity.this, Calendar.getInstance());
                } catch (Diary.AuthException e) {
                    m = "Дневник не принял логин или пароль";
                } catch (IOException e) {
                    m = "Нет связи с дневником (" + e.getClass().getSimpleName() + "). Попробуй позже или без VPN";
                } catch (Exception e) {
                    m = "Не получилось (" + e.getClass().getSimpleName() + ")";
                }
                final String result = m;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        busy = false;
                        message = result;
                        DiaryWidget.refresh(DiaryActivity.this);
                        show();
                    }
                });
            }
        }.start();
    }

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

    private EditText field(String hint, int kind) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSaveEnabled(false);
        e.setInputType(InputType.TYPE_CLASS_TEXT | kind);
        page.addView(e);
        return e;
    }
}
