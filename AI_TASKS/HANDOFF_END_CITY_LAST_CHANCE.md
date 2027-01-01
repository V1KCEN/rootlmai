# ROOT IMPACT — End City / Last Chance implementation handoff

## Current design (updated 2027-01-01)

Minecraft 1.21.1 / NeoForge 21.1.x / Java 21.

### End City rewards and vanilla Spire trim

- End City ship item frames are modified only during new structure generation: the vanilla Elytra stack in the original ship frame is replaced with one vanilla Spire Armor Trim Smithing Template.
- The original ItemFrame entity, position, and rotation are preserved.
- The existing global loot modifier now removes Spire Armor Trim and Elytra only when the root table ID is `minecraft:chests/end_city_treasure`. Other loot tables are unaffected.
- Vanilla Elytra flight is fully restored: the dedicated Elytra-blocking mixin is no longer registered and its source file is deleted.
- Spire is no longer a normal End City chest reward; its guaranteed End City acquisition point is the ship's original Elytra frame.
- The four custom Last Chance template items, their custom smithing recipes, their item models, and their custom recipe serializer have been removed.
- The vanilla `minecraft:spire_armor_trim_smithing_template` is now the sole Last Chance marker source.

### Applying the set marker

- `src/main/java/com/example/examplemod/mixin/LastChanceSpireTrimMixin.java`
  - Injects into vanilla `SmithingTrimRecipe.assemble` at RETURN.
  - Acts only when the input template is `Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE`.
  - Uses the actual base armor item's equipment slot to write one of `helmet`, `chestplate`, `leggings`, or `boots`.
  - Adds the persistent `examplemod:last_chance_armor` component to the vanilla trim result; it does not replace the vanilla trim component or alter its visual pattern/material.
- `LastChanceContent` now registers only the persistent Data Component. It no longer registers custom items or a custom smithing recipe serializer.
- `LastChanceHandler` adds a short tooltip to the Spire template and to armor carrying the marker. Both state that the bonus requires 4/4 Spire-trimmed armor.

### Last Chance activation

- Server-side `LivingDamageEvent.Pre`, lowest event priority.
- Requires all four marked armor pieces in their matching equipment slots.
- Qualifying hit would leave health at 2 HP or lower.
- Activation chance: **70%**, one server-side roll per qualifying damage event.
- Success prevents the hit, maintains at least 2 HP, clears fire, and applies:
  - Regeneration II: 900 ticks (45 seconds)
  - Absorption II: 100 ticks (5 seconds)
  - Fire Resistance I: 800 ticks (40 seconds)
- Cooldown: 120 seconds, persisted as an absolute Unix-millisecond timestamp in player persistent data.
- Success broadcasts 48 purple `ParticleTypes.PORTAL` particles around the player using `ServerLevel.sendParticles`.
- Existing exclusions remain: dead/creative/spectator/Ghost players, generic kill, and damage sources tagged `BYPASSES_INVULNERABILITY`.
- Set detection is not cached; removing any one marked piece immediately disables activation.

### Other mechanics retained

- Vanilla Elytra flight is restored to Minecraft defaults. No fall-flying or Elytra methods are intercepted.
- Optional Air Bison natural-spawn restriction remains unchanged.
- Limited Lives, Ghost and vanilla Totem handling are not changed by this update.

## Files changed in the 2027-01-01 update

Modified:
- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceContent.java` — only registers the persistent marker component.
- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceHandler.java` — 70% chance, purple server particles, concise Spire/armor tooltips.
- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceArmorMarker.java` — documentation updated for Spire trim source.
- `src/main/resources/examplemod.mixins.json` — remove ship-frame replacement mixin and register the Spire trim mixin.
- `src/main/resources/assets/examplemod/lang/en_us.json` — remove custom template strings and add compact Last Chance tooltips.
- `src/main/resources/assets/examplemod/lang/ru_ru.json` — remove custom template strings and add compact Russian tooltips.

Created:
- `src/main/java/com/example/examplemod/mixin/LastChanceSpireTrimMixin.java`

Deleted:
- `src/main/java/com/example/examplemod/mixin/structure/EndCityShipRewardMixin.java`
- `src/main/java/com/example/examplemod/rootimpact/armor/lastchance/LastChanceSmithingRecipe.java`
- `src/main/resources/assets/examplemod/models/item/last_chance_helmet_template.json`
- `src/main/resources/assets/examplemod/models/item/last_chance_chestplate_template.json`
- `src/main/resources/assets/examplemod/models/item/last_chance_leggings_template.json`
- `src/main/resources/assets/examplemod/models/item/last_chance_boots_template.json`
- `src/main/resources/data/examplemod/recipe/last_chance_helmet.json`
- `src/main/resources/data/examplemod/recipe/last_chance_chestplate.json`
- `src/main/resources/data/examplemod/recipe/last_chance_leggings.json`
- `src/main/resources/data/examplemod/recipe/last_chance_boots.json`

## Validation status

- Reviewed the target API signature for NeoForge 1.21.1 `SmithingTrimRecipe.assemble(SmithingRecipeInput, HolderLookup.Provider)`.
- Confirmed the vanilla Spire template item ID and `Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE` constant.
- Confirmed NeoForge 1.21.1 server-side particle delivery uses `ServerLevel.sendParticles`.
- JSON/resource validation is part of the current source update; no Gradle build or live Minecraft test has been performed for this update.
- In-game checks still required: Spire trim in all four armor slots writes the correct marker; other trim patterns do not mark armor; armor keeps the vanilla Spire visual; all four marked pieces activate the 70% effect; purple particles are visible to nearby players; ship Elytra frames and End City Spire chest loot remain vanilla.

## Existing worlds

No world migration or chunk scan is performed. Existing generated End City ships are left as-is; newly generated ships also retain their vanilla Elytra frames because the override has been removed.


## Follow-up correction — End City reward placement and vanilla Elytra flight

- `EndCityShipRewardMixin` is registered again. During generation of an `EndCityPiece` whose template name is exactly `ship`, it searches only the current structure-generation chunk box and changes the Elytra stack in the existing ItemFrame to `minecraft:spire_armor_trim_smithing_template`.
- The End City reward is guaranteed in that original ship frame (one item), rather than randomly choosing a custom item.
- `RestrictLootModifier` filters `minecraft:spire_armor_trim_smithing_template` and `minecraft:elytra` only from the `minecraft:chests/end_city_treasure` loot-table result. Other End City chest rewards and unrelated loot tables remain untouched.
- `DisableVanillaElytraMixin` is removed from `examplemod.mixins.json` and its source file is deleted. Vanilla Elytra flight is therefore restored.
- Existing already-generated End City ships and chests are not scanned or modified. The ship-frame replacement and chest-loot filter apply on newly generated structures / newly rolled loot after this mod update.
