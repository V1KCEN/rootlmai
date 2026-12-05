# Структура проекта (актуально для 1.5.0)

Мод: **Root Impact**, NeoForge 1.21.1, mod id `examplemod` (сохранён ради совместимости миров), пакет `com.example.examplemod`.

## Корень пакета
- `ExampleMod.java` — точка входа, регистрация обработчиков и data components.
- `ExampleModClient.java` — клиентская часть (экран конфига).
- `RootImpactConfig.java` — два конфига: SERVER (`examplemod-server.toml`: вес и пороги, множители урона, Creative Limit, TagRi) и CLIENT (`examplemod-client.toml`: HUD).

## rootimpact/
- Вес: `WeightRegistry`, `WeightCalculator`, `PlayerWeightHandler`, `WeightPenaltySystem`, `WeightHudOverlay`.
- Бой/броня: `CombatModifierHandler`, `JuggernautArmorHandler`.
- `enchant/` — `EnchantmentLimiter` (капы и запреты чар); логика наковальни — `mixin/AnvilMenuEnchantMixin`.
- `repair/`, `trade/`, `food/`, `enderchest/`, `creative/`, `vanish/`, `tagri/`, `loot/`.

## Наковальня
Чары обрабатываются в `AnvilMenuEnchantMixin`, ремонт — в `RepairHandler` (событие `AnvilUpdateEvent`).
Правило чаров: результат не превышает кап, но уже существующий на входе уровень не понижается; запрещённые чары, уже стоящие на предмете, сохраняются, новые не добавляются.

## Заметки
- Подробный статус систем — `IMPLEMENTATION_STATUS.md`; изменения — `CHANGELOG.md`.
- Проверок сборкой в этом снимке не выполнялось: перед использованием запустить `./gradlew clean build`.
