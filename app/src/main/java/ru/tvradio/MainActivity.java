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
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.List;

import ru.tvradio.util.Rutube;

public class MainActivity extends Activity {

    private ExoPlayer player;
    private MediaPlayer radioFallback;
    private SurfaceView surface;
    private TextView title, status, listHeader;
    private LinearLayout root, sidePanel, videoBox;
    private ListView list;
    private Button btnTv, btnRadio;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean tvMode = true;
    private boolean playing = false;
    private List<Data.Item> items;
    private int retries = 0;
    private int radioRounds = 0;   // защита от пинг-понга плееров

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int pad = dp(12);

        root = new LinearLayout(this);
        root.setBackgroundColor(Color.rgb(14, 14, 18));
        root.setOrientation(LinearLayout.HORIZONTAL);

        // ---------- видео ----------
        videoBox = new LinearLayout(this);
        videoBox.setOrientation(LinearLayout.VERTICAL);
        videoBox.setBackgroundColor(Color.BLACK);
        root.addView(videoBox);

        FrameLayout videoFrame = new FrameLayout(this);
        videoBox.addView(videoFrame);

        surface = new SurfaceView(this);
        videoFrame.addView(surface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(scale(20f, 14f, 26f));
        title.setPadding(dp(16), dp(10), dp(16), dp(4));
        title.setText("Выберите канал");
        videoFrame.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.rgb(150, 205, 150));
        status.setTextSize(scale(12f, 10f, 16f));
        status.setPadding(dp(16), dp(36), dp(16), dp(4));
        videoFrame.addView(status);

        // ---------- панель со списком ----------
        sidePanel = new LinearLayout(this);
        sidePanel.setOrientation(LinearLayout.VERTICAL);
        sidePanel.setPadding(pad, pad, pad, pad);
        root.addView(sidePanel);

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
        sidePanel.addView(tabs);

        listHeader = new TextView(this);
        listHeader.setTextColor(Color.rgb(200, 200, 210));
        listHeader.setTextSize(13);
        listHeader.setPadding(dp(2), pad / 2, 0, pad / 4);
        sidePanel.addView(listHeader);

        list = new ListView(this);
        list.setBackgroundColor(Color.rgb(22, 22, 28));
        list.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        sidePanel.addView(list);

        setContentView(root);
        applyLayout();
        switchMode(true);
    }

    private boolean isWide() {
        int wDp = getResources().getConfiguration().screenWidthDp;
        int hDp = getResources().getConfiguration().screenHeightDp;
        return wDp >= 600 && wDp > hDp;   // ТВ / планшет в ландшафте
    }

    /**
     * Ландшафт всегда. Панель занимает долю ширины экрана (не фикс. dp),
     * поэтому раскладка сама подстраивается под телефон, планшет и ТВ.
     */
    private void applyLayout() {
        int screenW = getResources().getDisplayMetrics().widthPixels;

        if (playing && !isWide()) {
            // телефон: во время просмотра видео на весь экран
            sidePanel.setVisibility(View.GONE);
            sidePanel.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
            videoBox.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            sidePanel.setVisibility(View.VISIBLE);
            int panelW = (int) (screenW * (isWide() ? 0.30f : 0.38f));
            panelW = Math.max(dp(200), Math.min(panelW, dp(430)));
            sidePanel.setLayoutParams(new LinearLayout.LayoutParams(panelW, ViewGroup.LayoutParams.MATCH_PARENT));
            videoBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }

        videoBox.getChildAt(0).setLayoutParams(
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        root.setOrientation(LinearLayout.HORIZONTAL);
        applyLayout();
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
                v.setTextSize(scale(16f, 13f, 20f));
                v.setPadding(dp(10), dp(14), dp(10), dp(14));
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
    }

    // ================= воспроизведение =================

    private void play(Data.Item item) {
        stopAll();
        retries = 0;
        radioRounds = 0;
        title.setText(item.name);
        playing = true;
        applyLayout();

        if (!item.isTv) {
            status.setText("Подключение к радио…");
            startRadio(item.id);
        } else {
            status.setText("Получаю поток…");
            Rutube.resolve(item.id, ui, new Rutube.Callback() {
                @Override public void onUrl(final String url) {
                    if (url == null) {
                        status.setText("Поток не найден, попробуйте другой канал");
                        return;
                    }
                    startStream(url, false, null);
                }
            });
        }
    }

    /**
     * @param audioOnly  радио (только звук, AAC)
     * @param name       имя станции для повтора
     */
    @OptIn(markerClass = UnstableApi.class)
    private void startStream(final String url, final boolean audioOnly, final String name) {
        stopAll();
        status.setText("Буферизация…");

        try {
            DefaultLoadControl load = new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(3000, 15000, 800, 1500)
                    .build();

            player = new ExoPlayer.Builder(this).setLoadControl(load).build();
            player.setVideoSurfaceView(audioOnly ? null : surface);

            MediaItem.Builder mb = new MediaItem.Builder().setUri(url);
            if (audioOnly) {
                mb.setMimeType(MimeTypes.AUDIO_AAC);
            } else {
                // live HLS: держимся у живого края, а не в буфере
                mb.setLiveConfiguration(new MediaItem.LiveConfiguration.Builder()
                        .setTargetOffsetMs(4000)      // 4 c от края — компромисс стабильность/задержка
                        .setMinPlaybackSpeed(0.97f)
                        .setMaxPlaybackSpeed(1.08f)
                        .build());
            }
            player.setMediaItem(mb.build());
            player.setPlayWhenReady(true);

            player.addListener(new Player.Listener() {
                @Override public void onPlaybackStateChanged(int state) {
                    if (state == Player.STATE_READY) {
                        status.setText(audioOnly ? "Играет радио" : "Идёт воспроизведение");
                        if (!audioOnly) seekLiveEdge();
                    } else if (state == Player.STATE_BUFFERING) {
                        status.setText("Буферизация…");
                    } else if (state == Player.STATE_ENDED) {
                        status.setText("Поток завершён");
                    }
                }

                @Override public void onPlayerError(PlaybackException e) {
                    if (retries < 2) {
                        retries++;
                        status.setText("Переподключение (" + retries + ")…");
                        ui.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (playing) startStream(url, audioOnly, name);
                            }
                        }, 1500);
                    } else if (audioOnly && radioFallback == null) {
                        status.setText("Пробую резервный плеер…");
                        startRadio(url);
                    } else {
                        status.setText("Ошибка потока — выберите другой канал");
                    }
                }
            });

            player.prepare();
            startLiveWatchdog(audioOnly);
        } catch (Exception e) {
            status.setText("Ошибка: " + e.getMessage());
        }
    }

    /** Для live-потоков: если отстали от края больше чем на 12 c — догоняем. */
    private void seekLiveEdge() {
        if (player == null) return;
        try {
            long off = player.getCurrentLiveOffset();
            if (off > 12000) player.seekToDefaultPosition();
        } catch (Exception ignored) {}
    }

    private final Runnable liveTick = new Runnable() {
        @Override public void run() {
            if (playing && player != null) {
                seekLiveEdge();
                ui.postDelayed(this, 15000);
            }
        }
    };

    private void startLiveWatchdog(boolean audioOnly) {
        ui.removeCallbacks(liveTick);
        if (!audioOnly) ui.postDelayed(liveTick, 15000);
    }

    /** Радио: MediaPlayer первым — он корректно читает ICY-метаданные AAC. */
    private void startRadio(final String url) {
        if (radioRounds++ >= 2) {
            status.setText("Радио недоступно — попробуйте позже");
            return;
        }
        stopAll();
        try {
            radioFallback = new MediaPlayer();
            radioFallback.setAudioStreamType(AudioManager.STREAM_MUSIC);
            radioFallback.setDataSource(url);
            radioFallback.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    status.setText("Играет радио");
                    mp.start();
                }
            });
            radioFallback.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    status.setText("Пробую второй плеер…");
                    startStream(url, true, null);
                    return true;
                }
            });
            radioFallback.prepareAsync();
        } catch (Exception e) {
            startStream(url, true, null);
        }
    }

    private void stopAll() {
        ui.removeCallbacks(liveTick);
        if (player != null) {
            try { player.setPlayWhenReady(false); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        if (radioFallback != null) {
            try { radioFallback.stop(); } catch (Exception ignored) {}
            try { radioFallback.release(); } catch (Exception ignored) {}
            radioFallback = null;
        }
    }

    // ================= назад =================

    @Override
    public boolean onKeyDown(int code, KeyEvent ev) {
        if (playing && (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU)) {
            playing = false;
            stopAll();
            status.setText("");
            applyLayout();
            list.requestFocus();
            return true;
        }
        return super.onKeyDown(code, ev);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) try { player.setPlayWhenReady(false); } catch (Exception ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (player != null && playing) try { player.setPlayWhenReady(true); } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAll();
    }

    /** Масштаб шрифта от ширины экрана. */
    private float scale(float base, float min, float max) {
        float w = getResources().getConfiguration().screenWidthDp;
        float k = w / 800f;               // 800 dp — эталон
        float v = base * Math.max(0.75f, Math.min(1.6f, k));
        return Math.max(min, Math.min(max, v));
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
