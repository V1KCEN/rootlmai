# Handoff: Gnosis softlock и модели (2026-12-23)

## Корневая причина (статический анализ, в игре не воспроизведено)
`AvatarAccessManager` вызывал `BendingData.addElement`: только список элементов и пустой `ElementProgress`
(level 1, xp 0, insight 0, без тиров). Стартовый Insight и Tier I даёт только `Progression.grantElement`
(JAR `avatarmod-0_4_0_1_.jar`, версия 0.1.0). Итог: `hasUsableTechnique=false` → боевая стойка недоступна.
`grantElement` даёт Insight лишь при `!hasProgress`, а миксин ROOT IMPACT сохраняет прогресс, поэтому поломка
оставалась и после естественного получения. `BendingManager.onJoin` мог выдать тиры, но не Insight.

## grantElement (проверено javap)
public static (ServerPlayer, Element, boolean): addElement; startingInsight при новой записи; стартовые тиры;
bindToFreeSlot всех изученных; Notify при true (передаём false); markDirty.

## Владение
`AvatarHistory.gnosisOnly` = временный доступ. Внешний `grantElement` (ProgressionMixin, `require=0`) снимает
пометку и переводит элемент в постоянные.
Счёт: слоты 0..35 + вторая рука; курсор только удерживает. Снятие: removeElement (прогресс сохраняется),
interruptAll, выключение стойки, если изученных техник не осталось.

## Восстановление старых данных
`AvatarBridge.dropUninitializedProgress`: level<=1, xp 0, insight 0, не mastered, тиры <= стартовых.

## Avatar State
Согласованного «исправления слотов» в коде и git не найдено (`git log -S workSlots` пуст). Есть только нативное
сохранение/возврат 9 слотов в `AvatarState.enter/end` — не менялось. Сохранение раскладки при снятии/возврате
элемента — отдельная нереализованная задача из заметок проекта.

## Изменено
AvatarBridge, AvatarAccessManager, AvatarHistory (clear), AvatarCommands (пять элементов), GnosisContent
(modelVariant), ExampleModClient (ItemProperties `examplemod:element`), models/item/gnosis*.json,
textures/item/gnosis_*.png, CHANGELOG.md.

## Проверки
- `./gradlew --offline clean build`: НЕ собрано, wrapper пытается скачать gradle-9.2.1, UnknownHostException.
- javac только с neoforge-21.1.248.jar: не проходит из-за отсутствующих библиотек; типы НЕ подтверждены.
- Ссылки моделей/текстур и геометрия проверены скриптом; превью — собственный рендер, не Minecraft.

## Ограничения / осталось
- Сборка, клиент, выделенный сервер, загрузка без Avatar, 21.1.259.
- Позиции слотов после снятия и повторной выдачи могут измениться.
- История, записанная старой версией, уже может содержать элементы Гнозиса (неотличимы от естественных).
- Элемент Гнозиса засчитывается нативными условиями (например, «четыре стихии» для Energybending).
- Если админ вручную обнулил Insight у нетронутого элемента, он будет восстановлен при входе.
