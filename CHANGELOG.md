# Changelog

## 3.0.3a (26.1.2) - Smaller Grimoire Illustrations

- Re-encoded all 22 Grimoire illustrations as indexed PNGs with individual palettes, saving about 3.44 MB per download while keeping the original 512 x 512 resolution.

## 3.0.3 (26.1.2) - Workshop Visual Rework, Shader Z-Fighting Polish & Clockwork Music Disc

### Added
- **Clockwork Master Music Disc (`Golem Logix - Clockwork`):**
  - Insert any playable Music Disc into a powered **Copper Reel Rewinder** (manually or via pipes/hoppers) to overwrite it into the workshop's `Clockwork` master record for **1 000 Source**, complete with a brass progress bar in the Rewinder GUI, Jade status readout, JEI **Music Disc Recording** recipe category and info tab, `#c:music_discs` tag support, and Occult Logistics Grimoire documentation.
- **Rotatable Copper Tank Gauge Axis:**
  - **Copper Fluid Tanks** now align their front and rear pressure dials along your placement axis and support lossless in-place axis rotation (`Z` / `X`) via the **Brass Setting Caliper** (`[R]`) while preserving stored fluid.
- **Export Bus Stock-Limit Regulator UX & Container `[Fluid / Item]` Mode:**
  - Upgraded per-slot stock-keeping on the **Pneumatic Injector Export Bus** (and **Stock Requester**): bare-handed **Left-Click** (as well as Middle-Click) on any filled filter slot now opens the slot settings dialog directly instead of inflating an unused ghost stack count, and scrolling the **Mouse Wheel** directly over a slot adjusts its target stock limit in place (`±1` item / `±1B`, or `Shift` for `±stack` / `±10B`, MouseTweaks-safe).
  - Added a **`[Fluid / Item]`** toggle inside the slot settings dialog across **Export**, **Import**, and **Periscope Storage** buses so buckets and fluid containers can either pump/filter raw fluid in `mB` (default) or stock/filter the filled container items themselves.
  - Added live stock-limit and container-mode lines to bus slot tooltips, fixed overlapping bucket labels on JEI fluid ghosts in Export Bus slots, and fixed cross-domain allow-lists on the **Periscope Storage Bus**.
- **Practical Grimoire Rewrite, Old Master's Notes & Illustrated Schematics:**
  - Rewrote the entire **Occult Logistics Grimoire** (`ru_ru` & `en_us`, over 100 entries) into a concise, scannable practical-guide format: every article now opens immediately with a 1-2 line functional summary, bold key specs (channels, Source cost, capacity, speed), and numbered step-by-step wiring and usage instructions, while separating in-world design notes and diorama observations into a dedicated shaded **Old Master's Notes** callout block written from the workshop founder's perspective at the end of the article.
  - Added 16 annotated `16x16` isometric 3D setup diagrams and refreshed all 6 legacy book illustrations across 20 entries.

### Visual & Shader Polish
- **16x16 Block & Renderer Rework:**
  - Added inlaid brass-and-cyan roof medallions across workshop terminals and benches (`Golem Smith`, `Copper Card Perforator`, `Hoist Order Terminal`, `Cryo-Void Relief Valve`, `Security Terminal`, `Stock Requester`), spoked copper-and-brass tape reels on the **Copper Reel Rewinder**, a clearer **Stock Manometer** dial with corrected left-to-right needle sweep, omnidirectional card and lamp readability on the **Stamping Gateway**, a brass coupling collar on the **Cryo-Diode**, a crystal seat on the **Creative Source Jar**, and raised operator visibility on the **Copper Card Perforator**.
  - Added smooth UV-swirling liquid surfaces (`BasinSurface`) on the **Logical Mana Receiver** and **Essentia Cryo-Cauldron**, and eliminated coplanar Z-fighting across more than 20 dynamic block renderers for clean rendering under Iris and Complementary Shaders.

### Optimizations & Mega-Modpack Hardening
- **Blueprint Arbiter Mega-Modpack LRU Cache (`85,000+` Recipes):**
  - Added a 512-entry LRU lookup cache (`RecipeConflicts`) with a single-scan fast path for non-conflicting inputs, per-slot stack-count keys, live dynamic-recipe revalidation, automatic invalidation on `/reload`, and fault isolation around third-party custom `Recipe.assemble(...)` implementations, cutting repeated conflict checks on 1,500+ mod packs from `~33 ms` down to `~6.5 us`.

### Fixed
- **Copper Reel Rewinder recipe & optional mind items:** replaced the Ars Nouveau-only `Raw Copper Mind` in the Copper Reel Rewinder recipe with a `1k Magnetic Copper Disk` (`golem_logix:copper_disk_1k`), hid Ars Nouveau (`Raw * Mind`) and Create (`Torn * Mind`) integration intermediates from the Creative tab and JEI when their mod is absent, and added a JEI info page explaining how to obtain `Raw * Mind` via Ars Nouveau Dispel when Ars Nouveau is installed.
- **Crafting Terminal & Blueprint Arbiter Dynamic Recipes and Container Remainders:**
  - Open Crafting Terminals and Portable Chronometers now refresh their crafting previews after a data pack reload. A click on a stale preview leaves the ingredients untouched. Recipe caches and paused crafting jobs release old recipe maps.
  - Verified live server recipe validity and output counts before dispensing from the Crafting Terminal result slot (preventing extra crafts or remainder duplication on stack-count-gated and state-gated dynamic recipes), and resolved container remainders from the exact variant selected in **Blueprint Arbiter** rather than the default first match.
- **Strict Autocrafting Punch Card Output Verification:**
  - Internal-CPU crafting, stonecutting, and smithing steps on Cryo-Calculators and Cryo-Counting Halls now verify the encoded recipe output before consuming ingredients (halting stale cards with `Invalid Pattern` after modpack recipe changes instead of crafting a different item), while preserving component transfers on **Fuzzy (`≈`)** upgrades such as damaged or named smithing gear.
- **720p GUI Scale 3 Fit & Filter Dialog Polish:**
  - Compacted the **Cryo-Void Relief Valve** window (`238 px` height) and bounded localized bus hint wrapping so every panel and label fits cleanly at `1280x720` (`GUI Scale 3`), fixed mouse-wheel threshold scrolling and positive presets on the **Stock Manometer**, supported 10-digit `mB` limits and rapid multi-notch wheel scrolling in filter slots, and hid the `250 mB` sample badge/tooltip line on unit fluid filter ghosts.

## 3.0.2 (26.1.2) - Blueprint Arbiter (Built-in Polymorph), Modpack Storage & Autocrafting Fixes, GUI Polish

### Added
- **Blueprint Arbiter - Built-in Recipe Conflict Resolution:**
  - Native Polymorph-style conflict resolver with no external mods or addons required whenever two or more recipes share the same inputs across **Crafting** (Cryo-Forge Workbench, Portable Chronometer, and Copper Card Perforator), **Smithing** (Copper Card Perforator), and single-input **Furnace / Blast Furnace / Smoker / Campfire** cooking recipes (Copper Card Perforator in Processing mode, including `x2` / `/2` batch scaling).
  - Displays a compact brass split-arrow button only when a real conflict exists: Left-Click opens a mouse-wheel scrollable popup strip to pick any variant in one click (Right-Click pins it open), while **`Shift + Mouse Wheel`** directly over the output slot switches between conflicting outputs in place.
  - Pressing **`+` in JEI** automatically locks onto the exact recipe output viewed in JEI; active choices persist across network auto-refills, and stamped punch cards craft that exact recipe on Cryo-Calculators and Cryo-Counting Halls (including with **Fuzzy (`≈`)** tag substitutions).
  - Added full English and Russian documentation in the **Occult Logistics Grimoire**.

### Fixed
- **Magnetic Cassette Mod-Removal Safety:** Items and fluids from temporarily removed or updated mods are now preserved intact on magnetic cassettes across world saves instead of being dropped, and automatically reappear when the mod is restored. Known contents remain readable and extractable while new writes, overflow voiding, and Copper Reel Rewinder transfers pause safely on affected cassettes to prevent overflow or false-empty ejection.
- **Autocrafting Reserve & Mod-Removal Protection:** Lowering the CPU core limit in config, breaking a Cryo-Counting Hall before its first tick, or loading an unfinished crafting order whose output came from a removed mod no longer drops items on the floor, vents refunds through Cryo-Void Relief Valves, or discards surviving ingredients; all remaining items and fluids return safely to network storage (or wait in persistent core refund storage while the network is full or offline).
- **Unloaded CPU & Replaced Atlas Core Recovery:** Fixed distant unloaded crafting CPUs losing refund authorization after repeated Atlas Core replacements at the same network hub.
- **Portable Chronometer & Aetherial Aspirator Isolation:** Fixed an issue where unequipping or swapping a Portable Chronometer (including from Curios or offhand) while configuring an Aetherial Aspirator could redirect settings to a second Chronometer in inventory.
- **Exact Odd-Numbered Cryo-Pump Output:** Fixed odd Cryo-Pump generation rates rounding to even numbers (such as `1 Source/s` outputting `2`, or `21 Source/s` outputting `20`), eliminating status flicker and premature catalyst consumption.
- **MouseTweaks Compatibility & GUI Visual Polish:** Fixed `Shift + Mouse Wheel` conflict cycling and scrollable mod screens conflicting with MouseTweaks wheel-crafting and OS horizontal-scroll translation; docked Blueprint Arbiter item tooltips cleanly outside the popup, moved the Copper Card Perforator popup above the recipe grid, cleared stuck button focus highlights after mouse clicks, auto-wrapped long localized tooltips across all screens at `GUI Scale 4`, and fixed a widow line in the English Cryo-Pump Grimoire entry.

### Optimizations
- **Path-Compressed Core Lineage & Conflict Lookup Caching:** Compressed multi-hop Atlas Core replacement chains for constant-time lookup without history eviction loss, and cached recipe conflict queries per input layout so terminals and encoders add zero idle tick overhead when no conflict is active.

## 3.0.1 (26.1.2) - Ars Nouveau Jar Siphoning, JEI Cryo-Source Guide, Config Screen & Hardening Fixes

- **Ars Nouveau `Cryo-Source Jar`, `Giga Jar` & `Antigravity Reactor` Siphoning + Pipe Docking:**
  - Enabled `Cryo-Source Jar` crafting and JEI documentation in pure **Ars Nouveau** setups (even when no other magic Source mod is installed and `Cryo-Pump` is asleep in `AUTO` mode).
  - Single `Cryo-Source Jars` now siphon up to `1 000 Source/s` from adjacent Ars Nouveau `Source Jars` (`ISourceTile`), while merged `2x2` `Giga Jars` (`-7%` network Source cost) and `3x3` `Antigravity Reactors` (`+25%` network channels) siphon Source from Ars Nouveau jars both directly touching them and remotely across connected `Frost Pipes` / networks.
  - Updated `Basic Snow Pipe` and `Dense Frost Pipe` to visually snap a brass device coupling (`Link.DEVICE`) onto adjacent Ars Nouveau `ISourceTile` blocks.
- **JEI `Liquid Cryo-Source` Interactive Info Tab & Single-Page Supply Schematic:**
  - Added a dedicated `"i"` **Information: Liquid Cryo-Source** JEI tab sorted strictly first before machine tabs when clicking `Liquid Cryo-Source`, explaining that `Liquid Cryo-Source` is not network energy, cannot be found in the world, bucketed, or stored on fluid disks, and featuring a clickable **"Generators" Chapter** button that opens the `Occult Logistics Grimoire` directly on the **Cryo-Source Generators** chapter.
  - Added a single-page **Liquid Cryo-Source Supply** JEI recipe tab right beside the Info tab showing all three network output blocks (`Pneumatic Injector Export Bus`, `Stamping Gateway`, and `Golem Interface` in Fluid mode), the live Source-to-mB conversion rate, and filter-slot setup instructions.
- **`Cryo-Pump ON/OFF` Config Toggle & In-Game NeoForge `Config` Screen:**
  - Added a boolean **`Cryo-Pump ON/OFF`** (`cryoPumpForceOn`, default `false`) toggle directly under `cryoPumpRate` and `cryoPumpWaterPerSource` in `[pump]`: `OFF` preserves automatic mode (active without magic Source mods, hidden alongside them), while `ON` force-enables the `Cryo-Pump` even alongside magic mods.
  - Enabled NeoForge's in-game **`Mods -> Golem Logix -> Config`** button (`ConfigurationScreen`) with full English and Russian translations across all configuration categories.
- **Wireless Chronometer & Curios Aspirator Binding Fix:**
  - Bound wireless `TerminalMenu` instances strictly to the exact `Portable Chronometer` stack and slot (`Curios`, offhand, or main inventory) used to open the terminal, preventing Aspirator module duplication or cross-writes when another Chronometer is carried in inventory.
  - Immediately invalidates the open terminal and blocks Aspirator slot edits if the bound Chronometer is removed or replaced while open.
- **Autocrafting Fluid & Large-Order Cancel, Rollback & Demolition Recovery:**
  - Cancelling an active autocrafting job on a `Cryo-Calculator` or `Cryo-Counting Hall` (`Cryo-Mainframe`) no longer discards reserved non-cryo fluids or floods the world with item entities when network storage is full or offline; unreturned items and non-cryo fluids stay compactly in `DELIVERING` state until storage space is available (`Liquid Cryo-Source` keeps its existing return-to-aether rule).
  - Breaking or unforming a CPU, rolling back a partial reservation, or breaking an `Atlas Core` holding pending refunds caps immediate world drops to at most 16 stacks per call and preserves remaining unreturned items and non-cryo fluids compactly in persistent core/world storage (`FluidRefundStore`) across restarts, flushing them back once connected storage space opens.
  - Enforced strict `Atlas Core` UUID ownership across `CraftingJob`, `CraftingCpus`, `CryoCalculator`, `CryoMainframe`, `NetworkCrafting`, and `FluidRefundStore`: rewired CPUs preserve their original owning `Atlas Core` UUID and never craft, deliver, cancel, or refund reserves into a foreign network, while retired-core succession is restricted strictly to a live replacement `Atlas Core` at the exact retired position and persisted via `CoreSuccessors` lineage so staggered and multi-hop replacements recover 100% of pending refunds across world reloads.
- **Aetherial Aspirator Ownership & Anti-Starvation:**
  - Both stationary `Golem Interface` Magnet-Collectors and portable `Portable Chronometer` Aspirators now respect `ItemEntity` target ownership (`getTarget()`): stationary collectors skip all player-targeted drops, and portable collectors skip drops targeted to other players while allowing the wearer's own drops.
  - Added per-owner round-robin scanning and separate filter-visit vs network-simulation budgets in `AspiratorTicker` so large piles of filtered-out or uninsertable drops cannot starve matching items.
- **Autocrafting UI, Order Limits & Live Sync Fixes:**
  - Added persistent per-job IDs (`jobId`) carried to `RecipeMonitorScreen` and `CalculatorScreen` and validated server-side via `CancelCraftingJobPayload` (with same-tick job-switch hardening on legacy menu button clicks), so stale or late Cancel clicks after a job finishes or changes can never cancel a newer job on the same CPU.
  - Unified the autocraft order limit between `CraftRequestScreen` and `TerminalOrders` at `9,999,999`, replacing silent clamping at `1,000,000` with explicit rejection of out-of-range requests.
  - Updated `TerminalSync` to detect network topology replacements (pipe disconnects, reconnects, and `Telegraph` changes) and push craftable-recipe deltas immediately to open terminals.
- **Storage Dedup Performance & Release Packaging:**
  - Replaced the `O(N^2)` per-slot cross-handler probing fallback for capped-extract and mixed-direction handlers in `NetworkStorage.ResourceSlotSeen` with forward and reverse rollbackable group probe transactions plus divide-and-conquer binary narrowing, reducing 4,096-slot full `insertOnly` + capped `extractOnly` dedup to linear/log-linear reads in both orders while preserving exact partial-overlap detection and slot invariance.
  - Excluded `NetworkStorageGameTests` classes from the release JAR in `build.gradle`.

## 3.0.0 (26.1.2) - Complete Native 16x16 Dark-Victorian Overhaul, Magnet-Collector Interface & Logistics Expansion

- **Unified Native `16x16` Dark-Victorian Pixel-Grid Redesign:**
  - Re-authored all 49 blocks, 7 multiblocks, cryo fluids, and all flat 2D items onto a crisp, cohesive `16x16` pixel grid in a unified Dark-Victorian clockwork and cryo-occult palette (aged brass, wrought iron, patinated bronze, oiled walnut, and luminous cryo-cyan).
  - Preserves 100% of existing world saves, block/item registry IDs, data components, and living golem, snowman, Atlant, and spirit puppet models.
- **Stationary Golem Interface Magnet-Collector Mode (`golem_interface` + `aetherial_aspirator`):**
  - Added a right-hand brass **Aetherial Aspirator** upgrade tab on `Golem Interface` that converts the block into a dedicated stationary **Magnet-Collector** on its `1` channel (with no `Portable Chronometer` battery charge required).
  - While an `Aetherial Aspirator` is installed, normal Interface stock-keeping and external pipe/hopper item and fluid I/O are suspended, and any items or fluids remaining in internal buffers automatically flush into network storage; removing the module restores normal Interface operation immediately.
  - Summons a stationary 3D **Phantom Vacuum Copper Golem** (enabled by default; can be hidden via `Golem: ON / OFF` so items pull directly into the block) that pulls matching ground drops within `1..11m` straight into the network (prioritizing waiting autocraft jobs first), with full `54`-slot (`9x6`) Allow/Deny, Fuzzy, and `#tag` filter and radius configuration, **Redstone Module** control, **Brass Setting Caliper** copy/paste support, **Jade** status tooltips (`Active / Paused` + radius), **JEI** ingredient info, and complete EN/RU `Occult Logistics Grimoire` documentation.
- **Aetherial Aspirator & Smooth Tornado Suction (`aetherial_aspirator`):**
  - Added an escapement vacuum companion upgrade module that also slots into a dedicated right-hand external brass tab on the `Portable Chronometer` terminal GUI (with a gear `Configure` button, quick `ON/OFF` toggle, and separate `54`-slot `9x6` filter and control window with `Allow / Deny`, `Fuzzy / #tag`, `Radius 1..11m`, `Active / Paused`, `Golem: ON / OFF`, `Clear`, and JEI ghost drag-and-drop).
  - Summons an intangible 3D translucent **Phantom Vacuum Copper Golem** carrying a dark-walnut bellows backpack, twin frosted cryo-coils, and a miniature `Telegraph` portal-mirror. Nearby drops lift and glide simultaneously along a smooth spiral trajectory without mid-air teleportation into a continuous swirling tornado vortex at the wide brass scoop nozzle before entering the bound network (skipping pickup-delayed items such as pedestals and fresh Q-drops, guaranteeing zero overflow loss, and costing 1 Source per ingested stack on Chronometers or 0 with an `Eternal Frost Source Resonator`).
- **Diamond-Dusted Punch Card (`diamond_punch_card`):**
  - Added an upgraded copper punch card inlaid with crushed diamond dust, crafted from either a blank or already-encoded `Copper Punch Card` + `Diamond` (preserving the encoded pattern cleanly).
  - Pressing `Shift + Right-Click` in air on an encoded card opens a dedicated per-ingredient side-routing window (`Auto / Up / Down / North / South / East / West` per processing input) with `Reset Sides` and `Clear Pattern`, allowing a single `Stamping Gateway` to atomically feed different faces of one sided machine with full rollback if any face is full.
  - Preserves existing input face assignments when re-stamping a `Diamond-Dusted Punch Card` in the `Copper Card Perforator`.
- **Cryo-Void Relief Valve (`cryo_void_valve`):**
  - Added a 0-channel brass-and-obsidian relief valve that mounts flush onto any horizontal side wall of a `Copper Reel Cabinet` (`2x2` `CopperDriveBay`) and doubles as a standalone **54-slot (`9x6`) cassette partitioning bench** for both item and fluid magnetic disks.
  - Supports **Allow / Deny** (Whitelist / Blacklist) partitioning, **Equal Quotas** (`1/k` per filled whitelist slot so bulk drops never starve rarer items or fluids), **From Disk**, **Fuzzy** (component-agnostic and tag cycling via middle-click), **Void**, **Clear**, and full JEI item/fluid ghost drag-and-drop across all 54 slots.
  - Enforces strict whitelist-only overflow voiding: only excess items or fluids explicitly marked for **Void Overflow** on full partitioned cassettes inside a cabinet with an attached Relief Valve are vented; Blacklist mode permanently locks Void Overflow and Equal Quotas off for safety, and unmarked slots, unpartitioned disks, and detached benches never void.
- **Copper Reel Rewinder (`copper_reel_rewinder`):**
  - Added a 1-channel open-deck copper tape rewinder with animated spoked copper reels, glowing cyan cryo read/write head, rear crank-turning miniature copper golem, and sliding front cassette output.
  - Bulk-transfers item and fluid disks in both directions (`Cassette -> Network` and `Network -> Cassette`), scaling smoothly from `0` to `28` `Compressed Cryo-Accelerators` (up to `65 536` items or `256 000 mB` per tick) with `When Done` / `When Idle` ejection policies, Redstone Module support, and pipe/hopper automation on its 3 input and 4 output slots, while strictly honoring cassette partitions and never voiding overflow.
- **Brass Setting Caliper & `[R]` Vernier Gimbal Dial (`brass_setting_caliper`):**
  - Added a 3D voxel brass vernier caliper with punch-tape drum that copies (`Shift + Right-Click`) and pastes (`Right-Click`) machine modes, output directions (`Stamping Gateway`), priorities, redstone modes, filter/stock slots, and upgrades across buses, interfaces, gateways, rewinders, cabinets, manometers, ledgers, telegraphs, and cryo-pumps (`Shift + Right-Click` air clears), pulling required upgrades from Survival inventory and returning surplus upgrades cleanly.
  - Added the **`[R]` Vernier Gimbal Dial** (rebindable keybind) while aiming at a block to rotate directional machines, buses, diodes, `Stamping Gateway` output faces, `Cryo-Void Relief Valves` (with cabinet-mount snapping), and vanilla directional or axis blocks in place with a live 3D preview while preserving all stored items, settings, and upgrades.
- **Autocrafting QoL (`Perforator`, `Brass Nameplates` & `15s Cryo-Beacon Ping`):**
  - **Copper Card Perforator (`pattern_encoder`):** dropping an already-encoded `Copper Punch Card` into either the input or output slot automatically unpacks its full recipe (all 4 modes, outputs, fluid quantities, fuzzy flags, and item tags) for instant editing and re-stamping; added atomic **`x2`** and **`/2`** batch multiplier buttons in **Processing** mode (up to `99` items and `1 000 000 mB` fluid per slot).
  - **Inline Brass Nameplate Renaming:** added an inline walnut-and-brass nameplate editor (`32`-char sanitized input, Enter saves, Esc cancels) inside both `Stamping Gateway` and `Cryo-Void Relief Valve` (for the inserted cassette), persisting across break/place and syncing to Jade tooltips, `Cryo Schematic Concentrator`, and `Crafting Roster`.
  - **15s Through-Wall Cryo-Beacon Ping & Universal Multiblock Target Resolution:** added brass reticle **Ping** buttons in `Cryo Schematic Concentrator` and **Locate** / CPU reticle / clickable waiting-item targets in `Crafting Roster` (`RecipeMonitor`) rendering a pulsing 3D beacon box and distance plaque through walls, plus `MultiblockTargetResolver` support across assembled internal and external multiblocks.
- **Enclosed Diorama Booths (`Terminals`, `Encoders`, `Ledgers` & `Autocrafting`):**
  - Added full enclosed roofs and corner pillars across all diorama terminal, encoder, ledger, and crafting booths (`Storage Terminal`, `Crafting Terminal`, `Copper Card Perforator`, `Ledger`, and `Recipe Monitor`) while preserving every miniature copper golem and snowman operator inside.
  - Upgraded `Recipe Monitor` with a 24-frame animated `16x16` starry nebula porthole, and redesigned `Cryo Schematic Concentrator` with a 3D octagonal Fresnel bezel, luminous faceted cryo-crystal prism, 5-card holo fan-out, and a sliding physical copper punch-card animation emerging from the recessed brass slot.
  - Redesigned `Cryo-Calculator`, `Cooling Co-Processor`, `Copper Reel Cabinet`, `Cryo-Void Relief Valve`, `Copper Reel Rewinder`, `Stamping Gateway`, and all 5 tiers of `Item` and `Fluid Cassettes` with high-contrast `16x16` tier readability.
- **Transparent Frosted Cryo-Blue Pipes & Network Fixtures:**
  - Rebuilt `Basic Snow Pipe` and `Dense Frost Pipe` on a transparent frosted cryo-blue `16x16` chassis that keeps internal snowmen and copper golem couriers clearly visible in transit.
  - Upgraded all pipe-mounted network fixtures onto the `16x16` grid: mini-warehouses with volumetric **Iris Airlock Depot Gates**, stepped patinated-copper handwheel **Pipe Plugs** (with world-directional face shading, emissive frost-pin, and matching `16x16` icon), snowy-gabled **Cuckoo Tally Houses**, and the Victorian Station Kiosk **Channel Counter**.
- **`Atlas Array` & Giant Multiblock Overhaul:**
  - Upgraded the `Atlas Array` core with a smooth 3-tier Hermite cross-block vertical color gradient across stacked rings and `16x16` runic stonework.
  - Rebuilt the `Mana Saturator` forge in `16x16` wrought iron, aged brass, translucent cryo-mana glass columns, and violet hourglass/triple-cross runes, adding animated **Victorian burgundy velvet theater stage curtains and brass valance** behind the Iron Golem smith that smoothly part and billow whenever helper copper golem carriers deliver materials.
  - Rebuilt the `Punch Card Catalog` (`5x2x2` oiled-walnut and bronze archive with 4 rotating parchment punch-card roof cylinders, brass-bezeled cyan porthole, and side-guarding copper golems) and the `Cryo-Counting Hall` (`5x2x2` bronze mainframe with clockwork gear/Nixie drum frieze, bunting pennants, 12 internal `Cryo-Calculator` units, Snow Crew, and `16x16`-textured Atlants).
- **Source Storage & Magic-Compat `16x16` Renderers:**
  - Migrated `Cryo-Source Jar`, `Giga Jar`, `Creative Source Jar`, `Cryo-Pump`, and `Cryo-Mixer` to native `16x16` stonework, bronze, aged brass, and frosted cryo glass while keeping all living golem crews and inspector animations intact.
  - Rebuilt `Antigravity Reactor` with warm roasted umber-brown `16x16` brickwork and a crisp `1px` crosshair telemetry monitor, and `Cryo-Distillation Tower` with oxblood-burgundy boiler masonry and an arterial crimson blood and vapour condenser core.
  - Migrated `Vis Condenser`, `Essentia Cryo-Cauldron`, `Ouija Board`, `Prometheus Cage`, and `Logical Mana Receiver` to native `16x16` textures and meshes while preserving Thaumometer goggles, Archmage robes, Otherworld goggles, chained spirits, lightning arcs, Winter Rune snowflakes, orbital gimbals, and druid-caped copper golems.
- **Guidebook, Localization, JEI, Jade & GUI Polish (EN/RU):**
  - Added complete EN/RU `Occult Logistics Grimoire` entries, crafting recipe pages, JEI ingredient info pages, 54-slot JEI ghost drag-and-drop, and Jade tooltips across all new `3.0.0` blocks and tools (`BookAudit 0/0`), while correcting progression and scaling notes across both languages.
  - Tightened narrow GUI button and title strings in `en_us.json` and `ru_ru.json` (`Diamond-Dusted Punch Card`, `Cryo-Void Relief Valve`, `Copper Reel Rewinder`, `Aetherial Aspirator`, `Golem Interface`, and slot-filter windows) for clean `1920x1080` readability with zero clipping.

## 2.5.3 (26.1.2) - Fork-Safe Integration Guards & Compatibility Hardening

- **Fork-Safe Integration Guards (`ModCompatGuard`):**
  - Added a centralized, class-probing `ModCompatGuard` across optional mod integrations (**Botania**, **Ars Nouveau**, **Thaumaturge**, **Occultism**, **Neo Vitae**, **Create**, **Curios**, **JEI**, **Jade**, and **Iris**).
  - Probes expected common/server-safe API classes once without initializing them (`initialize = false`) and latches any integration cleanly disabled on the first `LinkageError` or API mismatch with a single warning instead of crashing startup or gameplay when an incompatible mod fork shares a `modid` (such as `Botania Revived` using `botania`).
  - Split `CuriosBridge` out of `CuriosCompat`, added `CreateCompat` and `JeiCompat`, and routed `SourceHelper`, `BookModel`, `Chronometers`, `IncompleteAssemblyItem`, `GlowTypes`, and GameTest checks through the fork-safe compatibility guards so `Cryo-Pump` AUTO fallback and Guide Book visibility respond cleanly.
- **Datapack Recipe Compatibility Hardening:**
  - Hardened optional integration recipes across Botania, Ars Nouveau, Create, Thaumaturge, Occultism, and Neo Vitae with `neoforge:registered` recipe serializer and item conditions so missing serializers or items in forks or alternate mod versions skip cleanly without datapack load errors.
- **Testing:**
  - Added `ModCompatGuardTest` JUnit regression tests covering absent mods, missing API classes, non-initializing class probes, and `LinkageError` latch-off behavior.

## 2.5.2 (26.1.2) - 4-Mode Card Perforator, Botania Integration, Autocraft Rebalance & Polish

- **4-Mode Copper Card Perforator (`PatternEncoder`):**
  - Supports **Crafting**, **Processing**, **Stonecutting** (with a paginated `2x4` output variant picker), and **Smithing** (`[Template] [Base] [Addition]`, preserving enchantments, durability, and armor trims).
  - Carries over slots when switching to Processing, supports JEI `+` recipe transfer and recipe click areas, and executes directly inside `Cryo-Arithmometer` and `Cryo-Counting Hall` with full `Punch Card Catalog` and `Cryo Schematic Concentrator` support.
- **Botania Integration (`Overgrown Atlas Core` & `Logical Mana Receiver`):**
  - Optional Botania Source provider (`[source_providers].botania`) converting Botania Mana into Cryo-Source up to `150 Source/s` with 4 `Compressed Cryo-Accelerators`, featuring 32px livingwood and gold detailing, a bottom pipe socket, and a full-basin animated Mana vortex (dormant-ready bridge on MC 26.1.2; live on MC 1.21.1).
- **Autocrafting Speed Rebalance & Per-Tick Pacing:**
  - `Cryo-Arithmometer` rebalanced to `2 crafts/s` bare (`10` ticks/craft), `+1 craft/s` per adjacent `Cryo-Accelerator` (up to 4 blocks -> `6 crafts/s`), and `+2 crafts/s` per slotted `Compressed Cryo-Accelerator` (4 slots -> `10 crafts/s`, `14 crafts/s` combined).
  - `Cryo-Counting Hall` applies a `x2` multiplier per core (`4 crafts/s` bare, `+4 crafts/s` per `Compressed Cryo-Accelerator` across up to 24 cores -> `20 crafts/s` at 4, `28 crafts/s` at 6) with exact `StepBudget` per-tick pacing and `crafts/s` GUI and Jade telemetry.
- **UI, Amount Controls & Guidebook (`Occult Logistics Grimoire`):**
  - Replaced `+-100` with `+-64` in the Autocraft Order window and unified the step-from-`1` rule (`1 + 10 -> 10`, `1 + 64 -> 64`) across Autocraft Orders, Pattern Encoder / Bus / Stock Requester slot settings, and Golem Interface.
  - Added middle-click slot opening on Golem Interface, a dual-column Grimoire layout with compact integration lanes, and updated furnace sidedness, pipe plug removal, punch card yield (`24`), middle-click slot configuration, and autocraft speed guides in EN and RU (`bookaudit 0/0`).
- **Visual & World Polish:**
  - Redesigned walking-beam `Cryo-Accelerator` forge bellows, added the `Giga Jar` rooftop inspector golem, flush-seated `Cryo-Counting Hall` Atlant heads, added legacy `Atlas Array` auto-migration, and verified full 45-block visual parity across MC 1.21.1 and MC 26.1.2.

## 2.5.1 (26.1.2) - Server TPS Hardening, Client FPS, GUI & Visual Polish

- **Server TPS & Network Hardening:**
  - **Idle Sleep & Fast Wakeups:** buses, emitters, and requesters now back off when idle instead of polling every tick, with strict upper sleep caps (`40` ticks / `2 s` when a target inventory is full so external hoppers, pipes, or machines resume quickly; `200` ticks / `10 s` for offline or empty-source states) and instant wakeups on redstone/neighbor updates, config edits, network changes, and chunk reloads.
  - **Disk Save Cache & Integrity:** `DiskStore` caches serialized disk NBT behind a `SoftReference` to eliminate repeated full-disk serialization on idle autosaves while releasing memory under heap pressure, paired with an optional `verifyDiskSaveCache` debug setting to cross-check cached data against fresh serialization.
  - **Telegraph, Catalog & Terminal Sync:** indexed `Cryo-Source Telegraph` links by chunk (cleanly handling chunk-border unloads/reloads and cross-dimension links), switched `Punch Card Catalog` updates to incremental deltas, and stopped `StorageTerminal` from pushing redundant snapshots while idle.
  - **Autocrafting Budget & Deferred Status:** automated orders from buses and requesters cap planning work (`2,048` nodes / `5 ms`) and report a visible **Planning deferred** status in the GUI and Jade tooltips during backoff, while manual orders submitted by a player in the terminal are never deferred.
- **Client FPS & Visual Polish:**
  - **Renderer Optimization:** added distance culling and cached static transforms/meshes across terminals, cabinets, pipes, buses, counters, and multiblocks to cut per-frame draw calls and allocations in large bases.
  - **Models & Lighting:** raised `AtlasCore` roof clearance (`+2` px) so tall items stop clipping the ceiling, made Snow Pipe and Dense Frost Pipe split-flap counters readable from both sides, and balanced night-time emissive `_glow` brightness across pipes and machines.
- **GUI, Guidebook, JEI & Localization (EN/RU):**
  - Unified walnut-and-brass GUI chrome and fixed clipped Russian terminal channel badges, overlapping labels, and misaligned slot headers across screens.
  - Fixed `Occult Logistics Grimoire` pagination widows/orphans in English and Russian, polished JEI layouts and the `Pack of Tools` book texture, refined tooltips, and verified zero Creative Tab duplicates.
- **Reliability & Testing:**
  - Added automated soak and regression tests covering multi-source disk save/load integrity, bus sleep/wake recovery, cross-dimension and chunk-border Telegraph links, and `CraftLoad` planning deferral vs manual terminal orders.

## 2.5.0 (26.1.2) - Occult-Analog Visual Overhaul, 32px Texture Alignment & Grimoire Rewrite

- **Occult-Analog Visual Redesign (Drop-In World Compatible):**
  - **Channel Counter (`channel_counter`):** rebuilt from nixie tubes into a brass-and-walnut tally booth tended by a copper golem manually swapping up to **4 hanging numbered plaques** (displaying up to `2,000` channels with an Antigravity Reactor), complete with warm brass lanterns and Golem Logix swallowtail banners.
  - **Snow Pipe & Dense Frost Pipe Counters:** replaced nixie pipe lamps with animated **split-flap cuckoo counters** (automatically expanding to 3 digits up to `999` channels) tended by a miniature snowman semaphore operator.
  - **Cryo-Source Telegraph (`cryo_telegraph`):** replaced the top satellite dish with a frosted lantern pavilion stage where a snowman signals by pantomime into a swirling cyan-violet magic mirror framed by a rotating brass astrolabe rune ring above the brass Morse telegraph desk.
  - **Standalone Machines & Multiblocks:** replaced legacy CRT screens, LEDs, and modern computer styling across the **Cryo-Arithmometer** (`cryo_calculator`), **Copper Card Perforator** (`pattern_encoder`), **Gatekeeper's Vault Booth** (`security_terminal`), **Cryo-Counting Hall** (`cryo_mainframe`), **Copper Reel Cabinet** (`copper_drive_bay`, frosted sight-tubes), **Punch Card Catalog** (`punch_card_catalog`, frosted cryo-sphere porthole), **Cryo Schematic Concentrator** (soft faceted cabochon crystal), and **Portable Chronometer** (arcane viewport).
  - **3D Plinth Sight-Tubes & Native 2:1 Runic Panels:** replaced flat squashed plinth inlays on the **Giga Jar**, **Cryo-Source Jar**, **Cryo-Distillation Tower**, **Cryo-Mixer**, **Cryo-Pump**, and **Vis Condenser** with recessed 3D brass-and-frost capillary sight-tubes featuring travelling luminous beads and sliding pressure collars; added native `2:1` icy-cyan astrolabe side panels on the **Antigravity Reactor** and **Cryo-Source Telegraph** and centered the Reactor's top well floor.
- **Unified 32 px/block Texture Density:**
  - Aligned new animated panels (`cryo_panel_wide` `32x16`/frame), mirror astrolabe runes (`32x32`), pixel-art numeral strips (`counter_card_digits` `100x16`, `pipe_flap_digits` `120x16`), Golem Logix medallions, banners, dials, and UVs across 20 block models to the mod's `32 px/block` baseline while preserving full Minecraft mipmap level 4 and paired emissive `_glow` layers.
- **Display-Name Cleanup & Full EN/RU Grimoire Rewrite:**
  - Renamed 10+ blocks and items to remove modern electronics jargon (`Copper Reel Cabinet`, `Cryo-Arithmometer`, `Cryo-Accelerator`, `Compressed Cryo-Accelerator`, `Cryo-Counting Hall`, `Copper Card Perforator`, `Gatekeeper's Vault Booth`, `Crafting Roster`, `Cryo-Frost Valve`, `Aetherial Channel Expander`, `Cryo-Forge Workbench`) while keeping every registry ID unchanged so existing worlds upgrade cleanly.
  - Rewrote and proofread the entire **English and Russian** Occult Logistics Grimoire (`11` chapters, `91` entries, `237` pages) and added an in-book placement diagram for stabilizing a Thaumaturge Infusion Altar with an Antigravity Reactor.
- **Fixes:**
  - Fixed Z-fighting on the Copper Card Perforator (`pattern_encoder`).
  - Fixed 4-digit Channel Counter readouts and Antigravity Reactor / Channel Expander network totals up to `2,000` channels.

## 2.4.1 (26.1.2) - Mine Hoist & Cryo-Forge Terminals, Performance & Fixes

- **Redesigned Terminals (Drop-In Compatible):**
  - **Mine Hoist Storage Access (`analog_terminal`):** copper, dark walnut, and brass hoist cabinet featuring a miniature golem operator, a rising and lowering cable cage, a spinning brass pulley and winch, a Cryo-Source conduit, 3 recent-item display windows, and winch-hatch roof and inspection side panels. Keeps the same block and item ID so existing worlds upgrade seamlessly.
  - **Cryo-Forge Crafting Terminal (`crafting_terminal`):** copper-and-brass smithy workbench with a miniature golem smith hammering an anvil with cryo-sparks, a mechanical vise holding the crafted output, a sloped 3x3 brass-inlaid grid displaying the active recipe facing the player, a raised 3x3 skylight roof with a central amethyst crystal, and furnace-louver and tool-rack side panels.
- **Client & Server Performance:**
  - Cached static cassette meshes, closed cabinet doors, pipe topology and heat lamp state, and Atlas Array corner barrels per block entity with distance culling to reduce per-frame rendering allocations in large bases.
  - Switched storage disk mutation tracking to per-disk epochs so unrelated networks do not invalidate each other's storage caches, and streamlined Golem Interface inbox transfers.
  - Verified in 5,000,000-item / 10-base stress benchmarks (+81.1% Idle FPS and +62.5% Overall FPS vs `2.4.0`, `2.88 ms` average MSPT, `80.9 ms` terminal open latency, cutting the Idle FPS gap to AE2 by 67%): see [Performance Benchmarks](docs/BENCHMARKS.md).
- **Fixes & Quality of Life:**
  - Fixed Z-fighting on terminal gears and dials, Essentia Cryo-Cauldron and Cryo-Pump jar pipes, Giga Jar snowdrifts and valve plates, and Cryo-Mainframe Atlants and interior shelf floors.
  - Fixed the Mana Saturator anvil item icon overflowing inventory slots (now scaled cleanly to `0.625` in GUIs).
  - Fixed Shift+right-click removal of roof Cooling Co-Processors on assembled Mana Saturators (works with an empty main hand even while holding an offhand item, with an updated roof cooler hitbox).
  - Made inline `[text](entry_id)` links inside the Guide Book clickable with hover highlights and target article tooltips.

## 2.4.0 (26.1.2) - Occultism Integration

- **Prometheus Cage (Spirit-Powered Source Generator):**
  - **Four Spirit Tiers:** binds Foliot (`20 Source/s`, `150` durability / `15,000` Source), Djinni (`50 Source/s`, `500` durability / `50,000` Source), Afrit (`120 Source/s`, `1,500` durability / `150,000` Source), and Marid (`250 Source/s`, `5,000` durability / `500,000` Source) Spirit Gems behind frosted bars (`100` Source per durability by default), with two animated Copper Golem guards channeling Cryo-Source into adjacent Cryo-Source Jars and networked Giga Jars or Antigravity Reactors.
  - **Seamless Queue Rollover & Upgrades:** dedicated Active and Queue gem slots promote the queued gem on the exact shatter tick with zero Source flicker and no empty leftover item (pipes cannot pull the active gem early). Accepts up to `28` Compressed Co-Processors to scale both Source output and durability drain, honors **Unbreaking** to extend gem lifespan while blocking Mending, anvil repair, and grindstones, and displays full live status in Jade.
- **Ouija Spirit Board (Spirit Fire & Cryo-Shackle Automation):**
  - **Automated Spirit Fire Crafting:** 1x1 ritual table tended by two goggled Copper Golems and a Snow Golem guiding a glowing planchette through blue Spirit Fire. Automates all Occultism `spirit_fire` recipes as well as the three Cryo-Shackle transmutations.
  - **Strict Slots, Speedup & Auto-Output:** consumes an Igniter (`Flint & Steel` or `#c:tools/igniter`, `1` durability = `16` crafts), `1` Demon's Dream Fruit catalyst, and `200` Source over `5 s` per craft (down to `1 s` with up to `4` Compressed Co-Processors). Includes Redstone Module control, a built-in Auto-Output toggle matching the Cryo-Mixer (prioritizing adjacent Pattern Providers before neighboring inventories), plus a dedicated JEI recipe category and Jade tooltips.
- **Spirit Gems, Cryo-Shackles & Pentacle Rituals:**
  - Added `4` tiered **Spirit Gems** (`Foliot`, `Djinni`, `Afrit`, `Marid`) and `3` **Cryo-Shackles** (`Djinni`, `Afrit`, `Marid`) wired into Occultism Craft Pentacle rituals. Both the Prometheus Cage and the Foliot Spirit Gem bind for `0` Source as the entry point, while higher tiers temper Cryo-Shackles on the Ouija Spirit Board before ritual binding.
- **Occultism Storage & Periscope Integration:**
  - **Zero Item Doubling:** Periscope Storage Buses connect directly to Occultism **Dimensional Storage Actuators** and **Stable Wormholes** (including cross-dimension Wormholes and deep stacks above `64`), deduplicating shared vaults automatically so attaching multiple Periscopes across an Actuator and its Wormholes never double-counts items in terminals or autocrafting.
- **Occult Logistics Grimoire & Config Gating:**
  - **New Occultism Lore & Chapters:** added Occultism lore and conditional Guide Book chapters covering Storage Actuators & Periscopes, Prometheus Cage, Spirit Gems, and Ouija Spirit Board in English and Russian, alongside full-book layout and formatting cleanup (wrapping multi-row ritual diagrams and preserving literal `&` characters).
  - **Configurable Gating (`[source_providers].occultism` & `[occultism]`):** added the `[source_providers].occultism` toggle (working with `cryoPump` `AUTO` / `ALWAYS` / `NEVER` gating) and full `[occultism]` balance settings in `golem_logix-common.toml`. Disabling Occultism Source cleanly pauses the Prometheus Cage while keeping the Ouija Spirit Board and Periscope integration active.

## 2.3.4 (26.1.2) - Configurable Source Providers, Onboarding, Physics Stability & Texture Polish

- **Configurable Source Providers:**
  - **Per-Provider Config (`[source_providers]` in `golem_logix-common.toml`):** independently toggle `arsNouveau`, `distillation`, `thaumaturge`, and `cryoPump` (`AUTO` / `ALWAYS` / `NEVER`) to customize which Source providers are active in your world or modpack.
  - **Clean Machine & Integration Gating:** disabled providers pause cleanly without wasting fuel, chunk Vis, Essentia, or blood, and automatically hide or update matching recipes, JEI entries, Guide Book chapters, and Creative Tab items.
- **Onboarding & In-Game Feedback:**
  - **First-Join Guide Book:** players now automatically receive the **Occult Logistics Grimoire** on first join (`[onboarding].giveGuideBookOnFirstJoin = true`), tracked persistently across relogs and deaths.
  - **Starter Advancement Chain:** added a 6-step progression advancement chain (`Occult Grimoire`, `First Plate`, `Atlas Core`, `Copper Drive Bay`, `First Terminal`, and `Autocrafting`) to guide new players through building their first network.
  - **Community & Issue Links:** added clickable **Discord** and **GitHub Issues** buttons inside the Guide Book (EN/RU) and in the `/golemlogix_buses` command footer.
- **Physics, Contraption & Moving-Ship Stability (Sable / Create Aeronautics Prep):**
  - **UUID-Tracked Wireless Links:** Atlas Cores and Cryo-Source Telegraphs now track links by stable UUIDs with safe level-unload eviction and clone protection, keeping Portable Chronometers and Telegraph links reliable across movement and dimension unloads.
  - **Rotated Cryo-Source Jar Re-Election:** 2x2 Giga Jars and 3x3 Antigravity Reactors now store relative member offsets and safely re-elect their controller after 90/180/270-degree rotation or disassembly with zero Source loss.
  - **Multiblock Dupe & Rotation Guards:** added piston and contraption disassembly guards across multiblocks to prevent item duplication (such as Cooling Co-Processors on Mana Saturators), and implemented proper block rotation and mirroring for multiblock part blocks.
- **Visuals, Textures & Metadata:**
  - **Crisp 32x32 Pixel Density:** fixed 9 mismatched-resolution block and item textures to uniform 32x32 pixel density and removed unused texture assets.
  - **License & Metadata Cleanup:** cleaned `LICENSE` to pure MIT (moving third-party attributions to `THIRD_PARTY_NOTICES.md`) and updated `neoforge.mods.toml`, `README.md`, and `CURSEFORGE.md` metadata.

## 2.3.3 (26.1.2) - Standalone Cryo-Pump, Expanded Thaumaturge Integration & Storage Fixes

- **Standalone Cryo-Pump & Removal of Free Mode:**
  - **Source Always Required:** removed automatic Free Mode when no magic mod is installed; networks, Mana Saturators, Forge Hammers, Cryo-Calculators, and Portable Chronometers now always run on Source.
  - **Built-in Cryo-Pump:** when no magic Source mod (Ars Nouveau, Neo Vitae, or Thaumaturge) is installed, players can craft the new Cryo-Pump to power their network standalone. It draws water through its rear intake (a 1x3 or 2x2 infinite water pool keeps it fed, or water can be supplied by pipes and buckets) and freezes snow or ice catalysts (Snowball, Snow Block, Ice, Packed Ice, Blue Ice) into Cryo-Source through an overhead brass-and-ice connector pipe into adjacent jars and networked Giga Jars or Antigravity Reactors, pausing cleanly on Redstone. The Cryo-Pump is disabled whenever a magic Source mod is present.
- **Expanded Thaumaturge Integration:**
  - **In-World Essentia Cryo-Cauldron Ritual:** the Hollow Golem Head is now a placeable block. Stack it on top of a Warded Jar and sprinkle Salis Mundus to awaken the Essentia Cryo-Cauldron directly in the world (replacing its crafting table recipe).
  - **Mana Saturator & Crucible Recipes:** added balanced Mana Saturator recipes for Brass, Thaumium, Alumentum, and Yellow Nitor, plus research-gated Crucible recipes to craft golem plates without harming living golems.
  - **Infusion Altar Stabilization:** symmetric pairs of Eternal Frost Source Resonators around a Runic Matrix now stabilize infusions, and a charged 3x3 Antigravity Reactor centered beneath an Infusion Altar adds strong, zero-asymmetry stability (complete with upside-down copper golems bracing the floating core).
- **Autocrafting & Storage Fixes:**
  - **Blocking Pattern Providers:** when multiple calculators or blocking Pattern Providers run the same recipe in parallel, returning a batch through a shared provider now settles every job waiting on that provider first instead of prematurely releasing another waiting machine.
  - **Cryo-Mixer & Multiblock Periscopes:** connecting two Periscope Storage Buses to both halves of a Cryo-Mixer (or multiple parts of a Cryo-Distillation Tower or Mana Saturator) no longer doubles the reported stock or misleads autocrafting plans.
  - **Sided Machines & Multi-Tank Blocks:** machines exposing separate item inventories or independent fluid tanks on different faces of the same block now report and extract all slots and tanks accurately instead of hiding half the stock, while shared containers and shared fluid tanks (including insert-only input ports) still avoid double counting.
- **Performance:**
  - **Faster Storage Scans:** networks with multiple Periscope Storage Buses pointing to separate containers skip per-slot deduplication entirely, and multi-Periscope setups on large multi-thousand-slot storages (whether faces expose shared slots in any order or separate inventories filled with the same items) now scan in linear time without slowing down the server as slot counts grow.

## 2.3.2 (26.1.2) - Client Startup Hotfix, Double Chest & Cross-Dimension Fixes

- **Client Startup Crash Fix:**
  - **Clean Client Boot:** fixed a crash during game startup where item visuals for the Mana Saturator (and device screens) were initialized before NeoForge finished binding item data.
- **Storage & Autocrafting Fixes:**
  - **Double Chest Periscopes:** connecting two Periscope Storage Buses to opposite halves of a vanilla double chest no longer doubles the reported stock or disrupts autocrafting reservations. Each Periscope still keeps its own filters, access mode, and priority.
  - **Sided Machines:** placing multiple Periscopes on different faces of a sided machine (such as the top and side of a Furnace) now counts and transfers each face's slots accurately without collisions.
  - **Cross-Dimension Autocrafting:** Pattern Providers and crafting buses sitting at identical coordinates in different dimensions linked via Cryo-Source Telegraph no longer block each other while waiting on crafting jobs. Existing worlds upgrade automatically.
- **Performance:**
  - **Essentia Cryo-Cauldron:** removed an extra storage scan on reaction completion ticks.
  - **Client Rendering:** eliminated per-frame temporary allocations when rendering the animated Copper Golem on the Essentia Cryo-Cauldron and Vis Condenser.

## 2.3.1 (26.1.2) - Thaumaturge Polish, Multiplayer Security & Reliability Fixes

- **Thaumaturge Polish & Balance:**
  - **Vis Condenser Rebalance:** increased chunk Aura drain from `1 Vis/s` to `6 Vis/s` (still producing `15 Source/s` at `2.5 Source` per Vis), so chunks genuinely deplete instead of self-sustaining forever.
  - **Safe 10% Stop Floor:** setting the Vis Condenser's stop floor right at `10%` no longer emits Flux or flashes a red danger warning.
  - **Live Manometer & Config-Aware Danger Zone:** the 3D brass manometer needle now keeps tracking chunk Vis recovery while paused by Redstone, and the red Flux danger marker in both the GUI and the 3D dial now follows your configured threshold.
  - **Essentia Cryo-Cauldron Tube Docking:** Essentia Tubes now connect cleanly and flush to the cauldron's side nozzles on placement and chunk reload, with aligned Essentia stream ports and accurate full-tank phial feedback.
  - **Guide Book:** the Cryo-Source Jars, Giga Jar, and Antigravity Reactor chapter is now visible whenever Thaumaturge is installed, even without Neo Vitae.
- **Multiplayer Security Hardening:**
  - **Stronger Security Terminals:** unauthorized players can no longer attach pipes, export buses, or rogue Security Terminals to a secured network, break Atlas Array casings or Atlants, or break a Security Terminal without being its owner (or an operator). Networks with multiple Security Terminals now enforce all of them together.
  - **Live Permission Revocation:** revoking a player's Build access now immediately closes already-open network device menus.
  - **Recipe Monitor Access:** players with Craft permission (even without Build) can now open and manage crafting jobs in the Recipe Monitor.
- **Source, Multiblocks & Autocrafting Fixes:**
  - **Ars Nouveau Compatibility:** fixed an infinite Source exploit when drawing from Ars Nouveau Imbuement Chambers, and fixed Source generators silently losing output when placed next to Ars Nouveau Sourcelinks.
  - **Cross-Dimension Autocrafting:** ordering crafts across a cross-dimension Cryo-Source Telegraph now properly finds Crafting CPUs in the other dimension instead of reporting "No CPU".
  - **Chunk-Border Giga Jars & Reactors:** large Cryo-Source Jars now re-check their structure periodically without force-loading unloaded chunks, preventing orphaned jars or 1x1 Reactor exploits across chunk borders.
  - **Cryo-Diode Fixes:** parallel Cryo-Diodes (or a jar shared with a Diode) no longer double-count or lose Source on large draws, and adjacent Diodes no longer leak Source sideways or backwards.
  - **Outdated Crafting Patterns:** if a modpack update changes a crafting table recipe's output, running jobs now report an invalid pattern instead of hanging forever.
- **Devices, Menus & Server Performance:**
  - **Golem Interface Fuzzy Stocking:** fuzzy tag filters (such as buckets or foods) now respect each item's real stack size instead of overstacking non-stackable items like water buckets.
  - **Plasma Temper Enchantments:** fixed Silk Touch tools on the Annihilation Bus accidentally getting Fortune while missing Looting; Silk Touch now properly excludes Fortune while still receiving `+1` Looting.
  - **Annihilation Bus on Protected Blocks:** facing a claimed or protected block no longer loops endlessly with break sounds and particles.
  - **Smooth Crafting Terminal Shift-Click:** Shift-clicking the crafting result no longer causes server lag spikes in large modpacks (capped at one stack crafted per click).
  - **Terminal Fluid Buckets:** clicking a fluid with less than `1,000 mB` stored in an Extract-Only Periscope using an empty bucket no longer voids the remaining fluid.
  - **Server Stability & Performance:** stopped chunk-border Atlas Arrays and Essentia Cauldrons from force-loading adjacent chunks, prevented Redstone-upgraded Periscopes from clearing network caches on unrelated neighbor updates, fixed memory retention when Telegraph-linked dimensions unload, isolated corrupted third-party items when saving storage disks so one bad item never breaks disk saves, throttled rapid search changes in the Schematic Concentrator, and fixed machine GUI numbers overflowing under very high config multipliers.

## 2.3.0 (26.1.2) - Deep Thaumaturge Integration & Large Jar Network Rework

- **Deep Thaumaturge Integration (Optional Soft Dependency):**
  - Automatically detects `Thaumaturge` (`SourceHelper.thaumaturgeLoaded()`) alongside `Ars Nouveau` and `Neo Vitae`, leaving standalone Free Mode automatically while keeping zero hard dependencies when `Thaumaturge` is not installed (`integration/thaumaturge/*`).
  - **Vis Condenser (`vis_condenser`, 1x2):** early-game chunk Aura harvester draining `1.0 Vis/s` into `15 Source/s` (configurable in `[thaumaturge]`) and filling adjacent Cryo-Source Jars plus network-joined Giga Jars and Antigravity Reactors. Features an analog GUI with a live Aura/Flux bar, configurable stop floor (`0-95%` default `25%`, or exact `0-500 Vis`), `+5%` / `+5 Vis` recovery hysteresis, clean Redstone pause, and real Flux pollution if pushed below the `10%` Aura danger mark. Rendered with a live brass Aura manometer, frost condenser vortex, rotating armillary rings, and an animated Copper Golem wearing brass Thaumometer goggles and sweeping a Vis antenna rod (`VisCondenserBlock`, `VisCondenserBlockEntity`, `VisCondenserMenu`, `VisCondenserScreen`, `VisCondenserRenderer`).
  - **Hollow Golem Head (`hollow_golem_head`) & Essentia Cryo-Cauldron (`essentia_cryo_cauldron`, 1x2):** two-step crafting starting with a native `Thaumaturge` Crucible recipe (`Flattened Iron Core` + `20 Vacuos`, `20 Gelum`, `15 Auram` -> `Hollow Golem Head`), followed by Crafting Table assembly with Essentia Tubes and a Copper Matrix. Exposes two dedicated sided Essentia suction nozzles (`suction 128`, left = `Auram`, right = `Gelum`, configurable aspects) via `IEssentiaTransport`, `IEssentiaStorage`, `IEssentiaStreamPort`, and right-click Phials. Brews `1 Auram + 2 Gelum` every 4 seconds into `160 Source` (`40 Source/s` base, `0.25 + 0.125/coprocessor` reactions/s up to `28` Compressed Co-Processors -> `600 Source/s`) so tube logistics keep up cleanly. Cooled by an Ice block underneath (`Blue Ice 9000 -> Packed Ice 3000 -> Ice 1000 -> Water`): runs at `0` Flux when balanced, and boils `Auram` off into Flux after a 40-tick grace window if ice melts or `Gelum` runs dry (pauses safely on Redstone). Rendered as a hollowed Iron Golem Head cauldron with an animated Copper Golem Archmage in purple-and-gold robes and pointed wizard hat stirring with a ladle or waving in panic during Flux boil-off (`EssentiaCauldronBlock`, `EssentiaCauldronBlockEntity`, `EssentiaCauldronMenu`, `EssentiaCauldronScreen`, `EssentiaCauldronRenderer`).
  - **Aspects, Jade, JEI & Grimoire Lore:** added `data/thaumaturge/data_maps/item/base_aspects.json` so key Golem Logix items and blocks can be scanned with the Thaumometer; added Jade providers (`VisCondenserProvider`, `EssentiaCauldronProvider`), JEI info pages, EN/RU localization, new Grimoire lore explaining the Crucible hollowing ritual, and conditional `Thaumaturge` Guide Book chapters (`docs/guidebook/en_us.md`, `ru_ru.md`).
- **Economy Balance, Pre-End End Rod Ritual & Anvil Bonus:**
  - **3-Phase End Rod Cryo-Forging Ritual:** added a multi-phase manual forging ritual on the unassembled `Mana Saturator` anvil (`1x Diamond Block` + `2x Eye of Ender` + `2x Ghast Tear` + `1x Netherite Ingot` + `40` Forge Hammer strikes = `4,000 Source` surrounded on N/S/E/W by `4x Blue Ice`, degrading one tier per phase `Blue Ice -> Packed Ice -> Ice -> Water`), unlocking the assembled Saturator before reaching the End. Includes mid-ritual Shift+RMB refund safety, elongating 3D anvil rendering with orbiting reagents, live `Jade` phase tooltips, dedicated JEI recipe category (`EndRodRitualCategory`), and EN/RU Grimoire documentation (`EndRodRitual`, `ManaSaturatorBlockEntity`, `ManaSaturatorBlock`, `AnvilStrikePayload`, `ManaSaturatorRenderer`, `SaturatorProvider`).
  - **Iron Golem Anvil Bonus (`+33%`):** `flattened_iron_core` anvil crushing now has a `33%` chance (`bonus_chance: 0.33`) to yield `2` cores per crush, shown directly in JEI (`AnvilCrushCategory`) and the Grimoire (`AnvilCrushingRecipe`, `AnvilCrushingHandler`).
  - **Portable Chronometer Local Range (`64` blocks):** reduced the Tier-1 `Portable Chronometer` wireless range from `200` to `64` blocks (`localWirelessRange`) while keeping the `Cryo-Source Telegraph` Tier-1 range at `200` blocks (`localTelegraphRange`) via `GolemConfig`, `PortableChronometerItem`, and `TelegraphLinks`.
- **Large Cryo-Source Jar Rework (Giga Jar & Antigravity Reactor):**
  - **Giga Jar (2x2, T2):** removed the old `+7%` Cryo-Distillation Tower yield bonus (`gigaSourceBonus`) and replaced it with a non-stacking **`-7%` network Source consumption discount** (`gigaSourceDiscount`, default `7%`) across Atlas Core upkeep, autocrafting steps, networked Mana Saturator draws, and Liquid Cryo-Source synthesis using an exact hundredths credit accumulator persisted on the primary Atlas Core (`SourceDiscount`, `AtlasCoreBlockEntity`); multiple Giga Jars still stack storage.
  - **Antigravity Reactor (3x3, T3):** grants a non-stacking **`+25%` network channel capacity boost** (`reactorChannelBonus`, default `25%`) uniformly across bare cores (`8 -> 10`), starter towers/basic pipes/device pass-through (`16 -> 20`), bushings/Dense Frost Pipes/Telegraphs (`64 -> 80`), expander lines (`128 -> 160`, `192 -> 240`, `320 -> 400`), and full Atlas Arrays (`320 -> 400`, up to `2000`), recalculating immediately on multiblock join/break/disconnect (`ChannelCalculation`, `GolemNetwork`, `JarMerge`, `NetworkCache`); multiple Reactors still stack storage, and Giga Jar + Reactor bonuses coexist independently.
  - **Jade & Readouts:** added `CryoJarProvider`, `DistillationTowerProvider`, and `ChannelCounterProvider` Jade tooltips and updated `AtlasCoreBlock`, `CryoJarBlock`, `README.md`, and Guide Book entries.
- **Formation Bus Fluid Placement Toggle:**
  - Added a persistent **Replace / Respect Fluids** button (`replaceFluids`) to `FormationBusBlockEntity`, `BusMenu`, and `BusScreen`, letting the Formation Bus automatically replace melted water beneath the `Essentia Cryo-Cauldron` with fresh Ice (or skip fluid-occupied blocks when toggled off).
- **Visual Fix & Automated Verification:**
  - Fixed `CopperGolemPuppet` eye quad Z-fighting (`+0.012f` outward normal bias).
  - Added JUnit 5 math suites (`25/25` passing) and NeoForge GameTests (`304/304` passing both with `Thaumaturge` + `Neo Vitae` loaded and with `-PnoThaumaturge`).

## 2.2.2 (26.1.2) - Multiblock Visual Polish, Pillar Gradients & Client FPS Optimization

- **Seamless Atlas Array Pillars & Smooth Multi-Tone Gradients:**
  - **Continuous Light Columns:** `Atlas Conduit` blocks in vertical runs and assembled `Atlas Array` pillars now merge into a single uninterrupted glowing ice-crystal light column without horizontal copper dividers, anchored by bronze end sockets (`AtlasConduitBlock`, `atlas_conduit_*` models).
  - **Formed Expander Pillars:** `Channel Expander` and `Quantum Channel Expander` keep their standalone block appearance when placed individually, and automatically transform into glowing `Atlas Array` columns when assembled - deep Blue Ice (`conduit_blue`) for `Channel Expander` and animated shimmering Violet (`conduit_quantum`) for `Quantum Channel Expander` (`ChannelExpanderBlock`, `AtlasStructure`, `AtlasCoreBlock`).
  - **Smooth Pillar Color Gradients:** adjacent `Atlas Conduit`, `Channel Expander`, and `Quantum Channel Expander` blocks in the same `Atlas Array` pillar blend seamlessly across block boundaries via C1 Hermite (`smoothstep`) translucent per-vertex alpha gradients (`GlowModels`).
- **Multiblock Exterior Architecture & Z-Fighting Fixes:**
  - **Cryo-Mainframe:** eliminated casing/frame Z-fighting and replaced the flat rear wall with a sculpted 3-bay Cryo-Radiator & Arcane Backplane featuring recessed slate vents, bronze cooling fins, vertical frost manifolds, a glowing central rune-matrix inspection window, and recessed side cryo sight-glasses (`MainframeCabinetMesh`, `CryoMainframeRenderer`).
  - **Punch Card Catalog:** eliminated corner/roof Z-fighting and added 3D rear Archivist Vault bay doors, vertical frosted manifolds, a central glowing CRT status porthole, and side brass index plaques (`CatalogCabinetMesh`, `CardCatalogRenderer`).
- **Bus Lighting Fix:**
  - Fixed `Formation Bus` and `Annihilation Bus` darkening or flickering when solid blocks are placed or broken directly in front of their open face (`GolemPlaneBlock`, `FormationBusBlock`, `MachineParts`).
- **Major Client FPS & GC Optimization (Modpack-Scale Rendering):**
  - **Zero-Churn BER Buffer Arena:** replaced dynamic `float[]` expansion in `BerBuffers` with a 2,048-slot render-thread `Recorder` ring arena and pooled `BerBuffers` wrappers, hoisted matrix/normal transforms out of per-vertex loops, added format-safe direct `BufferBuilder` submission (`DefaultVertexFormat.ENTITY` fast path while preserving `.setNormal` on `DefaultVertexFormat.BLOCK`), and enabled small `Baked` mesh merging (`BerBuffers`, `LegacyBer`).
  - **Direct-Matrix Golem Puppets:** replaced per-frame `ModelPart.render` and `PoseStack.pushPose()` calls in `CopperGolemPuppet` with one-time `PartMesh` vertex capture, direct JOML matrix transforms (bypassing modpack `PoseStack` mixins and `CallbackInfo` allocations), a single-quad `EYES` pass (`4` vertices instead of `216`), and pre-baked carried barrels.
  - **Interior Culling, Pre-Baked Meshes & Distance LODs:** added closed-door front-hemisphere interior occlusion culling and `22`-block interior detail LOD to `DriveBayRenderer`; pre-baked all 6 orientations of pipe plugs, miniature warehouse docks/interiors, courier boxes, heat-lamp housings, distillation coils, jar/tower side brackets & wheels, and saturator roof cooler fans into `Baked` meshes with smooth distance LODs (`SnowPipeRenderer`, `PipeWarehouseRenderer`, `PipeRunnerRenderer`, `CryoJarRenderer`, `DistillationTowerRenderer`, `ManaSaturatorRenderer`, `PixelMesh`, `Quads`).

## 2.2.1 (26.1.2) - Security, Bugfixes, Major Optimization & Codebase Refactoring

- **Standalone Free Mode & Guide Book Notice:**
  - Confirmed zero hard mod dependencies (`Ars Nouveau` and `Neo Vitae` remain strictly optional, with automatic Free Mode when neither is installed).
  - Added an interactive **Free Mode** callout banner on the guide book's constellation map, a dedicated conditional **No Magic Mods** entry in *Basics*, and a conditional notice in *Source* whenever neither `Ars Nouveau` nor `Neo Vitae` is installed, explaining standalone Free Mode and recommending installing at least one of them for full progression.
- **Security, Packet Validation & Container Safety:**
  - Enforced server-side `stillValid`, interaction-range, dimension, and non-spectator checks across all C2S menu and device payloads, added non-negative/capacity bounds to network stream codecs, and capped S2C recipe/pattern encoder payloads.
  - Restricted `Security Terminal` breaking and management strictly to its owner (`BlockSecurity`), added `NetworkAccess` permission verification and Tier-2 range-loss feedback to `Portable Chronometer`, and hardened ghost-slot, shift-click, and filter bounds across `TerminalMenu`, `SecurityTerminalMenu`, `ConcentratorMenu`, `PatternEncoderMenu`, `CardCatalogMenu`, and `GolemMenu`.
  - Prevented bare-hand harvest drops on `Atlant` and `Copper Drive Bay`, fixed a `Mana Saturator` `giveBack` item duplication edge case, guarded `CopperTankJoinRecipe` against fluid capacity overflow, ensured internal/upgrade containers clear cleanly on block removal, and added `isLoaded` chunk guards to `MainframeStructure`, `CatalogStructure`, `ModCapabilities`, and Jade providers.
- **Network, Autocrafting & Device Bugfixes:**
  - **Network & Storage:** enforced deterministic `Cryo-Diode` scan order, respected `Cryo-Source` extraction caps, checked `sameTopology` in `GolemNetwork.inherit()` so unrelated networks never reset `networkEpoch` or `OrderBackoff`, and evicted static caches cleanly on world unload, server stop, and client disconnect (`GolemNetwork`, `DiskStore`, JEI `ClientLevel`, `PipeRunners`, `SnowPipeRenderer`, puppet models).
  - **Autocrafting:** prevented `CraftingPlanner` `long` arithmetic overflows and mutual-byproduct cyclic deadlocks, restored recipe lookups on `CraftingJob` world reload, and fixed `Golem Interface` machine fluid insertion (`insertFluidFromMachine`) and fluid autocraft return intake.
  - **Devices, Multiblocks & Blocks:** fixed `BusBlockEntity` leftover item drops, fluid round-robin cursor advancement, and `have >= keep` export checks; fixed `Stock Manometer` fuzzy matching, fluid counting, direct redstone output behind the attached block, and update-tag sync; fixed `Cryo-Distillation Tower` multi-network jar discovery, `Periscope Storage Bus` target cache invalidation, and `Mana Saturator` single-pass recipe lookup; added full rotated collision/outline shapes and `rotate`/`mirror` support to `Mana Saturator` and `Cryo-Mixer`; hardened `AnvilCrushingHandler` and `GolemMinds` guards.
  - **UI, Rendering & Assets:** fixed reactive client sync and bounds on `FilterSlot` and `InterfaceSlot`, keyboard focus/input in `StockManometerScreen`, `Order Ledger` status tooltips, dynamic `GolemButton` and lazy `IconButton` tooltips, `Cryo-Diode` negative tick-rewind animation, `Stock Manometer` two-pass redstone bridge rendering, `Recipe Monitor` upward render AABB, and deterministic blended render-type ordering in `BerBuffers.flush()` (fixing cyan pipe heat-lamp digits); removed orphaned legacy pipe models and unused lang keys (`0` issues in `bookaudit` for `en_us` and `ru_ru`).
- **Major Performance Optimizations:**
  - **Storage Index & Network Scanner:** added `NetworkStorage.DiskIndex` with O(1) item-location lookup, early-exit transfer simulations, small-list fluid merging, and atomic `DiskStore.ServerCache` (`extractItem` simulation **35.5× faster**, `insertItem` simulation **26.7× faster**, `listFluids` **-59%**), paired with primitive BFS scratch buffers in `NetworkScanner` (`GolemNetwork.scan` **2.5× faster**) and lazy per-key stock queries in `CraftingPlanner` (**-35% to -59%**).
  - **Idle-Device Backoff & Server Tick Scaling:** added satisfied/unsatisfied sleep scheduling and per-slot fluid bitmasks to `Golem Interface`, extended `BusBlockEntity` idle backoff (`200t`) with storage-wait sleeping and cached filter/upgrade snapshots, gated `Atlas Core` visual sync and cargo sampling, and tracked `Copper Drive Bay` disk-change epochs - cutting 226-device server tick p95 spikes by **-66.5%** when idle and **-49.8%** under load.
  - **Menus, UI & Block Entity Renderers:** cached `TerminalMenu` network resolution via `GolemNetwork.get()` (eliminating two full scans per click), implemented zero-allocation single-pass `TerminalSync` diffs (**-60%** idle broadcast cost), `Object2IntOpenHashMap` client catalog indexing, and O(1) JEI recipe-transfer hover lookups; added zero-allocation `BerBuffers` fast paths, baked static multiblock meshes (`Cryo-Mainframe`, `Punch Card Catalog`, `Cryo-Source Jar`, `Cryo-Mixer`, `Cryo-Distillation Tower`, `Cryo-Source Telegraph`), cached puppet `ModelPart`s, and `mayVisit()` idle culling for `PipeRunners` and `SnowPipeRenderer`.
- **Codebase Architecture, Readability & Automated Tests:**
  - Decomposed large classes into focused modules while preserving behavior and visual parity: split `GolemNetwork` (`NetworkCache`, `NetworkScanner`, `NetworkStorage`, `NetworkCrafting`), `TerminalMenu` (`TerminalSync`, `TerminalOrders`, `TerminalFluids`), `BookScreen` (`BookLayout`, `BookPageRenderer`, `BookMapView`), `TerminalScreen` (`TerminalCatalog`, `TerminalHud`), shared block/entity helpers (`BlockSecurity`, `AbstractTerminalBlock`, `VerticalMultiblock`, `SourceChargeHelper`, `BlockEntities`, `ViewerTracker`, `CraftingCpus`, `AnnihilationTools`, `SaturatorRecipes`), and renderer meshes (`PixelMesh`, `MachineParts`, `MainframeCabinetMesh`, `MainframeCrew`, `GigaJarRenderer`, `AntigravityReactorRenderer`, `PipeWarehouseRenderer`, `PipeRunnerRenderer`, `SaturatorCarrierRenderer`, `CatalogCabinetMesh`).
  - Hardened existing GameTests against timing fragility and added **36 new regression tests** (**287 GameTests** passing in total).

## 2.2.0 (26.1.2) - Visual Overhaul & Palette Harmonization

- **Standalone Block Redesigns (Waves 1–3):**
  - Rebuilt standalone block models, textures, and renderers for deeper 3D silhouettes, recessed screens, stepped frames, and cohesive Minecraft pixel density:
  - **Processing, Terminals & Control:** redesigned `Analog Terminal` & `Crafting Terminal` (recessed backlit screens), `Security Terminal`, `Pattern Encoder`, `Pattern Provider`, `Recipe Monitor`, `Cryo-Calculator`, `Cooling Co-Processor`, `Cryo Schematic Concentrator`, `Eternal Frost Resonator` (stepped industrial casing and gauges), and `Channel Counter`.
  - **Automation, Storage & Fluid Devices:** redesigned `Formation Bus` & `Annihilation Bus` (re-aligned copper/iron golem niches with full occlusion/skylight handling), `Vacuum Import Bus`, `Injector Export Bus`, `Golem Interface`, `Periscope Storage Bus`, `Copper Tank` (dual north/south pressure gauges and matched fluid bounds), `Stock Manometer` (stepped dial housing and docked redstone wire ports), `Order Ledger` (`Stock Requester`), and `Cryo-Diode` (3D baked spinning handwheel and full bounding alignment).
  - **Conduits & Expanders:** updated `Atlas Conduit`, `Cable Bushing`, `Channel Expander`, `Quantum Channel Expander`, `Creative Source Jar`, and pipe textures/models.
- **Unified Industrial Palette ("Warm Bronze & Aged Brass"):**
  - Harmonized textures and renderer tint hierarchies across both newly redesigned blocks and existing multiblocks (`Punch Card Catalog`, `Cryo-Mainframe`, `Mana Saturator`, `Cryo-Source Jar` / `Giga Jar` / `Antigravity Reactor`, `Cryo-Mixer`, `Cryo-Distillation Tower`, `Cryo-Source Telegraph`, and `Atlas Array`), replacing harsh blacks with slate-matched darks and warming bright legacy metals.

## 2.1.5 (26.1.2) - Optimization, Transfer API & Reliability

- **Autocrafting planner fixes:** returned catalysts now reserve a single upfront seed instead of one per iteration, and transitive sub-steps never consume a parent step's future byproduct.
- **Cross-dimension network synchronization:** shared `networkEpoch` across dimensions via the Atlas Core's global position so cross-dimension Telegraph outposts see storage changes and order-backoff resets immediately.
- **Golem & multiblock fixes:**
  - Refined the Antigravity Reactor iron golems' shoulder/arm pose (pinned to the upper back along the ring as a V without floating or z-fighting).
  - Breaking a running Cryo-Calculator or Cryo-Mainframe now refunds reserved job items and fluids to the network before dropping any overflow.
  - Fixed merging a full Giga Jar into an Antigravity Reactor so stored Source is never lost; Cryo-Jars update comparators across all cells and guard against removed owners.
- **Device & UI fixes:**
  - Fixed `GolemMenu` shift-clicking upgrades into ghost filter slots; persisted and dropped stray items from upgraded containers on chunk/world load.
  - `TerminalScreen` now closes its container before opening the guide book.
  - Fixed Stock Manometer hysteresis switches keeping stale analog redstone levels instead of `0`/`15`, Order Ledger syncing offline resets to clients, and the Golem Interface running intake and restock together in redstone pulse mode.
  - Keyed `OrderBackoff` per dimension (`ResourceKey<Level>`) so identical coordinates across dimensions never collide.
- **NeoForge 26.1 Transfer API & performance optimizations:**
  - Completed migration to NeoForge 26.1's native Transfer API (`ResourceHandler`, `Transaction`, `FluidUtil`), removing legacy `IItemHandler`/`IFluidHandler` adapters (`LegacyResources`) while keeping full world save compatibility and zero deprecation warnings.
  - Added O(1) disk gear-item tracking with tag-reload recounting (`/reload`), cached unit spheres with wrapped animation time in `JarWholeRenderer`, `StockRequesterRenderer`, and `StockManometerRenderer`, raised off-screen render bounds on `CryoJarRenderer` for Giga Jars and Antigravity Reactors, and server-stop / client-logout cleanup of static caches (`BusLoad`, `StaleLight`, `OrderBackoff`).
  - Tightened guide book pagination across English and Russian entries to eliminate widow-line layout warnings (`0` issues in `bookaudit`).
  - Expanded automated server GameTests to 251 (covering catalyst reuse, transitive byproducts, cross-dimension epochs, Distillation Tower carry delivery, old-disk recount on cabinet load, busy-calculator rejection, Channel Counter sync, and Plasma Temper Looting drops).

## 2.1.4 (26.1.2) - Anywhere on the network

- Giga Jars and Antigravity Reactors work through the network: a tower touching it pours into them wherever they stand.
- A Giga Jar on the network, or beside a tower, gives towers 7% more Source (config gigaSourceBonus). One is enough.
- Cryo-Source Jars have their own guide book entry.
- A tower no longer counts a jar twice when it stands beside the tower and on its network too (blood was drained for room that was not
  there), and Source that finds no room waits for the next batch instead of being lost.
- The Plasma Temper also harvests at netherite's level and adds one level of Fortune and one level of Looting to whatever the golem
  holds, whatever it is for: a sword that kills drops more, a pickaxe that digs drops more, and a weapon of another mod is treated the
  same way - the bus keeps no list of weapons. A tool from another mod that it cannot lift stays as it is, and the golem never breaks a
  block its hand would get nothing from. Silk Touch and Looting cannot live on one item: a tool that keeps the block keeps Silk Touch
  and does not get Looting.
- Disk counters from older worlds follow their contents once the cabinet loads.
- Worn or enchanted tools that also hold a fluid now count as equipment on disks and get their mark.
- The reactor's iron golems kneel under the ring and hold it on their shoulders, like atlantes. Dials and runes no longer flicker, and the snow
  golems' hands no longer pass through their bodies.
- The Cryo-Mixer's window shows its own limit of four co-processors.

## 2.1.3 (26.1.2) - No waiting at the door

- The Golem Interface and the Pattern Provider hand what they are given to the network at once, however much it is, as AE2 does: a
  machine no longer backs up behind them. The interface used to pass 16 items every 8 ticks and the provider emptied its return
  slots every 5. Compressed Co-Processors in an interface now speed up only keeping its stock.

- **Buses hold up to 28 Compressed Co-Processors**, as a stack in one upgrade slot; four upgrades already in a bus come together
  there on loading, and the slot shows a count even for one, so it is clear more fit. The rate grows in a straight line: 2 items a tick with none, 20 with four (about a fully sped-up AE2 bus),
  128 with 28, the old top speed. Fluids: 2500 mB a tick with four. The Interface keeps its four upgrades at the same rate; the
  Formation Bus keeps its four too, in one slot.
- **Buses pace themselves and keep their full speed.** A bus with a lot to move runs at its full rate within a few operations, a
  trickle waits for a batch (up to a second), an idle bus sleeps (up to two seconds) and wakes as soon as the block in front
  changes or, for an export bus, its own network's contents do. A bus moves as much as the ticks since its last operation allow, so
  pacing costs no throughput. A sped-up bus works every 5 ticks and moves more at a time, and a waiting one no longer looks at the
  network at all.
- **Server tools:** the config `busMaxMillisPerTick` (10 by default, of the 50 ms a tick has; 0 for no limit) puts buses off to the
  next tick when they use up their time, and they catch up afterwards. The command `/golemlogix_buses` shows operations a second and
  what the buses cost.
- The co-processor stacks to 64.
- The guide book explains all of this: the speeds, the one slot, how a bus paces itself, and the tools for server owners.
- Autocrafting has no limit on the size of an order any more. It used to refuse anything over 200 000 executions, and said an item was missing.
- Idle Cryo-Calculators and mainframe cores help: they lend their steps to the running job with the most left, always, for orders of any size,
  and stay free, so a new order takes one at once. A processor under a Redstone Module keeps to itself.
- The planner settles each item once instead of walking every path through the recipes: its time no longer grows with how deep they nest.
- Crafting steps no longer look their recipe up every time, and a job keeps one record per gateway however many portions are in machines,
  so a big job stays cheap to run and small in the save. New config craftMaxMillisPerTick (10) caps what autocrafting may take of a tick.
- The Cryo-Distillation Tower takes up to 28 Compressed Co-Processors in one slot (580 mB of blood a second), and past the fourth every four
  make its tank larger. It used to stop at four, which a single spawner on a good altar outran fifteen times over.
- Cryo-Source Jars join by themselves: four in a square are a Giga Jar, nine an Antigravity Reactor, one store with a little more room.
  Both were checked under Iris with a shader pack, and renderers can now build their geometry once and replay it (BerBuffers.Baked).
- Equipment on disks: a worn, enchanted or otherwise individual thing takes 4,000 pieces of a disk (1k and 4k disks always take one), with a
  yellow mark in terminals that leads to the guide book. Buckets, potions, enchanted books and the tag golem_logix:not_gear are exempt. Older disks lose nothing.
- Terminals send only what changed instead of the whole list, and open windows share one reading of the network.
- Automatic orders that lack ingredients wait before planning again, from 1 second up to 30, and do not plan at all without a free calculator.
- The game tests were reviewed: two duplicates went, tests that could not fail now can (each checked by breaking the mod on purpose),
  and new ones cover cyclic patterns, a network cut in two, two calculators at once, power loss during a job, a job reloaded with a portion inside a machine, rights taken away with a window open, rights and the Stock Manometer after a reload, wrongly built arrays, redstone modes and Fuzzy Cards on more buses, a provider feeding several sides, a disk moved between cabinets, a Ledger keeping a fluid, real bus throughput, huge orders and processors helping each other (227 in all).

## 2.1.2 (26.1.2) - Sharp at a distance

- Fixed: textures that do not divide by 16 limited the mipmaps of the whole block atlas, so distant blocks of every mod in a pack
  shimmered. All of the mod's block textures now divide by 16; they look the same.
- The guide book explains the Stock Manometer's bridges and their buttons, and the Order Ledger's pages and poppy.
- No more message in the chat on joining a world.
- The very small golems on the Manometer's bridges are not drawn from more than 24 blocks away; the bridges stay.
- Fixed: a doubled quad on the Copper Tank's needle.

## 2.1.1 (26.1.2) - The Warden's bridges

Still a **beta**: the promised rework of the new devices' look, and the design code carried over to the older blocks.

- **The Stock Manometer shows what it is wired to.** A thin copper bridge runs from the clock to each neighbour that takes its
  signal and is gone when that neighbour is. While the signal is on, a very small copper golem carries redstone dust over
  each bridge and comes back for more, the faster the stronger the signal; with no signal it waits at the clock.
- The game cannot tell what reacts to redstone, so the bridges go by two signs: the block tag `golem_logix:redstone_receivers`
  (dust, repeaters, comparators, lamps, pistons, doors, and machines of the mods in All the Mods 11 and FTB Evolution 2, found
  by scanning which of their classes read a signal) and whether the block agrees to connect to dust, as modded machines may.
  For anything else, each side with a block has a button in the Manometer's window: auto, always or never.
- **The new devices got their closed, carved look**, in the manner of Ars Nouveau: engraved rune bands with teal inlays, brass
  filigree, sigil medallions, with nothing to see the world through.
  - The Manometer is built like the buses, an octagonal wall flange and a copper body in brass bands, with a big clock face for a head.
  - A little copper golem clerk stands behind the Order Ledger, scribbles in it while an order is crafted and turns a page now
    and then. The open pages show what the ledger keeps, flat like the picture on a storage drawer. The poppy on its antenna blinks red (ingredients missing) or yellow (no pattern), or breathes green.
  - The Cryo-Diode is a brass valve on a real pipe section, a half block like the pipes, with flowing teal arrows on dark bronze
    and a five-handled wheel that turns while Source flows.
  - The Security Terminal's CRT sweeps.
- **The design code reached the older blocks.** Carved sides on the buses, the analog terminal, the gateway's top, the Atlas
  casing, the Copper Tank, the bronze machine walls, the Resonator's body, the monitor's top, the drive bay's sides and the
  Telegraph's walls.
  - The Channel Expanders keep their lattice window on the front and back, with carved copper side panels and a ring of runes
    round a crystal eye on top (teal; violet on the quantum one).
  - The Cryo-Calculator shows its screen only front and back, with carved slate-and-brass sides and a rune-ring roof for its snowmen.
  - The Cooling Co-Processor has brass rune bands and a carved lid with a teal core.
  - The Creative Source Jar stands in a brass cage with a copper rune band and a crystal cap.
  - The Annihilation Bus's iron sides are engraved.
- The pipes lost their black parts: brass bolts, warm bronze lamp sockets and meshes. Hoarfrost on block edges lies in pale blue
  clumps: an unbroken white row read as a see-through seam.
- The Mana Saturator's carriers wait on their deck corners and hop onto the anvil only for the hand-off, so they no longer
  crowd round the smith on a long order.
- The Channel Counter sits on a pipe's junction box on two brass saddles instead of floating above it, and its mount follows
  the pipe when the pipe changes shape.
- Fixed: Manometers, Order Ledgers and Security Terminals placed in an earlier version rendered black: their chunks kept the
  zero light of the old full-cube blocks, and placing them again did not help. The light is rechecked when they load, on the
  server and on the client.
- Fixed: under Sodium/Iris the pipes' heat lamps showed no digits: the lamp glass hid them; it is left out there.
- Fixed: the world showed through the assembled Mana Saturator behind its middle walls: sides that relied on a neighbour part
  to cover them were in fact open; the model builder now closes every open side it can see through.
- One more game test (198 in all).

## 2.1.0 (26.1.2) - The Warden, the Storekeeper and the Gatekeeper

A new minor version: five new devices and security for shared networks. It is a **beta**: joining a world, every player
is told so in the chat (with a link to the issues page) - the look of the newest devices will still be reworked.

- **Brass Stock Manometer (Warden)**, a level emitter: a ghost of an item or a fluid (from JEI too), "switch on at" and an
  optional "off again at" (on below 500, off above 2 000 - no flicker on one mark), a signal above or below the threshold or
  proportional to it; a brass console with a needle dial. With an Autocraft Module it signals while a craft of the item runs.
- **Copper Order Ledger (Storekeeper)** keeps up to nine items or fluids at a set amount in the network by ordering crafts,
  a little at a time and one job per item; each slot shows whether it is stocked, crafting, or lacks a pattern or
  ingredients. A bucket in a slot keeps buckets or, switched in the slot window, the fluid itself in mB. A copper clerk's
  lectern with an open ledger.
- **Cryo-Diode (Frost Valve)** joins two networks without merging them: channels, storage and crafting stay apart, while the
  network on its outlet side draws Source through it from the supplies of the inlet side - a subnet on the main base's power.
- **Iron Security Terminal (Gatekeeper)** and the **Identity Punch Card**: a card binds to the player who uses it; with the
  terminal in a network only its owner and the players whose cards are in it may use the network, each card with its own
  rights - put in, take out, order crafts, build (open and break the network's blocks). Creative operators pass.
- **Mechanical ASMR**: a typewriter-carriage ding when a calculator finishes a big job or one a player ordered, and a
  blinking, softly ticking lamp on the Recipe Monitor while a job is blocked; both can be turned off in the config.
- **The Pattern Encoder's cells have the slot window too**: a middle-click (the mouse wheel) on an input or an output sets
  how many items (up to 99) or how many mB of a fluid the pattern takes or gives, with step and preset buttons, and its
  fuzzy tag - the same window as the buses'.
- Glowing parts (the pipes' nixie heat lamps, the Concentrator's hologram, the Resonator's vortex) are drawn the game's own
  emissive way when Iris is installed: under shader packs they had vanished or shone through walls.
- The guide book has an article for each new device; 26 more game tests (197 in all).

## 2.0.12 (26.1.2) - The Hewer refills its tool

- **Hewer's Annihilation Bus takes an Autocraft Module**, which refills its tool slot from the network with what the player last
  put there: bone meal (or anything that stacks) is topped up with whatever the network has, even a few; a tool is used till
  it breaks and the least worn one of its kind takes its place. What the network lacks is ordered from the Cryo-Calculators
  one at a time - bone meal from bones - so the slot fills as fast as it is made. Taken out by hand, the slot stays empty.
- **An empty allow list stops the Annihilation Bus**, so it stands still while being set up. A new bus starts with an empty deny
  list and works on everything, as before; buses saved with an empty allow list keep working as they did.
- **JEI lists the Crafting Terminal** among the crafting tables of the crafting recipes.
- **A copper chest counts as a copper block** in every recipe of the mod but the plate recipes: the chest a copper golem
  leaves behind is not wasted (any oxidation, waxed too). The **Atlant** takes a copper block or chest between its legs - it
  has copper in its make.
- **Autocrafting makes fluids**: a processing pattern may give a fluid (set by hand in an output cell, or carried over by
  JEI's "+" in Machine mode). The Stamping Gateway takes the machine's fluid result into three return tanks of 16 buckets,
  filled by a machine or a pipe from any side, and passes it on to the job and the network; an import bus pumping fluid out
  of a machine feeds waiting jobs too. A fluid a pattern makes is ordered from the terminal like an item, in mB.
- **Pipes glow again in shader and Sodium setups**: a working pipe gives off a soft block light of its own, as the lit
  model's frost does.
- Fixed: Hewer's Annihilation Bus could not take a fluid with a bucket or a bottle on right click; now it scoops it, and an
  item that turned into another (an empty bucket into a water bucket) goes into the network, the slot left for the refill.
- 35 more game tests (171 in all), most of them on the Annihilation Bus: unbreakable blocks, chests with contents, Silk Touch,
  Fortune, Efficiency, tools at their last point, filters in every mode, pets and named mobs, redstone, two buses on one
  block, nested and competing autocraft jobs, a fluid output feeding the next step.
- **The guide book reads more cleanly**: emphasis is set in copper ink instead of Minecraft's bold, which ran dense letters
  (dense Cyrillic letters, the ¼ sign) together; fractions are written as digits. The Quick start is written anew: the first plates, power, the
  first network, what next. Brackets no longer spell out recipes or how a block is placed: recipes are in JEI and on the
  recipe pages, placing is the player's to find out.

## 2.0.11 (26.1.2) - The Copper Tank and the golem buses

- **New block: the Copper Tank.** Making a copper golem leaves a vanilla copper chest where the copper block was; four glass blocks
  round it in a crafting table (any glass, any copper chest) make a tank for **one fluid, 16 000 mB**. Buckets and any
  other fluid containers fill and empty it with a right-click, the network's buses and other mods' pipes reach it from every
  side, an empty hand shows what is inside and a comparator reads how full it is. The fluid shows behind the
  glass as high as the tank is full (lava glows); tanks stack into columns.
- **It keeps its fluid when broken**: the item carries the fluid and the capacity (with a fill bar), and placed again it is the
  same tank. As an item it is a fluid container too, so it can be poured into the terminal or into machines.
- **Bucket mode**, as on Mekanism's tanks: sneak + right-click with the tank in hand switches it. In bucket mode a right-click
  scoops up a bucket's worth of the fluid looked at (a source, a cauldron) or, if the tank cannot take it, pours a bucket out
  where it points - a way to move lakes of water or lava without pipe mods.
- **Joined tanks**, as with EvilCraft's: two to nine tanks anywhere in a crafting grid make one that holds as much as all of them
  (up to 1 024 000 mB) with all their fluid, as long as it is one fluid (empty tanks join any).
- **The Copper Tank looks the part**: a copper chest's base and lid with teal patina in the seams, riveted copper posts with brass
  caps, clear glass with a few highlights and a brass pressure gauge.
- **New block: Mason's Formation Bus.** A whole copper block with a copper golem fused into its front: it takes the blocks named
  in its filter out of the network and pushes them out of its brass mouth onto the free spot in front, one at a time. The push
  lasts the bus's interval, so the golem keeps pace with four Compressed Co-Processors; if the spot is taken meanwhile it holds
  the block and waits. Its golem rises from a brass sill in an alcove over the mouth, its back sunk into the wall. An order
  button: in order, round robin or at random. Upgrades as on the Export Bus (speed, Autocraft Module, Redstone Module, Fuzzy
  Card).
- **New block: Hewer's Annihilation Bus.** A small iron golem in a brass niche works the block in front of it with the tool in
  its slot - or, with the slot empty, with the strength of every iron tool (the best iron pickaxe, axe, shovel, hoe or sword
  for that block, never worn out). A given tool is used with its enchantments and worn, and put down before it would break.
  Settings as on a clicker: left click (mines like a player, as fast as the tool allows, the drops into the network) or right
  click (uses the item or the bare hand on the block, what falls out into the network), sneaking, the filter as an allow or a
  deny list, and "grown only" for crops. A third mode attacks: the creatures in front are struck with the tool (an iron sword
  by default) at full strength and without knockback, their loot goes into the network; players, pets and named creatures are
  never touched, spawn eggs in the filter choose the creatures and "grown only" spares the young. Upgrades: speed (four
  co-processors mine eightfold), Redstone Module, Fuzzy Card.
- **The Export Bus has an order button**: in order (as before), round robin (one filter slot an operation, each after the
  last) or at random.
- **One filter slot window for every bus**: a middle-click (the mouse wheel) on a filled filter slot opens its settings, as
  the gear does on the Golem Interface - the slot's tag with a Fuzzy Card (the next tag at a click), clearing the slot, and on
  the Export Bus the amount to keep. Ctrl+click still picks the next tag at once.
- **The Export Bus keeps an amount in the container**, like a regulator: in the slot window type how much the container in
  front should hold (16 coal in a furnace), or use the step and preset buttons; the bus tops it up to that and no further.
  0 exports without a limit, as before. Fluids in mB or buckets ("16B"). The number shows in the slot's corner.
- **The Periscope is a full storage bus**, as in AE2 or RS: a filter of 9 slots (what may go in and out; a bucket for a
  fluid), an allow or a deny list, an access mode - both ways, insert only (a dump the terminal does not show) or extract only
  (the network empties it) - and a slot for a Fuzzy Card.
- **The Import Bus can use a deny list**: everything but what the filter names comes in.
- **Fuzzy tags are picked from a list**: the slot window (middle-click) lists what may stand for the item - the item itself
  with any components, or each of its tags with a name and how many items it holds; one click picks. The Golem Interface's
  slot window (the gear) has the same list. Ctrl+click still goes to the next tag at once.
- **Glass side windows** on the Formation and Annihilation Buses: the golem is seen at work even with a whole block right
  in front. The Formation Bus alcove is deeper, and the copper golem's antenna no longer pokes through its roof.
- **Every upgrade slot is for one kind of upgrade**, in every machine: its ghost shows which, and an upgrade goes only
  there. Upgrades in older saves are sorted into their slots on loading.
- **Hewer's Annihilation Bus takes no co-processors**: it mines as fast as its tool (Efficiency counts) and strikes at the
  weapon's attack speed. Co-processors already in one drop out in front of it. Its swing stays inside the niche.
- Fixed: the golems of the Formation and Annihilation Buses went dark with a whole block in front.
- **The Plasma Temper is worn**: in the Annihilation Bus the iron golem wears it as a belt in temper colours, its plasma
  bead for a buckle.
- Fixed: loot other mods add to a creature's or a block's drops (Mystical Agriculture's essences, say) stayed on the ground
  instead of going into the network; whatever falls in front right after a strike is swept in too.
- Fixed: a bare-handed right-click on a Copper Tank crashed the game.
- **The Copper Tank's gauge shows how full it is**: its needle runs from the dial's lower left (empty) round to the red zone
  (full).
- Fixed: Mason's Formation Bus with an Autocraft Module ordered a missing block only when it had nothing else to lay, so a
  filter with stone and clay never got its clay made. Now every block of the filter the network lacks is ordered (8 at a time
  when the ingredients allow, otherwise one), and the bus wakes as soon as the craft lands in the network.
- The buses' casings are cleaner: smooth copper and iron plates with bevelled edges instead of speckled noise.
- **A secret upgrade for the Annihilation Bus**, made of what only the Wither's secret gives: with it the golem's tool never
  wears. Its recipe and its article open with the rest of the secret.
- Guidebook articles: the Copper Tank under Storage, both new buses under Buses.
- 132 game tests (new: a tank keeps its fluid when broken, tanks join, bucket mode pours and scoops, the Formation Bus sets
  blocks down, the Annihilation Bus mines (and leaves obsidian and unripe wheat alone) and clicks with shears, a tool that does not wear, round robin on the Formation and Export Buses, an Export Bus
  keeping 10 in a chest and its slot window, a pig
  struck down into the network, and both buses'
  windows: opened by a click, their setting buttons, shift-clicks into the tool slot, the filter and the upgrades, the layout).

## 2.0.10 (26.1.2) - Autocrafting finds the gateway at the machine

- **Fixed: an autocraft step could wait forever** when the same recipe sat on two Stamping Gateways with different fuzziness and
  the order picked the gateway with no machine beside it (the plates then went to storage without the job seeing them). A step
  now tries every gateway holding the same recipe, its own pattern first, and hands the portion to the one whose machine takes it.
  Jobs already waiting like that go on by themselves.
- **A new job status: "No machine beside the Stamping Gateway"**, instead of a silent "Waiting for a machine", when no gateway
  with the pattern has a machine on the side it feeds (the Recipe Monitor shows it as a fault).
- **The heat lamps on the pipes are nixie tubes**: two glass tubes on a walnut base, the channel count glowing in them as thin wire
  digits over the dark anode mesh, still cyan, amber and red by the load. They hang on horizontal runs only, upright.
- **New block: the Channel Counter.** Three small nixie tubes on a walnut base that show, like the heat lamps, the channels
  running through the pipe or node it is fixed to, lit on both sides; a right-click switches to that spot's capacity (in nixie
  orange). It stands on a block or rides a horizontal pipe in a brass saddle, or sits on a little shelf on the side of a block
  or a pipe (like the golem's on the Cryo-Distillation Tower), and takes no channel - for players without Jade, or for the look
  of a control room. Crafted from glass panes, copper ingots, a Flattened Copper Matrix and planks; the guidebook has its
  article under Network.
- **The Mana Saturator is crafted in the Nether**: blocks of quartz and a lightning rod instead of purpur and an End rod, so its
  anvil forges plates by hand from the Nether on. The machine around it still stands on an End Rod: automatic forging, two
  plates a block, stays after the End.
- **The Cryo-Distillation Tower makes 1.5 Source from 1 mB of blood** (was 1). This is the config default
  (`distillSourcePerMb`): a config file written by an older version keeps its 1.0 until it is changed or deleted.
- **The guidebook reads better and tells more of the story.** Source now comes first from Neo Vitae blood through the
  Cryo-Distillation Tower, with Ars Nouveau's jars as the other way. New lore pages: warm blood and cold Source, about this
  grimoire, why Atlants, a channel from inside, the language of punch cards. JEI, Jade, Curios and Create are no longer named
  outside the articles that only appear with those mods; the Stamping Gateway is called by its name everywhere; wording is
  simpler and corrected (the ghost keys in the array article are Y and N; the job tables list "No machine").
- **A Cryo-Source Jar sets Liquid Cryo-Source in a slot**: click a filter, stock or pattern slot with it (before, only an Ars
  Nouveau or Creative jar did), so fluid patterns and filters work without JEI or Ars Nouveau.
- The log no longer fills with "Failed to retrieve texture ..._glow" warnings when another mod (a map, for example) draws the
  mod's blocks.
- 118 game tests (new: plates through the Saturator in a row, a second pattern after the first, a recipe tree through the
  Saturator, a gateway at the wing with a fuzzy pattern beside a second gateway with no machine, two Channel Counters reading
  their own nodes).

## 2.0.9 (26.1.2) - The array assembles; heat lamps on the pipes

- **The Atlas Array assembles into one structure.** While the array is whole, its casings take their part of it: the ice columns
  between the Atlants, the balcony rail round the crown and the icicles over the Atlants now belong to the casings' own models
  instead of being drawn on top every frame - no more flicker or stray textures. Arrays of existing worlds assemble by themselves
  within a second of loading; a missing block takes the dress off again. The light in the ice columns runs visibly upwards.
- **The Atlants' heads are in proportion** to their bodies (on the array, the Cryo-Mainframe and the snowman foreman).
- **Heat lamps on the pipes.** Every sixth straight pipe block carries a brass heat lamp that shows how many channels run through
  it: cyan while there is room, amber as it fills, red when it is (nearly) full. The gauges on the pipes are gone.
- **Pipe junctions are open cast fittings** (copper edges, brass corners): the runners and the warehouses at dead ends are in sight
  again (the closed boxes had hidden them). **Devices are met by a brass flange** with bolts and a copper collar; the dark gasket is
  gone.
- **The Mana Saturator's roof is one even deck** with a single grid of rivets, five vents and the rune ring round the crystal, the
  same from every side. Its particles are few and varied and stay at the chamber's edges, so the smith stays in sight; the copper
  carriers hop onto the anvil instead of walking through its edge.
- **The three buses read from above**: the Import Bus shows cyan arrows pointing in, the Export Bus amber arrows pointing out, the
  Periscope a violet eye.
- **The Cryo-Distillation Tower fills as its tank does**: the blood stands in the column as high as the tank is full, and only the
  coil's rings under it glow.
- **Liquid Cryo-Source says where it comes from** in its tooltip (JEI and elsewhere): only the network makes it.
- The guide's pictures of the Atlas Array are redrawn.
- 113 game tests.

## 2.0.8 (26.1.2) - Pipe fittings with volume

- **The gauge on a pipe is a real round gauge** on a brass fitting and nut, with its dials facing the sides of the pipe, so it
  reads from where one walks along it; the needle trembles high on the scale.
- **The valve is a gate valve**: an octagonal brass bonnet, an iron stem and a red handwheel with a rim, spokes and a hub.
  The flat name plate is gone.
- **The snow inside the pipes** is packed snow with blue shade and blown ridges, with a few drifts that change from block to
  block; it lies only in horizontal pipes. The hoarfrost on the glass by the clamps is lighter.

## 2.0.7 (26.1.2) - New pipes, and faster

- **The pipes are redrawn.** The brass bands with painted gauges are gone: every block joint is now held by a copper clamp
  with a bolted ear, a thin layer of snow lies inside the tube, hoarfrost grows on the glass by the clamps, and pulses of cold
  light run along a powered pipe. Straight runs vary by themselves: some blocks carry a small gauge with a trembling needle,
  a red valve wheel or a brass name plate with the rune.
- **Junctions are copper manifold boxes** with ice portholes; **devices are met by a bolted flange** on a dark gasket with a
  copper collar.
- **Faster**: everything but the glass is now part of the baked block model, so no renderer draws the pipes' fittings every
  frame. On a field of 6 100 pipes: 204 FPS instead of 101 up close, 806 instead of 764 from afar.

## 2.0.6 (26.1.2) - The mainframe is lived in

- **The Cryo-Mainframe's shelves are furnished** at their free end and on the walls, out of the crews' way. Downstairs is the
  store: barrels, a crate of snowballs, a wall shelf with books and a potted orchid, a notice board. Upstairs is the bedroom:
  a cot with a pillow and a blanket, a picture of blue ice, hooks with the golems' wrenches. Both floors have two lanterns,
  a garland of little flags and a drift of snow in the front corner.

## 2.0.5 (26.1.2) - Warm metal, cold light

- **The Atlas Array in copper and brass**: copper rune plates in brass frames, hoarfrost creeping in from the corners and rare
  flecks of patina; the Cable Bushing matches it (a brass ring round a cyan core on copper).
- **Light flows up the ice columns** between the Atlants of an assembled array, in slow pulses.
- **The Atlants are iron and copper**: the iron golem's grey iron frame with copper over it (the chest plate with its rune, the
  bands at the joints, the belt, the hands and feet, the brow).
- The array's dress (columns, icicles, rail) is modelled inside its cells, so no face samples outside its texture.

## 2.0.4 (26.1.2) - Copper Atlants and a dressed Atlas Array

- **The Atlants are redrawn in the game's own style**: iron golem statues clad in copper gone green, with vines like the vanilla
  iron golem's, a glowing rune on the chest and cyan eyes; they hold the array up with raised arms. The same figures carry the
  Cryo-Mainframe, and the snowman foreman of a sped-up Cryo-Calculator wears the new copper head.
- **The Atlas Array in oxidized copper**: rune plates on the casings, ice pipes in the conduits. An assembled array grows a
  column of glowing ice between the Atlants on every side (unless a channel expander stands there), icicles under the top layer
  and a balcony rail of brass and spruce around the top.
- **The Atlant's head is the vanilla iron golem's**: tall, with the long nose and the heavy brow, in copper with cyan eyes.
- **The Cryo-Mainframe's shelves** have one floor picture each instead of a pattern of rune tiles: a deck of bronze plates with
  snow drifted against the walls, hoarfrost and a dim rune under the crew's projection.
- **All block textures share one pixel density** (32 px a block), so neighbouring blocks no longer mix fine and coarse pixels.
- 112 game tests.

## 2.0.3 (26.1.2) - Machines hand out their work; the buses come alive

- **Auto-output, on by default.** The Mana Saturator and the Cryo-Mixer hand out what they make by themselves, twice a second: into
  a neighbouring Pattern Provider first, otherwise into any neighbouring inventory (a chest, a hopper, an Interface). The mixer
  switches it with a new button to the left of its window; the Saturator, which has no window, with a right-click of the Forge
  Hammer (a right-click with an empty hand shows the state). The guide explains it on the pages of both machines.
- **Return slots on the Pattern Provider (Stamping Gateway).** A column of three slots on the right of its window: whatever lands
  there, from the machines' auto-output, a hopper or a player, goes straight into the network (to the job waiting for it first).
  A machine fed by a provider no longer needs its own Import Bus and channel. Automation can only put items in; the punch cards
  stay out of reach.
- **The buses come alive**: the Vacuum Import Bus turns its turbine, the Injector Export Bus blinks its violet dot, and an ender
  eye behind the Periscope's monocle looks around, each bus at its own pace (the item shows the eye looking straight ahead).
- The guide's pages no longer leave one or two lines alone on the next page (the core, the array hints, channels, disks, the
  Redstone Module).
- 112 game tests.

## 2.0.2 (26.1.2) - The Cryo-Mixer

- **New block: the Cryo-Mixer.** Two blocks high, with a water flask and a Liquid Cryo-Source flask on top, a copper module with a
  turning gear, louvred brass sides and a copper golem at the valve. It freezes water with Cryo-Source in two modes switched in its
  window: **snow** (a snow block a second from 250 mB of water and 25 mB of Cryo-Source) for snow golems and the plates for pipes,
  or **ice** (a block of ice every 5 seconds from 1000 + 100 mB) to pack into Packed Ice for Cryo-Substrate. Up to four Compressed
  Co-Processors speed it up (four make it five times faster), a Redstone Module puts it on a signal. Water goes in by bucket or by
  any pipe, Cryo-Source through an Export Bus from the network's Source; the snow or ice waits in the tray for the window or an
  Import Bus. A guide entry in the Rituals chapter, a JEI page with both modes.
- **JEI:** the Mana Saturator's page draws a small projection of the whole multiblock; a new page shows forging by hand on the
  anvil (a block and four Forge Hammer strikes make a plate).
- **The guide no longer leans on other mods**: the channels, devices, disks, fuzzy cards, orders and the concentrator are explained
  on their own, without "like in AE2/RS".
- Right-clicking the search field of a terminal or of the guide clears it.
- The mod's advancement tab shows its packed ice background again.
- **The Schematic Concentrator's hologram is back on its screen.** On 26.1 one nearly opaque texel (the glint on the glass) put
  the whole front into the translucent layer, which the game draws after the hologram and over it; the glow itself is added to
  the light again as on 1.21.1 (the game's own glow now blends as translucent). The Eternal Frost Resonator's vortex uses the same
  glow. The faces of the Recipe Monitor's portal and the Interface's metronome had the same stray texels and are solid again.
- The Cryo-Mixer window squeezes a line that is too long for its panel (the ice pace, longer translations).
- 109 game tests.

## 2.0.1 (26.1.2) - The core grows step by step; the tower pipes its jars

- **Three steps of the Atlas Core.** The core alone runs a small network of **8 channels** and connects only through its bottom
  face (a pipe, a bushing or a device right under it). On a **starter tower** (two conduits and a Cable Bushing under it) it gives
  **16 channels**; the whole Atlas Array keeps its 64 channels a bushing, and the expanders raise them as before. Right-clicking the
  core and Jade say which step it is on and what to build next.
- **The guide's Atlas chapter goes step by step**: the core, the starter tower, the whole array, the expanders, with the bushings,
  conduits, Atlants and diagnostics branching off.
- **The Cryo-Distillation Tower pipes its jars**: from the riser on its head a pipe runs over to every Cryo-Source Jar standing right
  against the plinth (on any side) and drops into the jar's vent. The guide now says plainly that jars must stand against the tower.
- **Network pipes dock onto Cryo-Source Jars** (and the Creative Source Jar) with a brass socket, on the sides and on the cap.
- **The copper golems step aside**: when a jar, a tower or a pipe stands where a golem of the tower or a jar would be, the golem,
  its bracket and its valve move to the first free side.
- The flask of the Cryo-Source Jar and the glass of the tower's column no longer flicker (they lay in the same planes as the frame
  rings).
- 108 game tests.

## 2.0.0 (26.1.2) - Golem Logix on Minecraft 26.1.2

The main line of Golem Logix now runs on Minecraft 26.1.2 and NeoForge 26.1.2 (Java 25). The 1.21.1 version stays in the branch
`mc-1.21.1` for critical fixes; jars are named after the game version (`golem_logix-26.1.2-2.0.0.jar`).

- **Copper golems are the game's own.** Copper Age Backport is no longer needed or mentioned: the anvil ritual and the Dispel take
  the vanilla copper golem, the Punch Card Catalog the vanilla copper golem statues, and the golem puppets on the machines wear the
  game's copper golem textures. The warning about a game without copper golems is gone with it.
- Everything of 2.0.0 for 1.21.1 is here too: the Cryo-Distillation Tower's window with four Compressed Co-Processor slots and the
  mounted platforms of the tower and the Cryo-Source Jar.
- Integrations: JEI 29, Jade, Curios 15 and Neo Vitae. Ars Nouveau and Create have no 26.1.2 builds yet: their recipes and
  integrations stay in the mod and wake up once they are ported. Without Ars Nouveau, Source comes from the Cryo-Distillation Tower.
- **Worlds from 1.21.1**: the disk contents move to the new save file (`data/golem_logix/disks.dat`) on the first load.
- **Data packs**: recipe ingredients use the 26.1 format (an item id, a `#tag` or a list of ids instead of `{"item": ...}`);
  `golem_logix:saturator` and `golem_logix:anvil_crushing` recipes written for 1.21.1 need the same change.
- The JEI anvil page draws the golem pressed down under the anvil (26.1 draws entities in GUIs into their own picture).
- The empty Curios Chronometer slot shows the outline of our Chronometer instead of a pocket watch.
- 107 game tests, all passing with and without JEI, Jade, Curios and Neo Vitae.

## 2.0.0 (1.21.1) - The tower window; the last big release for 1.21.1

From 2.0.0 the main line of Golem Logix is Minecraft 26.1.2 (see its own changelog in the main branch). This 1.21.1 build stays
for critical fixes only; jars are now named after the game version (`golem_logix-1.21.1-2.0.0.jar`).

- **The Cryo-Distillation Tower has a window** (right-click with an empty hand): the blood tank, the pace (mB of blood and Source a
  second), what it is doing (distilling, no blood, no jar with room). A column of **four slots for Compressed Co-Processors**: each
  one distils 20 mB more a second (config `distillCoprocessorBonus`), so four make the tower five times faster for a hungry
  network. They drop when the tower is broken.
- **The golems' platforms are mounted**: on the tower and the Cryo-Source Jar the little platform reaches the frame, is bolted to it
  with a brass bracket and rests on two brass struts down to the plinth.

## 1.1.9 - Cryo-Distillation: Source from blood

Source without Ars Nouveau (for packs and versions where it is not there), with Neo Vitae. Ars Nouveau jars keep working: both feed
the same network.

- **Cryo-Distillation Tower** (three blocks high, placed as one): pour **Essentia Vitae** into any of its blocks (pipes from an Ara
  Vitae, our buses, buckets; it only takes blood and never gives it back). It literally freezes the living warmth and chaos out of
  the blood: 20 mB a second become 20 Source, poured into the jars touching it. A coil inside glows from blood red to ice cyan,
  frost breathes from the louvres, a copper golem turns the valve.
- **Cryo-Source Jar** (two blocks high): holds 10 000 Source and feeds the network, the Saturator, the Forge Hammer and the
  Chronometer like an Ars Nouveau jar; a comparator reads its level, a click shows it.
- Both are crafted only with Neo Vitae installed (the tower needs a Tabula Rasa from the Ara Vitae); with Neo Vitae the network
  needs Source even without Ars Nouveau. The blood is the fluid tag `golem_logix:cryo_distillable` (a modpack can add another
  mod's blood); the rate, Source per mB and the jar size are in the config.
- A new guide entry (Cryo-Distillation), JEI info pages; 2 new game tests (108 in all), `-Pvitae` runs them with Neo Vitae.

## 1.1.8 - The foreman comes back

- **The atlant-headed foreman shows up again on a big speed-up.** In the Cryo-Calculator and the Cryo-Mainframe he was called only
  while the order was still running, and the cycle that finished it ended the speed-up in the same tick: with enough co-processors an
  order is over in one or two cycles, so he never came. An order the co-processors sped up now calls him even when it is over at once.
- **He stays at least 3 seconds** once called, and the snowman crew keeps working while he is there, so he no longer flickers in and
  out on short orders.
- 1 new game test (106 in all); the mainframe test checks him too.

## 1.1.7 - The anvil ritual in JEI, animated

- **The anvil ritual page in JEI is now a little scene** (like Flux Networks' in-world crafting): the anvil hangs above the golem's
  model, an arrow points down at it, the anvil falls, the golem flinches red and flattens with a burst of sparks, and its plate
  lights up under an "=" below. An arrow to the left of the golem points at how battered it must be, in hearts with the HP below
  (½ – 2 hearts, "1-4 HP" for the iron and the copper golem). The Wither's ritual keeps its condition as text.

## 1.1.6 - Fuzzy mode and the Fuzzy Card

Like RS's fuzzy mode and AE2's substitutions and Fuzzy Card, with one rule for the whole mod: a fuzzy slot takes the same item with
any components (damage, enchantments, a name), or any item of a tag chosen on it; the exact item is still taken first.

- **Pattern Encoder: fuzzy mode** (the new **≈** button). A crafting table pattern then takes in each cell what its recipe accepts
  there (any planks for a crafting table), so the recipe always still works; a machine pattern's input takes any components, and a
  **middle-click** (or Ctrl+click) on it goes through the item's tags (`#c:glass_blocks`: any glass for "glass"). Slots show ≈ or #,
  the tooltip says what they take; the punch card's tooltip shows the mode and the tags. Patterns written before stay exact.
- **Autocrafting uses it**: the planner counts the substitutes in storage and in leftovers, crafts the encoded item (or a substitute
  with a pattern) when they run out, and the job sends the very items it took to the machine or the crafting grid.
- **Fuzzy Card** (a new upgrade; glass, copper, a punch card and a Copper Matrix): in the import and export buses and the Interface
  the filters match fuzzily; a middle-click on a filter chooses its tag. The export bus and the Interface take the exact item first,
  then whatever matches; the export bus and the Interface got a 7th upgrade slot for it.
- 4 new game tests (105 in all): birch planks for a crafting table encoded with oak, red glass into a machine for "glass", the card
  on both buses (and nothing without it), the Interface keeping blue glass for "glass".

## 1.1.5 - Progression fixes

A review of the mod's progression (what opens when, and from which paths) found three things:

- **The Create assembly line needs the End now.** It made Compressed Co-Processors (bus speed upgrades, calculator upgrades, the
  Cryo-Mainframe) available in the Nether (the Deployer needs brass), while the Saturator that makes them is an End machine (purpur,
  End rods). A Deployer step with a **popped chorus fruit** keeps them after the End; the line still keeps the Saturator free.
- **The book no longer says to build the Saturator "as early as possible"**: it needs purpur and End rods. Until then plates come
  from the anvil, with Ars Nouveau also the Dispel, with Create the mixer.
- **No copper golem, no silent dead end.** Copper Age Backport is optional, but every way to the first Copper Matrix needs a copper
  golem (the Saturator needs a matrix itself, Create's mixer a running network). If the game has no copper golem and no recipe for
  the matrix, every player who joins is told what to install; the book says it too.
- 1 new game test (101 in all).

## 1.1.4 - Curios and a hotkey for the Chronometer, data-driven rituals, a Create assembly line

### Portable Chronometer

- **Curios integration**: with Curios installed players get a **Chronometer** slot (its own icon); a Chronometer worn there works
  like one in the inventory (charge, Resonator, range).
- **Ctrl+E** (rebindable, "Golem Logix" in the controls) opens the Chronometer without taking it in hand: the one in a hand, in the
  Curios slot or anywhere in the inventory. Its inventory slot stays locked while the window is open, wherever it is.

### For modpacks

- **Copper Age Backport is optional** (recommended for new players). Any mod's copper golem works: the entity tag
  `golem_logix:copper_golems`, or any mob with "copper_golem" in its id; the Punch Card Catalog's statues have the block tag
  `golem_logix:copper_golem_statues`.
- **The rituals are recipes now**: `golem_logix:saturator` (the Mana Saturator and forging by hand) and
  `golem_logix:anvil_crushing` (the anvil on a battered golem), changeable with data packs or KubeJS; JEI shows what the recipes
  say. See README, "For modpacks".

### Recipes

- **Create: a Co-Processor assembly line** - a Cooling Co-Processor on a belt passes a Spout (250 mB of Liquid Cryo-Source), a
  Deployer (an iron sheet) and a Press, three times round; nine of ten come out as Compressed Co-Processors, the rest as scraps.
  About as dear as the Saturator (Source plus iron) but it keeps the Saturator free; plates stay the Saturator's job.
- **Ars Nouveau: Blue Ice imbuement** - the Imbuement Chamber charges a Blue Ice block (three amethyst shards or quartz on the
  pedestals, 1000 Source) into two Cryo-Substrates: dearer than the Saturator, but it needs no golem and no machine.
- **Forge Hammer**: the stick in the middle is now an iron plate (a Flattened Iron Core or any iron sheet, tag
  `golem_logix:iron_plates`).

### Reliability and server load

- **Fixed: a possible crash in single player.** The snowmen in the pipes picked their cargo by reading the server's disk storage
  from the render thread while the server wrote it. The Atlas Core now sends a few samples of the network's contents with its
  update, and nothing reads the disks off the server thread.
- **Idle buses sleep**: a bus whose last operation moved nothing waits longer and longer (up to a second); a change next to it, a
  new filter or upgrade, or (for export buses) anything entering the network wakes it at once.
- **Buses and periscopes keep their target's handlers** (NeoForge capability caches) instead of looking them up on every operation.
- **A copied disk** (same id, e.g. a creative middle-click) is no longer counted twice: the network mounts the first one only.
- 5 new game tests (100 in all), also run without Copper Age Backport (`-PnoBackport`).

## 1.1.3 - Telegraph fixes

- **The Write slot takes a whole stack** of Aetherial Linkages (up to 16) and writes them all at once, so a growing base needs no
  card shuffling. Blank cards clicked onto written ones join them instead of swapping places with them; the window counts the
  written cards.
- **Shift-click sorts linkage cards**: blank cards go to Write, a written card goes to Memory. Before, a card brought from the base
  could be shift-clicked into the outpost's Write slot and rewritten by accident.
- **Fixed: the operator struck past the key.** The key stood under the golem's other side with the knob away from the hand. It is
  now a straight key in front of the right hand: the lever runs from the pivot towards the operator, and the hand comes down right on
  the knob. When the telegraph is idle the hand hangs beside the key.
- 1 new game test (95 in all): a stack is written, blank cards join written ones, shift-click never rewrites a written card.

## 1.1.2 - Cryo-Source Telegraph, a lighter server

### Cryo-Source Telegraph

- **A remote relay for outposts**: a rusty copper base 2x2 with a mast three blocks high (one item places it all, facing you). Two
  linked telegraphs join their networks, so an outpost far from the base runs on the base's Atlas Core: terminals, buses and
  cabinets at the outpost work as if they were next to the core. A telegraph carries 64 channels and takes none itself.
- **Linking with a card**: put an **Aetherial Linkage** into the **Write** slot of the base telegraph (the card records it), then into
  the **Memory** slot of a distant one. Write and Memory exclude each other: while one holds a card the other is locked and crossed out.
  The slots are labelled, an empty slot explains itself on hover, and the window shows the link, the coordinates, how many outposts
  are linked to this telegraph and whether the message goes through.
- **A big RESET button** erases the card in Memory and gives the telegraph a new seal: every card written for it stops working.
- **Range like the Portable Chronometer's**: 200 blocks without a card; the **Aether Resonance Core** reaches the whole dimension;
  the **Void-Glass Prism** reaches any dimension (a secret recipe: it opens with the other secrets and has its own secret page).
  The better card of the two ends counts. Both telegraphs must be loaded.
- **Upkeep**: every working link costs the Atlas Core 2 Source a second (config `telegraphSourcePerSecond`).
- **Animated, on the client only**: the Source strikes the violet crystal on the mast (it flashes and hums), the golem operator keys
  "GOLEM" in Morse, the desk lamp lights with every press, a blue pulse runs up the mast and the dish sweeps the sky.
- Guide book entry (with the range table), JEI recipes, both languages. 2 new game tests: an outpost works through a link, and
  a Nether outpost works on an overworld core with the prism (and is out of range without it).

### Server performance

- **The network is no longer walked every 8 ticks.** It is rebuilt only when a node or a peripheral next to it changes (a placed or
  broken pipe, device, Source jar, chest in front of a periscope), with a safety rescan every 5 seconds.
- **Bus order is cached**: buses sorted themselves by priority every tick (quadratic in the number of buses).
- **The Atlas Core** uses the cached network instead of walking it every second, and sends its look to clients only when it changes.
- **The Card Catalog** compared all 1728 slots every tick; now only after its contents change.
- **The pattern index** is rebuilt only when a pattern is added or removed, and only the drive cabinets whose disks changed are marked
  for saving.
- **Cryo Calculators** switch their lights without neighbour updates.
- All animations (snowmen, golems, reels, screens, the telegraph) run on the client; the server sends at most one "active" flag a
  second per machine.
- 1 new game test: the network follows a Source jar and a chest that are placed and broken next to it.

### Guide book

- **New entry "Pipe Plugs"**: how to keep two lines apart, when to plug a pipe, and that a plug takes no channel.

## 1.1.1 - AE2-style channels, Source Gems in the Saturator

### Channels rewritten after Applied Energistics 2

- **New channel assignment** (`system/ChannelCalculation`), the way AE2 hands out channels: a walk from the controller (the Atlas
  Core with its conduits) gives every device the shortest route; dense carriers go first (dense pipes, Cable Bushings, Channel
  Expanders), then basic pipes, then devices; a device gets a channel only if the network and every block on its route still have
  room. An independent implementation for this mod: no AE2 code is included (see README, "Credits and license").
- **A device carries as much as a basic pipe** (16, its own channel included), as AE2 devices carry as much as a normal cable.
  Config `deviceChannels` (array section). Long rows of devices need a dense pipe along them.
- **Fixed: channels crossed the array.** Devices behind a corner bushing were routed through the central bushing and the expanders,
  so their lines showed foreign channels and could fill up. Now each bushing and each expander counts only its own devices.
- **Fixed: a client network in the server's cache.** The pipe renderer's network (walked over the client's copy of the world) could
  land in the cache shared with the server in single player, and for a few ticks buses and terminals worked on client block entities;
  both threads also wrote into one map. The server and the client now keep separate caches per level.
- **Fixed: two cores.** Every core believed it ran the network. Now the same core is chosen from every device (a complete array
  before a tower, then the lowest position); the other one is idle and says so.
- **The network follows the world at once.** Placing, breaking or replacing a node makes the remembered networks stale in the same
  tick (as an AE2 grid repaths), and at the end of the tick the networks around get new channels and lights: devices cut off from the
  core go dark immediately instead of glowing forever.
- **Jade tooltips like AE2's**, with the numbers from the server's network: "Device Online", "Device Missing Channel" (with the full
  block that stopped it), "Device Offline" (no core or no Source), "X of Y Channels" on pipes and on devices that carry others, the
  line and the whole network on a bushing, the exit on an expander. Before, the tooltip walked the network on the client.
- 5 new game tests (90 in all): devices carry like basic pipes, no transit through the array, dense runs first, one core runs the
  network, the network follows changes. `lineLimit` and `pipeLimit` use combs of terminals along dense pipes.

### Mana Saturator makes Source Gems (Ars Nouveau)

- The assembled Saturator runs the **Imbuement Chamber's Source Gem recipes** (amethyst shard, amethyst block, lapis; read from the
  game's recipes, so modpack changes apply): **twice as fast** as the chamber (2.5 s per gem, 5 s per Source Gem block without
  coolers) for **a third more Source** (665 instead of 500, 2660 instead of 2000). Coolers on the roof speed it up as usual; buses and
  Pattern Providers feed it like the plates. JEI shows them in the Saturator category, the book has an entry for them.
- The Saturator pulls Source faster (150 per 5 ticks instead of 100), enough for a Source Gem block every 5 seconds.

### Cryo-Mainframe

- The copper golems no longer walk into the calculators: the second shelf's golem polished the back wall and sorted cards right
  inside the row of calculators, and two work spots were too close to them.

## 1.0.1 - Golem Interface and a cosmetic pass

### Liquid Cryo-Source, fluid autocrafting, Ars Nouveau and Create (later in 1.0.1)

- **Liquid Cryo-Source**, the network's own fluid. It is never stored: the network makes it from its Source (1 mB for 1 Source,
  `cryoSourceCost` in the common config) the moment automation pumps it out. Disks reject it, terminals do not list it, and it has
  no bucket: only an **Export Bus**, a **Pattern Provider** or a **Golem Interface** can pump it out. Leftovers are not returned.
- **Fluids in patterns and filters.** A fluid in a ghost slot is a fluid with an amount in mB: JEI "+" carries fluid ingredients of
  machine recipes into the encoder, JEI drag puts fluids into filters and stock slots (Liquid Cryo-Source also by clicking with a
  Source Jar), a click changes a fluid slot by 250 mB. The Pattern Provider pours the fluids into the same machine side as the items,
  only when the machine takes everything; the planner counts fluids in mB and Liquid Cryo-Source by the Source available.
- **The Dispel method (Ars Nouveau).** Your first plate made on an anvil (the falling anvil or the Forge Hammer) opens it (advancement
  "A Mind in the Metal" and a new book entry): a Dispel cast at a battered golem turns it into a **raw mind** (iron, copper, snow).
  On an Enchanting Apparatus a raw mind and six ingots (or snow blocks) give **two plates** for 1000 Source: better than the anvil,
  dearer than the Saturator.
- **Create.** A Mechanical Mixer turns a block (copper, iron, packed ice) and 250 mB of Liquid Cryo-Source in a Basin into a **torn
  mind**; a Mechanical Press turns it into a plate. Both steps run as autocrafting. Book entry shown with Create installed.
- New book entries with an in-game illustration; 7 new game tests (85 in all).

### Anvil, craft planner and polish (later in 1.0.1)

- **Mana Saturator before assembly is a magic anvil** (mid-game step; the 3x3x2 machine is its upgrade): a slate plinth with a rune
  line, a narrow bronze waist with a glowing rune belt, a wide steel body with a long horn and a heel. Right-click puts an iron
  block, a copper block or packed ice on it - only these three plates can be forged by hand - and the new **Forge Hammer**
  (left-click the anvil) forges it: 4 strikes give one plate (the machine gives two); right-click with an empty hand takes it.
- **Forge Hammer** (copper ingots, iron block, packed ice, sticks): a frost-iron hammer in copper bands with a golem mask. It runs on
  its own Source charge (4000, 100 per strike) and is charged like the Portable Chronometer - right-click a Source jar; it never
  drains jars by itself. It does not break the anvil. Guide book article.
- **Craft planner in the order window** (like AE2 / RS): while you type the amount the server plans the order and the window lists
  what is taken from the network, what will be crafted and what is missing (red, first). An order with missing resources cannot be
  started; a failed start (no free calculator, no power) shows the reason in the window instead of the chat.
- **JEI search sync is a terminal setting**: a "JEI" button next to the terminal cycles off / terminal → JEI / both ways (saved in
  the client config).
- **Pipe runners** no longer blink: the route is continuous (the runner is exactly at the block border when the next pipe takes
  over), time is computed without float rounding in old worlds, the cargo handed over is the one carried. Lonely pipes walk from
  outlet to outlet through the middle. Cargo in basic pipes stays inside the glass.
- **Warehouse docks** at pipe dead ends have their own roller-shutter gate with a hazard stripe and a lamp; ordinary dead ends get a
  redrawn plug - a clean brass flange with eight bolts, a dark stepped boss with a cryo sight glass, a small gauge and icicles.
  A lonely pipe between two devices no longer gets a plug over a device connection.
- **Minimum animation time** for the Cryo Calculator and Cryo-Mainframe now really works: instant orders keep the "working" state
  and the item for at least 2 seconds on all clients (the server holds it for display only; crafting speed is unchanged).
- **Mainframe copper golems are busy when idle**: the engineer wipes the door glass, oils the calculators, sweeps frost and reads
  the shift log; the operator polishes the matrix, sorts punch cards, winds a chronometer and stretches; the roof golem taps the
  gauge and polishes the valve wheel. They walk smoothly between jobs instead of popping into place.
### Punch Card Catalog, Schematic Concentrator and a design pass (later in 1.0.1)

- **New multiblock: Punch Card Catalog.** A 3 x 2 x 2 filing cabinet - the Catalog at the bottom middle of the front, five
  bookshelves around it, six copper blocks behind (any oxidation, waxed too) - with a copper block and a **copper golem statue** at
  each side. On assembly the statues come alive: two big copper golems (with the statues' oxidation) grow into the cabinet's sides,
  hold the roof corners and carry punch cards. It stores punch cards with **crafting-table recipes** (the calculators carry them out
  themselves), so they no longer need rows of Pattern Providers. Capacity comes from ordinary **Pattern Providers** put into its
  slot under the Redstone Module slot: 27 places each, up to a stack (64 → 1728 cards). Places without providers are locked;
  providers whose places hold cards cannot be taken out. A scrolling grid with a search by result; a Redstone Module switches the
  catalog's patterns on and off. While the window is open the drawers slide out showing the cards, the letter drums on the roof
  flip and steam pours from the chimney. Breaking any part returns every block as it was. One channel, recipe, Jade tooltip,
  guide book article with a materials checklist and a ghost blueprint. Config: catalogSlotsPerProvider.
- **New block: Cryo Schematic Concentrator** (like the RS autocrafting manager / AE2 pattern access terminal): every Pattern
  Provider of the network and every Catalog's places in one scrolling window, grouped - crafting-table cards together, the rest by
  the machine each provider feeds (block icon and name), and "No machine" for providers with machine cards but nothing to feed.
  Cards can be taken out and put in right there; Shift+click sends a card to the first free slot of the right kind; search by
  result. A rusty cube with a round holographic screen: rings turn on it, and while the window is open holographic cards fan out.
- **Pattern Provider: output side.** A button picks where it feeds: all sides (default, as before) or a single side - handy when
  machines stand side by side. The arrow on the faces now points at that side; a sun with rays means all sides.
- **Eternal Frost Resonator redesign** to match the rest of the network: a rusty copper body in a brass frame with a big turquoise
  dial, a glass chamber with a swirling snow vortex that rises into a chimney, frosted white pipes and icicles. It faces you.
- **Cryo-Mainframe atlants** now really stick out of the cabinet: their torsos come out of its sides, the outer arm wraps around
  the front corner, the inner one rests on the roof crest, frosted pipes curl out of copper housings at their feet. **More golems:**
  a copper golem on the roof turns the valve wheel, copper archivists walk the shelves bringing parts to the snowmen.
- **Pattern Encoder animation:** its digits change now and then, and the paper moves like in a typewriter.
- **Portable Chronometer stays put while its window is open:** its inventory slot is locked (turquoise frame) - clicks,
  Shift+click, Q and swapping it out with a hotbar key or F are ignored, so the window no longer closes unexpectedly.
- **Mana Saturator is faster:** 5 s per ritual (+40% per cooler, under 2 s with five). Blanks queue on the left deck (up to four of
  one kind) and the two carrier golems work independently - one takes the plates away while the other already brings the next
  blank, so the smith hardly waits.
### Cryo-Mainframe, channel fixes and snowmen (later in 1.0.1)

- **New multiblock: Cryo-Mainframe** (late mid-game). A 3 x 2 x 2 cabinet - the Mainframe at the bottom middle of the front, five
  glass blocks around it, six Atlas Casings behind - held at both sides by two atlants. Up to 12 Cryo Calculators go inside: each
  one gives **2 independent cores** (24 parallel orders), each Compressed Co-processor (up to six) **counts twice** and speeds up
  every core (1 + 8×N steps per cycle). The whole cabinet uses **one channel**; a pipe can attach to any part. The glass doors swing
  open while anyone has its window open; inside a turquoise matrix glows, the calculators stand on two shelves and snowman crews
  build what the cores make. A valve wheel on top turns while it works. Recipe, Jade tooltip, guide book article; the Recipe
  Monitor lists the cores as separate rows (#1, #2...). Multipliers are in the config.
- **Cryo-Mainframe atlants are built in:** when the cabinet assembles, the atlants become part of the multiblock like the
  Saturator's blocks: they step onto a shared plinth, hold a brass cornice spanning the whole cabinet with their raised arms, are
  strapped to its sides and still follow you with their heads. Breaking any part takes it apart again (a broken atlant drops
  whole). The guide book page has a materials checklist and a ghost blueprint, like the Saturator.
- **Drive Bay glass doors open** while anyone has its window open: the showcase door swings out on its left hinges, the narrow
  gauge-panel door on its right ones. (The bay model is now drawn in the cutout layer; the glass is drawn by its renderer.)
- **Channels:** devices beyond a line's capacity no longer look (or act) active - only the ones that got a channel light up. A basic
  pipe from a bushing now really limits the line to 16. **Channel Expanders** also act as exits: 64 channels out of their outer face
  (128 for the quantum one).
- **Pipe Plug** (copper ingot + snowball → 4): right-click a pipe side to close it, so neighbouring pipes do not join and channels do
  not merge; click again to take the plug back. The plug is drawn as a brass cap on that side.
- **Jade** shows channels on every pipe, expander and channel-using device (used/maximum, no core, no power, no free channel).
- **Eternal Frost Resonator** visibly connects to pipes.
- **JEI:** the search in terminals and JEI's search box follow each other; items and fluids can be dragged from JEI into filter,
  "keep in stock" and encoder slots without owning them (a fluid becomes its filled bucket).
- **Golem Interface:** a gear under every "keep in stock" slot (or a click on the slot with an empty hand) opens a settings window:
  amount in items or mB (type it, "16B" means 16 buckets), quick buttons -64…+64 or -10B…+10B, presets, fluid/item mode, Clear.
  The mouse wheel and empty-hand clicks no longer change or empty the slots. The "Accepted into the network" row takes items by hand
  (and by Shift+click from the inventory) - they go straight into the network.
- **Pattern Encoder** keeps its blank cards; put an encoded card into the output slot to edit the recipe and rewrite it in place;
  Shift+right-click with an encoded card in hand erases it. Encoded cards show their result while Shift is held (like AE2 patterns).
- **Upgrade slots** show translucent projections of the upgrades they accept.
- **Mana Saturator:** the blank appears on the left rear deck and a small copper golem carries it to the anvil; when the smith is
  done a second copper golem carries the plates to the right deck, where they are taken from. Rituals are a bit slower (base ~6 s,
  +37% per cooler) so the animations play out. A lamp-holding copper golem walks on its roof too.
- **Cryo Calculator:** the ice hills are replaced by a crew of snowmen of different sizes that toss ice parts into the hologram of
  the item; idle, they look around, hop, wave and doze. When co-processors actually speed the job up, a foreman with a black atlant
  head appears and urges them on.
- **Snowmen hold their boxes** with their stick arms (pipe runners too).
- **Recipe Monitor** roof: a ribbed steel deck with a brass rim and a rune circle instead of a plank-like brass plate.
- Fixed: the settings and crafting-order windows were blurred along with the world behind them.

- **New block: Golem Interface** (like the AE2/RS interface). One network channel for both directions:
  - *Keep in stock*: nine ghost slots with amounts (drop a stack to set item and amount, left/right click +-1). The interface takes
    what is missing from the network and returns the excess; hoppers, pipes of other mods and machines take the stock from any side.
  - *Intake*: anything inserted from any side goes into the network, crafting jobs that wait for it first. Intake cannot be
    pulled back out, so a hopper under the interface only ever gets the stock.
  - Upgrades like the export bus: up to four Compressed Co-Processors (faster, more per move), an Autocraft Module (orders stock
    the network lacks) and a Redstone Module.
  - Looks: a copper-and-brass cube with an intake and network socket on all six sides, filing drawers, live gauges, runes and
    frost. Flat metronomes in relief on the four side faces; while it works the intake turbines spin and the metronome pendulums
    swing, faster with co-processors.
  - Recipe: copper ingots, hoppers, an import bus, an export bus and a Flattened Copper Matrix. Guide book article in "Buses".
- **Punch cards:** blank cards stack to 64; an encoded card stacks to 1.
- **Golem Interface takes fluids** from any side (pipes, buckets): a 16-bucket intake tank that empties into the network.
- **Golem Interface keeps fluids in stock:** a bucket in a "keep in stock" slot means the fluid itself (one bucket = 1000 mB,
  up to 64 buckets per slot); pipes drain it from any side. A switch under each slot flips it between fluid and item mode
  (keep the buckets themselves).
- **Mana Saturator with roof coolers no longer runs dry:** Source is pulled twice as often and scales with the coolers (up to
  120 Source per tick with five); when the network has less than asked, it takes what there is instead of nothing.
- **Dense pipe at a bus or device:** the end is closed with a solid octagonal brass flange; the earlier washer with a hole and
  rotated corner tiles left gaps.
- **Living machines:** every gear on every machine texture turns, fans spin, amber screens count, glowing pipe windows blink in
  random order. Animated textures now declare their frame size, which fixes the squashed, too-fast animation on the back of the
  Drive Bay and the flicker on its left wall.
- **Drive Bay:** cassettes are big (reels fill the window) and sit forward on the shelves; the middle partition has a doorway in
  every row with brass saloon doors that swing open for the archivist golems. The see-through gap at the right edge is closed.
- **Mana Saturator:** the pedestal has a rune column, brass collars, four frosty cryo tubes and a rune ring on its base; on the back
  the gears and fan turn, the amber screen counts and the pipe windows on the right blink.
- **Crafting Terminal:** the side shows a saw cutting a board (sawdust falls) and a swinging hammer; on top a flat copper golem carries
  blocks between the cells of the 3x3 work plate.
- **Atlas Array:** atlant heads turn to follow the nearest player; one violet glyph per face of the formed array wanders over its
  casing; a blue light runs along each conduit and fills the line.
- **Recipe Monitor:** the vortex sits exactly in the porthole; side panels have blinking signal lights; the crystal on the roof is
  replaced by a small copper golem holding a lamp: violet when idle (and it strolls about the roof), blinking green while crafting,
  steady red if a job is stuck.
- **Bus at a dense pipe:** the dense pipe now ends in a brass washer around the bus's mini tube instead of a wide hollow sleeve.
- **Cryo-Calculator window:** the missing "steps per cycle" text is back and the job contents stay inside their frame.
- **Compact buses.** Import, export and periscope buses fit in half a block: a 6.4-unit body against the container with the working
  head in front. Side pipes leave from the middle of the body, the back pipe from its rear face; the selection box follows the model.
- **Buses and pipes are steps.** Their collision stops at half a block, so you walk onto them without jumping (the selection box is
  unchanged).
- **Runes glow.** Runes and glowing inlays on every machine get a soft light of their own: invisible in daylight, gently lit at night.
  More rune shapes (30 instead of 18) and each place on a texture picks its own glyph. The Atlas casing, atlants, cryo panels, the
  resonator and brass plates got engraved runes.
- **Gauges move.** Every pressure gauge needle sways smoothly (interpolated animation); each device keeps its own tempo: the
  Saturator forge breathes fast, the Recipe Monitor at a medium pace, the Drive Bay slowly.
- **Mana Saturator:** the liquid in the Source columns is solid and smooth (no more square tiles); the network port on the front is
  smaller, so the golem window and gauges of the crate stay visible; the anvil under the smith has a real anvil shape (foot, waist,
  face, horn and heel) in cold bluish steel with frost and icicles.
- **Guide book:** category tabs are bookmarks tucked under the cover and always fit between the brass corners; the corners are drawn
  over the content, and the search field no longer overlaps them.
- **Item icons redrawn in 32x32:** cassettes in perspective with tape reels, fluid capsules with a meniscus and bubbles, the punch
  card, the three flattened plates in isometry, the Wither plasma, the occult matrix and the guide book.

## 1.0.0 - first release

### Second playtest round (October 2026)

- **Multiplayer fixed and tested on a dedicated server.** Joining a server timed out: on join the client rebuilds the cache of every
  block state, and each of the 16,384 pipe states assembled its shape from boxes on every call. Pipe shapes are now precomputed
  (64 combinations), so joining works again and worlds load faster. A dedicated-server run with Ars Nouveau, JEI and Jade went through
  terminals, autocrafting with the "order ready" toast, the Recipe Monitor, JEI precraft, the Chronometer, bus upgrades, the secret
  state and the Mana Saturator with no errors on either side.
- **Pipes up close:** the octagonal brass rings and sleeves are closed now. Corner plates sit exactly on the chamfer and have front
  faces, so the rings no longer fall apart into loose planks with "Y" joints (most visible where dense pipes meet buses). The
  basic-to-dense joint no longer flickers: the dense side draws only the reducer washer, sized so nothing shares a plane.
- **Portable Chronometer** looks like a device now (not a flask): a brass handheld with a winding crown and a green screen. The Wither
  animation moved from the window onto the item itself, in the hotbar, the inventory and the hand: it charges, fires a skull at
  you, and the glass flashes and cracks. The window is the crafting terminal layout with a violet Source gauge. The item no longer
  dips in your hand every time its charge changes.
- **Cryo-Calculator** takes up to four Compressed Co-Processors in its upgrade column, +4 steps per cycle each (twice an adjacent
  co-processor; up to 29 steps per cycle with six around it). Its window shows the speed with small icons; "Abort" is hidden while
  idle.
- **Guide book:** the secret articles moved to their own section, **"Secret Knowledge"**, whose tab appears after the first trial.
  Tabs with unread articles show a pulsing marker.


**Machines**
- **Bus upgrades.** Import and export buses have six upgrade slots: up to four **Compressed Co-Processors** (speed: up to 8x per move,
  down to every tick), an **Autocraft Module** (export bus orders what the network lacks and delivers it when ready) and a **Redstone
  Module**. The periscope, pattern provider and cryo calculator take a Redstone Module too; the Mana Saturator takes it by right-click.
  Modes as in AE2/RS: ignore, with signal, without signal, one action per pulse. A Compressed Co-Processor is made by squeezing a
  Cooling Co-Processor in the Mana Saturator.
- **Pattern Provider waiting mode**: the next batch of ingredients is loaded only after the result of the previous one came back.
- **Recipe Monitor** - a new brass cabinet with a swirling portal: punch cards orbit inside for every running job; its window lists every
  calculator of the network with targets, progress, the current step, steps left, awaited machine outputs and an Abort button
  (JEI R/U work on its items).
- **"Order ready" notification** with a chime for whoever ordered the craft (terminal, precraft).
- **Precraft**: Ctrl + JEI "+" in a crafting terminal or the Chronometer orders all missing craftable ingredients as one job.
- Buses never shuffle items in a circle: a bus does not put items back into the container it works with, even when a periscope links it
  (this also stopped the endless injector clicking). The export bus tops up existing stacks first.

**Mana Saturator**
- A small iron golem now forges the blank on the anvil with five blows per ritual (and offers you a poppy when there is nothing to do).
- Five roof vents take **Cooling Co-Processors** from above (radiator with a fan); each adds +40% speed, all five make the ritual 3x faster.
- Network connectors on every side except the roof: front, back, both sides and bottom.

**Cryo-Calculator and co-processor**
- While working, a miniature of the current step's output floats and spins above the calculator, the ice hills on its roof rise and sink
  in random order and turquoise "matrix rain" runs down its side panels; everything spins up and down smoothly.
- The Cooling Co-Processor's fins pump like a flywheel while its calculator works, with a smooth start and run-down.

**Terminals and the Chronometer**
- Terminal windows can be stretched vertically (normal / tall / full screen), remembered for all terminals.
- JEI R and U work on items and fluids in the terminal list; JEI no longer covers the side buttons and upgrade columns.
- The Portable Chronometer opens a crafting terminal by default and runs on its own Source charge (charge it from a Source jar); a green
  screen beside the grid shows a flat Wither trying to shoot a skull into the glass.
- **Eternal Frost Resonator** reworked: it sends Source through the aether to the network's chronometers (they never need charging), but
  no longer powers the network and no longer fills Ars Nouveau jars. New recipe with a clock.

**Secret recipe**
- The Wither plasma and the Interdimensional Occult Matrix are hidden in the book and in JEI until two trials are done, in any order:
  defeat the Wither and try to open a Chronometer in another dimension. Each trial grants "Secret knowledge obtained" and a book page
  with the other trial; both reveal the full recipe.

**Visuals**
- Pipes glow softly while the network is powered (no block light, mobs still spawn); a brass reducer washer closes the gap where a
  basic pipe meets a dense one.
- Fixed: the Atlas Array's crate-carrying golems walked off the top of the array.
- Fixed: parts of models above or beside their block (calculator hills, monitor crystal and gauges, core crystal, cabinet item, pipe
  flanges) sampled neighbouring textures.

**Guide book**
- New articles: secret knowledge, bus upgrades, redstone, Recipe Monitor; new pages on roof cooling, window size, precraft, waiting mode,
  the calculator animation and Chronometer charge. Config and "system" remarks removed.
- Table cells wrap inside their columns (long cells used to be cut off), bold text no longer spills over line breaks, no page ends with a
  stray line; a layout audit checks this for both languages.

**Fixes found while testing**
- JEI integration failed to load when the plugin touched mod items too early (now created lazily).
- Calculator and Recipe Monitor block updates were ignored by the client (floating model, cards and status did not update).

### Storage and network
- Atlas Array multiblock (3x3x4), channel lines through cable bushings, channel expanders, Source power with Ars Nouveau (optional).
- **Drive Cabinet is now a 2x2 multiblock with 10 cassette slots** (it was a single block with 6). One item places all four parts like a
  door; any part opens the window, breaks the whole cabinet and connects to the network; the cabinet costs one channel.
- Item and fluid disks (1k-256k) stored server-side; bucket pouring in terminals; priorities for cabinets, buses and periscopes.
- Fixed: disks in a cabinet (and filters in buses/pattern providers) no longer shift to the first slots after a world reload.

### Mana Saturator is now a 3x3x2 multiblock
- The head (the old Saturator block) is a compact press on its own; build an **End Rod** (the base of the press) above a **Dense Frost Pipe**
  (the central crate) under it, and fifteen **Atlas Casings** around, and the blocks turn into one machine by themselves: two glass
  columns that fill with Source, an anvil with a golem smith, a violet crystal. Break any part and everything goes back to ordinary
  blocks. Clicking any part works as clicking the head.
- Source comes from the network through any connector (if the network has a core) or from jars next to the machine.
- The guide book lists the materials and projects ghost blocks of the machine (`Y` / `N`); the ghost follows your facing.

### Terminals
- The list now shows **items and fluids together** (default). A fluid counts in buckets: 1000 mB is one "item", with a droplet
  marker. Click a fluid with an empty container to fill it, with a full one to pour it into the network. The button cycles
  both / items only / fluids only.
- Analog terminal, crafting terminal and pattern encoder have their own sides, backs and tops: a CRT bulge and cooling grille, a tool rack
  with gears and a work plate, a card magazine and a paper reel.

### Visuals (redone from the new reference art)
- Cabinet: bronze frame with carved friezes, brass corner blocks, rune plaques, iron mesh compartment, glass door with gauges, frost.
  Dynamic parts: cassettes with colored labels and LEDs, spinning reels with tape that winds with the fill level, copper archivist
  golems, pulsing runes.
- Buses: compact brass bodies (8x8x6) with a working end in front (turbine funnel, injector nozzle, periscope lens), a rune plate with a
  star on top, and **a pipe socket on every side**; when a pipe, another bus or a device is next to a bus, the socket grows into a mini
  glass tube all the way to the neighbour.
- The back of the Drive Cabinet is one solid panel (cryo coil, amber screens, fan, louvres, rune tablet, pipes) instead of four tiles.
- Pipes: smooth octagonal translucent tubes, brass bands, brass cage junctions, sleeves only at device connections, dense pipe in deep
  blue ice with bronze bands; snowmen (dense: a real snow golem model) run through each pipe network.
- Copper golem puppets (CC0 textures from Copper Age Backport) orbit the core and carry crates around the array top.
- All textures are sized for full mip-mapping; a resource audit tool (`tools/Audit.java`) checks references and sizes.

### Fixes found by looking at the game
- Golems and crates above the Atlas Core were rendered black (light was sampled inside the core block); the core and the cooling coprocessor no longer count as opaque cubes.
- Cramped or overlapping text in the terminal, pattern provider, bus and periscope windows.

### Items and rituals
- Anvil crushing, Wither plasma ritual, Mana Saturator (purpur block + end rod recipe).
- Portable Chronometer, punch cards, pattern encoder/provider, cryo calculator with coprocessors, autocrafting.

### Guide book
- Searchable research map with zoom, material checklists with ghost-block projection (`Y`/`N`), remembers the last page, ru + en.

### Integrations
- JEI categories, Jade tooltips (both optional).

### Quality
- 59 game tests on a real server (with and without the optional mods), plus end-to-end scenarios on a real client - including a
  client connected to a dedicated server (terminal clicks, autocrafting request, bucket, cabinet and bus windows, ghost-key priority); a development screenshot harness (`gradle runDevShots`) that is excluded from the release jar.
