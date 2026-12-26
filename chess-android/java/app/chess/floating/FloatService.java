package app.chess.floating;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Держит поверх всех программ кружок и окно с доской. Окна не забирают фокус, игра под ними не встаёт на паузу. */
public class FloatService extends Service {
    static volatile boolean running;
    private static final String STOP = "stop", HOST = "appassets.androidplatform.net", PAGE = "https://" + HOST + "/chess.html";   // адрес зарезервирован Android для файлов приложения
    private WindowManager wm;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private ImageView bubble;
    private Panel panel;
    private WebView web;
    private AppMenu menu;
    private final EdgeHandle[] edges = new EdgeHandle[2];
    private final WindowManager.LayoutParams[] edgeAt = new WindowManager.LayoutParams[2];
    private WindowManager.LayoutParams bubbleAt, panelAt;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        foreground();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        if (bubble == null) { addBubble(); addEdge(0); addEdge(1); }
        handles(menu == null && (panel == null || panel.getVisibility() != View.VISIBLE));
        running = true;
        return START_STICKY;
    }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("place", MODE_PRIVATE);
    }

    private void foreground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("float", "Кружок поверх игры", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, FloatService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "float").setSmallIcon(R.drawable.note).setContentTitle("Окна поверх игры").setContentText("Проведите от левого или правого края, чтобы выбрать приложение")
            .setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null, "Убрать", stop).build()).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    private WindowManager.LayoutParams params(int w, int h, String title) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.setTitle(title);
        if (Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private Point screen() { Point s = new Point(); wm.getDefaultDisplay().getRealSize(s); return s; }
    private String side() { Point s = screen(); return s.x > s.y ? "land" : "port"; }   // место помнится отдельно для каждого положения экрана
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(v, Math.max(lo, hi))); }

    // КРУЖОК
    @SuppressLint("ClickableViewAccessibility")
    private void addBubble() {
        bubble = new ImageView(this);
        bubble.setImageResource(R.drawable.icon);
        bubble.setContentDescription("Открыть список приложений");
        bubble.setAlpha(0.85f);
        bubbleAt = params(dp(52), dp(52), "Шахматы, кружок");
        placeBubble();
        bubble.setOnClickListener(v -> ui.post(() -> openMenu(0)));   // первый запуск WebView не держит обработку касания
        final int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float x, y; int px, py; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: x = e.getRawX(); y = e.getRawY(); px = bubbleAt.x; py = bubbleAt.y; moved = false; break;
                    case MotionEvent.ACTION_MOVE:
                        if (!moved && Math.hypot(e.getRawX() - x, e.getRawY() - y) < slop) break;
                        moved = true;
                        Point s = screen();
                        bubbleAt.x = clamp(px + Math.round(e.getRawX() - x), 0, s.x - bubbleAt.width);
                        bubbleAt.y = clamp(py + Math.round(e.getRawY() - y), 0, s.y - bubbleAt.height);
                        wm.updateViewLayout(bubble, bubbleAt); break;
                    case MotionEvent.ACTION_UP:
                        if (moved) prefs.edit().putInt(side() + "bx", bubbleAt.x).putInt(side() + "by", bubbleAt.y).apply(); else v.performClick();
                }
                return true;
            }
        });
        wm.addView(bubble, bubbleAt);
    }

    private void placeBubble() {
        Point s = screen();
        bubbleAt.x = clamp(prefs.getInt(side() + "bx", s.x - bubbleAt.width - dp(8)), 0, s.x - bubbleAt.width);
        bubbleAt.y = clamp(prefs.getInt(side() + "by", s.y / 4), 0, s.y - bubbleAt.height);
    }

    /** Показать или спрятать всё, что открывает список. Кружок можно выключить совсем, полоски остаются. */
    private void handles(boolean on) {
        if (bubble != null) bubble.setVisibility(on && prefs.getBoolean("bubble", true) ? View.VISIBLE : View.GONE);
        for (EdgeHandle h : edges) if (h != null) h.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    // БОКОВЫЕ ПОЛОСКИ
    private void addEdge(int i) {
        edgeAt[i] = params(dp(18), dp(130), "Полоска " + (i == 0 ? "слева" : "справа"));
        placeEdge(i);
        edges[i] = new EdgeHandle(this, i == 0, new EdgeHandle.Host() {
            int from = -1;
            @Override public void swipe(boolean left) { ui.post(() -> openMenu(left ? -1 : 1)); }
            @Override public void shift(int dy, boolean end) {
                if (from < 0) from = edgeAt[i].y;
                edgeAt[i].y = clamp(from + dy, 0, screen().y - edgeAt[i].height);
                wm.updateViewLayout(edges[i], edgeAt[i]);
                if (end) { from = -1; prefs.edit().putInt(side() + "edge" + i, edgeAt[i].y).apply(); }
            }
        });
        wm.addView(edges[i], edgeAt[i]);
    }

    private void placeEdge(int i) {
        Point s = screen();
        edgeAt[i].x = i == 0 ? 0 : s.x - edgeAt[i].width;
        edgeAt[i].y = clamp(prefs.getInt(side() + "edge" + i, (s.y - edgeAt[i].height) / 2), 0, s.y - edgeAt[i].height);
    }

    // СПИСОК ПРИЛОЖЕНИЙ
    // side: -1 от левого края, 1 от правого, 0 рядом с кружком
    private void openMenu(int side) {
        if (menu != null) return;
        Point s = screen();
        WindowManager.LayoutParams p = params(Math.min(s.x - dp(24), dp(340)), Math.min(s.y - dp(32), dp(460)), "Список приложений");
        p.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        p.x = side < 0 ? dp(8) : side > 0 ? s.x - p.width - dp(8) : clamp(bubbleAt.x + bubbleAt.width / 2 - p.width / 2, dp(12), s.x - p.width - dp(12));
        p.y = side != 0 ? (s.y - p.height) / 2 : clamp(bubbleAt.y - dp(40), dp(16), s.y - p.height - dp(16));
        menu = new AppMenu(this, new AppMenu.Host() {
            @Override public void chess() { closeMenu(); open(); }
            @Override public void closeMenu() { FloatService.this.closeMenu(); }
        });
        handles(false);
        wm.addView(menu, p);
    }

    private void closeMenu() {
        if (menu == null) return;
        wm.removeView(menu);
        menu = null;
        handles(true);
    }

    // ОКНО С ДОСКОЙ
    private void open() {
        if (panel == null && !build()) return;
        handles(false);
        panel.setVisibility(View.VISIBLE);
        web.onResume();
        placePanel();
        wm.updateViewLayout(panel, panelAt);
    }

    private void close() {
        if (panel == null) return;
        panel.setVisibility(View.GONE);
        web.onPause();
        handles(true);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private boolean build() {
        try { web = new WebView(this); }
        catch (Exception e) { android.widget.Toast.makeText(this, "Не удалось открыть доску: обновите Android System WebView", android.widget.Toast.LENGTH_LONG).show(); return false; }
        web.setBackgroundColor(0);   // прозрачностью управляет страница
        web.setVerticalScrollBarEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setLongClickable(true);
        web.setOnLongClickListener(v -> true);
        web.setHapticFeedbackEnabled(false);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "FloatApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) {
                if (!HOST.equals(q.getUrl().getHost())) return null;
                try { return new WebResourceResponse("text/html", "utf-8", getAssets().open(q.getUrl().getLastPathSegment())); }
                catch (IOException | NullPointerException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0])); }
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { drop(); return true; }   // не хватило памяти: партия сохранена, окно откроется заново
        });
        panel = new Panel(this);
        panel.addView(web, new FrameLayout.LayoutParams(-1, -1));
        panel.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14)); } });
        panel.setClipToOutline(true);
        panelAt = params(dp(320), dp(466), "Шахматы, доска");
        placePanel();
        wm.addView(panel, panelAt);
        web.loadUrl(PAGE);
        return true;
    }

    private void drop() {
        if (panel == null) return;
        wm.removeView(panel);
        panel.removeAllViews();
        web.destroy();
        web = null; panel = null;
        handles(true);
    }

    private void placePanel() {
        Point s = screen(); boolean land = s.x > s.y;
        int h = land ? Math.min(s.y - dp(16), dp(330)) : Math.min(s.y - dp(80), dp(466)), w = land ? h + dp(132) : Math.min(s.x - dp(16), h - dp(146));
        panelAt.width = clamp(prefs.getInt(side() + "w", w), dp(270), s.x);
        panelAt.height = clamp(prefs.getInt(side() + "h", h), dp(260), s.y);
        panelAt.x = clamp(prefs.getInt(side() + "x", (s.x - w) / 2), 0, s.x - panelAt.width);
        panelAt.y = clamp(prefs.getInt(side() + "y", land ? dp(8) : dp(60)), 0, s.y - panelAt.height);
    }

    /** Страница сообщает, что палец лёг на заголовок или на угол. Дальше окно ведёт Panel по координатам экрана. */
    private class Bridge {
        @JavascriptInterface public void grab(boolean size) { ui.post(() -> { if (panel != null) panel.grab(size); }); }
        @JavascriptInterface public void hide() { ui.post(FloatService.this::close); }
    }

    private class Panel extends FrameLayout {
        private int mode;   // 0 нет, 1 двигаем, 2 тянем за угол
        private boolean down;
        private float x, y, lastX, lastY;
        private int px, py, pw, ph;
        Panel(Context c) { super(c); }

        void grab(boolean size) { if (!down) return; mode = size ? 2 : 1; x = lastX; y = lastY; px = panelAt.x; py = panelAt.y; pw = panelAt.width; ph = panelAt.height; }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            lastX = e.getRawX(); lastY = e.getRawY();
            if (a == MotionEvent.ACTION_DOWN) { down = true; mode = 0; }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                down = false;
                if (mode != 0) {
                    mode = 0;
                    String s = side();
                    prefs.edit().putInt(s + "x", panelAt.x).putInt(s + "y", panelAt.y).putInt(s + "w", panelAt.width).putInt(s + "h", panelAt.height).apply();
                    MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(c); c.recycle();
                    return true;
                }
            }
            if (mode == 0 || a != MotionEvent.ACTION_MOVE) return super.dispatchTouchEvent(e);
            Point s = screen(); int dx = Math.round(lastX - x), dy = Math.round(lastY - y);
            if (mode == 1) { panelAt.x = clamp(px + dx, 0, s.x - pw); panelAt.y = clamp(py + dy, 0, s.y - ph); }
            else { panelAt.width = clamp(pw + dx, dp(270), s.x - px); panelAt.height = clamp(ph + dy, dp(260), s.y - py); }
            wm.updateViewLayout(this, panelAt);
            return true;
        }
    }

    // Телефон повернули: у каждого положения своё место
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        closeMenu();
        if (bubble != null) { placeBubble(); wm.updateViewLayout(bubble, bubbleAt); }
        for (int i = 0; i < 2; i++) if (edges[i] != null) { placeEdge(i); wm.updateViewLayout(edges[i], edgeAt[i]); }
        if (panel != null) { placePanel(); wm.updateViewLayout(panel, panelAt); }
    }

    @Override public void onDestroy() {
        running = false;
        closeMenu();
        drop();
        if (bubble != null) { wm.removeView(bubble); bubble = null; }
        for (int i = 0; i < 2; i++) if (edges[i] != null) { wm.removeView(edges[i]); edges[i] = null; }
        super.onDestroy();
    }
}
