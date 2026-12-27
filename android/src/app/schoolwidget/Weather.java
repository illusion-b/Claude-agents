package app.schoolwidget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Weather in Manas (formerly Jalal-Abad) from Open-Meteo, which needs no key. */
public class Weather extends JobService {
    private static final String URL = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=40.93&longitude=73.00&current=temperature_2m,weather_code,is_day";
    private static final int JOB = 1;
    private static final long MINUTE = 60 * 1000;
    private static final long FRESH = 30 * MINUTE;
    private static final long OLD = 180 * MINUTE;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("weather", MODE_PRIVATE); }

    /** Asks the system to load the weather once there is a network, if what we have is not fresh. */
    static void ensure(Context c) {
        long age = System.currentTimeMillis() - prefs(c).getLong("at", 0);
        if (age >= 0 && age < FRESH) return;
        JobScheduler s = c.getSystemService(JobScheduler.class);
        for (JobInfo j : s.getAllPendingJobs()) if (j.getId() == JOB) return;
        s.schedule(new JobInfo.Builder(JOB, new ComponentName(c, Weather.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    @Override public boolean onStartJob(final JobParameters p) {
        new Thread() {
            @Override public void run() {
                boolean ok = false;
                try {
                    save(Weather.this, load(), System.currentTimeMillis());
                    ok = true;
                } catch (IOException e) {
                    android.util.Log.w("Weather", e);
                } catch (JSONException e) {
                    android.util.Log.w("Weather", e);
                }
                if (ok) DiaryWidget.refresh(Weather.this);
                jobFinished(p, !ok);
            }
        }.start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }

    private static String load() throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(URL).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(15000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            InputStream in = h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            h.disconnect();
        }
    }

    static void save(Context c, String json, long at) throws JSONException {
        JSONObject now = new JSONObject(json).getJSONObject("current");
        prefs(c).edit().putInt("degrees", (int) Math.round(now.getDouble("temperature_2m")))
                .putInt("code", now.getInt("weather_code")).putBoolean("day", now.getInt("is_day") == 1)
                .putLong("at", at).commit();
    }

    /** "☀️ +5°", or an empty string before the first load. */
    static String degrees(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("at")) return "";
        int d = p.getInt("degrees", 0);
        return icon(p.getInt("code", 0), p.getBoolean("day", true)) + " " + (d > 0 ? "+" + d : d < 0 ? "−" + -d : "0") + "°";
    }

    /** What the sky is like; for old data, when it was loaded. */
    static String sky(Context c, long now) {
        SharedPreferences p = prefs(c);
        if (!p.contains("at")) return "Погода…";
        long at = p.getLong("at", 0);
        if (now - at > OLD) return "данные " + new SimpleDateFormat("d.MM HH:mm", Locale.ROOT).format(new Date(at));
        return words(p.getInt("code", 0));
    }

    // WMO weather codes, as Open-Meteo documents them.
    private static String icon(int code, boolean day) {
        if (code <= 1) return day ? "☀️" : "🌙";
        if (code == 2) return day ? "⛅" : "☁️";
        if (code == 3) return "☁️";
        if (code <= 48) return "🌫️";
        if (code >= 95) return "⛈️";
        return snow(code) ? "❄️" : "🌧️";
    }

    private static String words(int code) {
        if (code <= 1) return "Ясно";
        if (code == 2) return "Облачно";
        if (code == 3) return "Пасмурно";
        if (code <= 48) return "Туман";
        if (code >= 95) return "Гроза";
        if (snow(code)) return "Снег";
        return code <= 57 ? "Морось" : code >= 80 ? "Ливень" : "Дождь";
    }

    private static boolean snow(int code) { return code >= 71 && code <= 77 || code == 85 || code == 86; }
}
