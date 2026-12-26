package app.windows.floating;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Экран запуска: разрешение, включение полосок и подсказка про оконный режим. */
public class MainActivity extends Activity {
    private TextView text;
    private Button main, dev, stop;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(24), dp(24), dp(24), dp(24));
        TextView title = new TextView(this);
        title.setText("Приложения в окнах");
        title.setTextSize(32); title.setTextColor(0xFFFFFFFF);
        text = new TextView(this);
        text.setTextSize(17); text.setTextColor(0xFFFFFFFF); text.setPadding(0, dp(12), 0, dp(24));
        main = new Button(this);
        main.setTextColor(0xFF0A2239);
        main.setBackgroundTintList(ColorStateList.valueOf(0xFF8FD3FF));
        dev = new Button(this);
        dev.setText("Параметры разработчика");
        dev.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
        stop = new Button(this);
        stop.setText("Выключить");
        stop.setOnClickListener(v -> { stopService(new Intent(this, EdgeService.class)); show(false); });
        box.addView(title); box.addView(text);
        for (Button x : new Button[]{main, dev, stop}) { x.setAllCaps(false); x.setTextSize(17); x.setMinHeight(dp(56)); box.addView(x); }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true); scroll.setFitsSystemWindows(true);
        scroll.addView(box, new ViewGroup.LayoutParams(-1, -2));
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override protected void onResume() { super.onResume(); show(EdgeService.running); }

    private void show(boolean on) {
        boolean ok = Settings.canDrawOverlays(this), windows = AppMenu.windowsAllowed(this);
        stop.setVisibility(ok && on ? View.VISIBLE : View.GONE);
        dev.setVisibility(ok && !windows ? View.VISIBLE : View.GONE);
        String how = windows ? "" : "\n\nЧтобы приложения открывались в окнах, а не на весь экран:\n1. Настройки → О телефоне → 7 раз нажмите «Номер сборки».\n2. В параметрах разработчика включите «Окна произвольной формы» (freeform) и «Изменение размера в многооконном режиме».\n3. Перезагрузите телефон.";
        if (!ok) {
            text.setText("Разрешите показ поверх других приложений: в открывшемся списке найдите «Приложения в окнах» и включите переключатель."
                + (Build.VERSION.SDK_INT >= 33 ? "\n\nЕсли переключатель серый: Настройки → Приложения → Приложения в окнах → ⋮ → «Разрешить ограниченные настройки»." : ""));
            main.setText("Открыть разрешение");
            main.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        } else if (on) {
            text.setText("Работает. Проведите пальцем от голубой полоски слева или справа к середине экрана: откроется список приложений. Полоску можно сдвинуть вверх или вниз." + how);
            main.setText("Свернуть");
            main.setOnClickListener(v -> moveTaskToBack(true));
        } else {
            text.setText("По бокам экрана появятся голубые полоски. Проведите от любой к середине и выберите приложение, оно откроется отдельным окном." + how);
            main.setText("Включить");
            main.setOnClickListener(v -> { startForegroundService(new Intent(this, EdgeService.class)); show(true); });
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
