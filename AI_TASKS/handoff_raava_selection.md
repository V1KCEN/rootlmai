# Handoff: Raava deterministic selection (2026-12-23)

Status: implemented, NOT compiled with Gradle, NOT run in game.

## Behavior
- Trust >= 8 + a "choose me" request opens a 100-tick window on that Raava entity. Highest trust at close wins;
  tie = first applicant; repeats do not move an applicant.
- The 12.5% roll (SpiritEntity.consider) is disabled, including its trigger on merely warm messages.
  Its 400-tick roll throttle goes with it.
- Request needs: Raava, not gone/attacking/fighting, hears(), mayHost(), reachable(). The last two are re-checked
  at close; spirit busy at close = window dropped. Unloaded past the deadline = dropped.
- Phrases are whole-message RU/EN (RaavaSelection.REQUESTS). An accepted request gets no reply until the close,
  and losers get no reply.
- Vaatu, and the combat choice after near-death, unchanged.
- Missing mixin or unsupported Avatar version: original behavior stays; a missing mixin logs a warning.

## Files
- new: compat/avatar/RaavaSelection, RaavaSelectionHooks, RaavaMixinPlugin; mixin/avatar/RaavaSelectionMixin;
  resources/examplemod.raava.mixins.json
- edited: compat/avatar/AvatarCompat.init (register call); META-INF/neoforge.mods.toml (mixin config)

## Verified
- javap on the uploaded avatarmod jar (fabric.mod.json version 0.1.0): hear, consider and its two callers in
  raavaHears, choose, mayHost, reachable, Talk.regard.
- RaavaSelection: 21 standalone checks passed. Hooks type-checked against hand-written stubs only.
- `bash gradlew compileJava --no-daemon` failed: UnknownHostException services.gradle.org (neo_version 21.1.248).

## Remaining
1. gradlew build (21.1.248; server is 21.1.259).
2. In game: log has no "mixin not applied"; trust 7/8, two players, tie, repeat, Vaatu; start without Avatar.
3. Confirm the Connector-remapped hear() takes ServerPlayer and chat reaches it on the server thread.
4. Brief items not started: localization, chat input, Koh, food stacking.
