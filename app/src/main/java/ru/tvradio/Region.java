package ru.tvradio;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Определение региона по IP.
 *
 * Сайт каналов принимает параметр region=NN, где NN — код региона
 * (как автомобильный код субъекта РФ: 71 = Тульская область, 77 = Москва и т.д.).
 * Определяем область через бесплатный geo-API и переводим название в код.
 */
public class Region {

    public static volatile String city = "";
    public static volatile String area = "";
    public static volatile boolean detected = false;

    /** Название области (англ., как отдаёт ip-api) -> код региона. */
    private static final Map<String, String> CODES = new LinkedHashMap<String, String>();

    static {
        // порядок важен: сначала более специфичные названия
        CODES.put("saint petersburg", "78");
        CODES.put("st. petersburg", "78");
        CODES.put("moscow city", "77");
        CODES.put("moscow", "50");
        CODES.put("tula", "71");
        CODES.put("kaluga", "40");
        CODES.put("ryazan", "62");
        CODES.put("tver", "69");
        CODES.put("yaroslavl", "76");
        CODES.put("vladimir", "33");
        CODES.put("ivanovo", "37");
        CODES.put("smolensk", "67");
        CODES.put("bryansk", "32");
        CODES.put("orel", "57");
        CODES.put("oryol", "57");
        CODES.put("kursk", "46");
        CODES.put("belgorod", "31");
        CODES.put("lipetsk", "48");
        CODES.put("tambov", "68");
        CODES.put("voronezh", "36");
        CODES.put("nizhny novgorod", "52");
        CODES.put("nizhniy novgorod", "52");
        CODES.put("kirov", "43");
        CODES.put("penza", "58");
        CODES.put("ulyanovsk", "73");
        CODES.put("samara", "63");
        CODES.put("saratov", "64");
        CODES.put("volgograd", "34");
        CODES.put("rostov", "61");
        CODES.put("krasnodar", "23");
        CODES.put("stavropol", "26");
        CODES.put("astrakhan", "30");
        CODES.put("kazan", "16");
        CODES.put("tatarstan", "16");
        CODES.put("bashkortostan", "02");
        CODES.put("ufa", "02");
        CODES.put("perm", "59");
        CODES.put("ekaterinburg", "66");
        CODES.put("sverdlovsk", "66");
        CODES.put("chelyabinsk", "74");
        CODES.put("tumen", "72");
        CODES.put("tyumen", "72");
        CODES.put("omsk", "55");
        CODES.put("novosibirsk", "54");
        CODES.put("kemerovo", "42");
        CODES.put("krasnoyarsk", "24");
        CODES.put("irkutsk", "38");
        CODES.put("buryatia", "03");
        CODES.put("zabaykalsky", "75");
        CODES.put("primorsky", "25");
        CODES.put("vladivostok", "25");
        CODES.put("khabarovsk", "27");
        CODES.put("amur", "28");
        CODES.put("sakha", "14");
        CODES.put("yakutsk", "14");
        CODES.put("kaliningrad", "39");
        CODES.put("murmansk", "51");
        CODES.put("arkhangelsk", "29");
        CODES.put("vologda", "35");
        CODES.put("novgorod", "53");
        CODES.put("pskov", "60");
        CODES.put("karelia", "10");
        CODES.put("komi", "11");
        CODES.put("udmurt", "18");
        CODES.put("chuvash", "21");
        CODES.put("mari el", "12");
        CODES.put("mordovia", "13");
        CODES.put("kabardino", "07");
        CODES.put("karachay", "09");
        CODES.put("dagestan", "05");
        CODES.put("chechnya", "95");
        CODES.put("ingushetia", "06");
        CODES.put("north ossetia", "15");
        CODES.put("adygea", "01");
        CODES.put("kalmykia", "08");
    }

    /** Определить регион по IP (в фоновом потоке); onDone вызовется в конце. */
    public static void detect(final Runnable onDone) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject o = getJson("http://ip-api.com/json/?fields=status,countryCode,regionName,city");
                    if (o != null && "success".equals(o.optString("status"))
                            && "RU".equalsIgnoreCase(o.optString("countryCode", ""))) {
                        city = o.optString("city", "");
                        area = o.optString("regionName", "");
                        detected = true;

                        String code = codeFor(area);
                        if (code != null) Data.REGION = code;   // подставляем в ссылки каналов
                    }
                } catch (Exception ignored) {}
                if (onDone != null) onDone.run();
            }
        }).start();
    }

    private static String codeFor(String regionName) {
        if (regionName == null) return null;
        String s = regionName.toLowerCase();
        for (Map.Entry<String, String> e : CODES.entrySet()) {
            if (s.contains(e.getKey())) return e.getValue();
        }
        return null;
    }

    private static JSONObject getJson(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "TvRadio/1.0");
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return new JSONObject(sb.toString());
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) try { c.disconnect(); } catch (Exception ignored) {}
        }
    }

    public static String describe() {
        if (!detected) return "";
        if (city != null && city.length() > 0 && area != null && area.length() > 0
                && !city.equalsIgnoreCase(area)) {
            return city + ", " + area;
        }
        return city != null && city.length() > 0 ? city : area;
    }
}
