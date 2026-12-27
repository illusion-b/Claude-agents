package app.schoolwidget;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Calendar;

/** Sign-in to the online diary, for now only to see how it answers. */
public class DiaryActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Проверка дневника");
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        TextView about = new TextView(this);
        about.setText("Логин и пароль ученика от e-Күндөлүк. Они уйдут только на сервер дневника kundoluk.edu.gov.kg "
                + "и нигде не сохранятся. В отчёте буквы и цифры заменены на «а» и «0».");
        page.addView(about);
        final EditText user = new EditText(this);
        user.setHint("Логин");
        user.setSaveEnabled(false);
        user.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        page.addView(user);
        final EditText password = new EditText(this);
        password.setHint("Пароль");
        password.setSaveEnabled(false);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        page.addView(password);
        final Button go = new Button(this);
        go.setText("Проверить");
        page.addView(go);
        final Button copy = new Button(this);
        copy.setText("Скопировать отчёт");
        copy.setVisibility(View.GONE);
        page.addView(copy);
        final TextView report = new TextView(this);
        report.setTextIsSelectable(true);
        page.addView(report);

        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String u = user.getText().toString().trim();
                final String p = password.getText().toString();
                if (u.isEmpty() || p.isEmpty()) return;
                go.setEnabled(false);
                copy.setVisibility(View.GONE);
                report.setText("Проверяю…");
                new Thread() {
                    @Override public void run() {
                        final String result = Diary.check(Diary.BASE, u, p, Calendar.getInstance());
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                go.setEnabled(true);
                                copy.setVisibility(View.VISIBLE);
                                report.setText(result);
                            }
                        });
                    }
                }.start();
            }
        });
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Отчёт", report.getText()));
                Toast.makeText(DiaryActivity.this, "Скопировано", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
