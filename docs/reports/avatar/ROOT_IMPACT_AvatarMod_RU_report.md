# ROOT IMPACT — AvatarMod Russian Integration

**Дата:** 31 декабря 2026 г.  
**Проект:** Minecraft 1.21.1 / NeoForge 21.1.248 / Java 21  
**Mod ID ROOT IMPACT:** `examplemod`

## Результат

Подготовлен исходный ZIP-патч из 13 изменённых и новых файлов ROOT IMPACT. Оригинальный AvatarMod JAR не изменялся и не включён в архив. Готовый JAR ROOT IMPACT не создавался: полная Gradle-сборка заблокирована недоступностью дистрибутива Gradle в окружении.

## Важное расхождение в AvatarMod JAR

Файл пользователя называется `avatarmod-0_4_0_1_.jar`, но внутренний `fabric.mod.json` указывает `id=avatarmod`, `version=0.1.0`, Minecraft `~1.21.1`, Fabric Loader `>=0.16.0`, Java `>=21`. Следовательно, имя файла не подтверждает AvatarMod 0.4.0. Анализ проводился исключительно по переданному JAR; другая версия не подменялась.

Патч ограничивает эту ветку интеграции версией Avatar `0.1.x`. Совместимость с отдельной сборкой, чьи внутренние метаданные действительно указывают `0.4.0`, данным тестированием не подтверждена.

## Что реализовано

### Встроенная локализация

Локализация помещена во встроенный клиентский ресурс-пак ROOT IMPACT:

`src/main/resources/resourcepacks/avatarmod_ru/`

Пак регистрируется через `AddPackFindersEvent` только на клиенте и только при наличии AvatarMod поддерживаемой версии. Используются `PackSource.BUILT_IN`, `alwaysActive=true` и `Pack.Position.TOP`, то есть пак автоматически активен и получает верхнюю позицию приоритета. Игроку не нужно отдельно устанавливать или включать ресурс-пак. Для Minecraft 1.21.1 в `pack.mcmeta` установлен формат 34.

Переведённый файл содержит 3251 ключ. По сравнению с `en_us.json` из переданного Avatar JAR не обнаружено пропущенных/лишних ключей, дубликатов, несовпадений форматных плейсхолдеров или Minecraft-кодов `§`. Переданный отдельным ZIP перевод содержит тот же набор из 3251 ключа, но 165 отличающихся значений; в ресурс-пак скопирована текущая локализация ROOT IMPACT, а не заменена на отличающийся вариант.

### Игровые механики

- **Раава:** кириллические русские триггеры преобразуются в оригинальные английские триггеры непосредственно перед `SpiritMind.heart(String)` в ветке `raavaHears`. Добавлены положительные/отрицательные слова и модификаторы. Английские слова сохраняются. Вызов Vaatu, `intent`, существующая логика доверия, окно выбора и разрешение ничьей не переписывались.
- **Кох:** исправлено распределение русских ответов на загадки Power/Fear/Strength/Will/Light (`власть`, `страх`, `сила`, `воля`, `свет`). Русские приветствия во время загадки передаются оригинальной обработке Avatar вместо запуска боя. Существующие хуки диалогов, `Composure.watch()`, боевая логика и прощание не заменялись.
- **Бизон:** добавлен отдельный необязательный Mixin, расширяющий исходную регулярку русскими `йип-йип` и `йип йип`; английский `yip-yip` остаётся в исходном шаблоне.
- **Отсутствие AvatarMod:** все точки связи с Avatar остаются необязательными; ресурс-пак не регистрируется, если мод отсутствует или версия не поддерживается. Новые Mixin-цели используют строковые имена и необязательные конфигурации.

## Проверки

| Проверка | Результат |
|---|---|
| JSON локализации, `pack.mcmeta`, Mixin-конфига | Успешно |
| TOML `neoforge.mods.toml` | Успешно; одна optional-зависимость Avatar с `ordering=AFTER` |
| Сверка EN/RU: 3251 ключ | Успешно; missing/extra/duplicate = 0 |
| Плейсхолдеры и `§`-форматирование | Несовпадений не найдено |
| `javac` для чистых классов правил Раавы и Коха | Успешно |
| Автотесты русских правил Раавы и Коха | Успешно |
| Вызов `SpiritMind.heart(String)` из предоставленного JAR на тестовых фразах | Успешно; совпадение результатов для проверенных русских/английских пар |
| Тесты регулярного выражения бизона | Успешно; английские/русские формы распознаются, частичные совпадения отбрасываются |
| `git diff --check` | Успешно |
| Полная Gradle-сборка | Не выполнена: `UnknownHostException: services.gradle.org` при попытке загрузить Gradle Wrapper 9.2.1; локального Gradle-дистрибутива/кэша нет |
| Запуск Minecraft-клиента/сервера | Не выполнялся |

Статические проверки и тесты отдельных правил не являются игровым тестированием. Фактическое разрешение приоритетов ресурс-паков и применение Mixin-ов в запущенном клиенте требуют проверки на машине разработки.

## Состав патча

ZIP содержит только следующие 13 путей относительно корня проекта:

1. `AI_TASKS/AVATARMOD_RU_HANDOFF.md`
2. `src/main/java/com/example/examplemod/mixin/avatar/BisonCallsMixin.java`
3. `src/main/java/com/example/examplemod/mixin/avatar/RaavaSelectionMixin.java`
4. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarCompat.java`
5. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarRussianResourcePack.java`
6. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/BisonCallsMixinPlugin.java`
7. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/KohDialogue.java`
8. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/RaavaMixinPlugin.java`
9. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/RaavaSelection.java`
10. `src/main/resources/META-INF/neoforge.mods.toml`
11. `src/main/resources/examplemod.bison.mixins.json`
12. `src/main/resources/resourcepacks/avatarmod_ru/assets/avatarmod/lang/ru_ru.json`
13. `src/main/resources/resourcepacks/avatarmod_ru/pack.mcmeta`

В ZIP нет AvatarMod JAR, собранных бинарников, временных тестовых файлов или файлов сторонних модов.

## Применение

1. Сделайте резервную копию проекта или создайте отдельную Git-ветку.
2. Распакуйте `ROOT_IMPACT_AvatarMod_RU_patch.zip` в корень проекта с сохранением каталогов, разрешив замену изменённых исходников.
3. На Windows с установленной Java 21 и доступным Gradle distribution выполните `gradlew.bat build`.
4. Установите собранный ROOT IMPACT вместе с Connector и предоставленным AvatarMod JAR. Выберите русский язык Minecraft.
5. Проверьте автоматическую активацию пакета `ROOT IMPACT — AvatarMod RU`, русские триггеры Раавы, загадки/приветствия Коха и команды бизона.

Альтернатива для Git: применить `ROOT_IMPACT_AvatarMod_RU_unified.diff` из корня проекта командой `git -c core.whitespace=cr-at-eol apply ROOT_IMPACT_AvatarMod_RU_unified.diff` (в исходниках проекта используется CRLF).

## Ограничения

До успешной Gradle-сборки и запуска Minecraft патч следует считать подготовленным исходным изменением, а не доказанно рабочей игровой сборкой. Если фактическая целевая версия Avatar — 0.4.0, нужен JAR с соответствующими внутренними метаданными, чтобы проверить его API и Mixin-цели; подменять предоставленный файл другой версией в рамках этой работы не стал.
