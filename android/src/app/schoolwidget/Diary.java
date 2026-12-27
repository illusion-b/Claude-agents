package app.schoolwidget;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Reads homework from the e-Күндөлүк server, the way its own app does. Unofficial: it may change. */
final class Diary {
    static String base = "https://kundoluk.edu.gov.kg/api";

    /** The server does not accept the token, or the login and password. */
    static final class AuthException extends Exception {}

    private Diary() {}

    static String login(String user, String password) throws IOException, JSONException, AuthException {
        JSONObject body = new JSONObject().put("username", user).put("password", password).put("device", "android");
        String token = new JSONObject(request("/auth/loginStudent", body.toString(), null)).optString("token", "");
        if (token.isEmpty() || token.equals("null")) throw new AuthException();
        return token;
    }

    /** Lessons of the week that starts on this Monday. */
    static List<JSONObject> week(String token, Calendar monday) throws IOException, JSONException, AuthException {
        JSONArray a = new JSONObject(request("/student/gradebook/list?start_date=" + Plan.key(monday)
                + "&end_date=" + Plan.key(Plan.plus(monday, 5)), null, token)).optJSONArray("actionResult");
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (int i = 0; a != null && i < a.length(); i++) out.add(a.getJSONObject(i));
        return out;
    }

    /**
     * What is due for each lesson. "lastTask" is what was set before that lesson; where the server leaves it
     * out, it is the "task" of the lesson before it in the same subject.
     */
    static List<Store.Task> homework(List<JSONObject> lessons, String[] ownWeek) {
        List<JSONObject> sorted = new ArrayList<JSONObject>(lessons);
        Collections.sort(sorted, new Comparator<JSONObject>() {
            @Override public int compare(JSONObject a, JSONObject b) { return order(a).compareTo(order(b)); }
        });
        Map<String, Store.Task> out = new java.util.LinkedHashMap<String, Store.Task>();
        Map<String, JSONObject> set = new HashMap<String, JSONObject>();
        Map<String, String> setOn = new HashMap<String, String>();
        for (JSONObject l : sorted) {
            String date = day(l);
            JSONObject s = l.optJSONObject("subject");
            if (date.isEmpty() || s == null) continue;
            String name = text(s, "nameRu");
            if (name.isEmpty()) name = text(s, "name");
            JSONObject due = l.optJSONObject("lastTask");
            if (due != null && (clean(text(due, "name")).isEmpty() || day(due).compareTo(date) >= 0)) due = null;
            if (due == null && setOn.containsKey(name) && setOn.get(name).compareTo(date) < 0) due = set.get(name);
            if (due != null) {
                Store.Task t = new Store.Task();
                t.date = date;
                t.subject = subject(name, ownWeek);
                t.text = clean(text(due, "name"));
                t.topic = topic(sorted, name, day(due), date);
                t.remote = true;
                String key = date + "|" + name + "|" + t.text;
                t.id = java.util.UUID.nameUUIDFromBytes(key.getBytes()).getMostSignificantBits();
                out.put(key, t);
            }
            JSONObject task = l.optJSONObject("task");
            if (task != null && !clean(text(task, "name")).isEmpty()) {
                set.put(name, task);
                setOn.put(name, date);
            } else if (!date.equals(setOn.get(name))) {
                set.remove(name);
                setOn.remove(name);
            }
        }
        return new ArrayList<Store.Task>(out.values());
    }

    /** Lessons by date, in the form that the schedule is typed in: "14:40-15:20 Алгебра". */
    static java.util.SortedMap<String, String> days(List<JSONObject> lessons) {
        java.util.SortedMap<String, java.util.SortedSet<String>> lines = new java.util.TreeMap<String, java.util.SortedSet<String>>();
        for (JSONObject l : lessons) {
            JSONObject s = l.optJSONObject("subject");
            String date = day(l);
            if (date.isEmpty() || s == null) continue;
            String name = text(s, "nameRu");
            name = subject(name.isEmpty() ? text(s, "name") : name, new String[0]);
            String start = time(text(l, "startTime"));
            String end = time(text(l, "endTime"));
            if (name.isEmpty()) continue;
            if (!lines.containsKey(date)) lines.put(date, new java.util.TreeSet<String>());
            lines.get(date).add((start.isEmpty() ? "" : start + (end.isEmpty() ? "" : "-" + end) + " ") + name);
        }
        java.util.SortedMap<String, String> out = new java.util.TreeMap<String, String>();
        for (Map.Entry<String, java.util.SortedSet<String>> d : lines.entrySet()) {
            StringBuilder b = new StringBuilder();
            for (String line : d.getValue()) b.append(b.length() == 0 ? "" : "\n").append(line);
            out.put(d.getKey(), b.toString());
        }
        return out;
    }

    /** "8:00:00" as "08:00". */
    private static String time(String t) {
        String[] p = t.split(":");
        return p.length < 2 || !p[0].matches("\\d{1,2}") || !p[1].matches("\\d{2}") ? "" : (p[0].length() == 1 ? "0" : "") + p[0] + ":" + p[1];
    }

    /** The name that the person's own schedule uses for a subject. */
    static String subject(String name, String[] ownWeek) {
        String n = clean(name).replaceAll("\\s*\\(.*$", "");
        if (n.toLowerCase().startsWith("история развития рел")) n = "ИРР";
        if (n.equalsIgnoreCase("Человек и общество")) n = "ЧИО";
        for (String day : ownWeek) {
            for (Plan.Lesson l : Plan.parse(day)) {
                if (n.equalsIgnoreCase(l.name)) return l.name;
            }
        }
        return n;
    }

    /** The topic of the lesson that set the homework: the one of that day, or the last one before the day it is due. */
    private static String topic(List<JSONObject> sorted, String name, String set, String due) {
        String topic = "";
        for (JSONObject l : sorted) {
            JSONObject s = l.optJSONObject("subject"), t = l.optJSONObject("topic");
            if (s == null || t == null || !name.equals(text(s, "nameRu").isEmpty() ? text(s, "name") : text(s, "nameRu"))) continue;
            if (set.isEmpty() ? day(l).compareTo(due) >= 0 : !day(l).equals(set)) continue;
            String found = clean(text(t, "name"));
            if (!found.isEmpty()) topic = found;
        }
        return topic;
    }

    private static String order(JSONObject l) { return day(l) + " " + text(l, "startTime"); }

    private static String day(JSONObject o) {
        String d = text(o, "lessonDay");
        return d.length() < 10 ? "" : d.substring(0, 10);
    }

    private static String text(JSONObject o, String key) { return o.isNull(key) ? "" : o.optString(key, ""); }

    private static String clean(String s) {
        return s.replaceAll("<[^>]{1,200}>", " ").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
    }

    private static String request(String path, String body, String token) throws IOException, AuthException {
        HttpURLConnection h = (HttpURLConnection) new URL(base + path).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(20000);
        h.setInstanceFollowRedirects(false);
        h.setRequestProperty("Accept", "application/json");
        if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
        try {
            if (body != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                h.getOutputStream().write(body.getBytes("UTF-8"));
            }
            int status = h.getResponseCode();
            // At sign-in 403 says nothing about the password: it can be a block of the network, such as a VPN.
            if (status == 401 || status == (body == null ? 403 : 400)) throw new AuthException();
            if (status != 200) throw new IOException("HTTP " + status);
            InputStream in = h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            h.disconnect();
        }
    }
}
