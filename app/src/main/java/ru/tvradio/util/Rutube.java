package ru.tvradio.util;

import android.os.Handler;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Получение прямого m3u8-потока Рутюба по id видео.
 * Работает в фоновом потоке, результат отдаёт в главный.
 */
public class Rutube {

    public interface Callback {
        void onUrl(String url);   // null — поток не найден
    }

    public static void resolve(final String videoId, final Handler ui, final Callback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                String url = null;
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(
                            "https://rutube.ru/api/play/options/" + videoId + "/?format=json").openConnection();
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11; TV)");
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(15000);

                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();

                    JSONObject o = new JSONObject(sb.toString());
                    if (o.has("live_streams")) {
                        JSONObject ls = o.getJSONObject("live_streams");
                        if (ls.has("hls")) {
                            JSONArray hls = ls.getJSONArray("hls");
                            if (hls.length() > 0) {
                                JSONObject first = hls.getJSONObject(0);
                                if (first.has("url")) url = first.getString("url");
                            }
                        }
                    }
                    if (url == null && o.has("video_balancer")) {
                        JSONObject vb = o.getJSONObject("video_balancer");
                        if (vb.has("m3u8")) url = vb.getString("m3u8");
                    }
                } catch (Exception ignored) {
                } finally {
                    if (c != null) try { c.disconnect(); } catch (Exception ignored) {}
                }

                final String result = url;
                ui.post(new Runnable() {
                    @Override public void run() { cb.onUrl(result); }
                });
            }
        }).start();
    }
}
