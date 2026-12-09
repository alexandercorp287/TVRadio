package ru.tvradio;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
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
    private LinearLayout leftPanel, rootLayout;
    private ListView list;
    private Button btnTv, btnRadio;
    private FrameLayout videoBox;

    private WebView web;
    private boolean streamFound = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean tvMode = true;
    private List<Data.Item> items;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        // не даём устройству уходить в сон, пока приложение на экране
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int pad = dp(14);

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.HORIZONTAL);
        rootLayout.setBackgroundColor(Color.rgb(16, 16, 20));

        // ---------- панель со списком ----------
        LinearLayout left = new LinearLayout(this);
        leftPanel = left;
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(pad, pad, pad / 2, pad);
        applyPanelWidth();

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

        // ---------- видео ----------
        videoBox = new FrameLayout(this);
        videoBox.setBackgroundColor(Color.BLACK);
        videoBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        surface = new SurfaceView(this);
        holder = surface.getHolder();
        holder.addCallback(this);
        videoBox.addView(surface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setPadding(dp(20), dp(12), dp(20), dp(6));
        title.setText("Выберите канал");
        videoBox.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.rgb(160, 200, 160));
        status.setTextSize(13);
        status.setPadding(dp(20), dp(44), dp(20), dp(6));
        videoBox.addView(status);

        rootLayout.addView(left);
        rootLayout.addView(videoBox);
        setContentView(rootLayout);

        switchMode(true);

        // регион важен: от него зависит, какой поток отдаст сайт каналов
        Region.detect(new Runnable() {
            @Override public void run() {
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (tvMode) switchMode(true);
                        String where = Region.describe();
                        if (where.length() > 0) {
                            status.setText("Регион: " + where + " (код " + Data.REGION + ")");
                        }
                    }
                });
            }
        });
    }

    /** Телевизор/планшет — панель сбоку, телефон — на всю ширину. */
    private void applyPanelWidth() {
        if (leftPanel == null) return;
        boolean wide = isWideScreen();
        int w = wide ? dp(340) : ViewGroup.LayoutParams.MATCH_PARENT;
        leftPanel.setLayoutParams(new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private boolean isWideScreen() {
        int wDp = getResources().getConfiguration().screenWidthDp;
        int hDp = getResources().getConfiguration().screenHeightDp;
        return wDp >= 600 && wDp > hDp;   // телевизор, планшет в ландшафте
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyPanelWidth();
    }

    // ================= режимы =================

    private void switchMode(boolean tv) {
        tvMode = tv;
        items = tv ? Data.tv() : Data.radio();
        String where = Region.describe();
        listHeader.setText(tv
                ? "Телеканалы (" + items.size() + ")" + (where.length() > 0 ? " · " + where : "")
                : "Радио (" + items.size() + ")");

        ArrayAdapter<Data.Item> ad = new ArrayAdapter<Data.Item>(this, android.R.layout.simple_list_item_1, items) {
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getView(position, convertView, parent);
                v.setTextColor(Color.WHITE);
                v.setTextSize(16);
                v.setPadding(dp(10), dp(12), dp(10), dp(12));
                return v;
            }
        };
        list.setAdapter(ad);
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                play(items.get(position));
            }
        });

        btnTv.setEnabled(!tv);
        btnRadio.setEnabled(tv);
        showPanel();
    }

    // ================= воспроизведение =================

    private void play(Data.Item item) {
        stopAll();
        title.setText(item.name);
        hidePanel();

        if (!item.isTv) {
            status.setText("Подключение…");
            startStream(item.id);
        } else if (item.isPage()) {
            sniffPage(item.id);
        } else {
            status.setText("Получаю поток…");
            resolveRutube(item.id);
        }
    }

    /** Rutube: m3u8 через api/play/options/<id>. */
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
                            status.setText("Поток не найден" + (e2 == null ? "" : ": " + e2));
                            return;
                        }
                        startStream(u);
                    }
                });
            }
        }).start();
    }

    /**
     * Каналы pervyi-tv.online: страница отдаёт поток только через плеер сайта,
     * поэтому грузим её в WebView и перехватываем запрос к .m3u8.
     */
    private boolean retryNoRegion = false;

    private void sniffPage(final String pageUrl) {
        status.setText("Открываю канал…");
        streamFound = false;

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    String u = request.getUrl().toString();
                    if (!streamFound && u.contains(".m3u8")) {
                        streamFound = true;
                        final String stream = u;
                        ui.post(new Runnable() {
                            @Override public void run() {
                                status.setText("Нашёл поток, запускаю…");
                                removeWeb();
                                startStream(stream);
                            }
                        });
                    }
                } catch (Exception ignored) {}
                return null;
            }
        });

        videoBox.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.loadUrl(pageUrl);

        // если поток не пришёл — один раз повторяем без параметра региона
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (streamFound || web == null) return;
                if (!retryNoRegion && pageUrl.indexOf("region=") > 0) {
                    retryNoRegion = true;
                    String plain = pageUrl.replaceAll("[?&]region=[0-9]+", "");
                    status.setText("Повтор без региона…");
                    removeWeb();
                    sniffPage(plain);
                    return;
                }
                status.setText("Плеер сайта (Back — список)");
            }
        }, 10000);
    }

    private void removeWeb() {
        if (web != null) {
            try { web.stopLoading(); } catch (Exception ignored) {}
            try { videoBox.removeView(web); } catch (Exception ignored) {}
            try { web.destroy(); } catch (Exception ignored) {}
            web = null;
        }
    }

    private void startStream(String url) {
        status.setText("Буферизация…");
        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if (holder != null) player.setDisplay(holder);
            player.setDataSource(url);
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    status.setText("Идёт воспроизведение");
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

    private void stopAll() {
        removeWeb();
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
    }

    // ================= панель =================

    private void hidePanel() {
        if (leftPanel != null) leftPanel.setVisibility(View.GONE);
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
                && (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU)) {
            stopAll();
            showPanel();
            return true;
        }
        return super.onKeyDown(code, ev);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAll();
    }

    // ================= surface =================

    @Override public void surfaceCreated(SurfaceHolder h) {
        if (player != null) { try { player.setDisplay(h); } catch (Exception ignored) {} }
    }
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}
    @Override public void surfaceDestroyed(SurfaceHolder h) {}

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
