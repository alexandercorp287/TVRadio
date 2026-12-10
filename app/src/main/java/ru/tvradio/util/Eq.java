package ru.tvradio.util;

import android.media.audiofx.Equalizer;

/**
 * Обёртка над системным эквалайзером.
 * Работает через аудио-сессию плеера (ExoPlayer или MediaPlayer).
 * Уровни — в миллибелах: 100 мБ = 1 дБ.
 */
public class Eq {

    private Equalizer eq;
    private int sessionId = -1;

    /** Подключить эквалайзер к аудио-сессии. false — устройство не дало доступ. */
    public boolean attach(int sessionId) {
        if (this.sessionId == sessionId && eq != null) return true;
        release();
        if (sessionId == 0) return false;
        try {
            eq = new Equalizer(0, sessionId);
            eq.setEnabled(true);
            this.sessionId = sessionId;
            return true;
        } catch (Exception e) {
            eq = null;
            this.sessionId = -1;
            return false;
        }
    }

    public void release() {
        if (eq != null) {
            try { eq.setEnabled(false); } catch (Exception ignored) {}
            try { eq.release(); } catch (Exception ignored) {}
            eq = null;
        }
        sessionId = -1;
    }

    public boolean ready() { return eq != null; }

    public int bands() {
        return eq == null ? 0 : eq.getNumberOfBands();
    }

    public short minLevel() {
        try { return eq == null ? -1500 : eq.getBandLevelRange()[0]; } catch (Exception e) { return -1500; }
    }

    public short maxLevel() {
        try { return eq == null ? 1500 : eq.getBandLevelRange()[1]; } catch (Exception e) { return 1500; }
    }

    public short bandLevel(int band) {
        try { return eq == null ? 0 : eq.getBandLevel((short) band); } catch (Exception e) { return 0; }
    }

    public void setBandLevel(int band, short millibel) {
        if (eq == null) return;
        short v = millibel;
        if (v < minLevel()) v = minLevel();
        if (v > maxLevel()) v = maxLevel();
        try { eq.setBandLevel((short) band, v); } catch (Exception ignored) {}
    }

    /** Частота полосы для подписи: 60 Гц / 910 / 3.6k / 14k. */
    public String bandFreq(int band) {
        try {
            int hz = eq.getCenterFreq((short) band) / 1000;
            if (hz >= 1000) {
                float k = hz / 1000f;
                String s = k >= 10 ? String.valueOf(Math.round(k)) : String.format("%.1f", k).replace(".0", "");
                return s + "k";
            }
            return String.valueOf(hz);
        } catch (Exception e) {
            return "?";
        }
    }

    public int presets() {
        try { return eq == null ? 0 : eq.getNumberOfPresets(); } catch (Exception e) { return 0; }
    }

    public String presetName(int i) {
        try { return eq == null ? "" : eq.getPresetName((short) i); } catch (Exception e) { return ""; }
    }

    public void usePreset(int i) {
        if (eq == null) return;
        try { eq.usePreset((short) i); } catch (Exception ignored) {}
    }

    public void reset() {
        if (eq == null) return;
        for (int b = 0; b < bands(); b++) setBandLevel(b, (short) 0);
    }

    /** Сдвиг всех полос на delta миллибел (для «+1 дБ» / «−1 дБ» по всему спектру). */
    public void shiftAll(short delta) {
        if (eq == null) return;
        for (int b = 0; b < bands(); b++) {
            setBandLevel(b, (short) (bandLevel(b) + delta));
        }
    }

    public String levelText(int band) {
        short mb = bandLevel(band);
        int db10 = Math.round(mb / 100f);          // десятые доли дБ
        String sign = db10 > 0 ? "+" : (db10 < 0 ? "" : " ");
        if (db10 % 10 == 0) return sign + (db10 / 10) + " дБ";
        return sign + String.format("%.1f", db10 / 10f) + " дБ";
    }
}
