# ROOT IMPACT — End City / Last Chance implementation handoff

## Scope

Task implemented in this working tree for Minecraft 1.21.1 / NeoForge 21.1.x / Java 21:

- Disable natural Air Bison spawning while retaining entity registration, manual spawn reasons, existing entities, and optional AvatarMod integration.
- Disable vanilla Elytra flight without changing the generic fall-flying state or AvatarMod's native Flight ability.
- Replace the Elytra item in the End City ship's original item frame with one of four Last Chance armor smithing templates at a 1-in-4 selection rate.
- Add four slot-specific Last Chance smithing templates/recipes and one full-set survival effect.

**Intentionally omitted:** the Glider Staff grant/acquisition/recipe changes. AvatarMod's supplied item documentation describes the staff as a combat weapon. No code, recipe, acquisition path, or behavior for that item was changed. Do not treat this handoff as implementing that portion of the request.

## Implementation map

### Air Bison spawning

- `src/main/java/com/example/examplemod/mixin/avatar/AirBisonNaturalSpawnMixin.java`
  - Optional `@Pseudo` mixin targeting `com.avatarmod.entity.bison.AirBisonEntity`.
  - Injects at the head of the target's static `canSpawn` predicate. The supplied AvatarMod JAR's `ModEntities` registration references this predicate as the spawn-placement test for `AIR_BISON`.
  - Returns false only for `MobSpawnType.NATURAL`, `CHUNK_GENERATION`, and `STRUCTURE`.
  - Leaves `SPAWN_EGG`, `COMMAND`, and other non-listed reasons untouched.
- `src/main/resources/examplemod.bison.mixins.json`
  - Adds the optional mixin to the existing `required:false` Avatar/Bison config.
- `src/main/java/com/example/examplemod/rootimpact/compat/avatar/BisonCallsMixinPlugin.java`
  - `postApply` records success only for the existing `BisonCalls` target, so the newly added second target cannot overwrite that plugin's existing verification flag.

No entity registration, entity removal, or existing-world scan was added. If AvatarMod is absent, its optional pseudo-target does not load and ROOT IMPACT has no direct AvatarMod class dependency in common code.

### Vanilla Elytra

- `src/main/java/com/example/examplemod/mixin/DisableVanillaElytraMixin.java`
  - Mixin targets vanilla `ElytraItem` only.
  - Returns false from `canElytraFly` to block starting Elytra flight.
  - Returns false from `elytraFlightTick` to stop Elytra flight continuation.
  - Checks `Items.ELYTRA`; does not clear or globally modify `LivingEntity` fall-flying state.
- Registered in `src/main/resources/examplemod.mixins.json`.

NeoForge 21.1 documentation confirms that `canElytraFly` is used on both client and server to decide whether flight may start, and `elytraFlightTick` is called each tick to decide whether it may continue. See `ElytraItem` API documentation: https://lexxie.dev/neoforge/1.21.1/net/minecraft/world/item/ElytraItem.html

### End City ship reward

- `src/main/java/com/example/examplemod/mixin/structure/EndCityShipRewardMixin.java`
  - Injects at `RETURN` from `TemplateStructurePiece.postProcess`.
  - Restricts action to `EndCityPieces.EndCityPiece` instances whose raw `templateName` is exactly `ship`.
  - Looks only for Elytra-bearing `ItemFrame`s in the current structure-generation chunk box.
  - Replaces the first matching item in-place with a randomly selected Last Chance template; the frame and placement are retained.
  - Uses `RandomSource.nextInt(4)`, providing equal selection probability for the four variants.
- Registered in the required common mixin list in `src/main/resources/examplemod.mixins.json`.

The hook runs during structure-piece generation, not on chunk load. Existing already-generated End City ships/chunks are not altered. No world-wide scan, migration, or destructive edit was introduced. A manual administrator migration would need to be planned separately if old ships must be converted.

NeoForge 1.21.1's `TemplateStructurePiece` API exposes the `templateName` field and the seven-argument `postProcess` method used by the injection: https://lexxie.dev/neoforge/1.21.1/net/minecraft/world/level/levelgen/structure/TemplateStructurePiece.html

### Last Chance armor data and recipes

- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceArmorMarker.java`
  - Data value with stable `setId` and `pieceId` strings.
  - Provides persistent `Codec` and network `StreamCodec`.
- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceContent.java`
  - Registers data component `examplemod:last_chance_armor`.
  - Registers helmet, chestplate, leggings, and boots SmithingTemplateItems.
  - Registers custom smithing `RecipeSerializer`.
  - `randomTemplate(RandomSource)` selects each template with equal probability.
- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceSmithingRecipe.java`
  - Implements `SmithingRecipe` and uses vanilla `RecipeType.SMITHING`.
  - Requires the corresponding custom template, an armor item with the matching equipment slot, and a Netherite Ingot addition.
  - Copies the base `ItemStack` and adds only the persistent Last Chance marker; it adds no attribute modifiers or individual bonus.
  - Refuses to re-upgrade an already marked base item.
  - The base ingredients are `minecraft:head_armor`, `minecraft:chest_armor`, `minecraft:leg_armor`, and `minecraft:foot_armor` respectively.
- Recipes:
  - `src/main/resources/data/examplemod/recipe/last_chance_helmet.json`
  - `src/main/resources/data/examplemod/recipe/last_chance_chestplate.json`
  - `src/main/resources/data/examplemod/recipe/last_chance_leggings.json`
  - `src/main/resources/data/examplemod/recipe/last_chance_boots.json`
- Item models use existing vanilla smithing-template textures:
  - `assets/examplemod/models/item/last_chance_helmet_template.json`
  - `assets/examplemod/models/item/last_chance_chestplate_template.json`
  - `assets/examplemod/models/item/last_chance_leggings_template.json`
  - `assets/examplemod/models/item/last_chance_boots_template.json`
- English and Russian display strings were added to `assets/examplemod/lang/en_us.json` and `ru_ru.json`.

The recipe uses a Netherite Ingot as the smithing addition because the request specified the smithing mechanism and slot restrictions but did not prescribe the addition ingredient. This is a balancing choice, not a requirement from vanilla.

### Last Chance activation and cooldown

- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceHandler.java`
  - Listens to `LivingDamageEvent.Pre` at `LOWEST` priority and operates only on `ServerPlayer`.
  - Skips dead, creative, spectator, and Ghost players.
  - Skips `DamageTypes.GENERIC_KILL` and all damage tagged `BYPASSES_INVULNERABILITY`.
  - Checks all four currently equipped armor slots every event; each slot must contain an `ArmorItem` in the matching equipment slot with the exact `last_chance` set ID and expected piece ID. No cached active-set state exists.
  - `LivingDamageEvent.Pre` receives final armor/potion-modified damage before absorption is deducted. The handler subtracts current absorption to determine the health damage; fully absorbed hits do not consume a chance.
  - For a hit that would reduce health to 2.0 HP or lower, makes exactly one server-side 50% roll.
  - Failure leaves the incoming damage unchanged.
  - Success sets the event damage to zero, ensures health is at least 2 HP, clears fire, and applies the vanilla Totem status-effect durations:
    - Regeneration II: 900 ticks (45 seconds)
    - Absorption II: 100 ticks (5 seconds)
    - Fire Resistance I: 800 ticks (40 seconds)
  - Persists an absolute Unix-millisecond ready-at time 120,000 ms in the player's persistent NBT.
- `src/main/java/com/example/examplemod/rootimpact/PlayerDataKeys.java`
  - Adds `LAST_CHANCE_READY_AT` and includes it in the existing `PlayerEvent.Clone` data-copy list so it survives death/respawn clone operations.
- `src/main/java/com/example/examplemod/ExampleMod.java`
  - Registers LastChanceContent registries and LastChanceHandler.

The persistent cooldown follows ROOT IMPACT's existing absolute-time persistence convention. It survives ordinary player save/reconnect/server restart once the player's normal save has been committed; an abrupt process/power failure before the next player save can still lose unsaved player data.

Vanilla Totem behavior is not intercepted by Last Chance. A vanilla held Totem retains its normal lethal-hit handling, including ROOT IMPACT's existing multi-use totem mixin. As a result, a lethal hit handled by a held Totem is dealt with by vanilla before the Last Chance `LivingDamageEvent.Pre` path; the custom set does not consume, replace, or alter the Totem.

The handler does not cancel `LivingDeathEvent`, does not touch `LivesHandler`, and does not change `GhostHandler`; a successful trigger prevents the damage before death processing, while a failed roll leaves ordinary death/Limited Lives flow intact.

## Modified files

1. `src/main/java/com/example/examplemod/ExampleMod.java` — register Last Chance content and handler.
2. `src/main/java/com/example/examplemod/rootimpact/PlayerDataKeys.java` — persistent cooldown key and clone-copy entry.
3. `src/main/java/com/example/examplemod/rootimpact/compat/avatar/BisonCallsMixinPlugin.java` — target-specific mixin apply verification.
4. `src/main/resources/examplemod.mixins.json` — vanilla Elytra and End City structure mixins.
5. `src/main/resources/examplemod.bison.mixins.json` — optional Air Bison spawn mixin.
6. `src/main/resources/assets/examplemod/lang/en_us.json` — English names and smithing template UI strings.
7. `src/main/resources/assets/examplemod/lang/ru_ru.json` — Russian names and smithing template UI strings.

## Created files

1. `src/main/java/com/example/examplemod/mixin/DisableVanillaElytraMixin.java`
2. `src/main/java/com/example/examplemod/mixin/avatar/AirBisonNaturalSpawnMixin.java`
3. `src/main/java/com/example/examplemod/mixin/structure/EndCityShipRewardMixin.java`
4. `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceArmorMarker.java`
5. `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceContent.java`
6. `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceSmithingRecipe.java`
7. `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceHandler.java`
8. `src/main/resources/assets/examplemod/models/item/last_chance_helmet_template.json`
9. `src/main/resources/assets/examplemod/models/item/last_chance_chestplate_template.json`
10. `src/main/resources/assets/examplemod/models/item/last_chance_leggings_template.json`
11. `src/main/resources/assets/examplemod/models/item/last_chance_boots_template.json`
12. `src/main/resources/data/examplemod/recipe/last_chance_helmet.json`
13. `src/main/resources/data/examplemod/recipe/last_chance_chestplate.json`
14. `src/main/resources/data/examplemod/recipe/last_chance_leggings.json`
15. `src/main/resources/data/examplemod/recipe/last_chance_boots.json`

This handoff file is an additional created documentation file.

## Validation performed

- Parsed both mixin configuration files as JSON.
- Parsed both language files as JSON.
- Parsed all four item model JSON files.
- Parsed all four recipe JSON files and asserted that all four unique piece IDs, smithing serializer IDs, and slot-specific armor tags are present.
- Parsed every changed/created Java source with the Java 21 JDK compiler parser; no Java syntax errors were reported (this is a parse check, not a type-check/compile).
- Reviewed the Last Chance damage logic against the existing `CreativeLimitHealthGuard`, `LivesHandler`, `GhostHandler`, and `LivingEntityTotemMixin` paths.
- Reviewed the exact NeoForge 1.21.1 API signatures for `ElytraItem.canElytraFly`, `ElytraItem.elytraFlightTick`, `LivingDamageEvent.Pre`, and `TemplateStructurePiece.postProcess` using 21.1 Javadocs.

## Build and runtime verification limitations

A Java 21 runtime is installed (`21.0.12.1`). The checked-out Gradle wrapper requires Gradle 9.2.1, but that distribution is not present locally. `bash gradlew build --no-daemon` attempted to download it and failed because `services.gradle.org` could not be resolved (`UnknownHostException`). Thus no full Gradle compile/build result is available.

No Minecraft/NeoForge client or dedicated server was launched. Consequently, the following remain unverified in-game: actual mixin application on the intended runtime, server/client Elytra behavior, AvatarMod/Connector Air Bison spawn hook behavior, new End City ship generation and random distribution, smithing UI/recipe loading, item component persistence through anvil/repair/smithing, combat chance behavior, and reconnect/restart cooldown persistence. These should be the next integration checks after restoring Gradle network/cache access and launching a test world.

## Existing-world behavior

Only newly generated End City ship structures receive the replacement item. Existing generated chunks and ships are left untouched. If migration is later requested, implement it as a bounded opt-in admin command over explicitly selected chunks/coordinates, not a global automatic scan.


---

## Superseding correction — End City ship reward (2027-01-02)

The earlier post-processing implementation described above was incorrect for the required replacement: it queried the generated world for an already-created Elytra frame and selected a random Last Chance template. This did not reliably intercept the frame creation path and did not match the requested reward.

The implementation has been replaced in commits `035ecfa7583e9ba64eaa666713f3860f24a44761` and `e543633daf7c7feacb760a3dc8a04aefc7324c16` (latest):

- `EndCityShipRewardMixin` now targets `EndCityPieces.EndCityPiece` directly.
- It injects at the HEAD of `handleDataMarker`, the exact vanilla method that handles the ship's `Elytra` data marker and creates the item frame.
- For that marker, it creates one item frame at the original marker position, with the original template rotation, and places `Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE` in it.
- It cancels vanilla handling of that marker, preventing the Elytra frame from being created.
- The existing mixin registration name remains unchanged.

This is a source-level correction only. A full Gradle build and in-game generation test have not yet been run; do not describe the fix as runtime-verified until a fresh End City ship is generated and inspected.
