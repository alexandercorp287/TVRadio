package ru.tvradio;

import java.util.ArrayList;
import java.util.List;

/**
 * Списки каналов и радиостанций.
 *
 * Типы источников:
 *  - id из 32 hex-символов  -> Rutube, поток берётся через api/play/options
 *  - id начинается с http   -> страница канала, поток перехватывается в WebView
 *  - isTv == false          -> прямой аудиопоток (радио)
 */
public class Data {

    public static class Item {
        public final String name;
        public final String id;
        public final boolean isTv;

        public Item(String name, String id, boolean isTv) {
            this.name = name;
            this.id = id;
            this.isTv = isTv;
        }

        public boolean isPage() {
            return isTv && id.startsWith("http");
        }

        @Override public String toString() { return name; }
    }

    private static final String P = "https://pervyi-tv.online/";

    public static List<Item> tv() {
        List<Item> l = new ArrayList<>();
        ch(l, "Первый канал",       "1kanal");
        ch(l, "Россия 1",           "rossia1");
        ch(l, "Матч",               "match");
        ch(l, "НТВ",                "ntv");
        ch(l, "Пятый канал",        "5kanal");
        ch(l, "Россия К",           "russiak");
        ch(l, "Россия 24",          "rossia24");
        ch(l, "Карусель",           "karusel");
        ch(l, "ОТР",                "otr");
        ch(l, "ТВЦ",                "tvc");
        ch(l, "РЕН ТВ",             "rentv");
        ch(l, "СПАС",               "spas");
        ch(l, "СТС",                "sts");
        ch(l, "Домашний",           "domashniy");
        ch(l, "ТВ3",                "tv3");
        ch(l, "Пятница",            "pyatnica");
        ch(l, "Звезда",             "zvezda");
        ch(l, "МИР",                "mir");
        ch(l, "ТНТ",                "tnt");
        ch(l, "Муз-ТВ",             "muztv");
        ch(l, "360",                "360sd");
        ch(l, "Че",                 "che");
        ch(l, "ТНТ4",               "tnt4");
        ch(l, "Ю",                  "channelu");
        ch(l, "Суббота",            "super");
        ch(l, "СТС Лав",            "stslove");
        ch(l, "2x2",                "2x2");
        ch(l, "Советские мультики", "rusmult");
        ch(l, "BRIDGE CLASSIC",     "br_classic");
        ch(l, "BRIDGE HIT",         "br_dance");
        ch(l, "BRIDGE ROCK",        "br_rock");
        ch(l, "BRIDGE",             "bridgetv");
        ch(l, "Мир сериала",        "mir-seriala");
        ch(l, "Хоррор ТВ",          "horror_tv");
        ch(l, "Роман",              "roman");
        return l;
    }

    /** Резервный набор Rutube — на случай, если сайт недоступен. */
    public static List<Item> tvRutube() {
        List<Item> l = new ArrayList<>();
        l.add(new Item("РЕН ТВ (Rutube)",  "54395b96ad1a7b49966f46a6eee370a4", true));
        l.add(new Item("Пятница (Rutube)", "9f87a9a0cecbe773be6fddcbd93585ac", true));
        l.add(new Item("ТВЦ (Rutube)",     "92198c96552e3ee4a62cc1735a98ee54", true));
        l.add(new Item("Звезда (Rutube)",  "5ab908fccfac5bb43ef2b1e4182256b0", true));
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

    private static void ch(List<Item> l, String name, String slug) {
        l.add(new Item(name, P + slug, true));
    }

    private static void add(List<Item> l, String name, String url) {
        l.add(new Item(name, url, false));
    }
}
