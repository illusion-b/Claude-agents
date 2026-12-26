package app.windows.floating;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/** Держит у краёв экрана две полоски. Свайп от любой открывает список приложений. */
public class EdgeService extends Service {
    static volatile boolean running;
    private static final String STOP = "stop";
    private WindowManager wm;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final EdgeHandle[] edges = new EdgeHandle[2];
    private final WindowManager.LayoutParams[] edgeAt = new WindowManager.LayoutParams[2];
    private AppMenu menu;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("place", MODE_PRIVATE);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        foreground();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        for (int k = 0; k < 2; k++) if (edges[k] == null) addEdge(k);
        running = true;
        return START_STICKY;
    }

    private void foreground() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("edge", "Полоски у краёв", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, EdgeService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "edge").setSmallIcon(R.drawable.note).setContentTitle("Приложения в окнах").setContentText("Проведите от края экрана, чтобы выбрать приложение")
            .setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null, "Выключить", stop).build()).build();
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

    private void addEdge(int i) {
        edgeAt[i] = params(dp(18), dp(130), "Полоска " + (i == 0 ? "слева" : "справа"));
        placeEdge(i);
        edges[i] = new EdgeHandle(this, i == 0, new EdgeHandle.Host() {
            int from = -1;
            @Override public void swipe(boolean left) { ui.post(() -> openMenu(left)); }
            @Override public void shift(int dy, boolean end) {
                if (from < 0) from = edgeAt[i].y;
                edgeAt[i].y = clamp(from + dy, 0, screen().y - edgeAt[i].height);
                wm.updateViewLayout(edges[i], edgeAt[i]);
                if (end) { from = -1; prefs.edit().putInt(side() + i, edgeAt[i].y).apply(); }
            }
        });
        wm.addView(edges[i], edgeAt[i]);
    }

    private void placeEdge(int i) {
        Point s = screen();
        edgeAt[i].x = i == 0 ? 0 : s.x - edgeAt[i].width;
        edgeAt[i].y = clamp(prefs.getInt(side() + i, (s.y - edgeAt[i].height) / 2), 0, s.y - edgeAt[i].height);
    }

    private void handles(int visibility) { for (View h : edges) if (h != null) h.setVisibility(visibility); }

    private void openMenu(boolean left) {
        if (menu != null || !running) return;
        Point s = screen();
        WindowManager.LayoutParams p = params(Math.min(s.x - dp(24), dp(340)), Math.min(s.y - dp(32), dp(460)), "Список приложений");
        p.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        p.x = left ? dp(8) : s.x - p.width - dp(8);
        p.y = (s.y - p.height) / 2;
        menu = new AppMenu(this, this::closeMenu);
        handles(View.GONE);
        wm.addView(menu, p);
    }

    private void closeMenu() {
        if (menu == null) return;
        wm.removeView(menu);
        menu = null;
        handles(View.VISIBLE);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        closeMenu();
        for (int i = 0; i < 2; i++) if (edges[i] != null) { placeEdge(i); wm.updateViewLayout(edges[i], edgeAt[i]); }
    }

    @Override public void onDestroy() {
        running = false;
        closeMenu();
        for (int i = 0; i < 2; i++) if (edges[i] != null) { wm.removeView(edges[i]); edges[i] = null; }
        super.onDestroy();
    }
}
