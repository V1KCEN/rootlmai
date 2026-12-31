# ROOT IMPACT — AvatarMod Russian Integration Handoff

**Дата:** 2026-12-31
**Платформа проекта:** Minecraft 1.21.1 / NeoForge 21.1.248 / Java 21
**Фактический modid ROOT IMPACT:** `examplemod`

## Проверенные исходные материалы

1. Исходный проект ROOT IMPACT взят из `ROOT-IMPACT-322be79(1).zip`.
2. Анализ Avatar выполнялся только по предоставленному `avatarmod-0_4_0_1_.jar`.
3. Перевод из `ROOT_IMPACT_AvatarMod_RU_Resources(1).zip` сравнивался с локализацией, уже находившейся в проекте.

### Важное расхождение версии Avatar

Имя предоставленного JAR выглядит как версия 0.4.0.1, однако внутренний `fabric.mod.json` сообщает:

- `id`: `avatarmod`;
- `version`: `0.1.0`;
- Minecraft: `~1.21.1`;
- Fabric Loader: `>=0.16.0`;
- Java: `>=21`.

Это Fabric-мод, предполагающий загрузку через совместимый слой вроде Connector. Внутренние метаданные не подтверждают версию 0.4.0. В работе не использовались другие версии AvatarMod. Существующая проверка ROOT IMPACT поддерживает ветку `0.1.x`; она оставлена согласованной с фактическим JAR.

В JAR проверены реальные точки интеграции:

- `assets/avatarmod/lang/en_us.json` — 3251 ключ;
- `com.avatarmod.entity.SpiritEntity#raavaHears` вызывает `SpiritMind.heart(String)`;
- `SpiritMind.words(String)` удаляет символы вне ASCII-набора `[a-z0-9'\\- ]`, поэтому кириллица до исходного счётчика не доходит;
- `com.avatarmod.entity.koh.KohEntity` содержит методы, на которых уже построены существующие Mixin-хуки;
- `com.avatarmod.entity.bison.BisonCalls` создаёт `YIP_YIP` через `Pattern.compile(String, int)` с исходной английской регуляркой `\\byip[ -]*yip\\b`.

## Локализация

- Исходная русская локализация ROOT IMPACT содержит 3251 ключ.
- В английской локализации предоставленного Avatar JAR — также 3251 ключ.
- Пропущенных и лишних ключей нет.
- Дубликатов ключей нет.
- Несовпадений форматных плейсхолдеров (`%s`, `%1$s` и т. п.) после исключения экранированных `%%` не обнаружено.
- Несовпадений кодов форматирования Minecraft (`§...`) не обнаружено.
- В предоставленном ZIP-переводе те же 3251 ключ, но 165 значений отличаются от актуального `assets/avatarmod/lang/ru_ru.json` в ROOT IMPACT. Для встроенного пакета использована текущая версия перевода из проекта, а не замена на отличающийся вариант.

## Архитектура встроенного ресурс-пака

Локализация не полагается на то, что обычный `assets/avatarmod/lang/ru_ru.json` ROOT IMPACT выиграет конфликт при слиянии ресурсов.

Добавлен встроенный пакет:

```text
src/main/resources/resourcepacks/avatarmod_ru/
├── pack.mcmeta
└── assets/avatarmod/lang/ru_ru.json
```

Он регистрируется обработчиком `AddPackFindersEvent` на MOD event bus, только на клиенте и только если `avatarmod` установлен и его версия проходит проверку `0.1.x`. Регистрация использует:

- `PackType.CLIENT_RESOURCES`;
- `PackSource.BUILT_IN`;
- `alwaysActive = true`;
- `Pack.Position.TOP`.

В NeoForge 1.21.1 `AddPackFindersEvent` — событие mod bus; его helper ищет пак под `resources/`, флаг `alwaysActive` делает ресурс-пак принудительно активным, а `Pack.Position.TOP` задаёт высокий приоритет. Для 1.21.1 указан `pack_format: 34`. Поэтому отдельная установка или ручное включение ресурс-пака не требуется.

Встроенный пакет содержит `ru_ru.json` для обычного русского и `rpr.json` для штатной локали Minecraft «Русскій дореформенный». В английской локали имя восстановлено по исходному Avatar JAR: `Koh` / `Koh the Face Stealer`. Обычная русская локаль использует `Кох` / `Кох, Похититель лиц`. Только в `rpr.json` задано `Koch bratan, stealer of golda`. В `neoforge.mods.toml` удалён дублирующий optional dependency Avatar; оставлена одна необязательная запись с `ordering = "AFTER"`.

## Реализованные игровые изменения

### Раава

- Добавлен `@ModifyArg` только на `SpiritMind.heart(String)` внутри `SpiritEntity.raavaHears`.
- Русские слова преобразуются в соответствующие английские триггеры исходного Avatar-счётчика. Остальные кириллические токены заменяются нейтральными словами, чтобы сохранить порядок и трёхсловное окно отрицаний исходного алгоритма.
- Покрыты положительные триггеры (баланс, мир, гармония, свет, защита, помощь, исцеление, доброта, сострадание, милосердие, прощение, смирение и связанные с ними термины), а также русские варианты негативных терминов и модификаторов.
- Английские слова не изменяются.
- Хук ограничен веткой Раавы. Вызов `vaatuHears`, `SpiritMind.intent`, доверие, `MIN_TRUST`, `WINDOW_TICKS`, выбор победителя, порядок разрешения ничьей и работа с Ваату не переписывались.
- Проверка применения Mixin-плагина теперь учитывает и новый хук подсчёта.

### Кох

- Исправлено распределение ответов на загадки: `власть` относится к Power, `страх` — к Fear, `сила` — к Strength, `воля` — к Will, `свет` — к Light.
- Перемещённые ответы больше не ошибочно засчитываются другой загадке.
- Русские приветствия (`привет`, `здравствуйте`, `добрый день`, `доброе утро`, `добрый вечер` и др.) во время загадки передаются штатной обработке Avatar вместо немедленного перехода в бой.
- Сохранены английские ответы, механизмы вопросов, состояние диалога, `Composure.watch()` и боевая логика. Дополнительная правка от 2026-12-31 глушит стандартные реплики на общем входе в очередь речи `KohEntity.say(Component, ServerPlayer, Component)`, не отменяя игровой код, который эти реплики инициирует.
- Все нераспознанные сообщения в режиме беседы теперь заканчиваются молчанием, а не стандартным Avatar small talk. Стандартные пулы Challenge/Farewell заменяются отдельными строками ROOT IMPACT. Собственные реплики пропускаются через scoped `ThreadLocal`-флаг.
- `Composure.watch()` находится в тиковом пути `holdAudience()` и не затрагивается речевым фильтром: периодическая проверка невозмутимости и последствия провала остаются исходными.

### Бизон

- Добавлен отдельный необязательный `examplemod.bison.mixins.json` и Mixin для `BisonCalls`.
- Аргумент исходного `Pattern.compile` расширяется русским вариантом `йип-йип` / `йип йип` с Unicode-регистронезависимостью и проверкой границ слова.
- Исходный английский шаблон не заменяется.
- Плагин проверяет применение Mixin; при несовпадении структура не должна ломать исходную команду.

## Изменённые и новые файлы

- `AI_TASKS/AVATARMOD_RU_HANDOFF.md`
- `src/main/java/com/example/examplemod/mixin/avatar/RaavaSelectionMixin.java`
- `src/main/java/com/example/examplemod/mixin/avatar/BisonCallsMixin.java` *(новый)*
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarCompat.java`
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarRussianResourcePack.java` *(новый)*
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/BisonCallsMixinPlugin.java` *(новый)*
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/KohDialogue.java`
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/RaavaMixinPlugin.java`
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/RaavaSelection.java`
- `src/main/resources/META-INF/neoforge.mods.toml`
- `src/main/resources/examplemod.bison.mixins.json` *(новый)*
- `src/main/resources/resourcepacks/avatarmod_ru/pack.mcmeta` *(новый)*
- `src/main/resources/resourcepacks/avatarmod_ru/assets/avatarmod/lang/ru_ru.json` *(новый, копия текущего 3251-ключевого перевода проекта)*

Оригинальный AvatarMod JAR не изменялся и не включён в патч. Несвязанные механики ROOT IMPACT не редактировались.

## Проверки

### Выполнены

- JSON-парсинг русской локализации, метаданных пакета и Mixin-конфига.
- TOML-парсинг `neoforge.mods.toml`; найдена ровно одна optional dependency `avatarmod`, `ordering = "AFTER"`.
- Сверка 3251 ключа EN/RU: ноль отсутствующих/лишних ключей, ноль дубликатов, ноль несовпадений форматных плейсхолдеров и `§`-кодов.
- `javac`-компиляция чистых Java-классов `RaavaSelection` и `KohDialogue`.
- Автотесты правил Коха: пять русских ответов, пять вариантов приветствия во время загадки; все проверки прошли.
- Автотесты адаптера Раавы: соответствие русских триггеров английским, сохранение контекста отрицаний, английские сообщения и прежнее распознавание запросов.
- Вызов `SpiritMind.heart(String)` напрямую из предоставленного Avatar JAR: тестовые русские фразы после адаптации дают тот же результат, что эквивалентные английские триггеры, включая отрицательные фразы.
- Отдельная Java-проверка регулярного выражения бизона: английские и русские варианты совпадают; одиночное `йип` и слова с кириллическими суффиксами/префиксами не совпадают.
- `git diff --check` с учётом CRLF проекта.

### Не выполнены / ограничения

- Полная Gradle-сборка не была запущена: wrapper должен скачать Gradle 9.2.1 с `services.gradle.org`, но среда не смогла разрешить DNS (`UnknownHostException`). В системном окружении также нет установленной Gradle и локального кэша дистрибутива.
- Minecraft-клиент/сервер не запускался. Поэтому регистрация пакета в живом клиенте, фактическое разрешение конфликтов всех подключённых мод-паков и применение Mixin-ов в игре не подтверждены runtime-тестом.
- Это исходный патч, а не готовый проверенный JAR ROOT IMPACT.

## Следующие проверки на машине разработки

1. Применить ZIP-оверлей в корень проекта или выполнить `git apply` для unified diff.
2. Выполнить `gradlew.bat build` на Windows с Java 21 и доступным Gradle distribution.
3. Установить собранный ROOT IMPACT вместе с Connector и именно тем Avatar JAR, внутренние метаданные которого указаны выше.
4. Выбрать русский язык Minecraft и проверить строки Avatar/Koh, появление встроенного пакета `ROOT IMPACT — AvatarMod RU` в списке ресурс-паков (он должен быть активен автоматически и иметь верхний приоритет).
5. Проверить на клиенте Raava (русские положительные/отрицательные сообщения и отсутствие изменений Vaatu), загадки Коха, приветствия во время загадки и оба написания команды бизона.
6. Если целевая версия действительно AvatarMod 0.4.0, передать JAR с внутренней мета-версией 0.4.0: текущий предоставленный файл таковой не является, поэтому совместимость с отдельной версией 0.4.0 этим патчем не подтверждена.


## Дополнение 2026-12-31 — замечания по Коху

### Исправления

1. **Стандартные реплики больше не должны звучать.** Добавлен Mixin на общий приватный метод Avatar `say(Component, ServerPlayer, Component)`. Когда необязательная интеграция активна, стандартная речь Avatar отменяется. Реплики ROOT IMPACT явно пропускаются через счётчик `ThreadLocal`, поэтому фильтр не блокирует собственные строки. Интеграция глушит речь только после подтверждения всех пяти инъекций `KohMixinPlugin`; при неуспешном применении Mixin исходная речь не отключается.
2. **Нераспознанные сообщения в аудитории дают тишину.** `KohDialogueHooks.chat()` потребляет обычное сообщение даже при результате `PASS`, вместо передачи его в стандартный Avatar small talk.
3. **Вызов и прощание используют пользовательские варианты.** Добавлены `koh.examplemod.challenge` и `koh.examplemod.farewell` в английский и русский ROOT IMPACT lang. Стандартные Avatar pools Challenge/Farewell также подменяются этими строками на речевом фильтре; боевой/режимный переход остаётся исходным.
4. **Имя исправлено по локалям.** `koh.examplemod.intro` говорит «Я Кох, Похититель лиц». `ru_ru` использует `Кох` / `Кох, Похититель лиц`. Английское имя возвращено к оригинальным значениям предоставленного JAR (`Koh` / `Koh the Face Stealer`). Фраза `Koch bratan, stealer of golda` находится только в `rpr.json` (обычная папка ресурсов и встроенный пакет). Код локали Minecraft — `rpr`, не `ru_rpr`.

### Файлы follow-up

- `src/main/java/com/example/examplemod/mixin/avatar/KohDialogueMixin.java`
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/KohDialogue.java`
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/KohDialogueHooks.java`
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/KohMixinPlugin.java`
- `src/main/resources/assets/avatarmod/lang/en_us.json`
- `src/main/resources/assets/avatarmod/lang/ru_ru.json`
- `src/main/resources/assets/avatarmod/lang/rpr.json` *(новый)*
- `src/main/resources/assets/examplemod/lang/en_us.json`
- `src/main/resources/assets/examplemod/lang/ru_ru.json`
- `src/main/resources/resourcepacks/avatarmod_ru/assets/avatarmod/lang/ru_ru.json`
- `src/main/resources/resourcepacks/avatarmod_ru/assets/avatarmod/lang/rpr.json` *(новый)*

### Дополнительные проверки

- `javac` + отдельный тестовый запуск `KohDialogue`: 10/10 проверок прошли (английские/русские вызов и прощание, молчание на неизвестное приветствие, русская загадка, неверный ответ).
- Все 37 JSON-ресурсов в дереве прошли парсинг.
- Строка `Koch bratan, stealer of golda` обнаружена только в двух файлах `rpr.json`; в `en_us` и `ru_ru` её нет.
- Проверены стандартные имена: EN — `Koh` / `Koh the Face Stealer`; RU — `Кох` / `Кох, Похититель лиц`.
- По байткоду именно предоставленного JAR подтверждено, что `Composure.watch()` вызывается в `holdAudience()` из серверного тикового пути. Новый фильтр расположен только в общем методе постановки речи в очередь и не меняет `holdAudience()`, `Composure.watch()`, `steal()` или боевые методы.
- Полная Gradle-сборка не завершена: Gradle wrapper 9.2.1 отсутствует в локальном кэше и скачивание с `services.gradle.org` завершается `UnknownHostException`. Временное исправление CRLF wrapper-скрипта выполнялось только для попытки запуска и не вошло в патч.
- Minecraft не запускался. Фактическое применение нового Mixin и воспроизведение фраз на клиенте требуют проверки в игре.
