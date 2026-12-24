Главная идея ROOT IMPACT Geology — **создать собственную геологическую систему мира, в которой распределение ресурсов зависит от географии, а не от биомов.**

Это не просто мод, увеличивающий размер рудных жил. Мы хотим сделать так, чтобы у мира была собственная геология, которую игроки постепенно открывают и используют.

Сначала объясню ключевые решения, затем дам единый текст, который можно сохранить в документации Claude Project.

## **1. Как должна работать система**

### **Геологическая карта мира**

Представь, что весь Overworld разделён на большие геологические области.

Но это не сетка квадратов с резкими границами. Богатство ресурсов должно плавно изменяться при перемещении по миру.

При этом у каждой руды своя независимая карта.

[Geological Maps - Geology Science](https://images.openai.com/static-rsc-4/wdqKjPu4TtsEZWdKyLZCn3K83c3v8DzfumolyNRdPnSGbPSfHfRSDkghGM7NnNTzh96tuUd7uqruNMNI0FmRJVYogkOl62os61LWlxtrYL_9c9-VHOhiyv_T05O6Dy9RbvX4_lz7k8BTjKTi7Al9q6HXxAUC-9rOsAMClR1a9Wg?purpose=inline)

[geologyscience.com](https://geologyscience.com/geology-branches/structural-geology/geological-maps/?utm_source=chatgpt.com)

Например:

- Север богат железом, но беден золотом.
- Восток богат медью, но почти не содержит угля.
- На юге есть небольшое количество всех ресурсов, но нет крупных месторождений.
- В центре располагается исключительно богатая золотая область.

**Богатство одного ресурса никак не гарантирует богатство другого.**

Размер геологических регионов тоже индивидуален. Например, железные области могут быть значительно крупнее золотых.

### **Два основных типа генерации**

**Обычные жилы**

[The most common iron level in Minecraft 1.18](https://images.openai.com/static-rsc-4/tZoGv1UJkIivLzu3NVW7SIb6gAzXnW6uYsyvrnXLz8WRdRTA-8-fviKUX-dJU9RKlkq8pGDIBJFwSkpi7URJLV8XxYknSA_hB6YNG8nrVWFADzCfHc5Ea06lbbpmAaIOVtyTHIZUy2WDjWkO65u_xambRzdywkVigLpoiP8rv1k?purpose=inline)

Появляются относительно часто. Размер зависит от конкретной руды и богатства местности.

В бедных областях встречаются редко, в богатых — чаще и могут быть крупнее.

**Крупные месторождения**

[【マイクラ1.18】新たに追加される巨大な鉱脈について紹介。1つの鉱脈で2000個を超える鉱石が生成されることも？ -             まいくらにっき](https://images.openai.com/static-rsc-4/1KvuQxhBKSlERPXwb7LRAumYA8dKqslVT0C11QqCbNe7zeJ4b1LfYvyQV50Xy-Vr8D3RGVnmBLpLniCnbozGm01XJk5BpVDLVmC71HEAKAsH1qE1w4Fjxkzf8ZLssATrc3paceQX5T7djVW8_RFnO3oFCVBke5lhOIfTLx6W5SU?purpose=inline)

Обычно 150–500 рудных блоков. Встречаются примерно раз на 5–10 регионов, с поправкой на площадь региона и его богатство.

**Исключительные месторождения**

Отдельная категория чрезвычайно редких залежей. Вероятность появления сильно зависит от богатства территории. Размер и остальные параметры пока не утверждены.

### **Высота и биомы**

Здесь важно не перепутать две независимые вещи.

Географическое распределение отвечает за то, насколько богата территория конкретной рудой.

Вертикальное распределение отвечает за то, на какой глубине её можно найти.

Мы сохраняем приблизительно привычные диапазоны высот Minecraft, но полностью убираем зависимость от биомов.

Например, изумрудная руда больше не должна быть привязана исключительно к горным биомам.

При этом допустимые типы вмещающих пород могут сохраняться: камень, глубинный сланец и другие подходящие блоки.

### **Разведка и карты**

[GeolosysFinder - Minecraft Mods - CurseForge](https://images.openai.com/static-rsc-4/FiVDM6pLMaDzi_ADNQWxQnecC-Q2hQFLaTjYMTGymq4oFR3hAQ6OY14rleTyvLDSyslF-e3WeZ8JyML7mpQrucfjEapbIVFS8Bwvw1E_i_w0qFV8CTEc8wpCKo2sYy7yTMWlKxC4d8jzOVfD9s9SuhxG3iAuEGd9wMAyumrEk1g?purpose=inline)

**Игроки**

Находят поверхностные образцы пород, исследуют местность и составляют собственные карты.

[Ophir Gold Corp.: Ophir Provides an Update on the Pilipas Lithium Project in James Bay, Quebec](https://images.openai.com/static-rsc-4/sKFKG59694MgREgi5RnfSDOqFXGYOaESK1lnFgfXj0s_0BcJfk2loRStL4bT9YdJd4bTadP2o9ow2VM2nuLkGD_F5z2nk7JfmTp6gbRd2uERgR_msroyhCnHrh9Zrei9G29DPcf--6RbxIl7TZ2nT4zJFz9EmgAdJZJpgWyIFMo?purpose=inline)

**Администрация**

Получает полную карту геологии мира со всеми ресурсами и месторождениями.

Образцы должны давать информацию о потенциальных подземных ресурсах, а не превращаться в инструмент точного определения каждого рудного блока.

## **2. Важные технические решения**

Есть пять моментов, которые обязательно нужно сохранить при разработке.

**1. Единый геологический движок.**

Генерация руды, административная карта и геологоразведка должны обращаться к одной системе расчёта геологических данных.

Иначе карта может показывать месторождение там, где генератор его никогда не создаст.

**2. Предсказуемая генерация.**

Результат должен зависеть от Seed мира, сохранённой секретной соли и параметров конкретной руды.

Один и тот же участок должен генерироваться одинаково независимо от того, в каком порядке игроки исследуют чанки. Большие месторождения не должны разрываться или дублироваться на границах чанков.

**3. Секретная соль.**

Для каждого мира создаётся собственная случайная соль, которая сохраняется в серверных данных и не передаётся обычным клиентам.

Это затрудняет предварительное вычисление полной геологической карты по одному Seed. Но это не абсолютная защита от читов.

**4. Совместимость с существующим миром.**

Не удалять и не перестраивать уже сгенерированные чанки. Новая система работает на новых территориях. Административная карта должна отличать старые чанки от новых.

**5. Независимость от конкретного мода.**

Мы можем использовать готовые генераторы и сторонние библиотеки, но не должны строить всю систему вокруг ограничений одного мода. Если готового решения недостаточно, пишем собственный движок.

## **3. Главный документ концепции для Claude**

Ниже полноценное техническое описание на английском. Его можно сохранить как `docs/geology/GEOLOGY_CONCEPT.md` и добавить в Project Knowledge.

# ROOT IMPACT — Geological Generation System

## Core Design Concept and Technical Requirements

**Project:** ROOT IMPACT\
**Target:** Minecraft 1.21.1\
**Mod Loader:** NeoForge 21.1.248\
**Java:** 21

---

# 1. VISION

ROOT IMPACT must have its own geological system.

The goal is NOT simply to increase ore vein sizes or reduce vanilla ore generation.

The goal is to create a world with a meaningful geological structure, where different geographical regions contain different concentrations of mineral resources.

Some regions should be exceptionally rich in certain minerals, while other regions may be poor in the same resources.

Exploration, geological prospecting, mining, resource trade and settlement development should benefit from this system.

The geological distribution must be independent of Minecraft biomes.

The system should feel like a natural geological world rather than a collection of predefined ore spawn locations.

# 2. INDEPENDENT GEOLOGICAL DISTRIBUTION

Every supported ore must have its own independent geological distribution map.

Examples:

- A region rich in iron does not necessarily contain much gold.
- Copper-rich regions may be poor in iron.
- Coal, diamonds, gold and other minerals must have their own geographical patterns.
- Each ore may have a different geological region size.

The system should use large geological regions with smooth transitions between areas.

Avoid obvious square boundaries, artificial grids and sudden changes in resource concentration.

Use a combination of large-scale geographical variation and smaller local variations.

The geological richness field should primarily operate horizontally across X/Z coordinates. Vertical ore distribution is handled separately.

Each ore must have independently configurable parameters, including:

- Geological region size.
- Transition scale.
- Minimum and maximum richness.
- Local variation.
- Normal vein frequency.
- Normal vein size.
- Large deposit probability.
- Exceptional deposit probability.

# 3. BIOME INDEPENDENCE

Biome identity must NOT influence geological richness or ore generation probability.

Selected ores must be able to generate in any valid Overworld biome.

This includes vanilla biome-dependent resources such as emerald ore, additional badlands gold and dripstone-related copper generation.

Preserve approximately familiar vanilla vertical generation ranges wherever appropriate.

Host block restrictions may remain.

Examples include stone, deepslate, tuff and other valid host materials.

The geological system must not use biome identity as a substitute for geographical resource distribution.

# 4. THREE DEPOSIT CATEGORIES

The system must support three independent categories.

## A. Normal Ore Veins

Normal veins represent relatively common underground deposits.

Their frequency and size depend on:

- Local geological richness.
- Individual ore configuration.
- Vertical distribution.
- Valid host blocks.

Different ores must have different vein sizes and generation frequencies.

Poor regions should produce fewer and generally smaller deposits.

Rich regions should produce more frequent and potentially larger deposits.

## B. Large Ore Deposits

Large deposits are significantly larger than ordinary veins.

Initial target: 150–500 actual ore blocks per deposit.

These are rare discoveries.

Initial target frequency: approximately one large deposit per 5–10 geological regions.

This is a balancing target, not a guaranteed fixed frequency.

The actual probability must account for:

- Geological richness.
- Individual ore characteristics.
- Region area.
- Deposit size.

Large deposits must be deterministic and correctly generated across chunk boundaries.

They must not duplicate, disappear or change shape depending on chunk generation order.

## C. Exceptional Deposits

This is a separate category of extremely rare geological discoveries.

Their probability should be strongly influenced by regional richness.

They should represent unusually valuable discoveries and provide meaningful exploration incentives.

Their exact size, probability and resource composition remain undecided.

Do not invent final balancing values without approval.

# 5. REGIONAL RICHNESS

Regional richness is the central variable controlling ore generation.

It must influence:

1. Normal vein generation frequency.
2. Normal vein size.
3. Large deposit generation probability.
4. Exceptional deposit generation probability.

Richness must have configurable minimum and maximum values.

Use controlled scaling and sensible limits.

Extremely rich regions must not become so saturated that ordinary regions lose their gameplay value.

The relationship between richness and generation probability should be configurable.

Avoid hardcoded relationships that require Java code changes for every balancing adjustment.

# 6. VERTICAL DISTRIBUTION

Preserve approximately vanilla vertical generation ranges for supported ores.

Different ores must retain individual height distributions.

Regional richness changes horizontal distribution and deposit probability, not the general vertical identity of each ore.

Exact Y-level parameters must be configurable per ore.

# 7. SUPPORTED ORES

The system must initially support the Overworld.

Nether and End generation are outside the first implementation scope.

Vanilla ores should be supported through explicit configurations.

Modded ores must be selected through a whitelist using their registry IDs.

Do not automatically replace or register every ore from installed mods.

Before implementation, audit the installed modpack and prepare a candidate list of supported ores for approval.

Preserve existing drops, recipes and progression.

# 8. GEOLOGICAL EXPLORATION

Players must discover geological resources through exploration.

Surface mineral samples are the preferred primary mechanic.

Use Geolosys as a conceptual reference for surface sample mechanics, but do not assume its implementation must be copied.

Samples should provide information about potential underground mineral resources.

They should not reveal every exact ore block or provide automatic access to the full geological map.

The exact prospecting interface and sample mechanics can be designed separately.

Players should gradually build their own geological knowledge and maps.

Information discovered by players may become valuable through trading and cooperation.

# 9. ADMINISTRATIVE GEOLOGICAL MAP

Only server administrators may access the complete geological map.

The administrative map should eventually support:

- Independent geological layers for each ore.
- Regional richness visualization.
- Large deposit locations.
- Exceptional deposit locations.
- Geological region boundaries or smooth transitions.
- Coordinate inspection.
- Different resource visibility layers.

The final implementation may use a web interface, an in-game interface or both.

The presentation method is secondary.

Correctness is essential.

The map must use the exact same geological calculation and placement rules as the world-generation engine.

It must distinguish:

- Theoretical geological potential.
- Deposits generated in new chunks.
- Existing pre-system chunks.
- Where actual generated geological data is unknown.

Do not claim that theoretical geological richness represents the exact remaining number of ore blocks after players have mined the area.

# 10. DETERMINISM AND WORLD DATA

Generation must be deterministic.

The same world seed, persistent world-specific secret salt, ore configuration and coordinates must produce the same geological results.

Generate a unique secret salt for each world.

Persist it in server-side world data.

Do not synchronize the secret salt or complete geological information to regular clients.

The geological map, world generation and prospecting system must use the same persistent geological parameters.

Do not make geological results depend on chunk loading order.

Large deposits must be calculated consistently across chunk boundaries.

Preserve the geological configuration and salt across world restarts and backups.

# 11. EXISTING WORLD COMPATIBILITY

The first implementation must preserve existing worlds.

Do not require a complete world reset.

New geological generation must apply to newly generated chunks.

Existing chunks must remain untouched.

The administrative map must distinguish chunks created before and after the new system was introduced.

Do not silently regenerate terrain or replace existing ore blocks.

# 12. PERFORMANCE

The server may host approximately 20–30 players.

The geological system must be designed for multiplayer performance.

Requirements:

- Avoid expensive per-block noise calculations.
- Cache reusable geographical calculations where appropriate.
- Avoid excessive persistent data.
- Keep generation deterministic.
- Avoid unnecessary client synchronization.
- Ensure large deposits can be generated in manageable chunk-local portions.
- Keep map generation separate from unnecessary world-wide block scanning.

The same geological rules must work for generation, prospecting and map visualization without duplicating expensive logic.

# 13. CONFIGURATION AND EXTENSIBILITY

Every ore should be configurable independently.

Adding a supported ore should primarily require configuration rather than custom Java implementation.

Potential configuration properties:

- Ore registry ID.
- Region size.
- Transition scale.
- Richness range.
- Local variation.
- Normal vein parameters.
- Large deposit parameters.
- Exceptional deposit parameters.
- Vertical range.
- Valid host blocks.
- Generation enable/disable flag.

These are conceptual properties, not a mandatory final JSON schema.

The implementation must remain extensible for future minerals and dimensions.

# 14. IMPLEMENTATION PHILOSOPHY

Do not force an existing mod to implement functionality it was not designed to support.

Evaluate existing ore generation mods objectively.

Possible approaches:

A. Use an existing mod if it genuinely supports the design.

B. Extend an existing mod if doing so is reliable and maintainable.

C. Implement a dedicated ROOT IMPACT geological engine if existing solutions are insufficient.

Prefer native Minecraft and NeoForge APIs.

Avoid Mixins when an official API, datapack resource or biome modifier can achieve the same result.

Do not introduce a Mixin without demonstrating why other options are insufficient.

# 15. DEVELOPMENT PRIORITIES

Recommended implementation order:

1. Complete source-code and WorldGen architecture audit.
2. Verify vanilla ore generation removal and replacement.
3. Design the geological richness calculation.
4. Create deterministic independent maps for each ore.
5. Produce a visual geological map export for testing.
6. Implement ordinary vein generation.
7. Implement large deposits. 
8. Implement exceptional deposits.
9. Add surface mineral samples and prospecting.
10. Implement the administrator geological map.
11. Implement player geological maps.
12. Test performance, multiplayer synchronization and existing-world compatibility.

Do not begin implementation until the architecture and generation approach have been reviewed.

---

# CORE PRINCIPLE

ROOT IMPACT must generate a world where resources are geographically distributed, not uniformly scattered.

Every mineral has its own geological identity.

Rich and poor regions must create meaningful differences in exploration and mining.

Players should discover and learn the world's geology rather than automatically knowing where every resource is located.

The complete geological map belongs to server administration.

The geological generation engine must remain the single source of truth for ore generation, prospecting and visualization.

## **4. Что ещё я бы обязательно сохранил**

Есть два момента, которые не стоит упускать при дальнейшей работе.

- **Карта богатства и карта реально существующих руд — не одно и то же.** Первая показывает геологический потенциал территории. Вторая должна учитывать фактически сгенерированные месторождения. После добычи карта потенциального богатства не должна утверждать, что руда всё ещё лежит под землёй.
- **Размер месторождения — это количество блоков руды, а не размер занимаемого пространства.** Например, месторождение может занимать объём 20×20×15 блоков, но содержать только 300 рудных блоков.

Также сохрани этот принцип: система должна быть детерминированной и не зависеть от порядка загрузки чанков. Иначе на границах месторождений появятся дубли, разрывы или несоответствия карте.

**Рекомендация:** сохрани документ именно как `GEOLOGY_CONCEPT.md` в `docs/geology/`, а `DEV_NOTES.md` оставь для текущего состояния разработки, проверок и принятых технических решений. Так концепция не потеряется даже после нескольких десятков задач Claude.