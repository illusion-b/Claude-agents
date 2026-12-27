package app.schoolwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Picks one color: ready ones to tap, and sliders for any other. */
final class ColorDialog {
    private static final int[] READY = {0xFFFFFFFF, 0xFFD5DADF, 0xFF6B7278, 0xFF1C1D1F, 0xFF000000, 0xFFB6E84A,
        0xFF2E9E4F, 0xFF4CC3F0, 0xFF1F5FD0, 0xFF7A3FD0, 0xFFF06AA8, 0xFFD22F2F, 0xFFF27A1A, 0xFFF5CB2E};
    private static final String[] NAMES = {"Красный", "Зелёный", "Синий", "Непрозрачность"};

    private ColorDialog() {}

    static AlertDialog show(final Activity a, final Store store, final Store.Part part, final Runnable changed) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * d);
        box.setPadding(pad, pad / 2, pad, 0);

        final int start = store.color(part);
        final GradientDrawable sample = round(start, d);
        View preview = new View(a);
        preview.setBackground(sample);
        box.addView(preview, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.round(44 * d)));

        final SeekBar[] bars = new SeekBar[part.seeThrough ? 4 : 3];
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(a);
            for (int i = row * 7; i < row * 7 + 7; i++) {
                final int color = READY[i];
                View v = new View(a);
                v.setBackground(round(color, d));
                v.setContentDescription(String.format("#%06X", color & 0xFFFFFF));
                v.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View x) { set(bars, color); }
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Math.round(34 * d), 1);
                p.setMargins(Math.round(2 * d), Math.round(6 * d), Math.round(2 * d), 0);
                line.addView(v, p);
            }
            box.addView(line);
        }
        for (int i = 0; i < bars.length; i++) {
            TextView t = new TextView(a);
            t.setText(NAMES[i]);
            t.setPadding(0, Math.round(10 * d), 0, 0);
            box.addView(t);
            bars[i] = new SeekBar(a);
            bars[i].setMax(255);
            bars[i].setContentDescription(NAMES[i]);
            box.addView(bars[i]);
        }
        set(bars, start);
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) { sample.setColor(get(bars)); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        };
        for (SeekBar b : bars) b.setOnSeekBarChangeListener(l);

        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        return new AlertDialog.Builder(a).setTitle(part.label).setView(scroll)
                .setPositiveButton("Готово", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        store.setColor(part, get(bars));
                        changed.run();
                    }
                })
                .setNeutralButton("Сбросить", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface x, int w) {
                        store.resetColor(part);
                        changed.run();
                    }
                })
                .setNegativeButton("Отмена", null).show();
    }

    /** A ready color is opaque; without this, one tapped after "no background" would stay invisible. */
    private static void set(SeekBar[] b, int color) {
        b[0].setProgress(Color.red(color));
        b[1].setProgress(Color.green(color));
        b[2].setProgress(Color.blue(color));
        if (b.length > 3) b[3].setProgress(Color.alpha(color));
    }

    private static int get(SeekBar[] b) {
        return Color.argb(b.length > 3 ? b[3].getProgress() : 255, b[0].getProgress(), b[1].getProgress(), b[2].getProgress());
    }

    static GradientDrawable round(int color, float density) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(8 * density);
        g.setStroke(Math.max(1, Math.round(density)), 0xFF8A9097);
        return g;
    }
}
