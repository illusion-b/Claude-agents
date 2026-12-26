package app.windows.floating;

import android.annotation.SuppressLint;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Список всех установленных приложений. Приложение открывается в отдельном окне. */
@SuppressLint("ViewConstructor")
class AppMenu extends LinearLayout {
    interface Host { void closeMenu(); }

    private static class App { ComponentName name; String label; Drawable icon; }
    private static final int FREEFORM = 5;   // WindowConfiguration.WINDOWING_MODE_FREEFORM
    private final List<App> apps = new ArrayList<>();
    private final SharedPreferences prefs;
    private final Host host;
    private final Grid grid = new Grid();
    private final TextView note;

    AppMenu(Context c, Host host) {
        super(c);
        this.host = host;
        prefs = c.getSharedPreferences("apps", Context.MODE_PRIVATE);
        setOrientation(VERTICAL);
        setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF00A2239); bg.setCornerRadius(dp(16));
        setBackground(bg);

        LinearLayout top = new LinearLayout(c);
        top.setBaselineAligned(false);
        TextView title = new TextView(c), close = button("✕", 0xFF1B4B74, 0xFFFFFFFF);
        title.setText("Открыть в окне"); title.setTextColor(0xFFFFFFFF); title.setTextSize(20); title.setGravity(Gravity.CENTER_VERTICAL); title.setPadding(dp(4), 0, 0, 0);
        close.setContentDescription("Закрыть список");
        close.setOnClickListener(v -> host.closeMenu());
        top.addView(title, new LayoutParams(0, dp(48), 1));
        LayoutParams side = new LayoutParams(dp(48), dp(48)); side.leftMargin = dp(8);
        top.addView(close, side);
        addView(top, new LayoutParams(-1, -2));

        note = new TextView(c);
        note.setTextColor(0xFFCFE6F7); note.setTextSize(14); note.setPadding(dp(4), dp(8), dp(4), dp(4));
        note.setText("Загружаю приложения…");
        addView(note, new LayoutParams(-1, -2));

        GridView view = new GridView(c);
        view.setNumColumns(GridView.AUTO_FIT);
        view.setColumnWidth(dp(72));
        view.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        view.setVerticalSpacing(dp(6));
        view.setAdapter(grid);
        view.setOnItemClickListener((p, v, i, id) -> launch(apps.get(i)));
        addView(view, new LayoutParams(-1, 0, 1));
        new Thread(this::load).start();
    }

    private void load() {
        PackageManager pm = getContext().getPackageManager();
        List<App> found = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            if (r.activityInfo.packageName.equals(getContext().getPackageName())) continue;
            App a = new App();
            a.name = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            a.label = String.valueOf(r.loadLabel(pm));
            a.icon = r.loadIcon(pm);
            found.add(a);
        }
        List<String> recent = recent();   // недавние сверху, остальные по алфавиту
        Collator abc = Collator.getInstance();
        found.sort((x, y) -> {
            int i = recent.indexOf(x.name.flattenToString()), j = recent.indexOf(y.name.flattenToString());
            if (i != j) return i < 0 ? 1 : j < 0 ? -1 : i - j;
            return abc.compare(x.label, y.label);
        });
        post(() -> { apps.clear(); apps.addAll(found); grid.notifyDataSetChanged(); hint(); });
    }

    private List<String> recent() { return new ArrayList<>(Arrays.asList(prefs.getString("recent", "").split("\n"))); }

    private void hint() {
        if (windowsAllowed(getContext())) { note.setVisibility(GONE); return; }
        note.setText("Окна выключены в телефоне, приложения откроются на весь экран. Нажмите здесь, чтобы включить.");
        note.setOnClickListener(v -> { host.closeMenu(); getContext().startActivity(new Intent(getContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
    }

    /** Поддержка есть в прошивке или включена в параметрах разработчика. Прошивки со своими окнами могут не признаться. */
    static boolean windowsAllowed(Context c) {
        if (c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) return true;
        try { return Settings.Global.getInt(c.getContentResolver(), "enable_freeform_support", 0) == 1; }
        catch (SecurityException e) { return false; }
    }

    private void launch(App a) {
        String key = a.name.flattenToString();
        List<String> recent = recent();
        recent.remove(key); recent.add(0, key);
        prefs.edit().putString("recent", TextUtils.join("\n", recent.subList(0, Math.min(8, recent.size())))).apply();

        int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        Rect r = w > h ? new Rect(w - Math.min(w * 9 / 20, dp(380)) - dp(24), dp(32), w - dp(24), h - dp(16)) : new Rect(w / 12, h / 8, w - w / 12, h * 5 / 8);
        Bundle b = ActivityOptions.makeBasic().setLaunchBounds(r).toBundle();
        b.putInt("android.activity.windowingMode", FREEFORM);
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        host.closeMenu();
        try { getContext().startActivity(i, b); }
        catch (RuntimeException e) {   // приложение удалили или прошивка отвергла оконный режим
            try { getContext().startActivity(i); }
            catch (RuntimeException e2) { Toast.makeText(getContext(), "Не удалось открыть: " + a.label, Toast.LENGTH_LONG).show(); }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_OUTSIDE) { host.closeMenu(); return true; }
        return super.onTouchEvent(e);
    }

    private TextView button(String text, int fill, int ink) {
        TextView t = new TextView(getContext());
        t.setText(text); t.setTextColor(ink); t.setTextSize(17); t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(10));
        t.setBackground(d);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private class Grid extends BaseAdapter {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int i) { return apps.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            LinearLayout cell = (LinearLayout) old;
            if (cell == null) {
                cell = new LinearLayout(getContext());
                cell.setOrientation(VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL); cell.setPadding(dp(2), dp(6), dp(2), dp(6));
                cell.addView(new ImageView(getContext()), new LayoutParams(dp(44), dp(44)));
                TextView t = new TextView(getContext());
                t.setTextColor(0xFFFFFFFF); t.setTextSize(12); t.setGravity(Gravity.CENTER); t.setLines(2); t.setEllipsize(TextUtils.TruncateAt.END);
                cell.addView(t, new LayoutParams(-1, -2));
            }
            App a = apps.get(i);
            ((ImageView) cell.getChildAt(0)).setImageDrawable(a.icon);
            ((TextView) cell.getChildAt(1)).setText(a.label);
            return cell;
        }
    }
}
