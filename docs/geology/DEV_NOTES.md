# ROOT IMPACT Geology — Development Notes

**Target:** Minecraft 1.21.1, NeoForge, Java 21  
**Status:** Design approved at concept level; source audited (see section 12); implementation not started.  
**Owner:** Geology development area.

## 1. Goal

Design a configurable regional geology system for ROOT IMPACT. The world should contain geographically distinct rich and poor resource areas. The same biome may contain very different quantities of a given resource depending on its world position.

Biomes must not determine ore distribution. The geological system is independent of biome identity. Vanilla-style approximate vertical generation ranges should remain the baseline, while horizontal distribution is controlled by geology.

Do not begin implementation until the current project's world-generation code, ore registration, dependency setup, and installed ore list have been inspected.

## 2. Approved design decisions

### 2.1 Geological regions

- Use a hybrid structure: large geological provinces with smooth transitions inside and between them.
- Avoid visible square borders or abrupt changes when crossing an arbitrary chunk/region boundary.
- Region scale may differ by ore. There is no single mandatory region size for every resource.
- Each ore has its own independent geological distribution map. A rich iron area does not imply a rich gold, copper, or coal area.
- A shared geological foundation may be used for implementation efficiency, but resource richness fields must remain independently controllable.

### 2.2 Biomes and dimensions

- Biomes do not influence ore distribution.
- Do not add biome allowlists/denylists as a default ore-generation rule.
- Dimension behavior is not yet decided. Audit the current world/dimension setup and ask for a decision before assuming all dimensions share one geological map.

### 2.3 Ordinary veins

- Ordinary veins are the common source of mineable ore.
- Their frequency must depend strongly on the local richness value for that specific ore.
- Their size must be individually configurable per ore.
- Do not assume one common vein size or spawn frequency for all resources.
- Preserve approximately familiar vanilla vertical ranges for each ore, changing horizontal frequency and vein behavior rather than arbitrarily relocating every resource vertically.

### 2.4 Large deposits

- Large deposits are much rarer than ordinary veins.
- Initial target: approximately one large deposit per 5–10 geological regions. This is a balancing target, not a strict guarantee until region sizing and probability semantics are defined.
- Initial block-count target: 150–500 ore blocks per large deposit.
- Local geological richness influences the chance of a large deposit.
- Large-deposit size and exact generation shape still need per-ore balancing.

### 2.5 Exceptional deposits

- A separate exceptional/unique deposit class is approved as a design direction.
- These should be significantly rarer and more valuable/interesting than ordinary large deposits.
- Exact size, content, frequency, and gameplay rewards are **not decided**. Do not invent final values or implement this class until specified.
- Very rich regions may increase the chance of exceptional deposits.

### 2.6 Richness effects

Local richness must influence all of the following:
1. Ordinary-vein spawn frequency.
2. Ordinary-vein size, within configured bounds.
3. Large-deposit spawn probability.
4. Exceptional-deposit spawn probability, once that class is designed.

Richness must be bounded and balanced. Avoid effectively infinite multipliers that make poor regions pointless or rich regions overwhelmingly abundant. Exact richness bands and multiplier curves are open design items.

## 3. Prospecting and player discovery

- Players discover geology themselves; they do not receive the complete world map.
- Surface samples/rock indicators are the preferred gameplay direction. The exact implementation is open: it may resemble Geolosys-style surface samples, but no dependency or specific implementation has been selected.
- Surface samples should provide useful clues about underground resources without revealing the entire world or functioning as an unrestricted x-ray.
- The exact information returned by a sample (resource identity, direction, approximate depth, richness category, confidence/range) is not decided.
- Players should be able to record discoveries on their own maps or in a personal survey record. Exact UI/item format is open.

## 4. Administrative geological map

- Administrators only may access the complete geological map/data.
- The map must be based on the exact same deterministic geological fields and deposit-placement rules used by world generation. It must not be a separate approximate simulation.
- Desired outputs: both a web map and an in-game administrative interface if technically practical. The exact presentation is not important; correctness and access control are more important.
- The map should support viewing individual ore layers and overall geological richness.
- It should distinguish predicted regional richness from confirmed/generated deposit locations. Do not display a predicted rich area as proof that a specific deposit actually generated.
- Ensure the full map and admin commands/data are server-authoritative and inaccessible to ordinary players. Do not leak complete geology data through client packets, public commands, logs, or player-accessible files.

## 5. Resource scope

The resource list will include:
- Selected vanilla Minecraft ores.
- A curated selection of modded ores chosen by the project owner.

Do not automatically include every ore registered by every installed mod. Do not hardcode a final resource list yet; it has not been supplied.

The intended long-term configuration should allow a resource to be added/removed and tuned without rewriting the geology engine, provided the ore block/state and generation integration are compatible.

## 6. Candidate technical architecture (proposal, not yet approved)

A dedicated internal subsystem such as `rootimpact-geology` is preferred if it keeps worldgen logic isolated and maintainable. It does not necessarily need to be a separate distributable mod.

Potential responsibilities:

1. **Ore definitions:** resource identifier, valid block/state(s), vertical range, region scale, richness bounds, vein settings, large-deposit settings, and optional exceptional-deposit settings.
2. **Deterministic geological fields:** independent seed-derived noise fields for each ore, combining large-scale provinces with smoother local variation.
3. **Richness evaluator:** maps world coordinates to a bounded richness value for a given ore.
4. **World-generation integration:** uses richness to control ordinary veins and deposit placement while avoiding duplicate vanilla generation.
5. **Deposit registry/index:** records deterministic deposit metadata for prospecting and administration, if required by the chosen implementation.
6. **Prospecting layer:** samples surface geology and exposes only limited information to players.
7. **Admin map/data export:** queries the same geological evaluator and, where needed, the generated-deposit index.

This is a conceptual decomposition, not a claim that the current project already contains these classes or that a particular Minecraft API hook is correct. Inspect NeoForge 1.21.1 APIs and the existing source before selecting implementation details.

## 7. Critical technical requirements

- Determinism: the same world seed, config, ore identifier, and coordinates must produce the same geological richness and deposit plan across restarts.
- Stable identifiers: use registry/resource identifiers rather than display names.
- Chunk safety: avoid race conditions and duplicate deposit placement across neighboring chunks.
- Chunk order independence: generating chunks in a different order must not alter the final deposit distribution.
- Performance: do not scan the entire world during chunk generation. Use local deterministic calculations and cache only where safe.
- Existing worlds: document clearly that newly configured generation normally affects newly generated chunks only. Never promise regeneration of existing chunks unless an explicit safe migration is implemented.
- Compatibility: inspect all vanilla and selected modded ore registrations and prevent the old vanilla/modded features from generating duplicates where replacement is intended.
- No biome dependence: do not accidentally inherit biome filters from a reused feature/configuration.
- Security: full geology data is admin-only.

## 8. Required source audit before implementation

The first coding task must be an audit only. Identify and report:

- Current ore/world-generation registration classes and data files.
- Whether ore generation is code-driven, datapack-driven, or mixed.
- Existing custom features, placed features, configured features, noise/density functions, and biome modifiers.
- How vanilla ore generation is currently changed or left enabled.
- The mod's registry/bootstrap lifecycle and relevant NeoForge 1.21.1 worldgen extension points.
- All dependencies that might affect world generation or maps.
- Build commands and whether the repository can compile in the current environment.
- Risks for existing worlds and already-generated chunks.

Do not change source code during this audit. Update this document with exact file paths and verified findings.

## 9. Candidate mods investigated — not selected

These were identified during preliminary research. Their capabilities must be verified against exact release files/source code before adoption:

- **Custom Ore Veins:** potentially useful for datapack-driven custom veins and density/noise-based placement. It does not by itself establish the complete richness-to-frequency/size/deposit system.
- **GeoVein:** offers region-oriented deposit configuration, but its output/material/drop behavior and suitability for preserving vanilla ore drops require careful review. Smooth independent richness fields were not confirmed.
- **Regional Ores:** offers regional richness/prospecting concepts, but independent richness maps per ore and the full requested behavior were not confirmed.
- **Geolosys:** useful reference for geological deposits and surface prospecting; not confirmed as the regional generator required here.
- **LargeVeins:** potentially useful reference for large deposits and maps; not confirmed as the complete regional geology engine.

Do not install multiple world-generation overhauls together without testing feature overlap, duplicate ore generation, and world compatibility. A mod may be used as a reference or as a component without becoming a hard dependency.

## 10. Open design decisions

Do not guess these values. Collect decisions from the project owner after the source audit:

- Final curated ore list.
- Per-ore region scale and transition scale.
- Exact richness range and how noise values map to richness categories.
- Minimum/maximum ordinary vein frequency and size per ore.
- Large-deposit probability semantics, including what counts as a region when region scales vary by ore.
- Large-deposit shape and whether the 150–500 count is exact block count or an approximate target.
- Exceptional-deposit definition, content, size, and frequency.
- Vertical ranges for each selected ore and whether they follow vanilla values exactly or approximately.
- Dimension rules.
- Surface-sample acquisition, accuracy, and information revealed.
- Player map/record format and whether discoveries are personal, shareable, or both.
- Admin map implementation and access controls.
- Whether existing vanilla/modded ore generation is completely replaced or selectively retained.

## 11. Current status / next safe task

**Status (2026-12-23):** Source audit and mod research done. Architecture below is a **proposal awaiting owner approval**. No geology code, config, dependency or worldgen data has been changed. Nothing has been compiled, launched or tested.

**Next safe task:** collect the decisions in section 17, then run Step 0 and Step 1 of section 18.

## 12. Source audit findings (verified by inspection)

### 12.1 Baseline

- Repository: branch `main`, HEAD `58a3600`. NeoForge `21.1.248`, Minecraft `1.21.1`, Java 21, NeoGradle userdev `7.1.38`, Parchment `2024.11.17` (`build.gradle`, `gradle.properties`, `settings.gradle`).
- Mod id is still `examplemod`, package `com.example.examplemod`. New registry IDs would be `examplemod:*`; renaming the mod id later would break placed blocks.
- **Uncommitted work exists** (ignoring line endings): `CHANGELOG.md`, `ExampleMod.java`, `AvatarCompat.java`, `LivesService.java`, `neoforge.mods.toml`; untracked `GhostAirSphereMixin.java`, `AI_TASKS/handoff_ghost_bending_block.md`, `docs/` (including this file). Plain `git status` shows many more files, apparently line-ending differences.

### 12.2 Ore generation and worldgen registration

- **The mod has no worldgen of its own.** Searches of `src/` found no configured/placed features, biome modifiers, custom features, noise or density functions, dimensions, structures or `src/generated`. No dedicated worldgen code registration.
- Vanilla ore generation is therefore unchanged.
- Entry point: `src/main/java/com/example/examplemod/ExampleMod.java` (DeferredRegisters on the mod bus, handlers on `NeoForge.EVENT_BUS`). `RootImpactConfig` registers `SERVER` and `CLIENT` specs.
- Mixin configs: `src/main/resources/examplemod.mixins.json` plus three Avatar configs, declared in `src/main/resources/META-INF/neoforge.mods.toml`. None targets worldgen.

### 12.3 Code and data that touch ores

| Path (under `src/main/`) | Relevance |
|---|---|
| `java/.../rootimpact/WeightRegistry.java` | Explicit weights for vanilla ores and raw materials. Large deposits feed directly into weight/logistics balance. New modded ores or sample blocks need a weight decision. |
| `java/.../rootimpact/MineralDeathDropHandler.java`, `resources/data/examplemod/tags/item/mineral_drops.json` | Uses `#c:ores`, `#c:raw_materials` etc.; tagged modded ores are covered. |
| `java/.../rootimpact/loot/` | Global loot modifier removes iron/diamond/netherite gear only. Ores and ingots unaffected. |
| `IMPLEMENTATION_STATUS.md`, trade code | Diamond/diamond ore trades are restricted; geology is a main source. |

### 12.4 Vanilla 1.21.1 systems that will conflict (checked in the cached vanilla jar and NeoForge sources)

1. **Ore placed features.** 19 overworld entries to remove if all vanilla metals/gems are taken over: `ore_coal_upper|lower`, `ore_iron_upper|middle|small`, `ore_copper|copper_large`, `ore_gold|gold_lower|gold_extra`, `ore_redstone|redstone_lower`, `ore_lapis|lapis_buried`, `ore_diamond|diamond_medium|diamond_large|diamond_buried`, `ore_emerald`. Nether (quartz, nether gold, ancient debris) depends on the dimension decision.
2. **Noise ore veins** (large copper y 0..50, large iron y -60..-8). These are **not features**. `NoiseChunk` adds `OreVeinifier` when `NoiseGeneratorSettings.oreVeinsEnabled()` is true (it is for the overworld). Biome modifiers cannot remove them, and they ignore any geology map.
3. **Biome dependence built into vanilla:** emerald (mountain biomes), extra gold (badlands), large copper (dripstone caves). These cannot be kept without biome rules.
4. **Structures:** `processor_list/fossil_diamonds` places coal ore and deepslate diamond ore. Small source; recommended to leave.

### 12.5 Vertical ranges to preserve (vanilla placed features)

| Ore | Feature: attempts per chunk, size, height (T = trapezoid, U = uniform) |
|---|---|
| Coal | upper: 30, 17, U 136..top; lower: 20, 17, T 0..192 |
| Iron | upper: 90, 9, T 80..384; middle: 10, 9, T -24..56; small: 10, 4, U bottom..72 |
| Copper | 16, 10 (dripstone variant 20), T -16..112 |
| Gold | 4, 9, T -64..32; lower: 0-1, 9, U -64..-48; badlands extra: 50, 9, U 32..256 |
| Redstone | 4, 8, U bottom..15; lower: 8, 8, T bottom-32..bottom+32 |
| Lapis | 2, 7, T -32..32; buried: 4, 7, U bottom..64 |
| Diamond | 7, 4 / medium 2, 8 (U -64..-4) / large 1-in-9, 12 / buried 4, 8; others T bottom-80..bottom+80 |
| Emerald | 100, 3, T -16..480 |

`size` is the vanilla shape parameter, not a block count. Air-exposure discard chances (coal lower, gold, diamond, lapis buried) must be copied too.

### 12.6 Dependencies and compatibility

- Only declared dependencies: NeoForge, Minecraft, and optional `avatarmod` (loaded through Connector per `neoforge.mods.toml` comments).
- `run/client` logs list only Minecraft, NeoForge and Root Impact. **The real modpack list is not in the repository**, so compatibility with terrain, ore or map mods (and whether AvatarMod adds worldgen) is unknown.
- No worldgen or map libraries are present.

### 12.7 Build

- Commands: `gradlew.bat build`, `runClient`, `runServer`, `runGameTestServer`; CI: `.github/workflows/build.yml` (`./gradlew build`).
- **Not built during this audit** (no network in the audit environment). `build_check_out.txt` records a `compileJava FAILED` of unknown date; `build_check_err.txt` cites `TagRiModMenu.java`, which no longer exists, so it is stale. A jar and client logs show some earlier version ran; that says nothing about the current uncommitted source.
- There is no `src/test`; unit tests would need a `build.gradle` change (shared; ask first).

### 12.8 Existing worlds

- New generation affects newly generated chunks only. `run/client/saves` holds a test world.
- Border between old and new chunks: vanilla ores on one side, geology on the other; noise veins and features can be cut off at the seam.
- Ore already mined or generated cannot be redistributed. A production server should ideally start a new world.

## 13. Existing solutions (web research 2026-12-23)

No mod was downloaded, installed or run. "1.21.1" means a file is published for it. Only listings, changelogs and, where noted, READMEs were read; **no Java source of any candidate was audited.**

| Mod | 1.21.1 NeoForge | What it does | Gap against requirements | License / source |
|---|---|---|---|---|
| Custom Ore Veins (orlouge) | Yes, `neoforge-1.0.1` (Dec 2024) | Datapack noise ore veins driven by density functions: toggle, ridged, gap, Y range, ore chances | Size and frequency are not separate settings; no block-count deposits, samples or map | MIT; public repo default branch is 1.20 (Fabric/Forge) |
| GeoVein (The_Captain101) | Yes, 1.1.0 (Jul 2026), new, few downloads | JSON deposits: shape, size, density, spawn rate | Replaces ore drops with graded chunks/billets (breaks progression rule); no regional fields listed | All Rights Reserved; linked GitHub could not be opened |
| Regional Ore Veins (assumed to be "Regional Ores") | **No**: 1.20/1.20.1 Forge and Fabric | Datapack on top of Custom Ore Veins, regional clustering | No 1.21.1 file; pairs are deliberately anti-correlated (not independent) | Public domain |
| Geolosys (oitsjustjose) | Yes, 8.0.x (Oct 2026), fresh port | Datapack deposits, surface samples, prospector's pick | No independent regional richness fields described; no admin map described | GPL-3.0; source host not opened. Do not copy code into this All Rights Reserved mod |
| LargeVeins (CurseForge 1655680) | Yes, 1.1.3 beta | Large low-density veins, ore maps, fluid layers, JSON | No regional richness model described | All Rights Reserved; no source found |
| Large Ore Veins (AbsoluteNarwhal; similar name) | Yes | Datapack BLOB/VEIN/PLATE veins, weights per biome; README read | Regionality is biome-based only | LGPL-3.0 |

If "Regional Ores" meant a different mod, send its link.

## 14. Approaches compared

| | A. Use existing mod | B. Extend existing mod | C. Own engine |
|---|---|---|---|
| Independent smooth field per ore | Not found in any candidate | Must be written anyway | Yes, by design |
| Richness drives frequency, size, deposits | No | Invasive changes to another mod | Yes |
| Admin map from the same rules | No | Needs access to mod internals | Same pure functions |
| Effort | Low, fails core requirements | Medium-high, plus fork upkeep and license limits | Highest up front |
| Main risk | Requirements dropped | Upstream divergence | Our own balancing and bugs |

**Recommendation: C.** Reuse vanilla `OreFeature` for ordinary veins, so only planning logic is new. Geolosys is the best reference for sample gameplay.

## 15. Recommended architecture (proposal)

Package `com.example.examplemod.rootimpact.geology`; one registration call added to `ExampleMod`.

1. **Core (pure Java, no world access):** `OreDefinition`, `RichnessField`, `DepositPlanner`, `SampleRules`. Generation, samples and map all call this.
2. **Ore definitions:** custom datapack registry `data/examplemod/geology_ore/*.json`, registered with **no network codec** (NeoForge then does not sync it). Fields: ore states per host tag, height providers, base attempts, size, air discard, region scale, multiplier bounds, deposit settings.
3. **Richness:** two octaves of seeded 2D noise (province + local detail), seed = stable hash of (world seed, optional server salt, ore id). Output is calibrated to bounded categories. Proposed starting multipliers: frequency 0.25x to 2.5x (world mean about 1x), size 0.7x to 1.4x.
4. **Ordinary veins:** one feature, added with `neoforge:add_features` to all biomes (`neoforge:any`), no biome filter, dimension checked in code. It loops over ore definitions; `attempts = base * frequency(R)` (fraction resolved by seeded roll), `size = base * size(R)`, placed through `Feature.ORE`. Randomness derives from (seed, ore, chunk), not the shared feature random.
5. **Large deposits:** per-ore grid with cell = region scale. Each cell exists with p of about 1/7.5, weighted by richness and normalized so the world average stays in 1 per 5-10. Center, Y, planned size 150-500 and shape come only from the seed. Every chunk computes the deposits overlapping it and writes **only its own blocks** (FEATURES steps may write one chunk outward at most). No saved state needed. Planned size is a target: caves and non-stone reduce the placed count.
6. **Overlap rule:** fixed ore priority; deposits may replace lower-priority geology veins, veins replace host stone only. This keeps the deposit result independent of chunk order. Overlaps between ordinary veins of different ores at chunk borders can still depend on order, as in vanilla.
7. **Vanilla removal:** `neoforge:remove_features` for the taken-over list only. Noise veins: a small geology mixin config making `oreVeinsEnabled()` return false. Reason: the alternative, overriding whole `noise_settings` files, collides with terrain datapacks and must be repeated for large_biomes/amplified/modded presets; no event was seen at the call site. This needs a new `[[mixins]]` entry in `neoforge.mods.toml` (shared file) and also removes the veins' granite/tuff and raw blocks.
8. **Exceptional deposits:** reserve a definition field and planner slot; do not implement.
9. **Surface samples:** new non-ore-dropping sample blocks placed after terrain, only inside the current chunk, from the same plan. Block placement is the only information sent to clients.
10. **Admin map:** phase 1: permission-level command that renders PNG layers and JSON for a bounded area into a server-side folder, off the main thread; optional static HTML viewer. Labelled "predicted". A "generated" deposit log (SavedData, written via the main thread) is a later option. In-game GUI later, sending data only after a server permission check. No built-in web server.

## 16. Risks

| Risk | Mitigation |
|---|---|
| Existing `ModConfig.Type.SERVER` config is **synced to clients** (`ConfigSync`) | Keep geology settings out of SERVER config |
| Mod jar plus a known seed allows anyone to compute the full map | Optional secret per-world salt in server SavedData; never log it; keep `/seed` op-only |
| Admin export or client packets leak data | Server-side folder, permission checks, no public commands, no JEI/tag exposure of fields |
| Changing definitions after worldgen makes the map disagree with old chunks | Store a config fingerprint in SavedData and warn on mismatch |
| Parallel worldgen race conditions | Pure functions, immutable definitions, bounded thread-safe cache only |
| Performance | Sample richness per chunk/attempt, never per block; cull deposits by bounding box; cap deposit radius to 16 blocks |
| Other mods adding ores or replacing terrain | Get the modpack list; per-ore explicit takeover; test each |
| Ore exposure shifts with terrain or cave mods | Measure generated counts on a dedicated server |
| X-ray clients still see generated ores | Out of scope here; separate anti-xray decision |
| Removing features changes decoration random indices | Applies to new chunks only; document it |

Multiplayer: generation is server-only; no custom synchronization is needed for veins, deposits or samples.

## 17. Open questions for the owner (in addition to section 10)

1. Final ore list, including modded ores, and the full modpack list with versions (especially terrain mods).
2. Overworld only for the first version? Nether later?
3. Emerald, badlands gold, dripstone copper: drop the biome rules (required by section 2.2), and what rarity for emerald everywhere?
4. Approve the noise-vein mixin and the `neoforge.mods.toml` entry?
5. Secret salt: yes or no?
6. New production world, or must an existing one continue?
7. Region scale per ore. With 1 deposit per 7.5 regions, mean spacing per ore is roughly: 512-block regions 1.4 km, 1024 2.8 km, 2048 5.6 km.
8. Keep fossil ores?

## 18. Next-step plan

0. **Owner:** answer section 17; commit or stash the current Avatar work; approve section 15.
1. **Baseline:** run `gradlew.bat build` and a dedicated server on the current source; record results. Count ore blocks by ore and Y in a fixed seed/area to get vanilla numbers.
2. **Core math only:** richness field and deposit planner, with determinism, bounds and frequency checks (ask before adding test dependencies). Acceptance: identical output across JVM restarts and query order.
3. **Map export first** (command + PNG), so region scales can be tuned visually before generation exists.
4. **Definitions + ordinary veins** for one ore (iron), including its feature removal and the vein mixin. Verify on a new world: no vanilla duplicates, height profile close to baseline, rich/poor difference visible.
5. **Large deposits** for that ore; test cross-chunk completeness and generation in two different chunk orders.
6. Roll out remaining vanilla ores, then selected modded ores.
7. **Surface samples** and player recording.
8. Exceptional deposits, only after they are specified.

## 19. Handoff (2026-12-23)

- **Task completed:** technical audit, mod research, architecture proposal. No implementation.
- **Files changed:** `docs/geology/DEV_NOTES.md` only (delivered as a download; copy it into the repository).
- **Validation:** source and data inspection of the uploaded archive, vanilla 1.21.1 jar and NeoForge 21.1.248 sources; web research. No build, launch or runtime test.
- **Git state:** `main` at `58a3600`, working tree not clean (see 12.1); nothing committed.
- **Next step:** owner decisions, then the baseline build and ore count.
