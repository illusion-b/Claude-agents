package app.schoolwidget;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

/**
 * The browser inside the app: a Custom Tab of the person's own browser, which keeps their sign-ins.
 * A browser that has no such tabs opens the page in the usual way, without our button.
 */
final class Browser {
    static final String GEMINI = "https://gemini.google.com/app";
    private static final String EXTRA = "android.support.customtabs.extra.";
    private static final String ACTION = "android.support.customtabs.customaction.";

    private Browser() {}

    /** Gemini, with a button that saves the page then open as the subject's book. */
    static void findBook(Activity a, String subject) {
        open(a, GEMINI, "Сохранить как учебник", "+",
                new Intent(a, BookActivity.class).putExtra("subject", subject), 10);
    }

    /** A book, with a button that asks Gemini about the homework. */
    static void openBook(Activity a, String url, Store.Task task) {
        open(a, url, "Спросить ИИ", "ИИ", new Intent(a, TapActivity.class).putExtra("id", task.id).putExtra("ask", true), 11);
    }

    /** Gemini's page takes no question from outside, so the question waits to be pasted. */
    static void ask(Activity a, String question) {
        if (question != null) {
            a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Вопрос", question));
            Toast.makeText(a.getApplicationContext(), "Вопрос скопирован, вставь его", Toast.LENGTH_LONG).show();
        }
        open(a, GEMINI, null, null, null, 0);
    }

    static boolean isGemini(String url) { return "gemini.google.com".equalsIgnoreCase(Uri.parse(url).getHost()); }

    private static void open(Activity a, String url, String label, String sign, Intent button, int code) {
        Bundle extras = new Bundle();
        // This key, even with no session in it, is what asks for a Custom Tab.
        extras.putBinder(EXTRA + "SESSION", null);
        extras.putInt(EXTRA + "TOOLBAR_COLOR", 0xFF1660C8);
        if (button != null) {
            // The browser adds the address of the open page, so this one has to be mutable.
            PendingIntent p = PendingIntent.getActivity(a, code, button.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 1 << 25 : 0));
            Bundle b = new Bundle();
            b.putParcelable(ACTION + "ICON", icon(sign, a.getResources().getDisplayMetrics().density));
            b.putString(ACTION + "DESCRIPTION", label);
            b.putParcelable(ACTION + "PENDING_INTENT", p);
            extras.putBundle(EXTRA + "ACTION_BUTTON_BUNDLE", b);
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).putExtras(extras)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(a.getApplicationContext(), "Не нашёл браузер", Toast.LENGTH_LONG).show();
        }
    }

    private static Bitmap icon(String sign, float density) {
        int size = Math.round(24 * density);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setFakeBoldText(true);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size * (sign.length() == 1 ? 1.1f : 0.75f));
        new Canvas(b).drawText(sign, size / 2f, size / 2f - (p.ascent() + p.descent()) / 2, p);
        return b;
    }
}
