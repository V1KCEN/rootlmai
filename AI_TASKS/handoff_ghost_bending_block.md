# Handoff — запрет бендинга Avatar для призраков (Limited Lives), v4

## Статус
Код v4 написан и сверен с байткодом (javap). **Gradle-сборка, запуск сервера и игровые тесты НЕ выполнены**: песочница не достучалась до services.gradle.org/maven; нет библиотек Mixin/ASM/FML/DFU/authlib/brigadier. Best-effort `javac` новых классов против jar'ов NeoForge 21.1.248/Minecraft из архива: ошибок по типам Minecraft/NeoForge нет, остались только нерешённые символы отсутствующих библиотек — это НЕ успешная компиляция. Выполнить у себя:
`.\gradlew.bat clean` ; `.\gradlew.bat compileJava --no-daemon` ; `.\gradlew.bat build --no-daemon`. NeoForge проекта 21.1.248; сервер 21.1.259 не проверялся.

## Файлы v4
EDIT: `AvatarGhostGate` (ownerState/blocksOwner/blocksSender fail-closed, audit без обходов, reportIncompatible, команды на любой позиции, MobEffectEvent, noteBury), `AvatarGhostCleanup` (переписан), `AvatarGhostVerification` (21 хук), `AvatarGhostMixinPlugin` (head=false допускает несколько вызовов), `examplemod.ghostbending.mixins.json`.
NEW: `AvatarGhostDependencies`, `GhostAvatarStateMixin`, `GhostBurialsMixin`.

## Исправленные fail-open
1. `isGhostId` -> `ownerState/blocksOwner` (UNKNOWN и null-владелец блокируются; `CONSOLE` явно разрешён). Все места использования: только `purgeStorms`.
2. `blocksSender` -> блок при неопределённом отправителе.
3. Ветка урона для Avatar-владельца — `blocks()`.
4. Эквивалентные проверки: `blocks(ServerPlayer)` уже fail-closed; `isGhost()` (только GHOST) остался лишь для «прямого» ghost-атакующего без Avatar-происхождения и выбора ветки очистки — сознательно, чтобы сбой не ломал обычный геймплей.
5. `execute as … run bending …` не обходит блок команд/атрибуцию.

## Аудит (при старте, Avatar + Lives включён)
Версия; 21 хук (байткод плагина + слитый обработчик в загруженном классе); `Context.player()`; `AvatarGhostDependencies.verify` (коллекции, поля-владельцы, методы, холостой вызов `LavaMoat.cool`); реестр `air_bound`. Любое «нет» -> ERROR + `server.halt(false)`. Lives выключен -> WARN, проверка повторяется в тике (halt при включении Lives). Нет флага/деградированного режима.

## Новые трассировки (байткод avatarmod, fabric.mod.json 0.1.0)
- `AvatarState`: `SESSIONS` не завершается `interruptAll`; `tick` сам вызывает `strike` по угрозам; `end(player,false)` восстанавливает слоты (так вызывают действие, команда и AvatarCycle).
- `Burials`: `BURIED` Map<UUID жертвы, Burial(world,y)>; держит жертву пока `encased`; создают `EarthSinking.onEnd`, `Cooling`(действия), `Earthquake.tickFissures`, `IceFissure.shutSlice`, `SinkingSands.pack` (тики структур, без области).
- Владельцы сущностей: Projectile (ваниль), `ownerUuid` (AirVortex/Hurricane/Tornado), `ownerId` (Wave), `owner` (PlantVine), `feller` (FallingTree); `ProjectedBody.owner()`, `SandFigure.sculptor()`, `StolenFace.owner()` (Optional) — НЕ удаляются; `StolenFace.owner` — жертва Ко, не кастер.
- Глобальные тики Avatar просмотрены (AvatarRings, Flying, AirTether, WaterRope, BlueBurns, PalmFlames, Bonds, Earthbending…): очистка/восстановление (`AirTether.LET_DOWN`, `WaterRope.SETTLING`, `PalmFlames.LIT`) сохранены; наступательные — действия (прерываются/не тикают), `AvatarState`, структуры (нейтрализованы).

## ЧТО ВЫПОЛНЕНО / НЕ ВЫПОЛНЕНО
Выполнено: статический разбор исходников и байткода; best-effort javac (см. выше).
Не выполнено: Gradle clean/compileJava/build; запуск dedicated-сервера; все 20 игровых тестов; подтверждение применения миксинов и ремаппинга Connector (подтвердится логом: `запрет бендинга призраков активен; подтверждены 21 хуков…`).

## Известные ограничения (запрет НЕ полностью доказан)
- Захоронения от тиков структур (`Earthquake.tickFissures`, `IceFissure.shutSlice`, `SinkingSands.pack`) создаются без области действия -> владелец не записывается, при переходе не освобождаются. Пока структура призрака активна она удаляется (новых захоронений не будет); существующие освобождаются сами, когда блоки (EarthWorks) откатываются.
- Статус-эффекты, наложенные вне области действия и без `source` (тики структур, снаряды), владельца не имеют и не снимаются; применённые до выхода этой версии — тоже. Эффекты `AIR_BOUND` атрибутированных тюрем снимаются.
- Автономное поведение живых сущностей Avatar (бизон и т.д.) сохраняется; их урон блокируется атрибуцией, команды — пакетом.
- Атрибуция «область действия» срабатывает только для кода, вызванного из `tryStart/tickAction` бендера.
- Остановка сервера при несовместимости — единственная защита от неподтверждённых хуков; при смене версии Avatar потребуется обновить таблицы.
- Прямой `setHealth/kill` глобально не перехватывается (закрыты все найденные call-site'ы блокировкой исходных действий).

## v4.1 (аудит + локализация)
- Причина остановки сервера: см. CHANGELOG v4.1 (ленивая загрузка классов + подсчёт возвратов). Исправлено в `AvatarGhostGate.audit` и `AvatarGhostVerification` (23 хука).
- НЕ проверено здесь (нет доступа к машине пользователя): установленные JAR ROOT IMPACT/Avatar в профиле Modrinth, их версии (снапшот: NeoForge 21.1.248, mod_version=1.5.0; в профиле наблюдались 21.1.259 и changelog 2.0.0 — расхождение не разрешалось), лог запуска, реальная сборка. Логи пользователя содержат имена хуков (`BendingManager.tryStart.return`, …), которых нет в этом дереве => запущенный JAR собран из другой реализации (V5), чем этот снапшот; сверить `git status`/`git log` и содержимое JAR (`jar tf`, мод-метаданные) до наложения патча.
- Блокер сборки в песочнице: `./gradlew --offline compileJava processResources` -> не скачивается `gradle-9.2.1-bin.zip` (`UnknownHostException: services.gradle.org`); у пользователя команда должна работать из кэша.
- Остаётся: призраки в игре, реальный запуск мира с Avatar+Lives, проверка локализации в игре.
