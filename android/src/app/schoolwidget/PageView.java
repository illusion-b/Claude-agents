package app.schoolwidget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Shows one page of a book as wide as the screen. Two fingers or a double tap make it larger, a swipe turns it. */
final class PageView extends View {
    /** A book that can draw its pages. Only one thread may use it. */
    interface Book {
        int pages();
        /** The page's width and height, in points. */
        int[] size(int page) throws Exception;
        /** Draws the page, whose points the matrix turns into the picture's pixels. */
        void draw(int page, Bitmap into, Matrix matrix) throws Exception;
        void close();
    }

    interface Listener {
        void shown(int page, boolean wide);
        void turn(int by);
        void failed();
    }

    private static final int GROUND = 0xFF2B2D30;
    private static final float MOST = 6;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final HandlerThread thread = new HandlerThread("pages");
    private final Handler worker;
    private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix matrix = new Matrix();
    private final ScaleGestureDetector pinch;
    private final GestureDetector gestures;
    private final Book book;
    private final Listener listener;

    private int page = -1;
    /** The page's size in points, or zeros while it is not known. */
    private int pageWidth, pageHeight;
    /** Pixels in a point, and where the page's corner is. */
    private float scale, x, y;
    private Shot whole, sharp;
    /** Raised with each change, so that a picture made for an earlier page or place is told from a new one. */
    private volatile int pageTurn, move;

    /** A picture of the view as it was at a certain place. */
    private static final class Shot {
        final Bitmap picture;
        final float scale, x, y;
        Shot(Bitmap picture, float scale, float x, float y) {
            this.picture = picture;
            this.scale = scale;
            this.x = x;
            this.y = y;
        }
    }

    private final Runnable redraw = new Runnable() {
        @Override public void run() { render(); }
    };

    PageView(Context c, Book book, Listener listener) {
        super(c);
        this.book = book;
        this.listener = listener;
        thread.start();
        worker = new Handler(thread.getLooper());
        try {
            // A phone that darkens apps by itself would turn the pages into negatives.
            View.class.getMethod("setForceDarkAllowed", boolean.class).invoke(this, false);
        } catch (ReflectiveOperationException e) {
            // Before Android 10 there is no such thing.
        }
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                zoom(scale * d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                x -= dx;
                y -= dy;
                moved();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                zoom(enlarged() ? fit() : fit() * 2.5f, e.getX(), e.getY());
                return true;
            }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (enlarged() || Math.abs(vx) < 2 * Math.abs(vy)) return false;
                PageView.this.listener.turn(vx < 0 ? 1 : -1);
                return true;
            }
        });
    }

    void show(final int number) {
        page = number;
        pageWidth = 0;
        whole = sharp = null;
        final int turn = ++pageTurn;
        invalidate();
        worker.post(new Runnable() {
            @Override public void run() {
                try {
                    final int[] size = book.size(number);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (turn != pageTurn) return;
                            pageWidth = size[0];
                            pageHeight = size[1];
                            place();
                            listener.shown(number, size[0] > size[1]);
                        }
                    });
                } catch (Exception e) {
                    fail();
                }
            }
        });
    }

    void close() {
        pageTurn++;
        ui.removeCallbacksAndMessages(null);
        worker.removeCallbacksAndMessages(null);
        worker.post(new Runnable() {
            @Override public void run() { book.close(); }
        });
        thread.quitSafely();
    }

    private float fit() { return (float) getWidth() / pageWidth; }

    private boolean enlarged() { return pageWidth > 0 && scale > fit() * 1.05f; }

    /** Puts the page at its first place: as wide as the view, and at the top. */
    private void place() {
        if (pageWidth == 0 || getWidth() == 0) return;
        whole = sharp = null;
        scale = fit();
        x = y = 0;
        clamp();
        render();
    }

    private void zoom(float to, float aroundX, float aroundY) {
        if (pageWidth == 0) return;
        to = Math.max(fit(), Math.min(fit() * MOST, to));
        x = aroundX - (aroundX - x) * to / scale;
        y = aroundY - (aroundY - y) * to / scale;
        scale = to;
        moved();
    }

    private void moved() {
        if (pageWidth == 0) return;
        clamp();
        invalidate();
        // A sharp picture is worth making once the finger rests.
        ui.removeCallbacks(redraw);
        ui.postDelayed(redraw, 120);
    }

    private void clamp() {
        x = within(x, getWidth(), pageWidth * scale);
        y = within(y, getHeight(), pageHeight * scale);
    }

    private static float within(float at, float room, float size) {
        return size <= room ? (room - size) / 2 : Math.max(room - size, Math.min(0, at));
    }

    private void render() {
        if (pageWidth == 0 || getWidth() == 0 || getHeight() == 0) return;
        final int turn = pageTurn, place = ++move, number = page, w = getWidth(), h = getHeight();
        final float s = scale, left = x, top = y, right = x + pageWidth * s, bottom = y + pageHeight * s;
        final boolean first = whole == null;
        worker.post(new Runnable() {
            @Override public void run() {
                // The first picture of a page is always made: it is what shows while the page moves.
                if (turn != pageTurn || (!first && place != move)) return;
                try {
                    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Paint white = new Paint();
                    white.setColor(Color.WHITE);
                    new Canvas(b).drawRect(left, top, right, bottom, white);
                    Matrix m = new Matrix();
                    m.setScale(s, s);
                    m.postTranslate(left, top);
                    book.draw(number, b, m);
                    final Shot shot = new Shot(b, s, left, top);
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (turn != pageTurn) return;
                            if (first) whole = shot;
                            else if (place == move) sharp = shot;
                            invalidate();
                        }
                    });
                } catch (Exception e) {
                    fail();
                } catch (OutOfMemoryError e) {
                    // The page stays as it is, only less sharp.
                    if (first) fail();
                }
            }
        });
    }

    private void fail() {
        ui.post(new Runnable() {
            @Override public void run() { listener.failed(); }
        });
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        pageTurn++;
        if (page >= 0) show(page);
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(GROUND);
        draw(c, whole);
        draw(c, sharp);
    }

    private void draw(Canvas c, Shot s) {
        if (s == null) return;
        float by = scale / s.scale;
        matrix.setScale(by, by);
        matrix.postTranslate(x - s.x * by, y - s.y * by);
        c.drawBitmap(s.picture, matrix, smooth);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        if (!pinch.isInProgress() && e.getPointerCount() == 1) gestures.onTouchEvent(e);
        else {
            MotionEvent stop = MotionEvent.obtain(e);
            stop.setAction(MotionEvent.ACTION_CANCEL);
            gestures.onTouchEvent(stop);
            stop.recycle();
        }
        return true;
    }
}
