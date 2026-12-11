# Исходники и сборка

В репозитории лежит изменённая серверная и клиентская часть BrainOut. Это неофициальная
модификация для игры с друзьями; оригинальный BrainOut/Deadlands создан **desertkun**.

## Что включено

- `src/client` — клиент, интерфейсы, казино, продажа, коллекция, локализация.
- `src/server` — сервер, свободная игра, охрана бункера, зомби, скины.
- `src/core`, `src/desktop`, `src/bin`, `src/data` — общие модули, запуск и данные.
- `src/build.gradle`, `settings.gradle`, `gradlew` — сборка Gradle.

Не включены:

- `base/` — игровые ресурсы и библиотеки, они не относятся к исходникам и весят сотни мегабайт;
- готовые карты и пакеты — они входят в `BrainOut-Server.zip` и обновления клиента;
- `account.txt`, `server/accounts`, `server/backups`, приватный ключ подписи.

## Сборка

Нужен JDK 11 и игровые ресурсы в ожидаемом оригинальном дереве.

```bat
gradlew.bat desktop:dist
gradlew.bat server:dist
```

Результаты:

- `desktop/build/libs/brainout-desktop.jar` — клиент;
- `server/build/libs/brainout-server.jar` — сервер.

Для клиентского обновления положите jar и пакеты в `game/client`:

```
game/client/brainout-desktop.jar
game/client/packages/base.zip
game/client/packages/freeplay.zip
game/client/packages/mainmenu.zip
game/client/packages/sounds.zip
game/client/packages/halloween.zip
```

Затем пересоберите манифест и подпишите его:

```bat
python tools/build.py game
java -cp tools\signer ManifestSigner sign manifest.json keys\manifest-private.b64 manifest.json.sig
python tools/check.py
```

`tools/build.py` обновляет `manifest.json` и `objects/`. После изменения манифеста
**обязательно** переподпишите его, иначе `check.py` и апдейтер отклонят обновление.

## Среда выполнения

Урезанный JRE собирается из полного JDK 11:

```bat
powershell -ExecutionPolicy Bypass -File tools\build-runtime.ps1 -Jdk "C:\Program Files\Java\jdk-11"
```

Скрипт включает модули, нужные клиенту и серверу: `java.desktop`, `java.sql`,
`jdk.httpserver`, `jdk.crypto.ec`, `jdk.charsets` и другие.

## Релиз

`player` и `server` не хранятся в git отдельными копиями. Клиент собирается из
`objects/` по манифесту, сервер берётся из папки `server/` (без `runtime`, аккаунтов
и бэкапов). Полные архивы собирает скрипт:

```bat
python tools/assemble-release.py runtime
```

Он создаёт `dist/BrainOut-Player.zip`, `dist/BrainOut-Server.zip` и
`dist/SHA256SUMS.txt`. Тег `v*` запускает GitHub Actions, который делает то же самое
на Windows и публикует Release.

## Что изменено

- казино: экономика, джекпот, кейсы, анимация, автомат у казино;
- продажа предметов: меню, цены, вес, запрет продажи ближнего боя;
- коллекция: категории, фильтры, скроллбар, постоянные скины;
- охрана бункера: дроп как у банка и запрет выхода из бункера;
- зомби: урон, радиация, скорость, группы и звук;
- куртка, хазмат, фонарик, банк, локализация;
- лаунчер: только host/IP, фиксированные порты, автозапуск без обновления;
- апдейтер: подпись манифеста RSA-2048/SHA-256, транзакционное обновление;
- HTML-карта и скриншоты интерфейсов.

## Лицензия

MIT. Оригинальный проект и ресурсы принадлежат их авторам.
