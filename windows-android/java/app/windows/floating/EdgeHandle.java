package app.windows.floating;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import java.util.Collections;

/** Тонкая полоска у края экрана. Свайп к середине открывает список, движение вверх-вниз переставляет полоску. */
@SuppressLint("ViewConstructor")
class EdgeHandle extends View {
    interface Host { void swipe(boolean left); void shift(int dy, boolean end); }

    final boolean left;
    private final Host host;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int slop;
    private float x, y;
    private int mode;   // 0 ждём, 1 переставляем, 2 уже открыли

    EdgeHandle(Context c, boolean left, Host host) {
        super(c);
        this.left = left; this.host = host;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setContentDescription("Список приложений");
        setOnClickListener(v -> host.swipe(left));   // для экранного диктора
    }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, w = 4 * d, x0 = left ? 2 * d : getWidth() - w - 2 * d;
        paint.setColor(0x998FD3FF);
        c.drawRoundRect(x0, 0, x0 + w, getHeight(), w, w, paint);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        // Просим систему не считать свайп по полоске жестом «Назад»
        if (Build.VERSION.SDK_INT >= 29) setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, r - l, b - t)));
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        float dx = e.getRawX() - x, dy = e.getRawY() - y;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: x = e.getRawX(); y = e.getRawY(); mode = 0; break;
            case MotionEvent.ACTION_MOVE: move(dx, dy); break;
            case MotionEvent.ACTION_UP:   // под нагрузкой промежуточных движений может не быть вовсе
                move(dx, dy);
                if (mode == 1) host.shift(Math.round(dy), true);
                break;
            case MotionEvent.ACTION_CANCEL: if (mode == 1) host.shift(Math.round(dy), true);
        }
        return true;
    }

    private void move(float dx, float dy) {
        if (mode == 0 && (left ? dx : -dx) > slop && Math.abs(dx) > Math.abs(dy)) { mode = 2; host.swipe(left); }
        else if (mode == 0 && Math.abs(dy) > slop * 2 && Math.abs(dy) > Math.abs(dx)) mode = 1;
        if (mode == 1) host.shift(Math.round(dy), false);
    }
}
