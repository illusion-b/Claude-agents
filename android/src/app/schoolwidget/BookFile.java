package app.schoolwidget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

/** A book that is a file on the phone. It is kept as the file's address with its name after a "#". */
final class BookFile {
    private BookFile() {}

    static boolean is(String book) { return book.startsWith("content://"); }

    /** Lets the app read the picked file from now on, and gives what to keep for it; null if the phone does not allow that. */
    static String keep(Context c, Uri file) {
        try {
            c.getContentResolver().takePersistableUriPermission(file, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException e) {
            return null;
        }
        String name = nameNow(c, file);
        return file.buildUpon().fragment(null).build() + "#" + Uri.encode(name == null || name.isEmpty() ? "Файл" : name);
    }

    static String name(String book) {
        String name = Uri.parse(book).getFragment();
        return name == null ? "Файл" : name;
    }

    static Uri address(String book) { return Uri.parse(book).buildUpon().fragment(null).build(); }

    /** Opens a PDF in the app's own reader at the homework's page, and any other file in the phone's app for it. */
    static void open(Activity a, String book, Store.Task task) {
        Uri file = address(book);
        if (nameNow(a, file) != null && "application/pdf".equals(type(a, file, name(book)))) {
            a.startActivity(new Intent(a, ReaderActivity.class).putExtra("book", book).putExtra("id", task.id)
                    .putExtra("page", Pages.filePage(book, task.text)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } else {
            openElsewhere(a, book);
        }
    }

    static void openElsewhere(Activity a, String book) {
        Uri file = address(book);
        if (nameNow(a, file) == null) {
            say(a, "Файл не найден: его удалили или перенесли. Прикрепи его заново.");
            return;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(file, type(a, file, name(book)))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            say(a, "На телефоне нет приложения для таких файлов: " + name(book));
        }
    }

    /** The file's name as the phone gives it now, or null if there is no such file any more. */
    private static String nameNow(Context c, Uri file) {
        try (Cursor found = c.getContentResolver().query(file, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (found == null || !found.moveToFirst()) return null;
            String name = found.getString(0);
            return name == null ? "" : name;
        } catch (RuntimeException e) {
            // Storage apps report a file that is gone, or that may not be read, in different ways.
            return null;
        }
    }

    private static String type(Context c, Uri file, String name) {
        String type = c.getContentResolver().getType(file);
        if (type != null && !type.equals("application/octet-stream")) return type;
        String end = name.substring(name.lastIndexOf('.') + 1).toLowerCase();
        if (end.equals("pdf")) return "application/pdf";
        if (end.equals("djvu") || end.equals("djv")) return "image/vnd.djvu";
        if (end.equals("epub")) return "application/epub+zip";
        String known = MimeTypeMap.getSingleton().getMimeTypeFromExtension(end);
        return known != null ? known : "*/*";
    }

    private static void say(Activity a, String s) { Toast.makeText(a.getApplicationContext(), s, Toast.LENGTH_LONG).show(); }
}
