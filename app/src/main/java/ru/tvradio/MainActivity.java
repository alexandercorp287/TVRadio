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

import ru.tvradio.util.Eq;
import ru.tvradio.util.RadioWave;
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
    private int radioAttempt = 0;
    private int radioStep = 0;   // 0=MediaPlayer, 1=ExoPlayer, 2=MediaPlayer http
    private String radioUrl = null;

    // эквалайзер
    private final Eq eq = new Eq();
    private LinearLayout eqPanel;
    private TextView eqFabView;
    private RadioWave wave;
    private boolean radioMode = false;   // true — играет радио (эквалайзер доступен)
    private TextView eqBandText;
    private int eqBand = 0;
    private boolean eqOn = true;
    private int eqAudioSession = 0;
    private int pendingEqSession = 0;
    private boolean eqWanted = false;          // пользователь открывал эквалайзер
    private short[] eqLevels = new short[0];   // сохранённые уровни полос
    private int eqPresetIdx = 0;   // подключаем только когда панель реально открыли

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        enableModernTls();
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
        spacing(logo, 0.12f);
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

        tabTv.setId(2001);
        tabRadio.setId(2002);
        tabTv.setNextFocusDownId(1001);
        tabRadio.setNextFocusDownId(1001);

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

        wave = new RadioWave(this);
        wave.setVisibility(View.GONE);
        videoFrame.addView(wave, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildEqPanel(videoFrame);

        final TextView eqFab = new TextView(this);
        eqFab.setText("ЭКВАЛАЙЗЕР");
        eqFab.setTextColor(C_TEXT);
        eqFab.setTextSize(scale(11f, 9f, 14f));
        spacing(eqFab, 0.1f);
        eqFab.setPadding(dp(14), dp(9), dp(14), dp(9));
        eqFab.setBackgroundResource(R.drawable.tile_selector);
        eqFab.setFocusable(true);
        eqFab.setClickable(true);
        eqFab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleEqPanel(); }
        });
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fabLp.gravity = Gravity.TOP | Gravity.END;
        fabLp.setMargins(0, dp(12), dp(14), 0);
        videoFrame.addView(eqFab, fabLp);
        eqFabView = eqFab;
        eqFab.setVisibility(View.GONE);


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
        spacing(head, 0.18f);
        head.setPadding(dp(6), 0, 0, dp(8));
        sidePanel.addView(head);

        grid = new GridView(this);
        grid.setId(1001);
        grid.setNumColumns(2);
        grid.setVerticalSpacing(dp(8));
        grid.setHorizontalSpacing(dp(8));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(R.drawable.tile_highlight);
        grid.setDrawSelectorOnTop(true);
        grid.setClipToPadding(false);
        grid.setPadding(0, 0, 0, dp(4));
        grid.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        grid.setFocusable(true);
        grid.setFocusableInTouchMode(true);
        grid.setNextFocusUpId(2001);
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

        // ТВ: сразу ставим фокус на список, чтобы пульт работал без лишних нажатий
        grid.post(new Runnable() {
            @Override public void run() {
                grid.requestFocus();
                grid.setSelection(0);
            }
        });
    }

    /** Сообщение показываем в нижней строке, чтобы не залезать на видео. */
    private void setStatus(String msg) {
        if (footer == null) return;
        if (msg == null || msg.length() == 0) {
            footer.setText(currentName.length() > 0
                    ? currentName + "    ·    " + HINT_PLAY
                    : HINT);
        } else {
            footer.setText(msg);
        }
    }

    private static final String HINT = "OK — смотреть    ← → ↑ ↓ — выбор    MENU — ТВ/радио";
    private static final String HINT_PLAY = "MENU — эквалайзер    BACK — к списку";

    // ================= мелкие помощники UI =================

    private TextView makeTab(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(C_DIM);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(scale(12f, 10f, 15f));
        spacing(t, 0.08f);
        t.setPadding(dp(16), dp(9), dp(16), dp(9));
        t.setFocusable(true);
        t.setFocusableInTouchMode(true);
        t.setClickable(true);
        t.setBackgroundResource(R.drawable.tile_selector);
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

        // ТВ: нижняя табличка тоже убирается, остаётся только картинка
        boolean hideFooter = playing && !radioMode;
        if (footer != null) footer.setVisibility(hideFooter ? View.GONE : View.VISIBLE);
        boolean showEq = playing && radioMode;
        if (eqFabView != null) eqFabView.setVisibility(showEq ? View.VISIBLE : View.GONE);
        if (!showEq && eqPanel != null) eqPanel.setVisibility(View.GONE);
        if (wave != null) {
            wave.setVisibility(radioMode && playing ? View.VISIBLE : View.GONE);
            if (radioMode && playing) wave.startRunning(); else wave.stopRunning();
        }
        if (surface != null) surface.setVisibility(radioMode ? View.GONE : View.VISIBLE);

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
                if (grid != null) {
                    grid.requestFocus();
                    if (grid.getCount() > 0) grid.setSelection(0);
                }
            }
        });
    }

    /** Переключить ТВ <-> Радио (для пультов без прямого доступа к вкладкам). */
    private void toggleMode() {
        switchMode(!tvMode);
    }

    private void highlightTab() {
        tabTv.setTextColor(tvMode ? C_ACCENT : C_DIM);
        tabRadio.setTextColor(tvMode ? C_DIM : C_ACCENT);
        tabTv.getPaint().setFakeBoldText(true);
        // «вверх» из списка ведёт на активную вкладку
        if (grid != null) grid.setNextFocusUpId(tvMode ? 2001 : 2002);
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
            tile.setBackgroundResource(R.drawable.tile);
            tile.setFocusable(false);
            tile.setClickable(false);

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


    // ================= эквалайзер =================

    /** Панель эквалайзера поверх видео: пресеты + полосы −1/+1 дБ. */
    private void buildEqPanel(FrameLayout host) {
        eqPanel = new LinearLayout(this);
        eqPanel.setOrientation(LinearLayout.VERTICAL);
        eqPanel.setBackgroundColor(0xE6101319);
        eqPanel.setPadding(dp(14), dp(10), dp(14), dp(10));
        eqPanel.setVisibility(View.GONE);

        TextView head = new TextView(this);
        head.setText("ЭКВАЛАЙЗЕР");
        head.setTextColor(C_DIM);
        head.setTextSize(scale(11f, 9f, 14f));
        spacing(head, 0.16f);
        eqPanel.addView(head);

        // пресеты
        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(6);
        eqPanel.addView(presets, plp);

        // полоса + уровень
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(8);
        eqPanel.addView(row, rlp);

        row.addView(eqBtn("◀", new View.OnClickListener() {
            @Override public void onClick(View v) { changeBand(-1); }
        }));

        eqBandText = new TextView(this);
        eqBandText.setTextColor(C_TEXT);
        eqBandText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        eqBandText.setTextSize(scale(14f, 11f, 18f));
        eqBandText.setGravity(Gravity.CENTER);
        eqBandText.setPadding(dp(14), 0, dp(14), 0);
        eqBandText.setMinWidth(dp(120));
        row.addView(eqBandText);

        row.addView(eqBtn("▶", new View.OnClickListener() {
            @Override public void onClick(View v) { changeBand(1); }
        }));

        row.addView(spacer(dp(16)));

        row.addView(eqBtn("−1 дБ", new View.OnClickListener() {
            @Override public void onClick(View v) { nudge((short) -100); }
        }));
        row.addView(eqBtn("+1 дБ", new View.OnClickListener() {
            @Override public void onClick(View v) { nudge((short) 100); }
        }));
        row.addView(eqBtn("СБРОС", new View.OnClickListener() {
            @Override public void onClick(View v) { eq.reset(); eqPresetIdx = 0; saveEqLevels(); refreshEqText(); }
        }));
        row.addView(eqBtn("ЗАКРЫТЬ", new View.OnClickListener() {
            @Override public void onClick(View v) { eqPanel.setVisibility(View.GONE); }
        }));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        host.addView(eqPanel, lp);
    }

    /** Пресеты в завис. от числа полос: плоский/бас/вокал/рок/классика. */
    private void fillPresets(LinearLayout host) {
        host.removeAllViews();
        int bands = eq.bands();
        if (bands <= 0) {
            host.addView(eqBtn("ЭКВАЛАЙЗЕР НЕДОСТУПЕН", new View.OnClickListener() {
                @Override public void onClick(View v) { eqPanel.setVisibility(View.GONE); }
            }));
            return;
        }
        String[] names = {"ПЛОСКИЙ", "БАС", "ВОКАЛ", "РОК", "КЛАССИКА", "ПОП"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            host.addView(eqBtn(names[i], new View.OnClickListener() {
                @Override public void onClick(View v) { applyPreset(idx); }
            }));
        }
    }

    private void applyPreset(int idx) {
        int bands = eq.bands();
        if (bands <= 0) return;
        eq.reset();
        short min = eq.minLevel(), max = eq.maxLevel();
        short[] curve;
        switch (idx) {
            case 1: curve = new short[]{ 900, 600, 200, 0, -100, -100 }; break;      // бас
            case 2: curve = new short[]{ -300, -100, 400, 700, 500, 0 }; break;      // вокал
            case 3: curve = new short[]{ 600, 300, -100, 200, 500, 600 }; break;     // рок
            case 4: curve = new short[]{ 400, 200, -100, 0, 300, 500 }; break;       // классика
            case 5: curve = new short[]{ -100, 200, 500, 300, 0, -200 }; break;      // поп
            default: curve = new short[]{ 0, 0, 0, 0, 0, 0 };                        // плоский
        }
        for (int b = 0; b < bands; b++) {
            short v = curve[Math.min(curve.length - 1, b * curve.length / Math.max(1, bands))];
            if (v < min) v = min;
            if (v > max) v = max;
            eq.setBandLevel(b, v);
        }
        eqPresetIdx = idx;
        saveEqLevels();
        refreshEqText();
    }

    private void changeBand(int dir) {
        saveEqLevels();
        int bands = eq.bands();
        if (bands <= 0) return;
        eqBand = (eqBand + dir + bands) % bands;
        refreshEqText();
    }

    private void nudge(short millibel) {
        if (eq.bands() <= 0) return;
        int session = 0;
        if (eqBand >= 0 && eqBand < eq.bands()) {
            eq.setBandLevel(eqBand, (short) (eq.bandLevel(eqBand) + millibel));
        }
        saveEqLevels();
        refreshEqText();
    }

    private void refreshEqText() {
        if (eqBandText == null) return;
        int bands = eq.bands();
        if (bands <= 0) { eqBandText.setText("нет доступа"); return; }
        if (eqBand >= bands) eqBand = 0;
        eqBandText.setText(eq.bandFreq(eqBand) + " Гц   " + eq.levelText(eqBand));
    }

    private TextView eqBtn(String text, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(C_TEXT);
        t.setTextSize(scale(12f, 10f, 15f));
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackgroundResource(R.drawable.tile_selector);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private View spacer(int w) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(w, 1));
        return v;
    }

    /** Сохранить текущие уровни полос, чтобы восстановить их после перезапуска плеера. */
    private void saveEqLevels() {
        int b = eq.bands();
        if (b <= 0) return;
        eqLevels = new short[b];
        for (int i = 0; i < b; i++) eqLevels[i] = eq.bandLevel(i);
    }

    /** Применить сохранённые уровни к свежеподключённому эквалайзеру. */
    private void restoreEqLevels() {
        if (!eq.ready()) return;
        int bands = eq.bands();
        for (int i = 0; i < bands && i < eqLevels.length; i++) {
            eq.setBandLevel(i, eqLevels[i]);
        }
    }

    /**
     * Подключить эквалайзер к НОВОМУ (ещё не играющему) MediaPlayer.
     * Делать это нужно до setDataSource/prepare — иначе на многих прошивках
     * привязка AudioEffect к живой сессии останавливает воспроизведение.
     */
    private void attachEqToNewPlayer(MediaPlayer mp) {
        if (!eqWanted || mp == null) return;
        try {
            int session = mp.getAudioSessionId();
            if (session == 0) return;
            if (eq.attach(session)) {
                eqOn = true;
                if (eqLevels.length > 0) restoreEqLevels();
                else if (eqPresetIdx > 0) applyPreset(eqPresetIdx);
                fillPresets((LinearLayout) eqPanel.getChildAt(1));
                refreshEqText();
            }
        } catch (Exception ignored) {}
    }

    private void toggleEqPanel() {
        if (eqPanel == null) return;
        if (eqPanel.getVisibility() == View.VISIBLE) {
            eqPanel.setVisibility(View.GONE);
            return;
        }

        eqWanted = true;

        // радио играет через MediaPlayer, а эквалайзер к нему ещё не привязан —
        // перезапускаем поток, чтобы AudioEffect встал до start()
        if (radioMode && !eq.ready() && radioUrl != null) {
            setStatus("Включаю эквалайзер…");
            startRadio(radioUrl);
        }

        fillPresets((LinearLayout) eqPanel.getChildAt(1));
        refreshEqText();
        eqPanel.setVisibility(View.VISIBLE);
        eqPanel.requestFocus();
    }

    // ================= воспроизведение =================

    private void play(Data.Item item) {
        stopAll();
        retries = 0;
        radioRounds = 0;
        currentName = item.name;
        radioMode = !item.isTv;
        playing = true;
        applyLayout();

        if (!item.isTv) {
            radioUrl = item.id;
            radioAttempt = 0;
            radioStep = 0;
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

                @Override public void onDenied(String reason) {
                    // геоблок: показываем поверх видео понятное объяснение
                    setStatus(reason + " · нужен российский IP или VPN");
                    deniedOverlay(reason);
                }
            });
        }
    }

    /** Крупное пояснение поверх видео, если канал закрыт по региону. */
    private void deniedOverlay(String reason) {
        if (wave == null) return;
        TextView t = new TextView(this);
        t.setText(reason + "\n\nВключите российский IP — VPN на телевизоре или на роутере — и выберите канал снова.");
        t.setTextColor(C_TEXT);
        t.setTextSize(scale(15f, 12f, 20f));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(40), dp(30), dp(40), dp(30));
        t.setBackgroundColor(0xE60B0D12);

        FrameLayout frame = (FrameLayout) videoBox.getChildAt(0);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        frame.addView(t, lp);

        // уберём через 8 секунд
        final TextView victim = t;
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    ViewGroup parent = (ViewGroup) victim.getParent();
                    if (parent != null) parent.removeView(victim);
                } catch (Exception ignored) {}
            }
        }, 8000);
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
            if (eqWanted) {
                try {
                    int session = player.getAudioSessionId();
                    if (session != 0 && eq.attach(session)) {
                        eqOn = true;
                        if (eqLevels.length > 0) restoreEqLevels();
                    }
                } catch (Exception ignored) {}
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
                    } else if (audioOnly) {
                        radioNextAttempt(url, "ExoPlayer");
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

    /**
     * Радио: три попытки подряд.
     * 1) MediaPlayer + https (правильно читает ICY-метаданные AAC)
     * 2) ExoPlayer + https
     * 3) MediaPlayer + http (если на устройстве старый TLS)
     */
    private void startRadio(final String url) {
        stopAll();
        radioAttempt++;
        try {
            radioFallback = new MediaPlayer();
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                radioFallback.setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
            } else {
                radioFallback.setAudioStreamType(AudioManager.STREAM_MUSIC);
            }
            attachEqToNewPlayer(radioFallback);   // строго до prepare
            radioFallback.setDataSource(url);
            radioFallback.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    setStatus("Играет радио");
                    mp.start();
                }
            });
            radioFallback.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    radioNextAttempt(url, "MediaPlayer " + what + "/" + extra);
                    return true;
                }
            });
            radioFallback.prepareAsync();
        } catch (Exception e) {
            radioNextAttempt(url, "исключение " + e.getClass().getSimpleName());
        }
    }

    /** Следующая попытка воспроизведения радио. */
    private void radioNextAttempt(String url, String why) {
        android.util.Log.w("TVRadio", "радио: шаг " + radioStep + " не удался (" + why + ")");
        radioStep++;
        if (radioStep == 1) {
            setStatus("Пробую другой плеер…");
            startStream(url, true, null);
            return;
        }
        if (radioStep == 2 && url.startsWith("https://")) {
            String plain = "http://" + url.substring(8);
            setStatus("Пробую без шифрования…");
            startRadio(plain);
            return;
        }
        setStatus("Радио недоступно — выберите другую станцию");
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

        // MENU вне просмотра — переключение ТВ/Радио (на пультах без вкладок)
        if (!playing && code == KeyEvent.KEYCODE_MENU) {
            toggleMode();
            return true;
        }

        // OK/Enter на вкладке
        if (!playing && (code == KeyEvent.KEYCODE_DPAD_CENTER
                || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            View f = getCurrentFocus();
            if (f != null && f.getId() == 2001) { switchMode(true); return true; }
            if (f != null && f.getId() == 2002) { switchMode(false); return true; }
        }

        if (playing && radioMode && code == KeyEvent.KEYCODE_MENU) {
            toggleEqPanel();
            return true;
        }

        if (playing && code == KeyEvent.KEYCODE_BACK) {
            if (eqPanel != null && eqPanel.getVisibility() == View.VISIBLE) {
                eqPanel.setVisibility(View.GONE);
                setStatus("");
                return true;
            }
            playing = false;
            radioMode = false;
            stopAll();
            eq.release();
            eqPanel.setVisibility(View.GONE);
            if (wave != null) { wave.stopRunning(); wave.setVisibility(View.GONE); }
            if (surface != null) surface.setVisibility(View.VISIBLE);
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

    /** На Android 4.x TLS 1.2 выключен по умолчанию — включаем вручную, иначе https не откроется. */
    private void enableModernTls() {
        if (android.os.Build.VERSION.SDK_INT >= 21) return;
        try {
            javax.net.ssl.SSLContext ctx = javax.net.ssl.SSLContext.getInstance("TLS");
            ctx.init(null, null, null);
            javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(ctx.getSocketFactory());
        } catch (Exception ignored) {}
    }

    /** setLetterSpacing появился только в Android 5.0 — на 4.x просто пропускаем. */
    private void spacing(TextView t, float v) {
        if (android.os.Build.VERSION.SDK_INT >= 21) t.setLetterSpacing(v);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
