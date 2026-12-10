package ru.tvradio;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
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

/**
 * ТВ-стиль: тёмный интерфейс, крупные плитки каналов с номерами,
 * подсветка фокуса, верхняя строка с вкладками и нижняя подсказка.
 */
public class MainActivity extends Activity {

    // ---- палитра ----
    private static final int C_BG      = 0xFF0B0D12;
    private static final int C_HEADER  = 0xFF12151D;
    private static final int C_TEXT    = 0xFFFFFFFF;
    private static final int C_DIM     = 0xFF8B93A5;
    private static final int C_ACCENT  = 0xFF5FB3FF;

    private ExoPlayer player;
    private MediaPlayer radioFallback;
    private SurfaceView surface;
    private String currentName = "";
    private LinearLayout root, sidePanel, videoBox, tabs;
    private TextView tabTv, tabRadio;
    private GridView grid;
    private TextView footer;
    private LinearLayout header;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean tvMode = true;
    private boolean playing = false;
    private List<Data.Item> items;
    private int retries = 0;
    private int radioRounds = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);

        // ================= верхняя строка =================
        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(C_HEADER);
        header.setPadding(dp(20), dp(10), dp(16), dp(10));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView logo = new TextView(this);
        logo.setText("ТВ и РАДИО");
        logo.setTextColor(C_TEXT);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        logo.setTextSize(scale(17f, 13f, 24f));
        logo.setLetterSpacing(0.12f);
        header.addView(logo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        header.addView(tabs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tabTv = makeTab("ТЕЛЕКАНАЛЫ");
        tabRadio = makeTab("РАДИО");
        tabs.addView(tabTv);
        tabs.addView(tabRadio);
        tabTv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMode(true); }
        });
        tabRadio.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchMode(false); }
        });

        // ================= тело =================
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- видео ----
        videoBox = new LinearLayout(this);
        videoBox.setOrientation(LinearLayout.VERTICAL);
        videoBox.setBackgroundColor(Color.BLACK);
        body.addView(videoBox);

        FrameLayout videoFrame = new FrameLayout(this);
        videoBox.addView(videoFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        surface = new SurfaceView(this);
        videoFrame.addView(surface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));


        // ---- панель каналов ----
        sidePanel = new LinearLayout(this);
        sidePanel.setOrientation(LinearLayout.VERTICAL);
        sidePanel.setBackgroundColor(0xFF0E1118);
        sidePanel.setPadding(dp(12), dp(12), dp(12), dp(8));
        body.addView(sidePanel);

        TextView head = new TextView(this);
        head.setText("ВЫБОР");
        head.setTextColor(C_DIM);
        head.setTextSize(scale(11f, 9f, 13f));
        head.setLetterSpacing(0.18f);
        head.setPadding(dp(6), 0, 0, dp(8));
        sidePanel.addView(head);

        grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setVerticalSpacing(dp(8));
        grid.setHorizontalSpacing(dp(8));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        grid.setClipToPadding(false);
        grid.setPadding(0, 0, 0, dp(4));
        grid.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        grid.setFocusable(true);
        grid.setFocusableInTouchMode(true);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                play(items.get(position));
            }
        });
        sidePanel.addView(grid);

        // ================= нижняя подсказка =================
        footer = new TextView(this);
        footer.setText(HINT);
        footer.setTextColor(C_DIM);
        footer.setTextSize(scale(11f, 9f, 14f));
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setBackgroundColor(C_HEADER);
        footer.setPadding(dp(20), dp(7), dp(20), dp(7));
        root.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        applyLayout();
        switchMode(true);
    }

    /** Сообщение показываем в нижней строке, чтобы не залезать на видео. */
    private void setStatus(String msg) {
        if (footer == null) return;
        if (msg == null || msg.length() == 0) {
            footer.setText(currentName.length() > 0
                    ? currentName + "    ·    BACK — к списку"
                    : HINT);
        } else {
            footer.setText(msg);
        }
    }

    private static final String HINT = "OK — смотреть    ← → ↑ ↓ — выбор    BACK — к списку";

    // ================= мелкие помощники UI =================

    private TextView makeTab(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(C_DIM);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(scale(12f, 10f, 15f));
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(16), dp(9), dp(16), dp(9));
        t.setFocusable(true);
        t.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(6), 0, 0, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private boolean isWide() {
        int wDp = getResources().getConfiguration().screenWidthDp;
        int hDp = getResources().getConfiguration().screenHeightDp;
        return wDp >= 600 && wDp > hDp;   // ТВ / планшет в ландшафте
    }

    /**
     * Ландшафт всегда. Пока канал не выбран — панель занимает долю ширины.
     * После включения канала панель убирается и плеер растягивается на весь экран
     * (на телефоне, планшете и ТВ одинаково).
     */
    private void applyLayout() {
        int screenW = getResources().getDisplayMetrics().widthPixels;

        if (header != null) header.setVisibility(playing ? View.GONE : View.VISIBLE);

        if (playing) {
            sidePanel.setVisibility(View.GONE);
            sidePanel.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
            videoBox.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            sidePanel.setVisibility(View.VISIBLE);
            int panelW = (int) (screenW * (isWide() ? 0.34f : 0.40f));
            panelW = Math.max(dp(240), Math.min(panelW, dp(520)));
            sidePanel.setLayoutParams(new LinearLayout.LayoutParams(
                    panelW, ViewGroup.LayoutParams.MATCH_PARENT));
            videoBox.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }

        // видео всегда заполняет свой контейнер целиком
        FrameLayout frame = (FrameLayout) videoBox.getChildAt(0);
        if (frame != null && frame.getChildCount() > 0) {
            View v = frame.getChildAt(0);
            v.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        root.setOrientation(LinearLayout.VERTICAL);
        applyLayout();
    }

    // ================= режимы =================

    private void switchMode(boolean tv) {
        tvMode = tv;
        items = tv ? Data.tv() : Data.radio();
        grid.setAdapter(new ChannelAdapter());
        highlightTab();
        ui.post(new Runnable() {
            @Override public void run() {
                if (grid != null && grid.getChildCount() > 0) {
                    grid.getChildAt(0).requestFocus();
                }
            }
        });
    }

    private void highlightTab() {
        tabTv.setTextColor(tvMode ? C_ACCENT : C_DIM);
        tabRadio.setTextColor(tvMode ? C_DIM : C_ACCENT);
        tabTv.setBackgroundColor(tvMode ? 0xFF1A2438 : Color.TRANSPARENT);
        tabRadio.setBackgroundColor(tvMode ? Color.TRANSPARENT : 0xFF1A2438);
    }

    /** Плитка канала: номер + название, подсветка при фокусе. */
    private class ChannelAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout tile = new LinearLayout(MainActivity.this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setPadding(dp(12), dp(10), dp(10), dp(10));
            tile.setBackgroundResource(R.drawable.tile_selector);
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setFocusableInTouchMode(false);

            final int pos = position;
            tile.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { play(items.get(pos)); }
            });

            Data.Item it = items.get(position);

            TextView num = new TextView(MainActivity.this);
            num.setText(it.isTv ? (position + 1 < 10 ? "0" + (position + 1) : "" + (position + 1)) : "FM");
            num.setTextColor(C_ACCENT);
            num.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            num.setTextSize(scale(11f, 9f, 14f));
            tile.addView(num);

            TextView name = new TextView(MainActivity.this);
            name.setText(it.name);
            name.setTextColor(C_TEXT);
            name.setTextSize(scale(14f, 11f, 18f));
            name.setMaxLines(2);
            name.setLineSpacing(dp(1), 1f);
            tile.addView(name);

            tile.setLayoutParams(new GridView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
            return tile;
        }
    }

    // ================= воспроизведение =================

    private void play(Data.Item item) {
        stopAll();
        retries = 0;
        radioRounds = 0;
        currentName = item.name;
        playing = true;
        applyLayout();

        if (!item.isTv) {
            setStatus("Подключение к радио…");
            startRadio(item.id);
        } else {
            setStatus("Получаю поток…");
            Rutube.resolve(item.id, ui, new Rutube.Callback() {
                @Override public void onUrl(final String url) {
                    if (url == null) {
                        setStatus("Поток не найден, попробуйте другой канал");
                        return;
                    }
                    startStream(url, false, null);
                }
            });
        }
    }

    @OptIn(markerClass = UnstableApi.class)
    private void startStream(final String url, final boolean audioOnly, final String name) {
        stopAll();
        setStatus("");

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
                mb.setLiveConfiguration(new MediaItem.LiveConfiguration.Builder()
                        .setTargetOffsetMs(4000)
                        .setMinPlaybackSpeed(0.97f)
                        .setMaxPlaybackSpeed(1.08f)
                        .build());
            }
            player.setMediaItem(mb.build());
            player.setPlayWhenReady(true);

            player.addListener(new Player.Listener() {
                @Override public void onPlaybackStateChanged(int state) {
                    if (state == Player.STATE_READY) {
                        setStatus("");
                        if (!audioOnly) seekLiveEdge();
                    } else if (state == Player.STATE_BUFFERING) {
                        setStatus("Буферизация…");
                    } else if (state == Player.STATE_ENDED) {
                        setStatus("Поток завершён");
                    }
                }

                @Override public void onPlayerError(PlaybackException e) {
                    if (retries < 2) {
                        retries++;
                        setStatus("Переподключение (" + retries + ")…");
                        ui.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (playing) startStream(url, audioOnly, name);
                            }
                        }, 1500);
                    } else if (audioOnly && radioFallback == null) {
                        setStatus("Пробую второй плеер…");
                        startRadio(url);
                    } else {
                        setStatus("Ошибка потока — выберите другой канал");
                    }
                }
            });

            player.prepare();
            startLiveWatchdog(audioOnly);
        } catch (Exception e) {
            setStatus("Ошибка: " + e.getMessage());
        }
    }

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
            setStatus("Радио недоступно — попробуйте позже");
            return;
        }
        stopAll();
        try {
            radioFallback = new MediaPlayer();
            radioFallback.setAudioStreamType(AudioManager.STREAM_MUSIC);
            radioFallback.setDataSource(url);
            radioFallback.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    setStatus("Играет радио");
                    mp.start();
                }
            });
            radioFallback.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    setStatus("Пробую второй плеер…");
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

    // ================= клавиши =================

    @Override
    public boolean onKeyDown(int code, KeyEvent ev) {
        // OK / Enter по текущему фокусу — работаем даже если фокус на самом GridView
        if (code == KeyEvent.KEYCODE_DPAD_CENTER
                || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            View f = getCurrentFocus();
            if (f != null && f.getId() == grid.getId()) {
                int pos = grid.getSelectedItemPosition();
                if (pos >= 0 && pos < items.size()) {
                    play(items.get(pos));
                    return true;
                }
            }
        }

        if (playing && (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU)) {
            playing = false;
            stopAll();
            currentName = "";
            setStatus("");
            applyLayout();
            grid.requestFocus();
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
        float k = w / 800f;
        float v = base * Math.max(0.75f, Math.min(1.6f, k));
        return Math.max(min, Math.min(max, v));
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
