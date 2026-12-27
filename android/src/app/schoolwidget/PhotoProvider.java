package app.schoolwidget;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Lends one file, the photo of a book's first page, to the camera and to the app it is sent to. */
public class PhotoProvider extends ContentProvider {
    static final Uri PHOTO = Uri.parse("content://app.schoolwidget.photo/book.jpg");

    static File file(Context c) { return new File(c.getCacheDir(), "book.jpg"); }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!PHOTO.equals(uri)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.parseMode(mode));
    }

    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        String[] all = {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor m = new MatrixCursor(columns == null ? all : columns);
        MatrixCursor.RowBuilder row = m.newRow();
        for (String c : m.getColumnNames()) {
            row.add(OpenableColumns.DISPLAY_NAME.equals(c) ? "book.jpg"
                    : OpenableColumns.SIZE.equals(c) ? (Object) file(getContext()).length() : null);
        }
        return m;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "image/jpeg"; }
    @Override public Uri insert(Uri uri, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String w, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String w, String[] a) { throw new UnsupportedOperationException(); }
}
