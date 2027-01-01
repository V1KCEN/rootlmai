# ROOT IMPACT — Bloodbending Costs and Full Moon Calendar Handoff

## Scope and explicit omission

This handoff records the two feature groups implemented in this source snapshot. The Glider Staff progression/acquisition group is **not implemented** in this deliverable. No Glider Staff starting-grant, recipe, village-loot, blueprint, or Aero Core changes are included. The existing AvatarMod item and its existing acquisition behaviour remain untouched by this patch. This is an explicit scope limitation, not a completed or partially implemented feature.

## Environment

- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21
- AvatarMod 0.4.0.1 supplied JAR inspected; its embedded mod version is `0.1.0`.
- AvatarMod remains optional. No AvatarMod classes are imported by common calendar/item code, and the original JAR was not modified.

## 1. Bloodbending Insight costs

### Exact registry identifiers

- `avatarmod:yakones_curse`
- `avatarmod:bending_severing`

### Actual source findings

The supplied JAR registers both techniques in `com.avatarmod.bending.technique.Techniques`.

- `YakonesCurse()` builds its node with initial cost array `[5]`.
- `BendingSevering()` builds its node with cost array `[4, 2]`, so it has two tiers. The first array value is the Tier I unlock price; the second is the Tier II upgrade price.

The Bending Scroll UI reads `TreeNode.cost(nextTier)`. The server-side purchase path in `Progression.learnBlocker(...)` compares Insight against the same `TreeNode.cost(nextTier)`, and `Progression.learn(...)` subtracts that same value from `ElementProgress.insight` before setting the new tier. This makes the node cost the correct shared point to modify; changing only translations or UI text would not have been sufficient.

### Implemented values

| Technique | New cost array | Result |
|---|---:|---|
| `avatarmod:yakones_curse` | `[7]` | Tier I unlock costs 7 Insight |
| `avatarmod:bending_severing` | `[14]` | Tier I unlock costs 14 Insight; Tier II is removed entirely |

Both mixins modify only the cost-array argument passed to the verified node factory call in the respective technique constructor. Bending Severing now receives a one-element array, so `Technique.maxTier()` becomes 1 and no Tier II can be purchased or displayed. The other node fields are not changed. The Severing mixin removes Tier II entirely.

The existing optional `examplemod.severing.mixins.json` configuration now includes both mixins. Runtime verification in `AvatarSeveringTier.verifyRuntime()` checks the live registry node values and logs a warning if either value differs from the intended cost. The existing mixin plugin still bytecode-verifies the Bending Severing hook; Yakone's Curse is checked against the initialized registry at server start.

## 2. Full Moon Calendar

### Registered item and recipe

- Item ID: `examplemod:full_moon_calendar`
- English name: Full Moon Calendar
- Russian name: Календарь полнолуний
- Creative tab: Tools & Utilities
- Recipe: shaped crafting recipe using four paper, one clock, and one amethyst shard.
- Model: generated item model referencing `examplemod:item/full_moon_calendar`.
- Texture: 16×16 RGBA PNG.

### Calculation source and compatibility decision

The supplied AvatarMod 0.4.0.1 bytecode for `com.avatarmod.bending.blood.Bloodbending.fullMoon(Level)` was inspected. Its actual lunar predicate is:

1. `Level.dimensionType().hasSkyLight()` must be true.
2. `Level.dimensionType().hasFixedTime()` must be false.
3. `Math.floorMod(Level.getDayTime(), 24000L)` must be in `[13000, 23000)`.
4. `Level.getMoonPhase()` must be `0` (full moon).

The method first checks AvatarMod's `bloodbendingNeedsTheFullMoon` config and returns `true` unconditionally when that config is disabled. That makes `Bloodbending.fullMoon(Level)` unsuitable as a pure calendar forecast: its result can mean “the configuration allows bloodbending” rather than “the current moon phase is full”. The calendar therefore reproduces the verified time/dimension predicate and uses Minecraft's `Level.getMoonPhase()` — the same world-backed phase accessor that AvatarMod itself calls — rather than the config-gated boolean method.

The moon phase is a repeating eight-day sequence, with phase `0` representing the full moon. The calendar calculates the next phase-0 day from the current `Level`'s own `getDayTime()` and `getMoonPhase()` values. It reports “Full moon tonight” while phase 0 has not passed the end of AvatarMod's visibility window; after tick 23000, the next full moon is eight in-game days away.

### Dimension, world, and synchronization behaviour

- The tooltip reads the current world from NeoForge's `Item.TooltipContext.level()`; it has no global cached day counter.
- Each world/dimension is evaluated using its own current Level instance and day time.
- The client tooltip is recomputed from the current world state. World day time is synchronized through Minecraft's normal server-to-client time synchronization; this implementation adds no custom network payload or arbitrary tick delay.
- Dimensions without skylight or with fixed time display a “lunar cycle unavailable” message, matching AvatarMod's dimension gate.
- If AvatarMod is absent, `ModList` is checked before any Avatar integration is attempted and the tooltip says that Avatar: Bending Arts is required. No Avatar classes are loaded or linked from the item class.
- If no world is available to the tooltip context, the item displays a neutral no-world message.

### Tooltip localisation

The item has localized English and Russian description/status lines. The Russian day-count forms distinguish:

- 1: `игровой день`
- 2–4: `игровых дня`
- 5–8: `игровых дней`

The possible forecast range is 1–8 days, so these forms cover the complete range without a locale-dependent client-only API.

## 3. Files modified

- `src/main/java/com/example/examplemod/mixin/avatar/BendingSeveringTierMixin.java` — changes the node costs to `[14]`, removing Tier II.
- `src/main/java/com/example/examplemod/mixin/avatar/YakonesCurseCostMixin.java` — new optional constructor-argument mixin changing `[5]` to `[7]`.
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarCompat.java` — updates the Bloodbending compatibility audit comment.
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarSeveringTier.java` — updates expected costs and checks both live technique nodes.
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/AvatarMoonCalendar.java` — new optional, Avatar-safe lunar calculation adapter.
- `src/main/java/com/example/examplemod/rootimpact/content/FullMoonCalendarItem.java` — new dynamic tooltip item.
- `src/main/java/com/example/examplemod/rootimpact/content/ModContent.java` — registers the calendar and adds it to Tools & Utilities.
- `src/main/resources/META-INF/neoforge.mods.toml` — updates the optional mixin configuration description.
- `src/main/resources/examplemod.severing.mixins.json` — adds the Yakone's Curse cost mixin.
- `src/main/resources/assets/examplemod/lang/en_us.json` — calendar translations.
- `src/main/resources/assets/examplemod/lang/ru_ru.json` — calendar translations.
- `src/main/resources/assets/examplemod/models/item/full_moon_calendar.json` — item model.
- `src/main/resources/assets/examplemod/textures/item/full_moon_calendar.png` — item texture.
- `src/main/resources/data/examplemod/recipe/full_moon_calendar.json` — crafting recipe.

No other source/resource files are changed by this patch. No AvatarMod JAR files are changed.

## 4. Compatibility risks and limitations

- The mixin targets are tied to the constructor bytecode and node-factory call descriptors verified in AvatarMod 0.4.0.1. A future AvatarMod update that changes either constructor shape may cause the optional mixin not to apply. The live registry check logs mismatches but does not force the mod to crash.
- Bending Severing has only Tier I. The original Tier II is removed by returning a one-element cost array; no tier-II upgrade exists.
- The Full Moon Calendar follows the lunar predicate verified in AvatarMod 0.4.0.1. If AvatarMod changes its phase window, dimension gates, or phase numbering in a later release, the adapter must be re-audited.
- The calendar cannot forecast while no world is present in tooltip context. It displays the localized no-world message instead.
- The Glider Staff feature group is not part of this patch, as stated above.

## 5. Tests and verification actually performed

### Performed

- Inspected AvatarMod 0.4.0.1 bytecode with `javap` for `Techniques`, `YakonesCurse`, `BendingSevering`, `Progression`, `TreeNode`, `BendingScrollScreen`, and `Bloodbending`.
- Confirmed the two exact technique IDs and original node cost arrays `[5]` and `[4, 2]`; the patched runtime array is `[14]` for Bending Severing.
- Confirmed the Bending Scroll reads `TreeNode.cost(nextTier)`.
- Confirmed the server-side learn path checks Insight against `TreeNode.cost(nextTier)` and subtracts that same amount from the player's Insight.
- Confirmed the AvatarMod lunar phase/time/dimension predicate from `Bloodbending.fullMoon(Level)` bytecode.
- Parsed the modified mixin configuration, language JSON files, item model JSON, and recipe JSON successfully.
- Verified all required calendar translation keys exist in both locales.
- Verified the calendar texture is a 16×16 RGBA PNG.
- Ran static lunar-cycle cases for phase 0 before/within/after the night window and for phases 1–7, including the 8-day wrap.
- Confirmed by directory diff that only the 14 files listed above are modified or created.

### Not performed

- No Minecraft client/server was launched, so no in-game tooltip, recipe crafting, multiplayer synchronization, or missing-Avatar runtime test was performed.
- No Java compilation or Gradle build completed. Both `bash gradlew compileJava --no-daemon --stacktrace` and `bash gradlew build --no-daemon` stopped before Gradle could start because the wrapper could not resolve `services.gradle.org` (`java.net.UnknownHostException`). The configured wrapper requires Gradle 9.2.1, and that distribution is not available locally in this environment.

Do not treat this patch as a verified successful build or an in-game-tested release.
