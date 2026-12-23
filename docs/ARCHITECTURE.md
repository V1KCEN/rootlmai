# ROOT IMPACT — Shared Architecture and Development Rules

**Project:** ROOT IMPACT  
**Target:** Minecraft 1.21.1, NeoForge  
**Java:** 21  
**Status:** Working architecture notes; verify all implementation details against the current source before changing code.

## 1. Project context

ROOT IMPACT is a hardcore survival overhaul focused on progression, logistics, weight, and interconnected gameplay systems. The project already integrates with external mods, including AvatarMod. Changes must preserve compatibility with the current modpack and existing worlds unless a task explicitly authorizes a breaking change.

The repository is the source of truth. These documents describe responsibilities and design decisions; they do not override the actual code, build files, registry names, or installed dependency versions.

## 2. Development areas

Development is divided by responsibility, not by separate codebases or simultaneous workers.

### Avatar integration — `docs/avatar/DEV_NOTES.md`

Owns AvatarMod-related work: localization, compatibility, bending integration, Gnosis-related mechanics, ghost interactions with Avatar mechanics, and other explicitly assigned Avatar features.

### Geology — `docs/geology/DEV_NOTES.md`

Owns ore/world-generation work: regional geology, ore distribution, deposits, prospecting/surface samples, and geological map data.

### Shared/core code

Changes to the mod entry point, common registries, build configuration, dependency declarations, shared configuration infrastructure, global event handling, or common APIs affect the whole project. Do not change these merely for convenience. First inspect the current implementation, explain why a shared change is required, and keep it as small as possible.

## 3. Ownership and boundaries

- Avatar work must not modify geology implementation or geology configuration unless the task explicitly requires a shared integration.
- Geology work must not modify Avatar integration, Avatar mixins, Avatar localization, or Avatar gameplay logic.
- Do not rename, move, or broadly refactor shared classes while implementing a feature-specific task.
- Avoid Mixins when supported NeoForge/Minecraft APIs, events, registries, data-driven features, or world-generation hooks can achieve the goal safely.
- If a Mixin is necessary, keep it in a feature-specific configuration and namespace where practical. Do not assume the current `neoforge.mods.toml` or Mixin setup: inspect it first.
- Do not add a dependency or alter a dependency version without checking the project's current dependency declarations and compatibility requirements.

## 4. Sequential Claude-account workflow

Different Claude accounts are used sequentially because of usage limits. They are not intended to edit the repository simultaneously.

Before switching accounts:
1. Finish or safely stop the current task.
2. Save all intended changes.
3. Run the narrowest relevant tests/build checks available.
4. Commit the completed work in Git, or clearly report uncommitted changes and why they remain uncommitted.
5. Update the relevant `DEV_NOTES.md` with the exact last change and current status.
6. List modified files, tests run, test results, unresolved issues, and the next safe action.

When resuming a task, the next Claude instance should read this file and only the relevant area notes, then inspect the specific source files named in the handoff. It should not reread the entire project by default.

## 5. Required handoff format

Every completed Claude task must end with a concise but sufficiently detailed handoff:

- **Task completed:** what changed and what did not change.
- **Files changed:** exact paths and purpose of each change.
- **Implementation details:** important classes, methods, registries, configs, data files, and behavior.
- **Validation:** exact commands and their outcomes; distinguish compile success from runtime testing.
- **Known issues:** errors, assumptions, unsupported cases, and untested behavior.
- **Git state:** branch, commit hash if committed, and whether the working tree is clean.
- **Next step:** one concrete recommended action.

Never claim a feature is tested when only source inspection or compilation was performed. Never claim a build succeeded if dependencies could not be resolved or the command did not finish successfully.

## 6. General implementation rules

- Target the project's actual Minecraft/NeoForge/API versions. Verify them in the build files before coding.
- Use Java 21 unless the repository explicitly establishes a different toolchain.
- Preserve existing save compatibility where possible. Any worldgen change must explicitly state whether it affects only newly generated chunks, existing chunks, or requires a new world.
- Make world-generation results deterministic from the world seed and stable feature/config identifiers. Do not use runtime randomness that makes results change between restarts or map generation.
- Keep gameplay settings data-driven/configurable where this does not create unnecessary complexity.
- Avoid unrelated refactors and broad formatting changes.
- Do not silently remove existing behavior, registry entries, data components, or compatibility hooks.
- Keep user-facing text/localization in the appropriate resource location and preserve translation keys.

## 7. Documentation status

These notes are a starting specification based on decisions recorded in the project conversation. They are not a completed code audit. When source inspection reveals a conflict, report the exact conflict and propose a correction before changing this shared document or implementing an incompatible design.
