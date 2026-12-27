package app.schoolwidget;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Finds out how the e-Күндөлүк server answers. The report has field names and value patterns only
 * ("Алгебра" becomes "Aaaaaaa"), so that it can be shared. Nothing is stored.
 */
final class Diary {
    static final String BASE = "https://kundoluk.edu.gov.kg/api";

    private static final class Reply {
        int status;
        String body;
    }

    private Diary() {}

    static String check(String base, String user, String password, Calendar today) {
        StringBuilder out = new StringBuilder();
        try {
            JSONObject login = new JSONObject().put("username", user).put("password", password).put("device", "android");
            Reply r = request(base + "/auth/loginStudent", login.toString(), null);
            String token = report(out, "loginStudent", r);
            if (r.status / 100 != 2 || token == null) return out.append("\nВход не удался").toString();
            Calendar monday = Plan.plus(today, -Plan.weekday(today) - 7);
            String range = "?start_date=" + Plan.key(monday) + "&end_date=" + Plan.key(Plan.plus(monday, 5));
            String[] paths = {"/student/gradebook/list" + range, "/student/homework/list?term_no=2"};
            for (String p : paths) report(out, p, request(base + p, null, token));
        } catch (IOException e) {
            out.append("\nНет связи: ").append(e.getClass().getSimpleName());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return out.toString();
    }

    /** Adds the shape of the reply, and returns the token if there is one. */
    private static String report(StringBuilder out, String name, Reply r) {
        out.append("\n== ").append(name).append(" → ").append(r.status).append('\n');
        try {
            Object json = new JSONTokener(r.body).nextValue();
            if (!(json instanceof JSONObject || json instanceof JSONArray)) throw new JSONException("no JSON");
            shape(out, json, 1);
            return token(json);
        } catch (JSONException e) {
            out.append("не JSON, длина ").append(r.body.length()).append('\n');
            return null;
        }
    }

    private static void shape(StringBuilder out, Object o, int depth) throws JSONException {
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            out.append("[] × ").append(a.length()).append('\n');
            if (a.length() > 0) {
                indent(out, depth).append("- ");
                shape(out, merged(a), depth + 1);
            }
        } else if (o instanceof JSONObject) {
            out.append("{}\n");
            JSONObject j = (JSONObject) o;
            for (Iterator<String> i = j.keys(); i.hasNext(); ) {
                String k = i.next();
                indent(out, depth).append(k.matches("[A-Za-z_]+") ? k : mask(k)).append(": ");
                shape(out, j.get(k), depth + 1);
            }
        } else {
            out.append(o instanceof String ? '"' + mask((String) o) + '"' : o == JSONObject.NULL ? "null"
                    : o instanceof Boolean ? "bool" : "число").append('\n');
        }
    }

    private static StringBuilder indent(StringBuilder out, int depth) {
        for (int i = 0; i < depth; i++) out.append("  ");
        return out;
    }

    /** One item that stands for all: each field with the first value that says something. */
    private static Object merged(JSONArray a) throws JSONException {
        JSONObject all = new JSONObject();
        for (int i = 0; i < a.length(); i++) {
            if (!(a.get(i) instanceof JSONObject)) return a.get(0);
            JSONObject o = a.getJSONObject(i);
            for (Iterator<String> k = o.keys(); k.hasNext(); ) {
                String key = k.next();
                if (empty(all.opt(key))) all.put(key, o.get(key));
            }
        }
        return all;
    }

    private static boolean empty(Object o) {
        return o == null || o == JSONObject.NULL || "".equals(o) || o instanceof JSONArray && ((JSONArray) o).length() == 0;
    }

    static String mask(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && i < 30; i++) {
            char c = s.charAt(i);
            b.append(Character.isDigit(c) ? '0' : Character.isUpperCase(c) ? 'A' : Character.isLetter(c) ? 'a' : c);
        }
        return b.toString();
    }

    private static String token(Object o) throws JSONException {
        if (!(o instanceof JSONObject)) return null;
        JSONObject j = (JSONObject) o;
        String[] names = {"token", "accessToken", "access_token"};
        for (String n : names) if (j.opt(n) instanceof String) return j.getString(n);
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            String t = token(j.get(i.next()));
            if (t != null) return t;
        }
        return null;
    }

    private static Reply request(String url, String body, String token) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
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
            Reply r = new Reply();
            r.status = h.getResponseCode();
            InputStream in = r.status >= 400 ? h.getErrorStream() : h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; in != null && (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            r.body = out.toString("UTF-8");
            return r;
        } finally {
            h.disconnect();
        }
    }
}
