package com.venice.aforizma;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

final class Yt {

    static final String KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8";

    static final String[][] CLIENTS = {
        {"ANDROID", "19.09.37", "30",
         "com.google.android.youtube/19.09.37 (Linux; U; Android 11) rv:19.09.37"},
        {"IOS", "19.09.3", "",
         "com.google.ios.youtube/19.09.3 (iPhone14,3; U; CPU iOS 15_6 like Mac OS X)"},
        {"ANDROID_VR", "1.60.19", "32",
         "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12; en_US)"}
    };

    static class Item {
        String id, title, author, dur;
    }

    static String body(int c, String extra) {
        StringBuilder sb = new StringBuilder("{\"context\":{\"client\":{");
        sb.append("\"clientName\":\"").append(CLIENTS[c][0]).append("\",");
        sb.append("\"clientVersion\":\"").append(CLIENTS[c][1]).append("\",");
        if (!CLIENTS[c][2].isEmpty())
            sb.append("\"androidSdkVersion\":").append(CLIENTS[c][2]).append(",");
        sb.append("\"hl\":\"tr\",\"gl\":\"TR\"}},").append(extra).append("}");
        return sb.toString();
    }

    static String post(String path, String body, String ua) throws IOException {
        HttpURLConnection c = (HttpURLConnection)
            new URL("https://www.youtube.com/youtubei/v1/" + path + "?key=" + KEY).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        c.setRequestProperty("User-Agent", ua);
        c.getOutputStream().write(body.getBytes("UTF-8"));

        InputStream in = c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    static List<Item> parse(String json) throws Exception {
        List<Item> out = new ArrayList<>();
        Deque<Object> st = new ArrayDeque<>();
        st.push(new JSONObject(json));
        while (!st.isEmpty()) {
            Object o = st.pop();
            if (o instanceof JSONObject) {
                JSONObject j = (JSONObject) o;
                JSONObject v = j.optJSONObject("videoRenderer");
                if (v != null) {
                    Item i = new Item();
                    i.id = v.optString("videoId");
                    i.title = v.optJSONObject("title") != null ? runs(v.optJSONObject("title")) : "";
                    i.author = v.optJSONObject("ownerText") != null ? runs(v.optJSONObject("ownerText")) : "";
                    i.dur = v.optJSONObject("lengthText") != null
                            ? v.optJSONObject("lengthText").optString("simpleText") : "";
                    if (!i.id.isEmpty()) out.add(i);
                    continue;
                }
                Iterator<String> k = j.keys();
                while (k.hasNext()) {
                    Object ch = j.opt(k.next());
                    if (ch instanceof JSONObject || ch instanceof JSONArray) st.push(ch);
                }
            } else if (o instanceof JSONArray) {
                JSONArray a = (JSONArray) o;
                for (int i = 0; i < a.length(); i++) {
                    Object e = a.opt(i);
                    if (e instanceof JSONObject || e instanceof JSONArray) st.push(e);
                }
            }
        }
        return out;
    }

    static String runs(JSONObject o) {
        JSONArray a = o.optJSONArray("runs");
        return a != null && a.length() > 0 ? a.optJSONObject(0).optString("text") : "";
    }

    static List<Item> search(String q) {
        for (int c = 0; c < CLIENTS.length; c++) {
            try {
                String json = post("search",
                        body(c, "\"query\":\"" + q.replace("\"", "") + "\""), CLIENTS[c][3]);
                List<Item> r = parse(json);
                if (!r.isEmpty()) return r;
            } catch (Exception e) { }
        }
        return new ArrayList<>();
    }

    static String audioUrl(String videoId) {
        for (int c = 0; c < CLIENTS.length; c++) {
            try {
                String json = post("player", body(c,
                        "\"videoId\":\"" + videoId + "\",\"contentCheckOk\":true,\"racyCheckOk\":true"),
                        CLIENTS[c][3]);
                JSONObject sd = new JSONObject(json).optJSONObject("streamingData");
                if (sd == null) continue;
                JSONArray f = sd.optJSONArray("adaptiveFormats");
                if (f == null) continue;
                String best = null;
                int bit = 0;
                for (int i = 0; i < f.length(); i++) {
                    JSONObject a = f.optJSONObject(i);
                    if (a == null) continue;
                    if (!a.optString("mimeType").startsWith("audio/mp4")) continue;
                    String u = a.optString("url", "");
                    if (u.isEmpty()) continue;
                    int br = a.optInt("bitrate", 0);
                    if (br > bit) { bit = br; best = u; }
                }
                if (best != null) return best;
            } catch (Exception e) { }
        }
        return null;
    }
}
