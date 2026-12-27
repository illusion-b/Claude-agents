package app.schoolwidget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Loads the schedule and homework about once an hour, while the person is signed in. */
public class DiarySync extends JobService {
    private static final int JOB = 2;
    private static final long FRESH = 60 * 60 * 1000;

    static void ensure(Context c) {
        if (!new Account(c).exists()) return;
        long age = System.currentTimeMillis() - new Store(c).syncedAt();
        if (age >= 0 && age < FRESH) return;
        JobScheduler s = c.getSystemService(JobScheduler.class);
        for (JobInfo j : s.getAllPendingJobs()) if (j.getId() == JOB) return;
        s.schedule(new JobInfo.Builder(JOB, new ComponentName(c, DiarySync.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    /** Loads last, this and next week. Signs in again when the token has run out, once. */
    static synchronized int sync(Context c, Calendar today)
            throws IOException, JSONException, GeneralSecurityException, Diary.AuthException {
        Account account = new Account(c);
        if (!account.exists()) return 0;
        Calendar from = Plan.plus(today, -Plan.weekday(today) - 7);
        List<JSONObject> lessons;
        try {
            lessons = load(account.get("token"), from);
        } catch (Diary.AuthException expired) {
            String token;
            try {
                token = Diary.login(account.get("user"), account.get("password"));
            } catch (Diary.AuthException refused) {
                // Never repeat a refused password: that could lock the account.
                account.clear();
                throw refused;
            }
            account.saveToken(token);
            lessons = load(token, from);
        }
        Store store = new Store(c);
        store.setDiaryDays(Diary.days(lessons));
        List<Store.Task> tasks = Diary.homework(lessons, store.week());
        store.replaceRemote(tasks, Plan.key(from), Plan.key(Plan.plus(from, 20)));
        return tasks.size();
    }

    private static List<JSONObject> load(String token, Calendar from)
            throws IOException, JSONException, Diary.AuthException {
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (int w = 0; w < 3; w++) out.addAll(Diary.week(token, Plan.plus(from, 7 * w)));
        return out;
    }

    @Override public boolean onStartJob(final JobParameters p) {
        new Thread() {
            @Override public void run() {
                boolean again = false;
                try {
                    sync(DiarySync.this, Calendar.getInstance());
                    DiaryWidget.refresh(DiarySync.this);
                } catch (Diary.AuthException e) {
                    android.util.Log.w("DiarySync", "signed out");
                } catch (Exception e) {
                    // The message is left out on purpose: it could hold personal data.
                    android.util.Log.w("DiarySync", e.getClass().getSimpleName());
                    again = true;
                }
                jobFinished(p, again);
            }
        }.start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return true; }
}
