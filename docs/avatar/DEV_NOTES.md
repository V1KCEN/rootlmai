# ROOT IMPACT Avatar Integration — Development Notes

**Target:** Minecraft 1.21.1, NeoForge  
**Status:** Existing Avatar-related work is in progress; the exact current source state must be verified before editing.  
**Owner:** Avatar integration development area.

## 1. Scope

This area owns work related to AvatarMod and its integration with ROOT IMPACT, including:

- AvatarMod Russian localization.
- Compatibility between AvatarMod bending mechanics and ROOT IMPACT ghost/lives mechanics.
- Gnosis-related items, data, and integration.
- Avatar-specific gameplay changes explicitly assigned by the project owner.
- Avatar-specific Mixins, only when required and after checking whether supported APIs/events can be used instead.

Do not make geology/world-generation changes in this area.

## 2. Current known localization decision

The previous localization attempt used a filename resembling `avatarmod_ru_ru.json`. The standard Minecraft language resource location is expected to be:

`assets/avatarmod/lang/ru_ru.json`

The previous filename format should not be reused as the active language resource. Verify the actual AvatarMod namespace, resource path, and language keys against the installed AvatarMod JAR/source before editing. Do not assume the namespace from a guessed filename.

Localization workflow:
1. Inspect the installed AvatarMod version and its actual `assets/<namespace>/lang/en_us.json` (or equivalent source language file).
2. Create the Russian file at the matching namespace's `lang/ru_ru.json` path.
3. Preserve translation keys exactly; translate values only.
4. Check for missing, extra, malformed, or duplicate keys and valid JSON.
5. Do not modify the original mod JAR. Keep the override in the appropriate ROOT IMPACT resource structure or a clearly documented resource pack, according to the current project architecture.
6. Verify in-game language loading; successful JSON parsing alone does not prove that Minecraft loaded the file.

## 3. Known Avatar / Ghost integration context

The project has a lives/ghost mechanic. Avatar integration must respect the real ROOT IMPACT ghost state rather than relying on a guessed or stale flag.

A previous Avatar compatibility investigation focused on preventing ghost players from starting or continuing bending and preventing bending-attributed damage while ghosted. Earlier patch work emphasized safe handling of unknown/unset owner state: unknown ownership must not accidentally allow ghost-caused effects. Any further work must inspect the current implementation and test the actual runtime lifecycle.

Do not assume any prior patch archive is integrated or correct. Verify the current repository and current AvatarMod version first.

## 4. Known Gnosis direction

The planned set contains five Gnosis-like artifacts:

- Air
- Fire
- Earth
- Water
- Energy Bending

The intended visual direction was inspired by the general Genshin-style Gnosis presentation, with each artifact expressing its element and color palette; chess-piece motifs are secondary. This is design context, not a license to copy protected assets or assume the current models/textures are complete.

Gnosis integration should be checked against the current AvatarMod APIs and actual bending/element identifiers. Do not invent registry IDs or commands without inspecting source/registries.

## 5. Other previously discussed Avatar design items

The following ideas have been discussed but must be treated as pending unless the current project notes/source confirm implementation:

- Remove automatic glider-staff spawning; retain acquisition through a more demanding crafting path.
- Remove naturally spawning air bison while retaining summon eggs.
- Disable elytra functionality.
- Consider an exploration reward/alternative incentive connected to finding ships and templates.
- Verify exact Avatar terminology such as “seismic pulse” against the installed mod's actual code/docs.
- Some bending abilities have had balance/timing requirements discussed; verify the latest decisions with the project owner before changing them.

Do not implement this entire list as part of a localization task.

## 6. Ownership boundaries

- Do not edit `docs/geology/DEV_NOTES.md` or geology implementation files.
- Do not change the main mod entry point, build files, common registries, or dependency versions without documenting why the Avatar task requires it.
- Keep Avatar-specific Mixin configuration separate from other feature configurations where the current loading setup allows it. Inspect the actual `neoforge.mods.toml` and Mixin bootstrap before making changes.
- Avoid broad refactors and avoid changing unrelated bending mechanics during translation work.

## 7. Required handoff

After every change, record:

- Exact AvatarMod version inspected.
- Exact files changed.
- Translation keys or mechanics changed.
- Relevant registry IDs/classes/methods verified from source.
- Build/validation commands and results.
- Whether in-game/server testing was performed.
- Known gaps and the next safe task.

Keep this document focused on Avatar work. Shared project rules are in `docs/ARCHITECTURE.md`.

## 8. Current status / next safe task

**Status:** AvatarMod localization/integration work is active, but the exact latest local changes are not represented in this starter document.

**Next task:** inspect the current project state and the installed AvatarMod assets/source, then update this file with the exact localization progress and any verified integration details. Do not revert or overwrite existing user changes.
