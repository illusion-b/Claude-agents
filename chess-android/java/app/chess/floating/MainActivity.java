package app.chess.floating;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Экран запуска: разрешение на показ поверх окон, старт и остановка. */
public class MainActivity extends Activity {
    private TextView text;
    private Button main, stop, dev, round;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        int p = dp(24);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(p, p, p, p);
        TextView title = new TextView(this);
        title.setText("Окна поверх игры");
        title.setTextSize(32);
        title.setTextColor(0xFFFBE9D7);
        text = new TextView(this);
        text.setTextSize(17);
        text.setTextColor(0xFFFBE9D7);
        text.setPadding(0, dp(12), 0, dp(24));
        main = new Button(this);
        main.setTextColor(0xFF2C0713);
        main.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFFD166));
        stop = new Button(this);
        stop.setText("Выключить");
        round = new Button(this);
        round.setOnClickListener(v -> {
            android.content.SharedPreferences set = getSharedPreferences("place", MODE_PRIVATE);
            set.edit().putBoolean("bubble", !set.getBoolean("bubble", true)).apply();
            startForegroundService(new Intent(this, FloatService.class));
            show(true);
        });
        dev = new Button(this);
        dev.setText("Параметры разработчика");
        dev.setVisibility(android.view.View.GONE);
        dev.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (android.content.ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
        for (Button x : new Button[]{main, round, dev, stop}) { x.setAllCaps(false); x.setTextSize(17); x.setMinHeight(dp(56)); }
        stop.setOnClickListener(v -> { stopService(new Intent(this, FloatService.class)); show(false); });
        box.addView(title); box.addView(text); box.addView(main); box.addView(round); box.addView(dev); box.addView(stop);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box, new ViewGroup.LayoutParams(-1, -2));
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override protected void onResume() { super.onResume(); show(FloatService.running); }

    private void show(boolean on) {
        boolean ok = Settings.canDrawOverlays(this);
        stop.setVisibility(ok && on ? android.view.View.VISIBLE : android.view.View.GONE);
        round.setVisibility(ok && on ? android.view.View.VISIBLE : android.view.View.GONE);
        round.setText(getSharedPreferences("place", MODE_PRIVATE).getBoolean("bubble", true) ? "Спрятать кружок" : "Показать кружок");
        if (!ok) {
            text.setText("Разрешите показ поверх других приложений: в открывшемся списке найдите «Окна поверх игры» и включите переключатель."
                + (Build.VERSION.SDK_INT >= 33 ? "\n\nЕсли переключатель серый: Настройки → Приложения → Окна поверх игры → ⋮ → «Разрешить ограниченные настройки»." : ""));
            main.setText("Открыть разрешение");
            main.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        } else if (on) {
            text.setText("Работает. Запускайте игру и проведите пальцем от жёлтой полоски слева или справа к середине экрана: откроется выбор приложений и шахматы. Полоску можно сдвинуть вверх или вниз." + windows());
            main.setText("Свернуть и играть");
            main.setOnClickListener(v -> moveTaskToBack(true));
        } else {
            text.setText("По бокам экрана появятся жёлтые полоски. Проведите от любой к середине, и поверх игры откроется выбор приложений и шахматы." + windows());
            main.setText("Включить");
            main.setOnClickListener(v -> { startForegroundService(new Intent(this, FloatService.class)); show(true); });
        }
    }

    /** Обычные приложения открываются окном, только если телефон это умеет. Подсказка, как включить. */
    private String windows() {
        dev.setVisibility(AppMenu.windowsAllowed(this) ? android.view.View.GONE : android.view.View.VISIBLE);
        return AppMenu.windowsAllowed(this) ? "" : "\n\nЧтобы приложения открывались в окнах, а не на весь экран:\n1. Настройки → О телефоне → 7 раз нажмите «Номер сборки».\n2. В параметрах разработчика включите «Окна произвольной формы» (freeform) и «Изменение размера в многооконном режиме».\n3. Перезагрузите телефон.";
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
