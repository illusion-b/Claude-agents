package app.schoolwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class MainActivity extends Activity {
    private static final String[] DAYS = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"};

    private Store store;
    private LinearLayout page;
    private LinearLayout taskList;
    private LinearLayout schedule;
    private LinearLayout bookList;
    private Calendar due;
    /** The date was chosen by hand, so the subject does not change it. */
    private boolean picked;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        page.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        heading("Домашка");
        buildTaskForm();
        taskList = new LinearLayout(this);
        taskList.setOrientation(LinearLayout.VERTICAL);
        page.addView(taskList);
        Button diary = new Button(this);
        diary.setText("Электронный дневник");
        diary.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new android.content.Intent(MainActivity.this, DiaryActivity.class));
            }
        });
        page.addView(diary);
        Button ai = new Button(this);
        ai.setText("Спросить ИИ");
        ai.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Browser.ask(MainActivity.this, null); }
        });
        page.addView(ai);
        heading("Учебники");
        TextView books = new TextView(this);
        books.setText("Нажми в виджете на текст задания, и откроется книга. Галочка отмечает, что сделано.");
        page.addView(books);
        bookList = new LinearLayout(this);
        bookList.setOrientation(LinearLayout.VERTICAL);
        page.addView(bookList);
        heading("Цвета виджета");
        for (Store.Part p : Store.Part.values()) buildColorButton(p);
        heading("Расписание");
        schedule = new LinearLayout(this);
        schedule.setOrientation(LinearLayout.VERTICAL);
        page.addView(schedule);
        TextView source = new TextView(this);
        source.setText("Погода в городе Манас: Open-Meteo.com\nВерсия " + version());
        source.setPadding(0, dp(24), 0, 0);
        page.addView(source);
    }

    @Override protected void onResume() {
        super.onResume();
        showTasks();
        showBooks();
        showSchedule();
    }

    private void buildTaskForm() {
        final Button date = new Button(this);
        page.addView(date);
        final AutoCompleteTextView subject = new AutoCompleteTextView(this);
        subject.setHint("Предмет");
        subject.setSingleLine(true);
        subject.setThreshold(1);
        page.addView(subject);
        final EditText text = new EditText(this);
        text.setHint("Что задали");
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        page.addView(text);
        Button add = new Button(this);
        add.setText("Добавить");
        page.addView(add);

        final Runnable next = new Runnable() {
            @Override public void run() {
                if (picked) return;
                Calendar now = Calendar.getInstance(), lesson = store.nextLesson(now, subject.getText().toString());
                due = lesson != null ? lesson : Plan.plus(now, Plan.defaultOffset(now, store.week()));
                date.setText("На " + DiaryWidget.date("EE, d MMM", due) + (lesson != null ? " – следующий урок" : ""));
            }
        };
        next.run();
        subject.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) { next.run(); }
        });
        date.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new DatePickerDialog(MainActivity.this, new DatePickerDialog.OnDateSetListener() {
                    @Override public void onDateSet(DatePicker p, int y, int m, int d) {
                        picked = true;
                        due.set(y, m, d);
                        date.setText("На " + DiaryWidget.date("EE, d MMM", due));
                    }
                }, due.get(Calendar.YEAR), due.get(Calendar.MONTH), due.get(Calendar.DAY_OF_MONTH)).show();
            }
        });
        subject.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                if (!focused) return;
                List<String> names = new ArrayList<String>();
                for (String day : store.week()) {
                    for (Plan.Lesson l : Plan.parse(day)) if (!names.contains(l.name)) names.add(l.name);
                }
                subject.setAdapter(new ArrayAdapter<String>(MainActivity.this, android.R.layout.simple_dropdown_item_1line, names));
            }
        });
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String what = text.getText().toString().trim();
                if (what.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Напиши, что задали", Toast.LENGTH_SHORT).show();
                    return;
                }
                // The app may have stood open since before the lesson.
                next.run();
                store.add(Plan.key(due), subject.getText().toString().trim(), what);
                Toast.makeText(MainActivity.this, "Добавлено на " + DiaryWidget.date("EE, d MMM", due), Toast.LENGTH_SHORT).show();
                picked = false;
                text.setText("");
                subject.setText("");
                changed();
            }
        });
    }

    private void buildColorButton(final Store.Part part) {
        final Button b = new Button(this);
        b.setText(part.label);
        final Runnable swatch = new Runnable() {
            @Override public void run() {
                android.graphics.drawable.Drawable d = ColorDialog.round(store.color(part), getResources().getDisplayMetrics().density);
                d.setBounds(0, 0, dp(28), dp(28));
                b.setCompoundDrawables(d, null, null, null);
                DiaryWidget.refresh(MainActivity.this);
            }
        };
        swatch.run();
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { ColorDialog.show(MainActivity.this, store, part, swatch); }
        });
        page.addView(b);
    }

    private void showTasks() {
        taskList.removeAllViews();
        String today = Plan.key(Calendar.getInstance());
        for (final Store.Task t : store.tasks()) {
            if (t.remote && t.date.compareTo(today) < 0) continue;
            CheckBox box = new CheckBox(this);
            box.setText(t.date.substring(8) + "." + t.date.substring(5, 7) + "  "
                    + (t.subject.isEmpty() ? "" : t.subject + ": ") + t.text);
            box.setChecked(t.done);
            if (t.done) box.setPaintFlags(box.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                    store.toggle(t.id);
                    changed();
                }
            });
            if (!t.remote) box.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    new AlertDialog.Builder(MainActivity.this).setMessage("Удалить задание?")
                            .setPositiveButton("Удалить", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    store.remove(t.id);
                                    changed();
                                }
                            }).setNegativeButton("Отмена", null).show();
                    return true;
                }
            });
            taskList.addView(box);
        }
    }

    private void showBooks() {
        bookList.removeAllViews();
        for (final String subject : store.subjects()) {
            Button b = new Button(this);
            int links = store.books(subject).size();
            b.setText((links == 0 ? "+ " : "✓ ") + subject + (links > 1 ? " (" + links + ")" : ""));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new android.content.Intent(MainActivity.this, BookActivity.class).putExtra("subject", subject));
                }
            });
            bookList.addView(b);
        }
    }

    private void showSchedule() {
        schedule.removeAllViews();
        if (store.hasDiaryWeek()) {
            option("Брать из электронного дневника", store.useDiaryWeek(), new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                    store.setUseDiaryWeek(on);
                    showSchedule();
                }
            });
        }
        if (!store.hasDiaryWeek() || !store.useDiaryWeek()) {
            TextView hint = new TextView(this);
            hint.setText("Один урок на строку, время по желанию:\n14:40-15:20 Алгебра");
            schedule.addView(hint);
            for (int i = 0; i < 7; i++) buildDay(i);
            return;
        }
        String[] week = store.week();
        String all = android.text.TextUtils.join("\n", week);
        if (all.contains(" ИРР") && all.contains(" ЧИО")) {
            option("Поменять местами ИРР и ЧИО", store.swap(), new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                    store.setSwap(on);
                    showSchedule();
                }
            });
        }
        for (int i = 0; i < 7; i++) {
            if (week[i].isEmpty()) continue;
            TextView t = new TextView(this);
            t.setText(DAYS[i] + "\n" + week[i]);
            t.setPadding(0, dp(12), 0, 0);
            schedule.addView(t);
        }
    }

    private void option(String label, boolean on, CompoundButton.OnCheckedChangeListener l) {
        CheckBox b = new CheckBox(this);
        b.setText(label);
        b.setChecked(on);
        b.setOnCheckedChangeListener(l);
        schedule.addView(b);
    }

    private void buildDay(final int day) {
        TextView label = new TextView(this);
        label.setText(DAYS[day]);
        label.setPadding(0, dp(12), 0, 0);
        schedule.addView(label);
        final EditText edit = new EditText(this);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setText(store.ownWeek()[day]);
        edit.setSaveEnabled(false);
        schedule.addView(edit);
        edit.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) { store.setDay(day, s.toString()); }
        });
    }

    @Override protected void onPause() {
        super.onPause();
        DiaryWidget.refresh(this);
    }

    private void changed() {
        showTasks();
        DiaryWidget.refresh(this);
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private void heading(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(22);
        t.setPadding(0, dp(16), 0, dp(4));
        page.addView(t);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
