# 📺 ТВ и Радио — Android TV

Приложение для Android TV (и Android 7.0+), которое превращает телевизор в простой
и быстрый агрегатор **прямых эфиров телеканалов** и **интернет-радио** — без рекламы,
подписок и аккаунтов.

![платформа](https://img.shields.io/badge/platform-Android%20TV%207.0%2B-3DDC84?logo=android&logoColor=white)
![версия](https://img.shields.io/badge/version-1.0-e0189d)
![лицензия](https://img.shields.io/badge/license-MIT-blue)

---

## ✨ Что внутри

### 35 телеканалов

Источник — публичные страницы каналов; поток берётся автоматически:

| # | Канал | # | Канал |
|---|---|---|---|
| 1 | Первый канал | 2 | Россия 1 |
| 3 | Матч | 4 | НТВ |
| 5 | Пятый канал | 6 | Россия К |
| 7 | Россия 24 | 8 | Карусель |
| 9 | ОТР | 10 | ТВЦ |
| 11 | РЕН ТВ | 12 | СПАС |
| 13 | СТС | 14 | Домашний |
| 15 | ТВ3 | 16 | Пятница |
| 17 | Звезда | 18 | МИР |
| 19 | ТНТ | 20 | Муз-ТВ |
| 21 | 360 | 22 | Че |
| 23 | ТНТ4 | 24 | Ю |
| 25 | Суббота | 26 | СТС Лав |
| 27 | 2x2 | 28 | Советские мультики |
| 29 | BRIDGE CLASSIC | 30 | BRIDGE HIT |
| 31 | BRIDGE ROCK | 32 | BRIDGE |
| 33 | Мир сериала | 34 | Хоррор ТВ |
| 35 | Роман |  |  |

Дополнительно в коде остались резервные источники Rutube (РЕН ТВ, Пятница, ТВЦ, Звезда) —
они включаются, если основной источник недоступен.

### 40 радиостанций Record

Record, Summer Dance, Organic, Ambient, Chill House, Lo-Fi, Dream Pop, Innocence,
Deep, Tech House, Russian Mix, Chill-Out, Pirate Station, Маятник Фуко, Black Rap,
Trancemission, Megamix, Record Gold, Big Hits, Remix, Russian Hits,
Супердискотека 90-х, Russian Gold, Bass House, VIP House, Trance Classics,
House Hits, EDM, Minimal/Tech, Tropical, House Classics, D'n'B Classics,
EDM Classics, Future House, Trap, Rap Classics, Progressive, Breaks, Trancehouse.

---

## 🎛 Возможности

- **Две вкладки** — «ТВ» и «Радио», переключение пультом.
- **Сворачивание списка** — при выборе канала боковая панель скрывается, видео
  занимает весь экран. Возврат — кнопка **Back** / **Menu** / **OK**.
- **Экран не гаснет**, пока приложение на переднем плане (`FLAG_KEEP_SCREEN_ON`).
- **Работает с пульта**: стрелки — навигация, OK — выбор, Back — назад.
- **Без рекламы, без аналитики, без интернет-разрешений сверх необходимого**
  (`INTERNET` + `ACCESS_NETWORK_STATE`).
- **Не требует root** и не устанавливает ничего в систему.

## 🧠 Как это работает

Rutube не отдаёт прямую ссылку на поток в HTML — она выдаётся через API и подписана
по времени. Приложение запрашивает:

```
GET https://rutube.ru/api/play/options/<VIDEO_ID>/?format=json
```

и берёт:

- `live_streams.hls[0].url` — для прямых эфиров (`/live/video/<id>/`);
- `video_balancer.m3u8` — для обычных видео (`/video/<id>/`).

Полученный HLS-плейлист играется системным `MediaPlayer`, поэтому ссылки не
«протухают»: каждая ссылка получена в момент запуска канала.

Радио — обычные AAC-потоки `radiorecord.hostingradio.ru`, играются напрямую.

## 📥 Установка

1. Скачайте **`TVRadio.apk`** из [releases](../../releases) (или из корня репозитория).
2. Запишите файл на флешку (FAT32), вставьте в телевизор.
3. Откройте файловый менеджер на ТВ → выберите APK → **Установить**.
   При запросе разрешите установку из неизвестных источников.
4. Запустите приложение **«ТВ и Радио»** из списка приложений.

Установка обновлением — поверх старой версии, настройки не теряются.

## 🛠 Сборка из исходников

Нужны JDK 17+ и Android SDK (platform 34, build-tools 34).

```bash
git clone https://github.com/alexandercorp287/tvradio.git
cd tvradio
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Проект без внешних зависимостей: только Android SDK, `MediaPlayer` и `org.json` —
поэтому собирается быстро и весит меньше 1 МБ.

## ⚠️ Ограничения

- Потоки Rutube доступны не во всех регионах и могут требовать российский IP.
- Приложение не скачивает контент и не обходит защиты — только воспроизводит
  публично доступные трансляции.
- Список каналов и станций задаётся в одном файле
  [`Data.java`](app/src/main/java/ru/tvradio/Data.java) — его легко расширить.
- Права на контент принадлежат правообладателям; приложение — только плеер.

## 🤝 Добавить свой канал

Откройте `app/src/main/java/ru/tvradio/Data.java`:

```java
// телеканал: название + ID видео Rutube
l.add(new Item("Мой канал", "0123456789abcdef0123456789abcdef", true));

// радио: название + прямая ссылка на поток
l.add(new Item("Моя станция", "https://example.com/stream.aac", false));
```

## 📄 Лицензия

MIT — см. [LICENSE](LICENSE). Делайте что хотите, только не продавайте как своё.
