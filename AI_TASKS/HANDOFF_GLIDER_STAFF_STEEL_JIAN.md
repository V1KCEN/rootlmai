# ROOT IMPACT — Steel Jian and Glider Staff Progression

## Scope

This patch contains two changes in ROOT IMPACT only:

1. Steel Jian default attack attributes are replaced so a neutral, fully charged ordinary melee hit has 3.0 HP base damage.
2. Glider Staff survival acquisition becomes a blueprint + Aero Core progression.

The original AvatarMod JAR is not modified.

## Steel Jian

- Registry ID: `avatarmod:steel_jian`.
- Verified in the supplied AvatarMod JAR's `ModItems` initializer.
- AvatarMod constructs it as a vanilla SwordItem with iron tier, constructor attack-damage input 3 and attack speed -2.2.
- ROOT IMPACT retains the `ModifyDefaultComponentsEvent` component override as a fallback and additionally changes the argument passed to `SwordItem.createAttributes` during `ModItems.<clinit>()` through an optional Mixin.
- In the supplied AvatarMod bytecode, the matching calls are ordered War Fans (ordinal 0), Steel Jian (ordinal 1), Meteorite Sword (ordinal 2). Only ordinal 1 is modified: `baseAttackDamage` changes from 3 to 0.
- Iron Tier adds 2 damage and a normal player has base `ATTACK_DAMAGE = 1.0`, yielding 3.0 HP total before target armor and other external modifiers.
- Attack-speed modifier remains -2.2.
- No damage events are intercepted or rewritten.
- Meteorite Sword and Boomerang are not modified.

## Glider Staff

- Registry ID: `avatarmod:glider_staff`.
- Automatic grant: AvatarMod's `ElementAssignment.bornGifts(ServerPlayer, Element)` adds the staff only on the AIR branch. The optional Mixin redirects that inventory insertion and suppresses only the item whose ID is `avatarmod:glider_staff`. Other gift insertions are passed through.
- Taiga loot: AvatarMod's `ModLoot.lambda$init$1` adds a direct Glider Staff pool to `minecraft:chests/village/village_taiga_house` with a 20% random chance. The optional Mixin changes that pool's item to `examplemod:air_nomad_blueprint` and its random chance to 3%.
- The original recipe is overridden at `data/avatarmod/recipe/glider_staff.json`. AvatarMod is declared optional with `ordering="AFTER"`; actual data-pack precedence must still be confirmed in a running instance.
- New component: `examplemod:aero_core`.
- Aero Core recipe: 1 Breeze Rod, 1 Echo Shard, 2 Phantom Membranes and 4 Feathers.
- Final recipe: 3 Sticks, 3 Wool, 1 String, 1 Air Nomad Blueprint and 1 Aero Core; output is the original AvatarMod Glider Staff.
- Existing staffs are never removed from inventories.
- Previously generated village chests are not modified.

## New content

- `examplemod:air_nomad_blueprint`
- `examplemod:aero_core`
- English and Russian display names.
- Item models and 16x16 textures.
- Aero Core recipe.
- AvatarMod Glider Staff recipe override.

## Version note

The supplied file is named `avatarmod-0_4_0_1_.jar`, but its internal `fabric.mod.json` reports `version=0.1.0`. The source branch's Avatar compatibility guard also expects AvatarMod 0.1.x. This implementation was matched to the actual supplied JAR bytecode and metadata, not to the filename.

## Verification status

Static inspection of the supplied JAR confirmed:
- The exact Steel Jian registry ID and attribute-construction parameters.
- The exact Airbender starting-grant method and insertion call.
- The Taiga village loot table hook, the original 20% chance and item-entry call.
- The original Glider Staff recipe and registry ID.

The source patch and data resources still require a complete Gradle build and a live Minecraft/Connector test. In particular, verify:
1. Both optional Mixins report successful application.
2. The modified Taiga pool returns the blueprint at 3%.
3. ROOT IMPACT's recipe override wins against AvatarMod's bundled recipe.
4. Steel Jian shows 3.0 base attack damage, while Meteorite Sword remains unchanged.

Do not treat this handoff as proof of in-game verification.
