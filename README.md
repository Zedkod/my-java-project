# URL Shortener (Pet Project)

Консольный сервис сокращения ссылок: короткие коды, лимит переходов,
TTL с автоудалением, UUID-идентификация пользователей.

## Требования

- JDK 17+
- Maven 3.8+

## Установка и запуск

```bash
git clone <your-repo-url>
cd shortener
mvn clean package
java -jar target/shortener-1.0.0.jar
```

При старте приложение печатает UUID текущего пользователя. Параметры
работы читаются из `config.properties` в корне проекта:

```properties
link.ttl.seconds=86400
link.default.max.clicks=10
link.code.length=8
cleanup.interval.seconds=30
```

## Команды CLI

| Команда | Описание |
|---|---|
| `create <url> [maxClicks]` | Создать короткую ссылку. Лимит опционален (по умолчанию из конфига) |
| `open <code>` | Перейти по короткому коду (открывает браузер) |
| `list` | Мои ссылки со статусами `АКТИВНА` / `ЛИМИТ` / `ИСТЁК` |
| `edit <code> <maxClicks>` | Изменить лимит переходов (только владелец) |
| `delete <code>` | Удалить ссылку (только владелец) |
| `whoami` | Показать текущий UUID |
| `use <uUId>` | Переключиться на другого пользователя |
| `help` | Справка |
| `exit` | Выход |

## Пример сессии

```
=== Сервис сокращения ссылок ===
Ваш UUID: 7b1c8e8a-6b55-4b5a-9c1e-3d4f7e1c2a9a

> create https://www.baeldung.com/java-9-http-client 3
Короткая ссылка: Ab3xY9kq
Оригинал:        https://www.baeldung.com/java-9-http-client
Лимит:          3
Действует до:   2026-12-01T14:22:41Z

> open Ab3xY9kq
Переход по ссылке: https://www.baeldung.com/java-9-http-client
Осталось переходов: 2
(открывается браузер)

> list
Ваши ссылки:
  Ab3xY9kq -> https://www.baeldung.com/java-9-http-client [АКТИВНА] (1/3)

> edit Ab3xY9kq 5
Новый лимит: 5

> delete Ab3xY9kq
Ссылка удалена.
```

В headless-среде (CI, SSH, WSL без GUI) `open` напечатает:

```
(Браузер недоступен. Скопируйте URL: https://www.baeldung.com/java-9-http-client)
```

## Архитектура

```
shortener/
├── config/      AppConfig (читает config.properties)
├── core/        ShortLink, CodeGenerator, LinkService
├── infra/       LinkRepository (in-memory ConcurrentHashMap)
├── UI/          ConsoleUI (CLI)
└── Main
```

Слои: `UI` → `core` → `infra`. `core` ничего не знает о `UI`.
Зависимости передаются через конструкторы (`Main` собирает всё вручную).

## Ключевые решения

- **Уникальность кодов.** `CodeGenerator` генерирует случайный Base62-код
  заданной длины. `LinkService.generateUniqueCode()` проверяет код на
  коллизию в репозитории (до 10 попыток). Один и тот же URL у разных
  пользователей получает разные коды — это покрыто тестом.
- **Лимит переходов.** `ShortLink.currentClicks` инкрементируется в
  `LinkService.resolve()`. При превышении лимита бросается
  `IllegalStateException` — пользователь видит сообщение
  «Лимит переходов исчерпан».
- **TTL и автоудаление.** TTL задаётся в `config.properties` (пользователь
  не может его изменить). Фоновый `ScheduledExecutorService` в
  `LinkService.startCleanup()` каждые `cleanup.interval.seconds` секунд
  удаляет ссылки с истёкшим `expiresAt`. При удалении пишет в консоль
  строку `[Уведомление] Ссылка <code> (владелец <uUId>) удалена по
  истечении TTL`.
- **Права владельца.** `edit` и `delete` проверяют `link.getOwnerId()` и
  бросают `IllegalStateException` при попытке изменить чужое.
- **Редирект.** `ConsoleUI.openInBrowser()` использует
  `Desktop.getDesktop().browse(URI)`, если среда поддерживает GUI. Иначе
  печатает URL и сообщение о невозможности открыть браузер. Переход
  засчитывается в `resolve()` вне зависимости от успеха открытия браузера.
- **Идентификация.** UUID генерируется при старте сессии. Команда
  `use <uUId>` позволяет переключиться (нужно для проверки прав на чужую
  ссылку).

## Тестирование

### Автоматические тесты

```bash
mvn test
```

Покрыто ~25 тестов:

| Класс | Что проверяет |
|---|---|
| `CodeGeneratorTest` | длина кода, алфавит Base62, уникальность, отказ на длине ≤ 0 |
| `ShortLinkTest` | активность, истечение TTL, достижение лимита, `setMaxClicks` |
| `AppConfigTest` | загрузка значений из файла, дефолты для отсутствующих ключей |
| `LinkServiceTest` | создание ссылки, использование лимита по умолчанию, уникальность кода для разных пользователей на один URL, инкремент счётчика, блокировка после лимита, блокировка после TTL, ошибка на несуществующий код, `edit`/`delete` владельцем, запрет `edit`/`delete` не-владельцем, автоудаление в `cleanup()`, валидация URL (невалидный, `ftp://`, пустой), неположительный лимит |

### Ручная проверка сценариев из ТЗ

**1. Уникальность кодов у разных пользователей**
```
> whoami
> create https://example.com       # получить CODE1
> use <новый-uUId>
> create https://example.com       # CODE2 != CODE1
```

**2. Блокировка после исчерпания лимита**
```
> create https://example.com 1
> open <code>                      # успех, лимит = 0
> open <code>                      # "Ошибка: Лимит переходов исчерпан"
```

**3. TTL и автоудаление**

Временно в `config.properties`:
```properties
link.ttl.seconds=5
cleanup.interval.seconds=1
```
Затем:
```
> create https://example.com
# подождать 6 секунд
> list                       # ссылка исчезла
# в консоли: [Уведомление] Ссылка ... удалена по истечении TTL
```

**4. Права владельца**
```
> use <uUId-A>
> create https://example.com   # код K
> use <uUId-B>
> edit K 100                   # "Ошибка: Нет прав на управление этой ссылкой"
> delete K                     # аналогично
```

## CI

`.github/workflows/ci.yml` на push/PR выполняет `mvn -B clean verify`
(сборка + тесты).

## Ограничения

- Хранилище in-memory — данные теряются при перезапуске.
- UUID сессионный (генерируется при старте).
- Уведомления об исчерпании лимита/истечении TTL выводятся только в
  консоль.