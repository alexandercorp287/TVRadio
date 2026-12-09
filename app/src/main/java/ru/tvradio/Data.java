package ru.tvradio;

import java.util.ArrayList;
import java.util.List;

/**
 * Списки каналов и радиостанций.
 *
 * Каналы: страницы russia-tv.online/<slug>?region=NN — поток перехватывается в WebView.
 * Регион NN определяется автоматически по IP (см. Region.java) и подставляется в ссылку.
 */
public class Data {

    /** Текущий регион для ссылок каналов (ISO-номер, который понимает сайт). */
    public static volatile String REGION = "";  // пусто = регион определяет сам сайт

    public static class Item {
        public final String name;
        public final String id;
        public final boolean isTv;

        public Item(String name, String id, boolean isTv) {
            this.name = name;
            this.id = id;
            this.isTv = isTv;
        }

        /** Страница канала (нужен перехват потока в WebView). */
        public boolean isPage() {
            return isTv && id.startsWith("http");
        }

        @Override public String toString() { return name; }
    }

    private static final String BASE = "https://russia-tv.online/";

    public static List<Item> tv() {
        String r = REGION;
        List<Item> l = new ArrayList<>();
        ch(l, "Первый канал",       "1kanal", r);
        ch(l, "Россия 1",           "rossia1", r);
        ch(l, "Матч",               "match", r);
        ch(l, "НТВ",                "ntv", r);
        ch(l, "Пятый канал",        "5kanal", r);
        ch(l, "Россия К",           "russiak", r);
        ch(l, "Россия 24",          "rossia24", r);
        ch(l, "Карусель",           "karusel", r);
        ch(l, "ОТР",                "otr", r);
        ch(l, "ТВЦ",                "tvc", r);
        ch(l, "РЕН ТВ",             "rentv", r);
        ch(l, "СПАС",               "spas", r);
        ch(l, "СТС",                "sts", r);
        ch(l, "Домашний",           "domashniy", r);
        ch(l, "ТВ3",                "tv3", r);
        ch(l, "Пятница",            "pyatnica", r);
        ch(l, "Звезда",             "zvezda", r);
        ch(l, "МИР",                "mir", r);
        ch(l, "ТНТ",                "tnt", r);
        ch(l, "Муз-ТВ",             "muztv", r);
        ch(l, "Че",                 "che", r);
        ch(l, "ТНТ4",               "tnt4", r);
        ch(l, "Ю",                  "channelu", r);
        ch(l, "Суббота",            "super", r);
        ch(l, "СТС Лав",            "stslove", r);
        ch(l, "2x2",                "2x2", r);
        ch(l, "Советские мультики", "rusmult", r);
        ch(l, "BRIDGE CLASSIC",     "br_classic", r);
        ch(l, "BRIDGE HIT",         "br_dance", r);
        ch(l, "BRIDGE ROCK",        "br_rock", r);
        ch(l, "BRIDGE",             "bridgetv", r);
        ch(l, "Мир сериала",        "mir-seriala", r);
        ch(l, "Хоррор ТВ",          "horror_tv", r);
        ch(l, "Роман",              "roman", r);
        return l;
    }

    public static List<Item> radio() {
        List<Item> l = new ArrayList<>();
        add(l, "Record",              "https://radiorecord.hostingradio.ru/rr_main96.aacp");
        add(l, "Summer Dance",        "https://radiorecord.hostingradio.ru/summerparty96.aacp");
        add(l, "Organic",             "https://radiorecord.hostingradio.ru/organic96.aacp");
        add(l, "Ambient",             "https://radiorecord.hostingradio.ru/ambient96.aacp");
        add(l, "Chill House",         "https://radiorecord.hostingradio.ru/chillhouse96.aacp");
        add(l, "Lo-Fi",               "https://radiorecord.hostingradio.ru/lofi96.aacp");
        add(l, "Dream Pop",           "https://radiorecord.hostingradio.ru/dreampop96.aacp");
        add(l, "Innocence",           "https://radiorecord.hostingradio.ru/ibiza96.aacp");
        add(l, "Deep",                "https://radiorecord.hostingradio.ru/deep96.aacp");
        add(l, "Tech House",          "https://radiorecord.hostingradio.ru/techouse96.aacp");
        add(l, "Russian Mix",         "https://radiorecord.hostingradio.ru/rus96.aacp");
        add(l, "Chill-Out",           "https://radiorecord.hostingradio.ru/chil96.aacp");
        add(l, "Pirate Station",      "https://radiorecord.hostingradio.ru/ps96.aacp");
        add(l, "Маятник Фуко",        "https://radiorecord.hostingradio.ru/mf96.aacp");
        add(l, "Black Rap",           "https://radiorecord.hostingradio.ru/yo96.aacp");
        add(l, "Trancemission",       "https://radiorecord.hostingradio.ru/tm96.aacp");
        add(l, "Megamix",             "https://radiorecord.hostingradio.ru/mix96.aacp");
        add(l, "Record Gold",         "https://radiorecord.hostingradio.ru/gold96.aacp");
        add(l, "Big Hits",            "https://radiorecord.hostingradio.ru/bighits96.aacp");
        add(l, "Remix",               "https://radiorecord.hostingradio.ru/rmx96.aacp");
        add(l, "Russian Hits",        "https://radiorecord.hostingradio.ru/russianhits96.aacp");
        add(l, "Супердискотека 90-х", "https://radiorecord.hostingradio.ru/sd9096.aacp");
        add(l, "Russian Gold",        "https://radiorecord.hostingradio.ru/russiangold96.aacp");
        add(l, "Bass House",          "https://radiorecord.hostingradio.ru/jackin96.aacp");
        add(l, "VIP House",           "https://radiorecord.hostingradio.ru/vip96.aacp");
        add(l, "Trance Classics",     "https://radiorecord.hostingradio.ru/trancehits96.aacp");
        add(l, "House Hits",          "https://radiorecord.hostingradio.ru/househits96.aacp");
        add(l, "EDM",                 "https://radiorecord.hostingradio.ru/club96.aacp");
        add(l, "Minimal/Tech",        "https://radiorecord.hostingradio.ru/mini96.aacp");
        add(l, "Tropical",            "https://radiorecord.hostingradio.ru/trop96.aacp");
        add(l, "House Classics",      "https://radiorecord.hostingradio.ru/houseclss96.aacp");
        add(l, "D'n'B Classics",      "https://radiorecord.hostingradio.ru/drumhits96.aacp");
        add(l, "EDM Classics",        "https://radiorecord.hostingradio.ru/edmhits96.aacp");
        add(l, "Future House",        "https://radiorecord.hostingradio.ru/fut96.aacp");
        add(l, "Trap",                "https://radiorecord.hostingradio.ru/trap96.aacp");
        add(l, "Rap Classics",        "https://radiorecord.hostingradio.ru/rapclassics96.aacp");
        add(l, "Progressive",         "https://radiorecord.hostingradio.ru/progr96.aacp");
        add(l, "Breaks",              "https://radiorecord.hostingradio.ru/brks96.aacp");
        add(l, "Trancehouse",         "https://radiorecord.hostingradio.ru/trancehouse96.aacp");
        return l;
    }

    private static void ch(List<Item> l, String name, String slug, String region) {
        String url = region.length() > 0 ? BASE + slug + "?region=" + region : BASE + slug;
        l.add(new Item(name, url, true));
    }

    private static void add(List<Item> l, String name, String url) {
        l.add(new Item(name, url, false));
    }
}
