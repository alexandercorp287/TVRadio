package ru.tvradio;

import android.app.Activity;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.WindowManager;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;

public class MainActivity extends Activity implements SurfaceHolder.Callback {

    private MediaPlayer player;
    private SurfaceView surface;
    private SurfaceHolder holder;
    private TextView title, status, listHeader;
    private LinearLayout leftPanel;
    private ListView list;
    private Button btnTv, btnRadio;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean tvMode = true;
    private String pendingUrl = null;

    private List<Data.Item> items;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        // не даём телевизору уходить в сон, пока приложение на экране
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int pad = dp(16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.rgb(16, 16, 20));

        // ---------- левая колонка ----------
        LinearLayout left = new LinearLayout(this);
        leftPanel = left;
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(pad, pad, pad / 2, pad);
        left.setLayoutParams(new LinearLayout.LayoutParams(dp(360), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);

        btnTv = new Button(this);
        btnTv.setText("ТВ");
        btnTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMode(true); }
        });

        btnRadio = new Button(this);
        btnRadio.setText("Радио");
        btnRadio.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMode(false); }
        });

        LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tabs.addView(btnTv, tabLp);
        tabs.addView(btnRadio, tabLp);
        left.addView(tabs);

        listHeader = new TextView(this);
        listHeader.setTextColor(Color.rgb(200, 200, 210));
        listHeader.setTextSize(14);
        listHeader.setPadding(0, pad / 2, 0, pad / 4);
        left.addView(listHeader);

        list = new ListView(this);
        list.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        list.setBackgroundColor(Color.rgb(24, 24, 30));
        left.addView(list);

        // ---------- правая часть: видео ----------
        FrameLayout right = new FrameLayout(this);
        right.setBackgroundColor(Color.BLACK);
        right.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        surface = new SurfaceView(this);
        holder = surface.getHolder();
        holder.addCallback(this);
        right.addView(surface, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setPadding(dp(24), dp(16), dp(24), dp(8));
        title.setText("Выберите канал");
        right.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.rgb(160, 200, 160));
        status.setTextSize(14);
        status.setPadding(dp(24), dp(52), dp(24), dp(8));
        right.addView(status);

        root.addView(left);
        root.addView(right);
        setContentView(root);

        switchMode(true);
    }

    // ================= режимы =================

    private void switchMode(boolean tv) {
        tvMode = tv;
        items = tv ? Data.tv() : Data.radio();
        listHeader.setText(tv ? "Телеканалы (" + items.size() + ")" : "Радио (" + items.size() + ")");

        ArrayAdapter<Data.Item> ad = new ArrayAdapter<Data.Item>(this, android.R.layout.simple_list_item_1, items) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getView(position, convertView, parent);
                v.setTextColor(Color.WHITE);
                v.setTextSize(16);
                v.setPadding(dp(12), dp(10), dp(12), dp(10));
                return v;
            }
        };
        list.setAdapter(ad);
        list.setOnItemClickListener((parent, view, position, id) -> play(items.get(position)));

        btnTv.setEnabled(!tv);
        btnRadio.setEnabled(tv);

        if (tv) list.requestFocus();
        else list.requestFocus();
    }

    // ================= воспроизведение =================

    private void play(Data.Item item) {
        hidePanel();
        stopPlayer();
        title.setText(item.name);

        if (item.isTv) {
            status.setText("Получаю поток Rutube…");
            resolveRutube(item.id);
        } else {
            status.setText("Подключение…");
            startStream(item.id);
        }
    }

    /** Rutube: берём m3u8 из api/play/options/<id>. */
    private void resolveRutube(final String videoId) {
        new Thread(new Runnable() {
            @Override public void run() {
                String url = null;
                String err = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(
                            "https://rutube.ru/api/play/options/" + videoId + "/?format=json").openConnection();
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android TV)");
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
                            if (hls.length() > 0) url = hls.getJSONObject(0).getString("url");
                        }
                    }
                    if (url == null && o.has("video_balancer")) {
                        JSONObject vb = o.getJSONObject("video_balancer");
                        if (vb.has("m3u8")) url = vb.getString("m3u8");
                    }
                } catch (Exception e) {
                    err = e.getMessage();
                }

                final String u = url;
                final String e2 = err;
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (u == null) {
                            status.setText("Не удалось получить поток" + (e2 == null ? "" : ": " + e2));
                            return;
                        }
                        status.setText("Играю…");
                        startStream(u);
                    }
                });
            }
        }).start();
    }

    private void startStream(String url) {
        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if (tvMode && holder != null) player.setDisplay(holder);
            player.setDataSource(url);
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    status.setText(tvMode ? "В эфире" : "Играет: " + title.getText());
                    mp.start();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    status.setText("Ошибка воспроизведения (" + what + "/" + extra + ") — попробуйте другой канал");
                    return true;
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer mp) { status.setText("Поток завершён"); }
            });
            player.prepareAsync();
        } catch (Exception e) {
            status.setText("Ошибка: " + e.getMessage());
        }
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPlayer();
    }

    // ================= surface =================

    @Override public void surfaceCreated(SurfaceHolder h) {
        if (player != null) { try { player.setDisplay(h); } catch (Exception ignored) {} }
    }
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}
    @Override public void surfaceDestroyed(SurfaceHolder h) {}

    /** Свернуть боковую панель, чтобы видео было на весь экран. */
    private void hidePanel() {
        if (leftPanel != null && leftPanel.getVisibility() == View.VISIBLE) {
            leftPanel.setVisibility(View.GONE);
        }
    }

    private void showPanel() {
        if (leftPanel != null) {
            leftPanel.setVisibility(View.VISIBLE);
            list.requestFocus();
        }
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent ev) {
        if (leftPanel != null && leftPanel.getVisibility() != View.VISIBLE
                && (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU
                    || code == KeyEvent.KEYCODE_DPAD_CENTER)) {
            showPanel();
            return true;
        }
        return super.onKeyDown(code, ev);
    }
    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
