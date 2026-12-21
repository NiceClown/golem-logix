<!--
  Golem Logix guide book (English). This file is the book's source: the build turns it into
  assets/golem_logix/book/en_us.json. See docs/guidebook/README.md for the format.
-->

# Occult Logistics Grimoire

## Basics
<!-- {"id": "basics", "icon": "golem_logix:guide_book", "color": "38d9d6"} -->
> where it all begins

### Introduction to Golem Logix
<!-- {"id": "intro", "icon": "golem_logix:guide_book", "x": 0, "y": 0, "gold": true} -->

#### What the mod adds

Golem Logix unites storage, logistics, and autocrafting for items and fluids.

- **Power:** magical **Source** in jars (no RF/FE).
- **Storage:** **disks** in cabinets + **terminals**.
- **Logistics:** **16/64-ch pipes** and **buses** for import, export, storage, placing, and mining.
- **Autocrafting:** **punch cards**, **Gateways**, and **Arithmometers**.

#### Using this book

1. **Left tabs** open core chapters; **right tabs** open active mod integrations.
2. Drag the map to pan and scroll to zoom. Press **Tab** or **/** to search.
3. Turn pages with arrows, wheel, or **<- ->**. Press **Backspace** or **Esc** for the map.
4. Open [Quick start](quickstart) for your first network, or [Cryo-Source Generators](cryo_gen_overview) for power routes.

>> No wired lightning hums in my workshop: I built it all from beaten copper, brass clockwork, punch cards, and snow-golem frost. To iron golems I entrusted the network's heart, to copper golems its hands, and to snowmen the chill in every line.

### No Magic Mods
<!-- {"id": "free_mode", "icon": "golem_logix:cryo_pump", "x": 0, "y": -1, "parents": ["intro"], "requires": "no_source_mod", "gold": true} -->

#### Standalone mode

&6No magic Source mod is installed.&r Golem Logix has zero hard dependencies and runs completely standalone.

- **Specs:** the built-in [Cryo-Pump](cryo_pump) is active (up to **20 Source/s** from water and snow or ice).
- **Next step:** craft a **Cryo-Pump** and [Cryo-Source Jars](src_jars) to power your Atlas Core, Mana Saturator, Forge Hammer, and Portable Chronometer.

#### Optional integrations

Installing any supported magic mod puts the Cryo-Pump to sleep in `AUTO` mode in favor of dedicated generators:

- **Ars Nouveau:** direct Source Jar power, fast Saturator gems, and Dispel rituals.
- **Neo Vitae:** freezing `Essentia Vitae` blood inside the Cryo-Distillation Tower.
- **Thaumaturge:** Vis Condenser, Essentia Cryo-Cauldron, and Infusion Altar stabilization.
- **Occultism:** Prometheus Cage (Spirit Gems), Ouija Spirit Board, and Wormhole storage.
- **Botania:** Logical Mana Receiver fed by Mana Spreaders and Sparks.

>> In lands without altars or wizards, I taught snow-golem frost to wring calm Cryo-Source straight out of spring water and ice.

### Source, the Only Energy
<!-- {"id": "source", "icon": "golem_logix:creative_source_jar", "x": 1, "y": 0, "parents": ["intro"]} -->

#### Standalone power
<!-- {"when": "no_source_mod"} -->

&6No external Source magic mod detected.&r

Craft a [Cryo-Pump](cryo_pump) and [Cryo-Source Jars](src_jars) to condense Source from water and snow or ice. Adding a magic mod later puts the pump to sleep in `AUTO` mode (force it on anytime via `cryoPumpForceOn` in config).

#### Powering the network

Every network runs strictly on **Source** (never RF or FE).

1. Pick any active generator in [Cryo-Source Generators](cryo_gen_overview) and fill a [Cryo-Source Jar](src_jars) (**Ars Nouveau** Source Jars and the **Creative Source Jar** work directly too).
2. Place the jar **flush against any network block**: a pipe, bushing, cabinet, bus, or core.
3. The Atlas Core draws power automatically from every connected jar.

*The Eternal Frost Source Resonator never powers the network itself; it recharges Portable Chronometers wirelessly.*

#### Source consumption

- **Core upkeep:** **1 Source/s** for the Atlas Core + **0.25 Source/s** per active channel (rounded up; e.g. 40 channels = `1 + 10 = 11 Source/s`).
- **Autocrafting:** **2 Source** per crafting step.
- **Discount:** attaching a `2x2` [Giga Jar](src_multiblocks) cuts all network Source costs by **7%** (once per network).
- **Power loss:** if Source runs dry, the network pauses safely (terminals lock, buses and crafts wait) and resumes on its own as soon as power returns.

>> Across runes, blood, aura, spirits, and living mana I found the very same Source; my cryo-vessels simply chill it still enough to feed the Core cleanly.

### Quick start
<!-- {"id": "quickstart", "icon": "golem_logix:analog_terminal", "x": 2, "y": 0, "parents": ["source"], "gold": true} -->

#### Step 1: First plates

Core blocks are crafted from three **plates**. Your starter batch comes from the **anvil ritual** (0 Source):

1. Lower a golem down to **1-4 HP** (for a snow golem, **one bare-handed hit** drops it to 3/4 HP).
2. Drop an **Anvil** from at least 1 block above its head:
   - Iron Golem -> **Flattened Iron Core**;
   - Copper Golem -> **Flattened Copper Matrix**;
   - Snow Golem -> **Flattened Cryo-Substrate**.

Gather **4 Iron Cores** and **6 Copper Matrices** (**7** with a starter tower). Once you mine Nether quartz, build the [Mana Saturator](saturator) to press plates without harming golems.

#### Step 2: Source supply

Your core draws **1 Source/s + 0.25 per active channel**. Place any filled supply touching your network:

- a [Cryo-Source Jar](src_jars) charged by any generator in [Cryo-Source Generators](cryo_gen_overview);
- an Ars Nouveau Source Jar;
- a **Creative Source Jar** (for Creative testing).

#### Step 3: Build your first network

1. Place an **Atlas Core**: alone it provides **8 channels**, connecting **only through its bottom face**.
2. Stack two **Atlas Conduits** and a **Cable Bushing** underneath it to form the **16-channel** starter tower.
3. Place a **Copper Reel Cabinet** (`2x2`) touching the bushing and insert a **1k Magnetic Copper Disk**.
4. Place a **Mine Hoist Storage Access** touching the bushing or cabinet and right-click it.

Touching devices pass up to 16 channels directly without pipes. *Right-click the Core anytime to check channel usage.*

#### Step 4: Next upgrades

- [Cryo-Forge Workbench](st_crafting): storage screen with a `3x3` crafting grid and JEI `+` recipe transfer.
- [Cryogenic pipes](net_pipes): route **16-** and **64-channel** lines across your workshop.
- [Buses](bus_intro) & [Copper Tank](st_tank): automate import/export, expose external chests via **Periscope**, and store fluids.
- [Atlas Array](array_overview): scale your network from 16 up to **320-2 000 channels**.
- [Autocrafting](ac_overview) & [Portable Chronometer](eg_chrono): punch-card automation and wireless pocket access.

### The Old Master's Notebooks
<!-- {"id": "lore", "icon": "golem_logix:flattened_cryo_substrate", "x": 0, "y": 1, "parents": ["intro"]} -->

#### Frozen Runes & Golem Will

*Personal journal pages from the workshop's founder. For setup instructions, jump to [Quick start](quickstart).*

>> Warm **Source** in classical sorcery runs too restless: weave a hundred runes in heated aether and the warmth warps them. My breakthrough came from **snow golems**: inside their quiet chill, item runes freeze into dense ice glyphs. In one speck of frost I bound a chest of ore and sent glyphs down pipes faster than sound.

>> No mortal hand could sort thousands of frozen glyphs. I pressed the will of **golems** into flat plates: my copper hands read a card's punched holes without error and assemble finished wares in a heartbeat.

#### Blood, aura, and spirits

>> Crimson **Essentia Vitae** brims with power, yet its hot pulse would thaw my cassettes at once. So I raised the Cryo-Distillation Tower, where snow golems draw all heat and fear out of the blood until silent Cryo-Source settles at the base.

>> Ambient **Vis** I learned to comb from the sky with an antenna before strained aura tears into Flux, or brew from Auram and Gelum over ice inside a crucible-scoured **Hollow Golem Head**.

>> Fierce spirits of the Other Place I locked inside **Spirit Gems** behind the frosted bars of my **Prometheus Cage**, binding the higher orders in shackles tempered through cold blue flame on the **Ouija Spirit Board**.

#### About these notebooks

>> This grimoire is bound from my own bench notebooks: up front I left clean schematics and figures, and at the foot of the page I kept notes from my frost-rimmed margins. Whoever tends this workshop after me, keep my three rules: never cripple a golem past first need, never let frost leak from a pipe, and never starve the Core of Source.

### Glossary
<!-- {"id": "glossary", "icon": "minecraft:writable_book", "x": 1, "y": 1, "parents": ["intro"]} -->

#### Terms
<!-- {"type": "table", "widths": [50, 98]} -->

| Word | Meaning |
|---|---|
| Network | connected blocks |
| Node | one network block |
| Channel | one device slot |
| Line | one bushing outlet |
| Array | 3x3x4 core monument |
| Core | network controller |
| Disk | storage cassette |
| Pattern | punched recipe card |

#### Article layout

- **Copper ink** highlights block names, buttons, and exact specs.
- *Italics* mark brief practical tips.
- The shaded **Old Master's Notes** box at the end of an entry keeps the inventor's personal bench notes separate from mechanics.

## Cryo-Source Generators
<!-- {"id": "cryo_generators", "icon": "golem_logix:cryo_source_jar", "color": "4ae0d2"} -->
> Source & jars

### Cryo-Source Overview
<!-- {"id": "cryo_gen_overview", "icon": "golem_logix:creative_source_jar", "x": 0, "y": 0, "gold": true} -->

#### Generator columns

Each vertical column on this map is an **active Source route** in your pack:

- **Column 1 (always shown):** [Cryo-Source Jar](src_jars) storage and [Giga Jar & Reactor](src_multiblocks) bonuses.
- **Extra columns:** appear for installed magic mods (**Neo Vitae**, **Ars Nouveau**, **Thaumaturge**, **Occultism**, **Botania**) or the standalone [Cryo-Pump](cryo_pump).

*Deep-dive tabs for each mod sit on the **right edge** of the book.*

#### Jar connection rules

1. **Single Jar (1x1):** fills when **touching** a generator (or via pipe where supported).
2. **Giga Jar (2x2) & Reactor (3x3):** fill **remotely across pipes** from any generator on the same pipe network.
3. In `AUTO` mode, the Cryo-Pump sleeps when a magic Source mod is loaded (toggle **Cryo-Pump ON/OFF** under `[pump]` to force on).

### Cryo-Source Jar
<!-- {"id": "src_jars", "icon": "golem_logix:cryo_source_jar", "x": 0, "y": 1, "parents": ["cryo_gen_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_jar", "when": "cryo_jar"} -->

Primary storage vessel for buffering **Source** and powering networks or handheld tools.

- **Channels:** 0 | **Capacity:** 10 000 Source | **Size:** 1x2x1.

#### Setup & usage

1. Place the jar **flush against** any Cryo-Source generator (or an Ars Nouveau Source Jar to siphon up to 1 000 Source/s).
2. Connect any pipe or block of your network to the jar (pipes dock onto it automatically with a brass collar) so your Atlas Core and Mana Saturator can draw power.
3. **Right-click empty-handed** to read stored Source; **right-click with a Forge Hammer or Chronometer** to recharge it; attach a **comparator** to read fill level.
4. Place 4 or 9 jars in a level square to merge them into a [Giga Jar or Antigravity Reactor](src_multiblocks).

>> My early thin flasks cracked beside hot furnaces, so I cast thick frosted glass clamped tight in bronze hoops.

### Giga Jar & Antigravity Reactor
<!-- {"id": "src_multiblocks", "icon": "golem_logix:aether_resonance_core", "x": 0, "y": 2, "parents": ["src_jars"], "gold": true} -->

#### Three vessel tiers
<!-- {"type": "image", "texture": "jar_multiblocks", "size": 126} -->

1x1 Jar (10k), 2x2 Giga Jar (44k), and 3x3 Reactor (108k).

#### Specs & network bonuses

- **Single Jar (1x1, 2 tall):** **10 000 Source**, no network modifier.
- **Giga Jar (2x2 of 4 jars, 4 tall):** **44 000 Source** (+10%) and **-7% to all network Source costs** (core upkeep, autocrafting, Saturator, and Liquid Cryo-Source pumping).
- **Antigravity Reactor (3x3 of 9 jars, 5 tall):** **108 000 Source** (+20%) and **+25% to all channel limits** (pipes `16->20` and `64->80`, array `320->400`, up to **2 000** max; adds **+1.0** Infusion Altar stability with Thaumaturge).

Each bonus applies **once per network** and both stack together: keep one Giga Jar alongside your Reactor for maximum efficiency.

#### Step-by-step assembly & remote charging

1. Clear open air above the footprint up to 4 blocks (Giga Jar) or 5 blocks (Reactor); only the bottom 2 layers are solid.
2. Place **4 jars in a 2x2 square** or **9 jars in a 3x3 square** on the same level to merge automatically.
3. Connect a cryogenic pipe to any block in the bottom two layers: **every generator touching that pipe network fills the multiblock remotely**.
4. **Drain before breaking:** mining any part splits stored Source evenly across the remaining 10k jars, venting any overflow above 10 000 per jar.

>> Atop the Giga Jar's walking-beam pumpjack I stationed a copper valve crew and riveted a side ladder so my inspector golem can climb the catwalk to log gearbox pressure.

### Cryo-Pump
<!-- {"id": "cryo_pump", "icon": "golem_logix:cryo_pump", "x": 1, "y": 0, "requires": "cryo_pump", "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_pump"} -->

Standalone **Source** generator using water and snow/ice (active without magic Source mods or via `cryoPumpForceOn`).

- **0 channels** | Up to **20 Source/s** (`10 mB` water = `1 Source`), redstone pauses.

#### Connection diagram
<!-- {"type": "image", "texture": "cryo_pump_setup", "size": 126} -->

Water at rear intake + snow/ice inside -> Source to jar.

#### Step-by-step setup

1. Dig a `1x3` or `2x2` infinite water source and place the **Cryo-Pump** with its **rear intake nozzle** pointing straight into water (pipes and buckets can fill it too).
2. Set a [Cryo-Source Jar](src_jars) flush against any other face, or link the pump by cryogenic pipe to a networked [Giga Jar](src_multiblocks).
3. Feed [snow or ice catalysts](cryo_pump_catalysts) by hand, hopper, or Export Bus. Whenever all connected jars are full, the pump pauses automatically without burning catalysts.

>> I drafted this piston pump for remote outposts: its cylinder drives water through a frosted jacket, wringing steady Cryo-Source from melting ice.

### Water & Frost Catalysts
<!-- {"id": "cryo_pump_catalysts", "icon": "minecraft:blue_ice", "x": 1, "y": 1, "parents": ["cryo_pump"], "requires": "cryo_pump"} -->

#### Catalyst yield table
<!-- {"type": "table", "widths": [84, 64]} -->

| Catalyst | Yield |
|---|---|
| Snowball | 5 Source |
| Snow Block | 20 Source |
| Ice | 80 Source |
| Packed Ice | 720 Source |
| Blue Ice | 6 480 Source |

Catalysts inside a [Cryo-Pump](cryo_pump) never burn while connected jars are full.

#### Automating supply

1. **Early game:** enclose a snow golem over a hopper setup to feed free snowballs continuously.
2. **Mid game:** feed Ice or Packed Ice from network storage via an **Injector Export Bus** (easily produced in a [Cryo-Mixer](cryo_mixer)).
3. Add a `2x2` [Giga Jar](src_multiblocks) to cut all network Source consumption by **7%**.

### Distillable Blood (Essentia Vitae)
<!-- {"id": "gen_vitae_blood", "icon": "golem_logix:copper_tank", "x": 2, "y": 0, "requires": "distillation_source", "gold": true} -->

#### Neo Vitae fuel supply

**Essentia Vitae** from an **Ara Vitae** altar (or any `golem_logix:cryo_distillable` fluid) fuels Source distillation.

- **Ratio:** **20 mB** blood = **30 Source** (**1.5 Source/mB**).
- **Piping:** feed blood into a [Cryo-Distillation Tower](gen_vitae_tower) via pipes, **Copper Tank**, or buses. *See [Essentia Vitae Supply](vitae_blood_pipeline).*

### Cryo-Distillation Tower
<!-- {"id": "gen_vitae_tower", "icon": "golem_logix:cryo_distillation_tower", "x": 2, "y": 1, "parents": ["gen_vitae_blood"], "requires": "distillation_source"} -->

#### Specs & connection

Three-block column (`1x3x1`) distilling [Essentia Vitae](gen_vitae_blood) into Cryo-Source.

- **Channels:** 0 | **Base rate:** 30 Source/s (20 mB/s), 8 000 mB internal tank.
- **Scaling:** up to **28 Compressed Cryo-Accelerators** -> **870 Source/s** (580 mB/s) and a **20 000 mB** tank.
- **Output:** fills [Cryo-Source Jars](src_jars) touching the plinth, or networked [Giga Jars & Reactors](src_multiblocks) remotely across pipes.

*Recipe and full setup in the Neo Vitae tab: [Cryo-Distillation](distillation).*

### Ars Sourcelinks
<!-- {"id": "gen_ars_links", "icon": "ars_nouveau:source_gem", "x": 3, "y": 0, "requires": "ars_nouveau", "gold": true} -->

#### Direct Source generation

With **Ars Nouveau** installed, no converter block is needed: every native **Sourcelink** (Agronomic, Alchemical, Volcanic, Mycelial, Vitalic) produces Source ready for Golem Logix.

1. Place any Sourcelink beside [Ars Source Jars](gen_ars_jars).
2. Relay Source into your workshop with Ars Nouveau Source Relays if needed.

*Full integration details in the right-hand Ars Nouveau tab: [Ars Source Jars & Bridge](ars_source_bridge).*

### Ars Source Jars
<!-- {"id": "gen_ars_jars", "icon": "ars_nouveau:source_jar", "x": 3, "y": 1, "parents": ["gen_ars_links"], "requires": "ars_nouveau"} -->

#### Network connection

Any **Ars Nouveau Source Jar** (or `ISourceTile` block) powers a Golem Logix network directly.

1. Place an Ars Source Jar flush against any pipe or network block: pipes snap a brass collar onto it and the Core draws power right away.
2. To unlock the **-7%** upkeep discount and **+25%** channel bonus, set a [Cryo-Source Jar](src_jars) beside it or link a [Giga Jar & Reactor](src_multiblocks) on your pipes: both siphon Source out of Ars jars automatically.

*More in the Ars Nouveau tab: [Ars Source Jars & Bridge](ars_source_bridge).*

### Vis Condenser
<!-- {"id": "gen_thaum_vis", "icon": "golem_logix:vis_condenser", "x": 4, "y": 0, "requires": "thaumaturge_source", "gold": true} -->

#### Early Thaumaturge generator

Two-block tower (`1x2x1`) condensing ambient chunk **Vis** into Cryo-Source.

- **Channels:** 0 | **Output:** **15 Source/s** (drains **6 Vis/s**).
- **Flux safety:** right-click the plinth and keep its stop floor (default **25%**) safely above the **10% Flux threshold**.
- **Output:** charges touching [Cryo-Source Jars](src_jars) or networked [Giga Jars & Reactors](src_multiblocks).

*Recipe in [Vis Condenser](vis_condenser); scale higher below with [Essentia Cryo-Cauldron](gen_thaum_cauldron).*

### Essentia Cryo-Cauldron
<!-- {"id": "gen_thaum_cauldron", "icon": "golem_logix:essentia_cryo_cauldron", "x": 4, "y": 1, "parents": ["gen_thaum_vis"], "requires": "thaumaturge_source"} -->

#### High-output essentia brewing

Two-block cauldron (`1x2x1`) brewing zero-Flux Source when properly cooled.

- **Channels:** 0 | **Base rate:** **40 Source/s** (`1 Auram + 2 Gelum` per 4 s = 160 Source) | **Scaling:** up to **600 Source/s** (28 accelerators).
- **Setup:** dust a **Hollow Golem Head** atop a Warded Jar with **Salis Mundus**; pipe **Auram** into the left nozzle, **Gelum** into the right, and replace melting ice underneath with a Mason's Formation Bus.

*Full rituals and Flux rules in the Thaumaturge tab: [Essentia Cryo-Cauldron](essentia_cauldron).*

### Spirit Gems & Shackles
<!-- {"id": "gen_occ_gems", "icon": "golem_logix:marid_spirit_gem", "x": 5, "y": 0, "requires": "occultism_source", "gold": true} -->

#### Four Occultism fuel tiers

**Spirit Gems** act as replaceable fuel cells inside a [Prometheus Cage](gen_occ_prometheus):

- **Foliot:** **20 Source/s** (15 000 total, 0 Source start).
- **Djinni:** **50 Source/s** (50 000 total).
- **Afrit:** **120 Source/s** (150 000 total).
- **Marid:** **250 Source/s** (500 000 total).

Djinni, Afrit, and Marid gems require **Cryo-Shackles** tempered on the [Ouija Spirit Board](occ_ouija). Full table: [Spirit Gems](occ_gems).

### Prometheus Cage
<!-- {"id": "gen_occ_prometheus", "icon": "golem_logix:prometheus_cage", "x": 5, "y": 1, "parents": ["gen_occ_gems"], "requires": "occultism_source"} -->

#### Spirit-gem generator

Draws steady Cryo-Source out of slotted [Spirit Gems](gen_occ_gems).

- **Channels:** 0 | **Slots:** 1 active + 1 auto-swap queue | **Scaling:** up to **28 Compressed Cryo-Accelerators** (+100% rate and wear each).
- **Connection:** place a [Cryo-Source Jar](src_jars) directly against the cage or link [Giga Jars / Reactors](src_multiblocks) via pipes (no internal buffer).

*Pentacle ritual in the Occultism tab: [Prometheus Cage](occ_prometheus).*

### Overgrown Atlas Core
<!-- {"id": "gen_bot_core", "icon": "golem_logix:overgrown_atlas_core", "x": 6, "y": 0, "requires": "botania_source", "gold": true} -->

#### Botania intermediate

Botanical heart required to craft the [Logical Mana Receiver](gen_bot_receiver).

- **Channels:** 0 | **Cost:** 0 Source (~60 s beside a **Pure Daisy**).
- **Setup:** place a spare **Atlas Core** next to a Pure Daisy and harvest it once transmuted.

*Details in the right-hand Botania tab: [Overgrown Atlas Core](bot_overgrown_core).*

### Logical Mana Receiver
<!-- {"id": "gen_bot_receiver", "icon": "golem_logix:logical_mana_receiver", "x": 6, "y": 1, "parents": ["gen_bot_core"], "requires": "botania_source"} -->

#### Mana-to-Source converter

Two-block basin (`1x2x1`) converting Botania Mana losslessly into Source.

- **0 channels** | `25 Mana = 1 Source` | **30..150 Source/s** (up to 4 accelerators).
- **Wiring:** feed Mana via **Spreader** or **Spark** on the lower basin. Output to a touching [Jar](src_jars) or a **Frost Pipe on its bottom face**. *See [Logical Mana Receiver](bot_mana_receiver).*

## Golem Rituals
<!-- {"id": "rituals", "icon": "golem_logix:flattened_iron_core", "color": "e0b04a"} -->
> plates from iron, copper and ice

### Anvil ritual
<!-- {"id": "anvil", "icon": "minecraft:anvil", "x": 0, "y": 0, "gold": true} -->

#### Overview & rules

Starter way to obtain the three base plates with zero machines and zero Source.

- **Cost:** 0 Source (the falling Anvil is not consumed).
- **HP threshold:** **1-4 HP** on an Iron or Copper Golem; **1-3 HP** on a Snow Golem. Full-health golems never drop plates.
- **Drop height:** the Anvil must fall from **at least 1 block above** the golem's head.

#### Ritual diagram
<!-- {"type": "image", "texture": "anvil_ritual", "size": 126} -->

Wounded golem under a falling anvil -> base plate.

#### Step-by-step execution

1. Fence off a `1x1` pen and build your golem inside.
2. Lower health to the threshold: punch a **Snow Golem** **once bare-handed** (3/4 HP); drop a **Copper** (12 HP) or **Iron Golem** (100 HP) to 1-4 HP via weapon, lava, fall, or harming potion (check HP in Jade).
3. Set an **Anvil** on a support block >= 1 block above its head and break the support.

#### Iron Golem
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:iron_block"], "outputs": ["golem_logix:flattened_iron_core"]} -->

> A golem with 1-4 HP (out of 100).

Yields **1 Flattened Iron Core** (plus a **33% chance** for a bonus second plate). Used for the Atlas Core, casings, Atlants, and arithmometers.

#### Copper Golem
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:copper_block"], "outputs": ["golem_logix:flattened_copper_matrix"]} -->

> A golem with 1-4 HP (out of 12).

Yields **1 Flattened Copper Matrix**. Used for disks, cabinets, buses, terminals, and punch cards.

*Copper golems come from Copper Age Backport (pumpkin on a copper block) or another mod. Without one, craft a [Chilled Copper Golem](chilled_copper_golem).*

#### Snow Golem
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:snow_block"], "outputs": ["golem_logix:flattened_cryo_substrate"]} -->

> A golem with 1-3 HP (out of 4).

Yields **1 Flattened Cryo-Substrate** (snowballs deal 0 damage to snow golems; hit once bare-handed). Used for pipes, fluid disks, and cryo machines.

>> Those first trials weighed heaviest on me: a hale golem's Source lattice holds fast, fracturing only near death so an anvil blow can collapse it into a plate.

### Chilled Copper Golem
<!-- {"id": "chilled_copper_golem", "icon": "golem_logix:chilled_copper_golem", "x": 0, "y": 1, "parents": ["anvil"], "requires": "no_copper_golem"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:chilled_copper_golem"} -->

Standalone frozen statue yielding starter **Copper Matrices** when no copper-golem mod is installed.

- **Cost:** 0 Source (Anvil stays intact).

#### Crushing the statue
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["golem_logix:chilled_copper_golem"], "outputs": ["golem_logix:flattened_copper_matrix"]} -->

1. Place the statue on solid ground and drop an **Anvil** from **at least 2 blocks above** -> **1 Flattened Copper Matrix**.
2. Once you build a [Mana Saturator](saturator), press matrices straight from Copper Blocks.

>> Where copper golems refused to wake, I cast these frozen effigies: under an anvil, the casting shatters into as clean a matrix.

### Mana Saturator
<!-- {"id": "saturator", "icon": "golem_logix:mana_saturator", "x": 1, "y": 0, "parents": ["anvil"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:mana_saturator"} -->

Forge pressing plates and upgrades from raw blocks without harming golems.

- **Single:** anvil (**1 plate** / **400 Source**). **3x3x2:** auto-forge (**0 ch**, **2 plates** / **1 000 Source**).

#### Mode 1: Manual forging

Before building the multiblock, place the Saturator alone:

1. **Right-click** with Iron Block, Copper Block, or Packed Ice.
2. Strike **4 times (LMB)** with a charged [Forge Hammer](hammer) (100 Source/hit).
3. **Right-click** empty-handed to take **1 plate**. *Also forges End Rods: [End Rod Cryo-Forging](end_rod_ritual).*

#### Materials list (3x3x2)
<!-- {"type": "checklist", "variant": "saturator"} -->

Click the preview button to project ghost blocks (**Y** lock, **N** clear): the front-center column stacks a **Dense Frost Pipe**, an **End Rod**, and the **Mana Saturator** from bottom to top, framed by **15 Atlas Casings**.

#### Forge setup diagram
<!-- {"type": "image", "texture": "mana_saturator_setup", "size": 126} -->

Source pipe + roof coolers -> 2 plates back to Gateway.

#### Mode 2: 3x3x2 assembly & automation

1. Build the `3x3x2` frame following the ghost preview (right-click the Saturator to check any missing block).
2. Supply power: connect a cryogenic pipe from a powered network to any of the **5 lower brass sockets** (front, back, sides, or underside; the roof takes no pipes), or place a Source jar directly against the hull.
3. Feed inputs (**right-click** up to 4 into the queue, or automate via Export Bus / **Stamping Gateway**) on any hull block:
   - Iron Block / Copper Block / Packed Ice -> **2 plates each**;
   - Cryo-Accelerator -> **1 Compressed Cryo-Accelerator**.

#### Roof coolers, auto-output & redstone

- **Roof cooling (up to 3x speed):** right-click up to **5 Cryo-Accelerators from above** onto the roof grilles (`+40%` speed each; **Shift+right-click** empty-handed removes).
- **Auto-output (on by default):** pushes finished plates every 0.5 s into a touching **Stamping Gateway** first (returning straight to storage with zero extra channels), or into any adjacent chest/hopper. Toggle by **right-clicking with a Forge Hammer**.
- **Redstone Module:** **right-click the hull** with a module to install or cycle modes; **Shift+right-click** a wall empty-handed to remove.

>> To retire the anvil, I staged an iron smith behind burgundy velvet curtains with twin copper carriers beside him. Left idle, the old smith still holds out a red poppy to me.

### Forge Hammer
<!-- {"id": "hammer", "icon": "golem_logix:forge_hammer", "x": 1, "y": 1, "parents": ["anvil"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:forge_hammer"} -->

Handheld tool for hammering plates and End Rods on an unformed [Mana Saturator](saturator), and toggling auto-output on the assembled forge.

- **Buffer:** **4 000 Source** | **Cost:** **100 Source** per strike (4 strikes per plate).

#### Charging & striking

1. **Right-click** a filled [Cryo-Source Jar](src_jars) or Ars jar with the hammer to charge it.
2. Place a blank on an unformed Saturator (**RMB**) and strike (**LMB**) 4 times. Never loses durability.

>> I clamped this frost-iron head in copper bands so every blow drives pure Source straight into the blank.

### End Rod Cryo-Forging
<!-- {"id": "end_rod_ritual", "icon": "minecraft:end_rod", "x": 1, "y": 2, "parents": ["hammer", "saturator"], "gold": true} -->

#### Overview & total cost

Pre-End ritual forging an **End Rod** on a single unformed [Mana Saturator](saturator) block before fighting the Ender Dragon.

- **Hammer charge:** **4 000 Source** (40 strikes at 100 Source each).
- **Surrounding ice:** **4 Blue Ice blocks** placed flush against N, S, E, and W faces.
- **Reagents:** 1 Block of Diamond, 2 Eyes of Ender, 2 Ghast Tears, 1 Netherite Ingot.

#### Cryo-forging layout
<!-- {"type": "image", "texture": "end_rod_forging", "size": 126} -->

Unformed Saturator ringed by 4 Blue Ice + charged Hammer.

#### Step-by-step phases

1. **Phase 1:** right-click a **Block of Diamond** onto the empty anvil ringed by 4 Blue Ice and strike **15 times (LMB)** (Blue Ice thaws to Packed Ice).
2. **Phase 2:** right-click **2 Eyes of Ender** in and strike **15 times** with Packed Ice or colder on all 4 sides (thaws to regular Ice).
3. **Phase 3:** right-click **2 Ghast Tears** and **1 Netherite Ingot** in, then strike **10 final times** with Ice or colder -> collect your **End Rod**.

*Jade and right-clicking show live phase progress; **Shift + Right-Click** empty-handed cancels safely and refunds every inserted item.*

### Plates and their uses
<!-- {"id": "plates", "icon": "golem_logix:flattened_copper_matrix", "x": 2, "y": 0, "parents": ["saturator"]} -->

#### Plate reference
<!-- {"type": "table", "widths": [58, 90]} -->

| Plate | Used for |
|---|---|
| Iron core | Atlas Core, casing, Atlant, arithmometer |
| Copper matrix | disks, cabinets, buses, screens, perforator |
| Cryo substrate | pipes, fluid disks, cryo blocks |
| Occult Matrix | chronometer, aetherial expander, resonator |

#### Progression tiers

1. **Start:** [Anvil ritual](anvil) (0 Source, 1 plate per wounded golem).
2. **Nether quartz:** unformed [Mana Saturator](saturator) + Hammer (400 Source, 1 plate per block).
3. **Assembled 3x3x2 Saturator:** automated forging (**1 000 Source -> 2 plates** per block).

### Cryo-Mixer
<!-- {"id": "cryo_mixer", "icon": "golem_logix:cryo_mixer", "x": 3, "y": 0, "parents": ["plates"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_mixer"} -->

Two-block machine (`1x2x1`) freezing water into **Snow Blocks** or **Ice** using Liquid Cryo-Source pumped from your network.

- **Channels:** 0 (does not attach to cryogenic pipes directly) | **Output:** **1 Snow/s** or **1 Ice/5 s**.

#### Feeding diagram
<!-- {"type": "image", "texture": "cryo_mixer_feed", "size": 126} -->

Export Bus feeds Liquid Cryo-Source and Water.

#### Step-by-step setup

The Cryo-Mixer never pulls Source from a touching jar on its own: feed it fluid via an Export Bus.

1. Point an **Injector Export Bus** flush into either the upper or lower block of the mixer and wire the bus to a powered network (1 channel on the bus).
2. Open the Export Bus filter and click a slot with a **Cryo-Source Jar** (or drag **Liquid Cryo-Source** from JEI) so it condenses network Source into the right flask at `1 Source = 1 mB`.
3. Supply **Water** into the left flask by bucket, external fluid pipe, or a second filter slot on the same Export Bus, then select **Snow** or **Ice** inside the mixer window.

#### Upgrades & auto-output

- **Speed:** up to **4 Compressed Cryo-Accelerators** (`+100%` base speed each, reaching **5x** speed).
- **Redstone:** a **Redstone Module** gates operation by signal or produces 1 block per pulse.
- **Auto-output (on by default):** pushes finished blocks straight into an adjacent **Stamping Gateway** or chest. Click the left **hopper / chest** button to hold items in the tray instead.

>> Above the vat I blew twin frost flasks and trained my copper hand at the valve wheel to step around to an open face whenever pipes crowd his spot.

## Atlas Array
<!-- {"id": "array", "icon": "golem_logix:atlas_core", "color": "7fd0e8"} -->
> from one core to a 3x3x4 monument

### The Atlas Core, Step by Step
<!-- {"id": "array_overview", "icon": "golem_logix:atlas_core", "x": 0, "y": 0, "gold": true} -->

#### Four channel stages

Total network capacity scales with the structure built beneath your **Atlas Core**. Each stage builds right over the previous one with zero teardown:

1. **Core alone:** **8 channels** (bottom face only).
2. **Starter Tower (1x4x1):** 2 Atlas Conduits + 1 Cable Bushing beneath the Core = **16 channels**.
3. **Full Atlas Array (3x3x4):** 5 Cable Bushings at 64 channels each = **320 channels**.
4. **Wall Expanders:** up to **8 Channel Expanders** scale the array to **1 600 channels** (**2 000** with an Antigravity Reactor).

#### The finished monument
<!-- {"type": "image", "texture": "array_full"} -->

3x3x4 Atlas Array: Core crowned in casings atop four Atlants.

#### Core architecture

- Every network permits **strictly one active Atlas Core**.
- All external trunks exit through the **5 base Cable Bushings** or the outer faces of installed **Channel Expanders**.

>> Memory carries real weight: my first overloaded Core pressed its stone plinth into the dirt. So I forged four iron Atlants and raised the pillar onto their shoulders, where they bear the network's mind day and night.

### Step 1: the Atlas Core
<!-- {"id": "array_core", "icon": "golem_logix:atlas_core", "x": 1, "y": 0, "parents": ["array_overview"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_core"} -->

Central network controller routing every channel and paying Source upkeep.

- **Standalone capacity:** **8 channels** | **Upkeep:** `1 + channels/4` Source/s | **Outlet:** **bottom face only**.

#### Connection & rules

1. Place the Core with clearance underneath and attach a pipe, bushing, or device **strictly to its bottom face** (its top and four sides never connect externally).
2. Place a filled Source jar touching any block of that network.
3. Never connect two Cores to the same pipe run: the duplicate Core stays offline.
4. **Right-click the Core** to print active/max channels and highlight the next missing tower or array block with spark particles.

>> As soon as I powered the spire crystal, tiny copper satellites began orbiting it on their own: one above a tower, three around a full array.

### Step 2: the Starter Tower
<!-- {"id": "array_tower", "icon": "golem_logix:atlas_conduit", "x": 2, "y": 0, "parents": ["array_core"], "gold": true} -->

#### Materials list
<!-- {"type": "checklist", "variant": "tower"} -->

Click the preview button (**Y** lock, **N** clear): from bottom to top, stack a **Cable Bushing**, two **Atlas Conduits**, and the **Atlas Core**.

#### Step-by-step build (16 channels)

1. Set a **Cable Bushing** on the floor, stack **2 Atlas Conduits** on top of it, and cap the 4-block column with the **Atlas Core**.
2. Connect pipes, cabinets, and terminals to the bottom **Cable Bushing** (external blocks never connect to Conduits) and touch a Source jar to any node.
3. Later, build the `3x3x4` Atlas Array directly around this central spine without breaking it.

### Step 3: the Full Atlas Array
<!-- {"id": "array_assembly", "icon": "golem_logix:atlas_casing", "x": 3, "y": 0, "parents": ["array_tower"], "gold": true} -->

#### Materials list
<!-- {"type": "checklist", "variant": "full"} -->

Checked live against your inventory. Toggle the ghost preview (**Y** lock, **N** clear; aiming near an existing Core snaps onto it automatically). Obstructing blocks highlight red.

#### Exploded layer view
<!-- {"type": "image", "texture": "array_layers"} -->

Four layers bottom-to-top around your central starter tower.

#### Layer 1: the base
<!-- {"type": "blueprint", "layer": 0} -->

**Cable Bushings** at the 4 corners and center; **Atlas Conduits** on the 4 edges. Connect external pipes to the bushings.

#### Layer 2: the Atlants' legs
<!-- {"type": "blueprint", "layer": 1} -->

Lower halves of **Atlants** at the corners, **Conduit** in the center, and **Conduits** or **Channel Expanders** on the 4 sides.

#### Layer 3: the shoulders
<!-- {"type": "blueprint", "layer": 2} -->

Upper halves of **Atlants** at the corners (placed as one item from Layer 2), **Conduit** in the center, **Conduits** or **Expanders** on the sides.

#### Layer 4: the crown
<!-- {"type": "blueprint", "layer": 3} -->

Eight **Atlas Casings** around the perimeter ring with the **Atlas Core** in the center.

#### Startup & verification (320 channels)

1. Build in any order; each **Atlant** places 2 blocks tall from a single item.
2. If the monument fails to form, **right-click the Core** to see the exact missing block name, coordinates, and spark markers.
3. Once formed, the array supplies **5 independent 64-channel lines** (**320 channels** total).

>> Once the final crown stone locks in, my four corner Atlants pivot outward on their own while miniature crate-hauling golems begin marching around the bronze cornice.

### Step 4: Expanding Channels
<!-- {"id": "array_expanders", "icon": "golem_logix:quantum_channel_expander", "x": 4, "y": 0, "parents": ["array_assembly"], "gold": true} -->

#### Overview & specs

Swapping up to **8 side Atlas Conduits** across Layers 2 and 3 boosts **all 5 lines** at once:

- **Channel Expander:** **+16 channels** per line (+80 network total), plus a direct **64-channel** outer face socket.
- **Aetherial Channel Expander:** **+32 channels** per line (+160 network total), plus a direct **128-channel** outer face socket.

#### Expander wall slots
<!-- {"type": "image", "texture": "array_middle"} -->

8 side slots on Layers 2-3.

<!-- {"type": "crafting", "recipe": "golem_logix:channel_expander"} -->

Basic wall expander (+16 per line, 64-channel direct outlet).

<!-- {"type": "crafting", "recipe": "golem_logix:quantum_channel_expander"} -->

Aetherial wall expander (+32 per line, 128-channel direct outlet).

#### Total capacity table
<!-- {"type": "table", "widths": [84, 64]} -->

| Expanders | Line / total |
|---|---|
| none | 64 / 320 |
| 4 basic | 128 / 640 |
| 8 basic | 192 / 960 |
| 4 aetherial | 192 / 960 |
| 8 aetherial | 320 / 1600 |
| mix 4+4 | 256 / 1280 |

Adding an [Antigravity Reactor](src_multiblocks) lifts every figure by **+25%** (reaching **400 / 2 000**).

#### High-capacity trunk rules

1. Expanders only function inside a **fully completed array wall** (breaking a wall drops capacity back to the 16-channel tower until repaired).
2. Because one Dense Frost Pipe carries 64 channels (80 with a Reactor), draw 192 or 320 channels out of an upgraded line by running multiple dense pipes off separate faces of its bushing and expanders.

### Cable Bushings and Lines
<!-- {"id": "array_bushings", "icon": "golem_logix:cable_bushing", "x": 2, "y": -1, "parents": ["array_tower"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cable_bushing"} -->

Primary channel outlet for the starter tower and Atlas Array base.

- **Channels:** 0 | **Line limit:** **16** on a tower, **64..320** on an array (**400** max with a Reactor).

#### Trunk & plug layout
<!-- {"type": "image", "texture": "bushings_and_dense_pipes", "size": 126} -->

Bushing -> Dense trunk (64) -> Basic branches (16) + Plug.

#### Step-by-step trunk wiring

1. Run **Dense Frost Pipes** (64 ch) from corner **Cable Bushings** to factory rooms; the center bushing takes a jar underneath.
2. Branch **Basic Snow Pipes** (16 ch) off dense trunks to machine rows.
3. Cap touching parallel pipes with a [Pipe Plug](net_plugs) (RMB) so lines never merge. **RMB any bushing** to print line load.

#### Line capacities
<!-- {"type": "table", "widths": [74, 74]} -->

| Line | Network (5 lines) |
|---|---|
| 64 (base) | 320 |
| +16 (1 exp.) | 400 |
| +128 (8 exp.) | 960 |
| +256 (8 aetherial) | 1600 |

### Casing and Conduits
<!-- {"id": "array_casing", "icon": "golem_logix:atlas_conduit", "x": 2, "y": 1, "parents": ["array_tower"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_casing"} -->

Structural hull block forming the 8-block Layer 4 crown of the Atlas Array, as well as the walls of the [Mana Saturator](saturator) and [Cryo-Counting Hall](ac_mainframe). Carries 0 channels.

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_conduit"} -->

Internal spine of the starter tower and Atlas Array (Layer 1 edges, central shaft, and Layer 2-3 side pillars).

#### Connection rule

- **Atlas Conduits** connect **only to internal array parts** (Core, Bushings, Conduits).
- External pipes and devices touching a Conduit or Casing **never connect**: route lines through Bushings or Expanders.

>> I wrapped the internal conduits in sealed rune insulation so channel streams never leak out past the base bushings.

### Atlants
<!-- {"id": "array_atlants", "icon": "golem_logix:atlas_atlant", "x": 3, "y": -1, "parents": ["array_assembly"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_atlant"} -->

Two-block load-bearing colossus bracing the corners of the [Atlas Array](array_assembly) and the flanks of the [Cryo-Counting Hall](ac_mainframe).

- **Channels:** 0 | **Size:** 1x2x1 (places and drops as a single item).

#### Placement rules

1. Clear **2 vertical blocks**: in an Array, feet stand on **Layer 2** and shoulders on **Layer 3**.
2. Formed Atlants pivot outward automatically and do not connect external pipes.

>> Forged by my hand from flattened iron cores, the colossi stand unyielding beneath the crown yet turn their heavy heads to watch me pass.

### When Something Is Wrong
<!-- {"id": "array_diagnosis", "icon": "minecraft:spyglass", "x": 1, "y": 1, "parents": ["array_core"]} -->

#### Core messages
<!-- {"type": "table", "widths": [74, 74]} -->

| Message | Cause |
|---|---|
| Core alone | 8 ch., bottom face |
| Incomplete | block missing |
| Array OFFLINE | out of Source |
| Another core | duplicate core |
| No channels | line or pipe full |

**Right-click the Core** to reveal missing blocks with sparks.

## Network
<!-- {"id": "network", "icon": "golem_logix:basic_snow_pipe", "color": "9fe3f0"} -->
> pipes and channels

### Channels
<!-- {"id": "net_channels", "icon": "golem_logix:dense_frost_pipe", "x": 0, "y": 0, "gold": true} -->

#### Four channel limits

Every active network machine claims **1 channel**. To come online, free headroom must exist across every link from the Core:

- **Core total:** 8 (core alone), 16 (tower), 320..1 600 (array).
- **Bushing line:** 16 on a tower, 64..320 per array bushing.
- **Pipe stretch:** **16 channels** on a Basic Snow Pipe, **64 channels** on a Dense Frost Pipe.
- **Direct device chain:** touching devices pass at most **16 channels** (matching a basic pipe).

*One [Antigravity Reactor](src_multiblocks) on the network boosts every limit by **+25%** (`16->20`, `64->80`, `320->400`).*

#### Routing priority & channel costs

Shortest path wins: **Dense Pipes** first, then **Basic Pipes**, then chained devices.

- **1 channel:** terminals, Cabinet, Rewinder, buses, Interface, Manometer, Gatekeeper, Perforator, Gateway, Arithmometer, Counting Hall, Catalog, Concentrator, Roster, Ledger.
- **0 channels:** pipes, plugs, bushings, Valve, Counter, Void Valve, jars, Resonator, Saturator, Mixer, external Accelerators, Chronometer.

>> A channel in my network is no copper wire, but a taut thread of frozen runes. Each pipe holds only as many threads as its frost keeps solid; one thread too many thaws, leaving the far device quietly asleep.

### Cryogenic pipes
<!-- {"id": "net_pipes", "icon": "golem_logix:basic_snow_pipe", "x": 1, "y": 0, "parents": ["net_channels"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:basic_snow_pipe"} -->

Branch line for machine rows and terminals. Uses **0 channels**, carries **16 channels** (**20** with a Reactor).

<!-- {"type": "crafting", "recipe": "golem_logix:dense_frost_pipe"} -->

Heavy trunk line for routing bushing outlets. Uses **0 channels**, carries **64 channels** (**80** with a Reactor).

#### Wiring rules

1. Pipes snap automatically onto neighboring pipes, network devices, and Source jars (a brass reducer collar seals joints between dense and basic pipes).
2. Pipes ignore internal array blocks (Conduits, Casings, and Core side faces).
3. If more than 16 devices sit behind a basic pipe, excess blocks go offline: upgrade the trunk to a **Dense Frost Pipe** or isolate parallel lines with [Pipe Plugs](net_plugs).

>> I frosted the pipe glass so its soft glow never disturbs an unlit hall, while letting you watch my tiny pumpkin-headed snowman courier hurry past with a crate.

### Placing devices
<!-- {"id": "net_devices", "icon": "golem_logix:copper_drive_bay", "x": 2, "y": 0, "parents": ["net_pipes"]} -->

#### Chaining devices flush

Network devices pass channels straight through their housings, letting you place terminals, cabinets, and gateways side by side without pipes.

- **Chain cap:** up to **16 channels** in a row (the 17th chained device goes offline unless backed by a Dense Frost Pipe).
- **Source jars & Resonator:** touch any network node or pipe, use 0 channels, and **do not pass channels through themselves**.

#### Sample base layout
<!-- {"type": "image", "texture": "array_setup", "size": 126} -->

Source Jar at bushing, storage branch, and CPU branch.

#### Step-by-step first base

1. Place a **Cryo-Source Jar** (or Giga Jar) flush against an open face of a bushing or pipe.
2. Wire one bushing face to your **Copper Reel Cabinet** and **Cryo-Forge Workbench**.
3. Wire a separate bushing face to your **Cryo-Arithmometer**, Gateways, and factory buses so machine banks never crowd your storage branch.

### Planning a network
<!-- {"id": "net_plan", "icon": "minecraft:map", "x": 1, "y": 1, "parents": ["net_channels"]} -->

#### Scaling without bottlenecks

1. **Budget 1 channel** per cabinet, terminal, bus, gateway, and arithmometer.
2. **Past 8 devices:** raise your Core onto a starter tower (16 ch); **past 16**, complete the Atlas Array (320 ch).
3. **Long machine banks:** run a **Dense Frost Pipe** (64 ch) behind them rather than chaining devices directly (16 ch).
4. **Multiple rooms:** pull separate trunks from **different corner bushings** and separate touching runs with [Pipe Plugs](net_plugs).
5. **Megabases:** slot [Channel Expanders](array_expanders) into array walls and connect an [Antigravity Reactor](src_multiblocks) (+25%).

### Diagnostics
<!-- {"id": "net_diagnose", "icon": "minecraft:redstone_lamp", "x": 2, "y": 1, "parents": ["net_plan"]} -->

#### Status messages
<!-- {"type": "table", "widths": [66, 82]} -->

| Message | What to do |
|---|---|
| No Atlas Core | wire to the Core |
| No Source | fill & attach jar |
| No channels | dense pipe / bushing |
| Waiting for machine | add Import Bus |
| No gateway | insert punch card |
| Paused | check Redstone Mod |

#### In-world inspection tools

Hover `Ch X/Y` at the bottom of any terminal for a full summary.

- **RMB Bushing / Core:** prints line load or highlights missing multiblock parts.
- **Pipe tallies:** appear every 6th straight pipe (&3cyan&r, &6amber&r, &4red&r). Mount a [Channel Counter](net_counter) anywhere for 4-digit counts.

>> On every sixth straight pipe I perched a tiny gabled tally house where a cuckoo snowman flips numbered split-flaps as traffic climbs.

### Channel Counter
<!-- {"id": "net_counter", "icon": "golem_logix:channel_counter", "x": 3, "y": 1, "parents": ["net_diagnose"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:channel_counter"} -->

Live 4-digit scoreboard displaying active channels or maximum line capacity at the mounted block.

- **Channels:** 0 | **Pass-through:** never conducts network lines.

#### Mounting & modes

1. Place onto any network block or pipe: it picks a **pedestal** atop solid blocks, a **brass saddle** atop horizontal pipes, or a **shelf bracket** on side faces.
2. Read plaque colors (mirrored on the 4-digit rear strip): &3cyan&r spare room, &6amber&r filling up, &4red&r near limit, brass at `0000`.
3. **Right-click the counter** to toggle between **active channels** and golden **maximum capacity** plaques (`16`, `64`, up to `2 000`).

>> Inside this bannered walnut kiosk I set a step-stool for a miniature copper tallyman, who swaps plaques across four brass hooks by hand and sits to rest when Source goes dark.

### Pipe Plugs
<!-- {"id": "net_plugs", "icon": "golem_logix:pipe_plug", "x": 2, "y": -1, "parents": ["net_pipes"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:pipe_plug"} -->

Brass cap sealing off one chosen face of a cryogenic pipe.

- **Channels:** 0 | **Source jars:** never blocks attached jars.

#### Step-by-step usage

1. **Right-click a pipe** with a Pipe Plug near the face you want to disconnect.
2. To remove and recover the plug, **right-click the capped face** while holding another Pipe Plug.

Use plugs to **keep parallel bushing trunks from merging** and to prevent side machines from tapping into a passing dense trunk.

### Cryo-Frost Valve
<!-- {"id": "net_diode", "icon": "golem_logix:cryo_diode", "x": 2, "y": 2, "parents": ["net_plan"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_diode"} -->

One-way power bridge between two separate networks: passes **Source** along its arrow while isolating channels, storage, and crafting.

- **Channels:** 0 | **In-place rotation:** press **R** with a [Brass Setting Caliper](bus_caliper).

#### Subnet power diagram
<!-- {"type": "image", "texture": "cryo_diode_subnet", "size": 126} -->

Passes Source forward while blocking channels both ways.

#### Step-by-step subnet isolation

1. Build a standalone subnet with **its own Atlas Core** (such as a dedicated farm loop) leaving a 1-block gap to your main base pipe.
2. Place the **Cryo-Frost Valve** in the gap with its housing arrow pointing **from the main powered network toward the subnet**.
3. The subnet draws Source freely from your main jars while keeping 100% independent channels, disks, and orders.

>> I lapped the frozen gate inside this valve to stop channel runes dead while letting pure Source chill seep freely through.

### Cryo-Source Telegraph
<!-- {"id": "net_telegraph", "icon": "golem_logix:cryo_source_telegraph", "x": 3, "y": 0, "parents": ["net_devices"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_telegraph"} -->

Wireless bridge extending network channels and storage to distant outposts and across dimensions.

- **Carries:** up to **64 channels** (80 with a Reactor) | **Upkeep:** **2 Source/s** per active link | **Size:** 2x2x3.

#### Aetherial link diagram
<!-- {"type": "image", "texture": "telegraph_link", "size": 126} -->

Base (Write slot) -> Linkage card -> Outpost (Memory slot).

#### Step-by-step station linking

1. Clear a `2x2` footprint (3 blocks tall) for your base **Telegraph** and attach a cryogenic pipe to any block of its copper base.
2. Open the base station, place blank **Aetherial Linkages** into the **Write** slot to stamp the stack, and pull a card out.
3. Place a second Telegraph at your outpost, insert the card into its **Memory** slot, and add a range upgrade on **either** end if over **200 blocks** apart.
4. Keep both stations chunk-loaded and run pipes off the outpost base. One base station can feed unlimited outposts; clicking **RESET** invalidates all old cards bound to that station.

#### Range upgrades
<!-- {"type": "table", "widths": [76, 72]} -->

| Card | Range |
|---|---|
| none | 200 blocks |
| Aether Resonance Core | same dimension |
| Void-Glass Prism | any dimension |

Whichever end holds the stronger range card governs the link.

<!-- {"type": "crafting", "recipe": "golem_logix:aetherial_linkage"} -->

Address card (stamps up to 16 at once inside a base Telegraph's Write slot).

<!-- {"type": "crafting", "recipe": "golem_logix:aether_resonance_core"} -->

Range card extending a Telegraph link anywhere within the same dimension.

>> Rather than haul pipes to distant mines, I set a copper Morse operator at the base mast and stationed a top-hatted snowman in the upper lantern to signal through a gimbaled portal-mirror.

## Storage
<!-- {"id": "storage", "icon": "golem_logix:copper_drive_bay", "color": "e08c4a"} -->
> disks, cabinets, terminals

### Magnetic disks
<!-- {"id": "st_disks", "icon": "golem_logix:copper_disk_16k", "x": 0, "y": 0, "gold": true} -->

#### Overview & specs

Item storage cassettes mounted inside a [Copper Reel Cabinet](st_bay).

- **Capacity rule:** counts total items stored (**no limit on distinct item types**).
- **Sizes:** **1k** (1 000 items), **4k** (4 000), **16k** (16 000), **64k** (64 000), **256k** (256 000).
- **Exception:** damaged, enchanted, or custom-NBT gear costs **4 000 units** each (see [Equipment on disks](st_gear)).
- **Usage:** slot into a cabinet to use, or partition filters inside a [Cryo-Void Relief Valve](st_void_valve). Removed disks keep all contents intact.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_1k"} -->

Starter cassette holding 1 000 items.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_4k"} -->

Cassette holding 4 000 items.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_16k"} -->

Cassette holding 16 000 items.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_64k"} -->

Cassette holding 64 000 items.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_256k"} -->

Top-tier cassette holding 256 000 items.

>> Onto magnetic tape I record frozen item runes rather than raw weight, letting a chest full of iron rest light as a feather on a copper spool.

### Equipment on disks: read this!
<!-- {"id": "st_gear", "icon": "minecraft:diamond_chestplate", "x": 0, "y": 1, "parents": ["st_disks"], "gold": true} -->

#### The 4 000-unit rule

Any item carrying unique state is flagged with a **yellow `!`** in terminals and claims **4 000 units** of disk space (protecting server TPS from mob farms dumping thousands of mismatched swords).

- A **256k disk** holds **64** such pieces; **1k** and **4k** disks each accept at most **1** piece.
- **Costs 4 000 units:** anything damaged or enchanted (tools, weapons, armor), renamed non-stackables, and filled shulker boxes.
- **Costs 1 unit (normal):** fresh unenchanted gear, empty or filled buckets and fluid tanks, potions, and enchanted books.

#### Best way to store gear

1. Expose chests through a high-priority [Periscope](st_periscope) filtered to gear.
2. Void or smelt unwanted mob-farm gear drops before they reach network disks.

>> A blade scarred by battle or enchantments fits no shared stencil, so my archivist must freeze it onto the tape whole, spending room enough for four thousand plain runes.

### Cryo Fluid Disks
<!-- {"id": "st_fluid", "icon": "golem_logix:fluid_disk_16k", "x": 1, "y": -1, "parents": ["st_disks"]} -->

#### Overview & specs

Blue-lit cassettes storing fluids inside a [Copper Reel Cabinet](st_bay) (rejects solid items).

- **Unit:** millibuckets (**1 000 mB = 1 bucket**), with no cap on distinct fluid types.
- **Sizes:** **1k** (1 B), **4k** (4 B), **16k** (16 B), **64k** (64 B), **256k** (256 B).

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_1k"} -->

Fluid cassette holding 1 000 mB (1 bucket).

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_4k"} -->

Fluid cassette holding 4 000 mB (4 buckets).

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_16k"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_64k"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_256k"} -->

### Copper Reel Cabinet
<!-- {"id": "st_bay", "icon": "golem_logix:copper_drive_bay", "x": 1, "y": 0, "parents": ["st_disks"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_drive_bay"} -->

Main network drive bay housing up to **10 item or fluid magnetic disks**.

- **Channels:** 1 | **Size:** 2x2x1 (4 blocks from one item) | **Side mount:** accepts a [Cryo-Void Relief Valve](st_void_valve).

#### Placement & controls

1. Right-click with 1 block of clearance **above and to the right**: the `2x2` cabinet builds facing you.
2. Connect a pipe or adjacent device to **any of its 4 blocks**.
3. Right-click to insert disks (Shift-click) and set **priority** (higher priority receives deposits first and drains last). Breaking the cabinet drops all disks intact with every item preserved.

#### Front display legend

- **Tier labels (1k..256k):** items - copper, iron, gold, diamond, amethyst; fluids - sky blue, ice, blue ice, lapis, purpur.
- **Fill gauge:** &3cyan&r <65%, &6amber&r 65-85%, &4red&r >85%.

>> Behind the frosted display doors I built a miniature vault where copper archivists wheel crates through swinging doors while cassette reels spin by rune-light.

### Cryo-Void Relief Valve
<!-- {"id": "st_void_valve", "icon": "golem_logix:cryo_void_valve", "x": 1, "y": 1, "parents": ["st_bay"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_void_valve"} -->

Standalone **54-slot (9x6) cassette partitioning bench** and strict whitelist-only overflow vent for a [Copper Reel Cabinet](st_bay).

- **Channels:** 0 | **Safety:** only voids explicitly marked slots in Allow (whitelist) mode.

#### Step-by-step partitioning & voiding

1. Place the valve (standalone or **flush on any horizontal side wall of a Copper Reel Cabinet**) and insert an item or fluid disk to open its `9x6` filter grid (supports JEI drag-and-drop).
2. Configure rules: **Allow / Deny**, **Equal** (even `1/k` quota per whitelist slot), **Disk** (copy current disk contents), **Fuzzy** / MMB for `#tags`, **✎** inline cassette rename, and **Clear**.
3. To vent farm overflow, stay in **Allow** mode, **right-click empty-handed** on target whitelist slots (glows violet-cyan, or click **Void**), and place the disk inside a cabinet with a side-mounted Relief Valve. Blacklisted or unpartitioned disks never destroy items.

### Copper Reel Rewinder
<!-- {"id": "st_rewinder", "icon": "golem_logix:copper_reel_rewinder", "x": 0, "y": -1, "parents": ["st_disks"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_reel_rewinder"} -->

Tape deck migrating items/fluids between cassettes and storage, or recording the workshop disc.

- **1 channel** | Up to **28 accelerators** + Redstone Module.

#### Step-by-step usage

1. Wire the Rewinder to your network (inserted cassettes are never mounted as live network storage).
2. Pick direction: **Cassette -> Network** (drain disk into cabinets) or **Network -> Cassette** (pack matching stock onto the disk, honoring partitions without voiding).
3. Pick ejection rule: **When Done** (100% empty/full) or **When Idle** (ejects as soon as nothing moves). Hoppers and pipes automate **3 input** and **4 output** slots.
4. **Clockwork master disc:** insert any standard Music Disc into a powered Rewinder to engrave **Golem Logix - Clockwork** for **1 000 Source**.

>> Behind spoked copper reels and a cyan read-head, a copper hand turns the drive crank; on quiet evenings I used that same head to cut our workshop's rhythm onto records.

### Mine Hoist Storage Access
<!-- {"id": "st_terminal", "icon": "golem_logix:analog_terminal", "x": 2, "y": 0, "parents": ["st_bay"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:analog_terminal"} -->

Basic storage terminal for browsing, searching, depositing, and withdrawing all network items and fluids.

- **Channels:** 1 | **Connection:** touch any pipe, bushing, or active network device.

#### Grid click controls
<!-- {"type": "table", "widths": [66, 82]} -->

| Action | Result |
|---|---|
| LMB on item | take a stack |
| RMB on item | take half |
| MMB on item | take 1 |
| Shift+LMB | stack to inventory |
| LMB with item | insert all |
| RMB with item | insert 1 |
| Shift+click inv. | send to network |
| Ctrl+LMB | order autocraft |

#### Search, filters & window size

- **Search (`Tab` or `/`):** plain text matches names, `@mod` filters by mod ID (`@minecraft`), `#text` searches tooltips.
- **Right-edge buttons:** sort order (name / count / mod), direction, type (**Both / Items / Fluids**), **Craft** filter, and **Size** (normal / tall / full screen, shared across all terminals).
- **JEI hotkeys:** hover any entry and press **R** (recipes) or **U** (uses). The bottom bar displays disk fill and `Ch used/max`.

>> I built my first terminal like a mine shaft: inside the walnut booth, a copper hoistman works winch and lever to run crates up and down the frosted chute.

### Cryo-Forge Workbench
<!-- {"id": "st_crafting", "icon": "golem_logix:crafting_terminal", "x": 3, "y": 0, "parents": ["st_terminal"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:crafting_terminal"} -->

Primary workshop terminal combining full storage access with an auto-refilling **3x3** crafting grid and JEI recipe transfer.

- **Channels:** 1 | **Grid:** automatically refills spent ingredients from network disks.

#### Fast crafting & Precraft

- **Crafting grid:** click **v** to return the grid to storage (closing the window returns items too); **Shift+LMB** on the output crafts maximum batches.
- **JEI transfer (`+`):** pulls ingredients from storage and inventory (`Shift + "+"` loads full stacks; missing slots highlight red).
- **Precraft (`Ctrl + "+"`):** when missing ingredients have punch cards on the network, JEI's `+` glows turquoise. Press **Ctrl + "+"** (add `Shift` for a stack) to queue every missing intermediate in one order.

#### Blueprint Arbiter (recipe conflicts)

Whenever multiple mods share the exact same `3x3` layout, a brass split-arrow **Blueprint Arbiter** button lights up above the output slot:

1. Click the Arbiter button (right-click pins it), **scroll the mouse wheel** through variants, and **left-click** your desired output.
2. Or hold **Shift + Mouse Wheel** directly over the output slot. Pressing `+` in JEI locks onto the viewed recipe automatically.

>> Right beneath the sloped crafting tray I tucked a tiny smithy, where a copper smith hammers each vise-clamped blank beside a pulsing cryo-heart.

### Gatekeeper's Vault Booth
<!-- {"id": "st_security", "icon": "golem_logix:security_terminal", "x": 3, "y": 1, "parents": ["st_terminal"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:security_terminal"} -->

Multiplayer security terminal restricting who can open screens, access cabinets, queue crafts, or mine network blocks.

- **Channels:** 1 | **Owner (placer):** always keeps full access. Without a booth, the network stays public.

#### Identity card & permissions
<!-- {"type": "crafting", "recipe": "golem_logix:identity_punch_card"} -->

1. A player holds a blank **Identity Punch Card**, **right-clicks** in air to stamp their name, and hands it to the network owner.
2. The owner inserts the card into the **Vault Booth** and toggles 4 rights: **hopper** (insert), **dropper** (extract), **crafting table** (order autocrafts), and **pickaxe** (open/break network blocks).

*Creative-mode server operators bypass restrictions.*

>> To keep stray hands off my racks, I posted a monocled copper guard inside this arched vault with a key, code wheel, and iron semaphore flags.

### Fluids in the terminal
<!-- {"id": "st_fluids_ui", "icon": "minecraft:bucket", "x": 3, "y": -1, "parents": ["st_terminal", "st_fluid"]} -->

#### Viewing & scooping fluids

Every terminal and Chronometer lists fluids stored on [Cryo Fluid Disks](st_fluid) and tanks behind a [Periscope](st_periscope).

- **Display units:** in combined view, fluids show a droplet badge counted in buckets (`1 = 1 000 mB`); switch the right filter to **Fluids** to read exact `mB` inline.
- **Fill from storage:** hold an **empty bucket** (or fluid tank item) on your cursor and **left-click** a fluid row.
- **Pour into storage:** hold a **full bucket** or tank and click the fluid row (or **right-click** the grid in item view).

### Copper Tank
<!-- {"id": "st_tank", "icon": "golem_logix:copper_tank", "x": 2, "y": -1, "parents": ["st_fluid"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_tank"} -->

Standalone portable fluid tank storing **16 000 mB (16 buckets)** of one fluid.

- **Channels:** 0 | **When broken:** preserves all stored fluid and capacity | **Gauge axis (`Z/X`):** press **R** with a [Brass Setting Caliper](bus_caliper).

#### Usage & bucket mode

1. **Placed block:** fill or drain via right-click with buckets, network buses, or modded fluid pipes on any face. Right-click empty-handed to read volume; comparators read fill level; tanks stack into columns.
2. **Bucket mode (`Shift + Right-Click` in hand):** scoops fluid source blocks or cauldrons directly on right-click (or pours a bucket out when full) instead of placing the block.

#### Merging tanks
<!-- {"type": "crafting", "grid": ["golem_logix:copper_tank", "golem_logix:copper_tank", "", "", "", "", "", "", ""], "result": "golem_logix:copper_tank"} -->

Combine **2 to 9 Copper Tanks** in a crafting grid (empty or holding the same fluid) into **one single-block tank** with combined capacity up to **1 024 000 mB** and all fluid preserved.

>> Rather than scrap the hollow copper chests left behind when golems woke, I fitted them with four sight-glasses and twin brass gauges as portable tanks.

### Periscope
<!-- {"id": "st_periscope", "icon": "golem_logix:periscope_storage_bus", "x": 2, "y": 1, "parents": ["st_bay"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:periscope_storage_bus"} -->

External storage bus exposing any chest, barrel, drawer, or fluid tank directly to network storage without moving items onto disks.

- **Channels:** 1 | **Upgrades:** Fuzzy Card, Redstone Module.

#### External storage diagram
<!-- {"type": "image", "texture": "periscope_external_storage", "size": 126} -->

Periscope lens flush against chest or tank -> live terminal stock.

#### Step-by-step setup & access modes

1. Aim the Periscope's **round monocle lens** flush against a chest, drawer, tank, or modded vault, and connect a cryogenic pipe to any rear/side face.
2. Right-click to set **priority** (higher priority receives incoming items ahead of reel cabinets).
3. Configure its **9 filter slots** (**allow / deny list**; empty-hand click on a bucket slot toggles **Fluid / Item** mode) and **access mode**:
   - **Two-way (chest):** read and write.
   - **Insert only (hopper):** dumps items in without listing them in terminals (ideal for trash sinks).
   - **Extract only (dropper):** reads contents without depositing more.

## Buses
<!-- {"id": "buses", "icon": "golem_logix:vacuum_import_bus", "color": "d4a017"} -->
> vacuum and pneumatics

### Interaction buses
<!-- {"id": "bus_intro", "icon": "golem_logix:vacuum_import_bus", "x": 0, "y": 0, "gold": true} -->

#### Core rules for all buses

Buses transfer items and fluids automatically between your network and adjacent blocks.

- **Channels:** **1 channel** per bus.
- **Base speed:** up to **16 items** or **1 000 mB** per cycle (2.5 cycles/s = **40 items/s**, scaling up to **2 560 items/s**).
- **Facing:** aim the active front face (funnel, nozzle, lens, or golem) **flush against the target block**; the other 5 sides accept network pipes.
- **Loop protection:** buses never push items back into the same container they pulled from, even alongside a Periscope. Their half-block profile lets you walk over pipes and buses like steps.

### Vacuum import bus
<!-- {"id": "bus_import", "icon": "golem_logix:vacuum_import_bus", "x": 1, "y": -1, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:vacuum_import_bus"} -->

Pulls items and fluids out of an adjacent chest, furnace, or tank into network disks.

- **Channels:** 1 | **Base rate:** 40 items/s (2 500 mB/s) | **Upgrades:** up to 28 accelerators, Fuzzy Card, Redstone Module.

#### Step-by-step setup

1. Mount the **funnel flush against the output face** of a furnace, chest, or tank (underneath furnaces) and connect a pipe.
2. **Empty filter** pulls everything; filled slots match listed items/fluids (**allow / deny** toggle).
3. Awaited autocraft outputs route **straight into the active arithmometer** even when disks are full.

### Injector export bus
<!-- {"id": "bus_export", "icon": "golem_logix:injector_export_bus", "x": 1, "y": 0, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:injector_export_bus"} -->

Pushes filtered items or fluids from network storage into an adjacent chest, machine, or tank.

- **Channels:** 1 | **Empty filter:** outputs nothing | **Upgrades:** up to 28 accelerators, Autocraft, Fuzzy, Redstone.

#### Step-by-step setup & stock limits

1. Point the **steel nozzle flush into the target input face** (top of a vanilla furnace for ore, side for fuel) and attach a network pipe.
2. Place items or fluid buckets into the **9 filter slots** (left button cycles **in order**, **round robin**, or **random**; with an **Autocraft Module**, missing items queue automatically on your arithmometers).
3. **Exact Keep limit:** **scroll the mouse wheel** over any filled filter slot (`Shift` steps by stacks or `10B`), or **empty-hand left-click / middle-click** the slot to maintain an exact stock count in the target block (`0` = unlimited feed) and toggle buckets between **Fluid (`mB`) / Item** mode.

### Mason's Formation Bus
<!-- {"id": "bus_formation", "icon": "golem_logix:formation_bus", "x": 2, "y": -1, "parents": ["bus_export"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:formation_bus"} -->

Pulls filtered blocks from network storage and places them straight into the open block space in front.

- **Channels:** 1 | **Empty filter:** places nothing | **Upgrades:** up to 4 accelerators, Autocraft, Redstone.

#### World-interaction diagram
<!-- {"type": "image", "texture": "world_buses_mason_hewer", "size": 126} -->

Mason places blocks -> Hewer harvests drops into storage.

#### Step-by-step setup

1. Aim the front copper golem face at the target air/fluid cell (for example underneath an [Essentia Cryo-Cauldron](essentia_cauldron) to replace ice) and wire a pipe to any of the other 5 sides.
2. Add at least one block to its **filter slots**.
3. Use the left buttons to pick **selection order** (in order / round robin / random) and **fluid replacement** (overwrite water/lava vs place into dry air only).

>> For tireless masonry I seated a copper bricklayer waist-deep in the front collar, laying stone straight off the network stream.

### Hewer's Annihilation Bus
<!-- {"id": "bus_annihilation", "icon": "golem_logix:annihilation_bus", "x": 2, "y": -2, "parents": ["bus_import"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:annihilation_bus"} -->

Mines blocks, right-clicks items, or attacks mobs in the cell ahead, pulling all drops straight into storage.

- **Channels:** 1 | **Speed:** set by the slotted tool (cryo-accelerators do not fit) | **Upgrades:** Autocraft, [Plasma Temper](plasma_temper), Redstone.

#### Paired with Mason's Bus
<!-- {"type": "image", "texture": "world_buses_mason_hewer", "size": 126} -->

Automated block conversion loop between Mason and Hewer.

#### Step-by-step setup & click modes

1. Point the iron-golem alcove at the block, crop, or mob kill cell and wire a pipe to any other face.
2. **Tool slot:** an empty slot mines and fights at unbreakable iron tier. Insert a tool with **Efficiency, Fortune, or Silk Touch** to apply its enchants (an **Autocraft Module** auto-replaces broken tools and consumables like bone meal).
3. Pick an action mode on the left:
   - **Left click:** mines blocks (pauses while storage is full).
   - **Right click:** uses the held item or hand on a timer (levers, shearing, hoes, bone meal).
   - **Attack:** strikes mobs at full strength without knockback (spares players, pets, and named mobs; accepts spawn eggs in filter).
4. Left toggles also control **Sneaking**, **Allow / Deny filter** (empty allow-list pauses), and **Grown only** (ripe crops and adult mobs only).

>> Inside this brass alcove I stationed a miniature iron golem who swings pick or blade without tiring and sweeps every shard straight into storage.

### Filters
<!-- {"id": "bus_filters", "icon": "minecraft:hopper", "x": 2, "y": 0, "parents": ["bus_import", "bus_export"]} -->

#### Ghost slot controls

All 9 filter cells in buses and Periscopes are ghost slots that never consume your items.

- **Set slot:** click with a carried item, `Shift+LMB` from inventory, or drag directly from **JEI**.
- **Clear slot:** `RMB` empty-handed or `Shift+LMB` on the cell.
- **Slot settings dialog:** **empty-hand left-click or middle-click** any filled slot to pick `#tags` (with a Fuzzy Card installed; `Ctrl+LMB` cycles tags inline), set exact Export Bus stock limits (also adjustable via **mouse wheel** right over the slot), or switch fluid containers between **Fluid / Item** mode.

### Bus upgrades
<!-- {"id": "bus_upgrades", "icon": "golem_logix:compressed_coprocessor", "x": 2, "y": 1, "parents": ["bus_import", "bus_export"], "gold": true} -->

#### Upgrade column

The right-hand slot column inside machine windows accepts matching upgrades via `Shift+LMB`:

- **Compressed Cryo-Accelerator:** stacks up to **28** in one slot on Import/Export Buses, Rewinder, Cauldron, Tower, and Prometheus Cage (up to **4** in Mason, Mixer, Interface, and Mana Receiver).
- **Autocraft Module:** auto-orders missing items in Export, Mason, Hewer, Interface, and Manometer.
- **Redstone Module:** enables redstone signal control.
- **Fuzzy Card:** ignores durability/NBT (`≈`) or matches item tags (`#`) across buses, Periscope, and Interface.

#### Compressed Cryo-Accelerator
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["golem_logix:cooling_coprocessor"], "outputs": ["golem_logix:compressed_coprocessor"]} -->

> 1 000 Source inside an assembled 3x3x2 Mana Saturator.

Compresses a full Cryo-Accelerator into a slot-sized speed upgrade.

#### Bus throughput table
<!-- {"type": "table", "widths": [60, 34, 54]} -->

| Upgrades | Per move | Per second |
|---|---|---|
| none | 16 | 40 |
| 1 | 33 | 132 |
| 2 | 55 | 220 |
| 4 | 100 | 400 |
| 8 | 190 | 760 |
| 16 | 370 | 1480 |
| 28 | 640 | 2560 |

Fluid rates scale together: `1 000 mB` bare, `12 500 mB` at 4 upgrades, and `83 750 mB` at 28.

#### Server TPS safety

- **Adaptive sleep:** idle buses sleep up to 2 s and wake instantly on block or storage changes with zero throughput loss.
- **Profiling:** `/golemlogix_buses` reports live ops/s and tick usage; `busMaxMillisPerTick` and `craftMaxMillisPerTick` (default 10 ms) cap per-tick server load.

<!-- {"type": "crafting", "recipe": "golem_logix:autocraft_module"} -->

Queues missing filtered items on arithmometers (at most once per 2 s per slot).

<!-- {"type": "crafting", "recipe": "golem_logix:redstone_module"} -->

Adds a redstone behavior toggle button on the left side of supported windows.

<!-- {"type": "crafting", "recipe": "golem_logix:fuzzy_card"} -->

Unlocks NBT-ignoring (`≈`) and `#tag` matching inside the filter slot dialog.

### Redstone
<!-- {"id": "bus_redstone", "icon": "golem_logix:redstone_module", "x": 3, "y": 1, "parents": ["bus_upgrades"]} -->

#### Four module modes
<!-- {"type": "table", "widths": [66, 82]} -->

| Mode | Runs when |
|---|---|
| Ignore | always |
| With signal | redstone on |
| Without signal | redstone off |
| Per pulse | 1 cycle per edge |

The mode button appears on the left margin as soon as a **Redstone Module** is slotted.

#### Per-machine behavior

- **Buses & Stamping Gateway:** gate transfers by signal level, or move **1 batch per pulse**.
- **Periscope & Catalog:** toggle storage or recipe visibility by signal (no pulse mode).
- **Cryo-Arithmometer:** pauses active computation, or advances **1 craft step per pulse**.
- **Mana Saturator:** **right-click the hull** with a module to insert or cycle modes (`Shift+RMB` empty-handed removes).

### Brass Stock Manometer (Warden)
<!-- {"id": "bus_manometer", "icon": "golem_logix:stock_manometer", "x": 4, "y": 1, "parents": ["bus_redstone"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:stock_manometer"} -->

Monitors network stock of one item or fluid and outputs redstone across configured thresholds.

- **Channels:** 1 | **Upgrade:** an **Autocraft Module** also emits while the network is actively crafting that item.

#### Step-by-step threshold setup

1. Set an item, bucket, or JEI ghost and scroll **mouse wheel** over the slot (or **LMB / MMB**) to set **Switch on** and **Switch off** marks.
2. Pick mode on the left: **Torch** (`>=` mark), **Lever** (`<=` mark, e.g. on `500`, off `2 000`), or **Comparator** (`0..15`).
3. Power emits on all 6 faces; side buttons (`auto / always / never`) only toggle visual bridges.

>> Out from the dial I laid thin copper bridges, across which my tiny courier sprints with redstone dust faster and faster as signal strength rises.

### Layouts
<!-- {"id": "bus_examples", "icon": "minecraft:furnace", "x": 3, "y": 0, "parents": ["bus_filters"]} -->

#### Always-on furnace (3 channels)

To smelt all incoming ore continuously without crafting orders:

1. **Top face:** Export Bus filtered to raw ore.
2. **Side face:** Export Bus filtered to coal (optional `Keep: 16` limit).
3. **Bottom face:** Import Bus pulling ingots back to disks.

#### On-demand processing (2 channels)

To smelt exact ordered batches, replace the export buses with one [Stamping Gateway](ac_machines) (using a [Diamond-Dusted Punch Card](ac_diamond_card) to feed ore on top and fuel on the side) paired with the bottom Import Bus.

### Golem Interface
<!-- {"id": "bus_interface", "icon": "golem_logix:golem_interface", "x": 1, "y": 1, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:golem_interface"} -->

All-sided `6-in-1` hub acting as a **two-way pipe buffer** or **stationary drop Magnet-Collector**.

- **1 channel** | Up to 4 accel., Autocraft, Fuzzy, Redstone, [Aspirator](eg_aspirator) tab.

#### Two operating modes
<!-- {"type": "image", "texture": "golem_interface_modes", "size": 126} -->

Left: pipe I/O buffer; right: Aspirator magnet collector.

#### Setting up both modes

1. **Mode 1 - Standard I/O buffer (no Aspirator):**
   - Set target items or fluids (via bucket; button underneath switches **droplet** `mB` vs **square** bucket item) in the top row to keep stocked for external hoppers and pipes on all 6 faces.
   - Anything pushed or piped in from outside enters network disks immediately (prioritizing active autocraft orders).
2. **Mode 2 - Stationary Magnet-Collector:**
   - Open the right brass tab and insert an **Aetherial Aspirator**: pipe I/O shuts off while a stationary collector vacuums drops within **1..11 m** across **54 filter slots** straight into storage at zero Source cost (`Golem: ON/OFF` hides the 3D figure). Remove the Aspirator to restore Mode 1.

>> I fitted every port with intake turbines and side brass metronomes that tick in rhythm while stock moves, beating faster with added accelerators.

### Brass Setting Caliper
<!-- {"id": "bus_caliper", "icon": "golem_logix:brass_setting_caliper", "x": 0, "y": 1, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:brass_setting_caliper"} -->

Precision workshop tool for one-click machine configuration copy/paste and lossless in-place block rotation.

- **Channels:** 0 | **Cost:** 0 Source.

#### Copying settings & upgrades

1. **Shift + Right-Click a device:** records modes, output face, priority, redstone setting, all filter/stock slots, and installed upgrades onto its punch tape.
2. **Right-Click a compatible device:** pastes the full setup. In Survival, it automatically **pulls required upgrades from your inventory** and refunds surplus modules.
3. **Shift + Right-Click air:** clears the tape. Supports all buses, Periscope, Interface, Gateway, Rewinder, Manometer, Order Ledger, Reel Cabinet, Telegraph, and Cryo-Pump.

#### Rotating blocks in place (`[R]`)

Hold the Caliper, aim at a block, and hold **R** (rebindable): pick an orientation on the **Vernier Gimbal Dial** by mouse or wheel and release `R` / left-click (right-click cancels). Rotates buses, Cryo-Frost Valves, Gateway output sides, cabinet-mounted Void Valves, **Copper Tank** gauge axes, and vanilla blocks with zero item loss.

## Autocrafting
<!-- {"id": "autocraft", "icon": "golem_logix:cryo_calculator", "color": "5ec8ff"} -->
> punch cards and cryo-arithmometers

### From recipe to result
<!-- {"id": "ac_overview", "icon": "golem_logix:cryo_calculator", "x": 0, "y": 0, "gold": true} -->

#### Four autocrafting blocks

Autocrafting builds multi-step item and fluid chains for **2 Source per crafting step**:

1. [Copper Card Perforator](ac_cards): stamps recipes onto punch cards.
2. [Stamping Gateway](ac_provider) (or [Punch Card Catalog](ac_catalog)): registers cards on the network and feeds machines.
3. [Cryo-Arithmometer](ac_cpu) (or [Cryo-Counting Hall](ac_mainframe)): plans the recipe tree, reserves stock, and executes steps.
4. [Terminal](ac_order): launches orders via `Ctrl+LMB` and delivers finished batches to storage.

#### Core capabilities

- **Inside the arithmometer (no external machine):** **Crafting**, **Stonecutting**, and **Smithing** cards.
- **External machines:** **Processing** cards (furnaces, crushers, mixers, Saturator, altars) via a Stamping Gateway and Import Bus.
- **Exact batching:** orders always produce the requested count on top of existing stock while pulling stored intermediates first.

>> My golems cannot read ink; copper fingers read punched holes alone. Every perforation fixes one recipe rune that they trace without error across a thousand runs.

### Punch cards and the Card Perforator
<!-- {"id": "ac_cards", "icon": "golem_logix:pattern_encoder", "x": 1, "y": -1, "parents": ["ac_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_punch_card"} -->

Blank punch cards for encoding recipes (24 cards per craft).

<!-- {"type": "crafting", "recipe": "golem_logix:pattern_encoder"} -->

Recipe stamping bench. Claims **1 channel** when wired, though card encoding works standalone offline too.

#### Four encoding modes

Pick a mode tab below the grid (clicking **`+` in JEI** switches tabs and fills slots automatically):

- **Crafting:** `3x3` crafting-table grid; output resolves automatically (executes inside arithmometers).
- **Processing:** up to 9 item/fluid inputs and 3 outputs for external machines (`LMB/RMB` steps count, **MMB** opens exact item or `mB` entry, and **x2** / **/2** scale the entire batch).
- **Stonecutting & Smithing:** 1 input + output picker on the right (Stonecutting), or `Template + Base + Addition` preserving enchants and durability (Smithing). Both execute directly inside arithmometers.

Click **Punch** to stamp; dropping an existing encoded card into either card slot unpacks its recipe automatically for editing.

#### Fuzzy mode (`≈`) & Blueprint Arbiter

- **Fuzzy mode (`≈`):** accepts valid recipe substitutes (such as any wood planks) once exact stock runs out. On **Processing** inputs, **MMB** opens a `#tag` picker (`Ctrl+LMB` cycles tags inline).
- **Blueprint Arbiter:** when multiple recipes share identical inputs (across Crafting, Smithing, or single-input furnace cooking in Processing mode), click the split-arrow button beside the output slot (or `Shift + Mouse Wheel`) to lock the exact variant onto the card.

### Diamond-Dusted Punch Card
<!-- {"id": "ac_diamond_card", "icon": "golem_logix:diamond_punch_card", "x": 1, "y": -2, "parents": ["ac_cards"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:diamond_punch_card"} -->

Upgraded punch card routing different ingredients of one recipe into **different faces of the same machine** from a single Gateway (upgrading an encoded card preserves its recipe).

#### Step-by-step side routing

1. Stamp a Processing recipe (for example raw ore + coal) onto a Diamond-Dusted Punch Card.
2. Hold the card and press **Shift + Right-Click in air** to open the side-routing dialog.
3. Click `LMB` / `RMB` on each input slot to pick its target machine face: **Auto** (Gateway face), **Up**, **Down**, **North**, **South**, **East**, or **West** (`MMB` resets to Auto).
4. Insert the card into **one Stamping Gateway** touching a blast furnace or brewing stand: the Gateway delivers every input atomically to its assigned face (waiting cleanly if any side is full). Re-stamping preserves assigned faces.

### Stamping Gateway
<!-- {"id": "ac_provider", "icon": "golem_logix:pattern_provider", "x": 1, "y": 0, "parents": ["ac_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:pattern_provider"} -->

Holds up to **9 punch cards** on the network and pushes recipe batches into adjacent machines.

- **Channels:** 1 | **Built-in return buffer:** item return slots + 3x 16 000 mB fluid tanks | **Upgrade:** Redstone Module.

#### Step-by-step setup & modes

1. Mount the Gateway **flush against a machine's input face**, connect a network pipe, and insert encoded cards (multiple touching machines receive batches round-robin).
2. Configure left-side toggles:
   - **Output side (sun / arrow):** push into any touching non-network block, or lock strictly to one side (rotatable via **R** with a Caliper).
   - **Blocking mode (hopper / clock):** **clock** mode waits for the previous batch's output to return before feeding the next batch, preventing mixed-ingredient jams.
3. Click **✎** in the header to rename the Gateway for quick lookup in the **Schematic Concentrator**, **Crafting Roster**, and Jade. Golem Logix machines with auto-output push results straight back into the Gateway with no Import Bus needed.

### Cryo-Arithmometer
<!-- {"id": "ac_cpu", "icon": "golem_logix:cryo_calculator", "x": 1, "y": 1, "parents": ["ac_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_calculator"} -->

Autocrafting CPU running **1 order** at a time, executing Crafting/Stonecutting/Smithing steps internally and driving Gateways. **1 channel**, **2 Source per step**.

<!-- {"type": "crafting", "recipe": "golem_logix:cooling_coprocessor"} -->

External cooling bellows (**0 channels**): place flush against an arithmometer to boost craft speed.

#### Speed & co-processing

- **Base:** **2 crafts/s** (10 ticks per step).
- **External Accelerators (up to 4 touching):** **+1 craft/s** each.
- **Slotted Compressed Accelerators (up to 4):** **+2 crafts/s** each (cap: **14 crafts/s**).
- **Co-processing:** idle arithmometers automatically lend steps to the largest active job (Redstone Module isolates the CPU to its signal).

#### Job states
<!-- {"type": "table", "widths": [70, 78]} -->

| State | Meaning |
|---|---|
| Computing | running steps |
| Waiting for machine | needs Import Bus |
| No gateway | card offline |
| No machine | no target block |

#### Job states (more)
<!-- {"type": "table", "widths": [70, 78]} -->

| State | Meaning |
|---|---|
| Not enough Source | refill jars |
| Invalid pattern | recipe changed |
| Delivering | disks are full |
| Paused | Redstone Module |

>> Behind the glass my brass counting drums spin, while on the roof a snowman crew under a black-masked Atlant foreman tosses frost parts into a hovering model until the carriage bell chimes.

### Ordering in the terminal
<!-- {"id": "ac_order", "icon": "golem_logix:crafting_terminal", "x": 2, "y": 0, "parents": ["ac_cards", "ac_provider", "ac_cpu"], "gold": true} -->

#### Step-by-step ordering

1. Open any terminal or Chronometer (toggle the right-hand **Craft** button to list craftable items only).
2. **Ctrl + LMB** any craftable item or fluid (or plain LMB an out-of-stock entry marked **C**).
3. Enter a quantity (up to `9 999 999`) or click `±1 / ±10 / ±64`.
4. Click **Preview** to inspect required stock and shortages in chat, or **Start** to launch right away.

*Inside a Cryo-Forge Workbench, `Ctrl + "+"` from JEI queues every missing sub-craft in one click.*

#### Reservation & safe abort

- At launch, all required stock is **reserved straight into the arithmometer** so buses and players cannot pull ingredients mid-job.
- Clicking **Abort** (or breaking the CPU) safely refunds every reserved item and fluid back to network storage.

### Cryo-Counting Hall
<!-- {"id": "ac_mainframe", "icon": "golem_logix:cryo_mainframe", "x": 2, "y": 2, "parents": ["ac_cpu"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_mainframe"} -->

Multiblock mainframe (`5x2x2` with Atlants) housing up to **12 Cryo-Arithmometers** for **24 parallel x2-speed CPU cores** on a single channel.

- **Channels:** **1 channel** total | **Upgrades:** up to 6 Compressed Cryo-Accelerators.

#### Materials
<!-- {"type": "checklist", "variant": "mainframe"} -->

Toggle the ghost preview (**Y** lock, **N** clear): place the Counting Hall at bottom-front center framed by **5 Glass** blocks, **6 Atlas Casings** behind, and **2 Atlants** on the front flanks. Without a copper golem mod, use two **Chilled Copper Golems**.

#### Assembled Counting Hall
<!-- {"type": "image", "texture": "cryo_mainframe_setup", "size": 126} -->

Up to 12 Arithmometers (24 x2 threads) on 1 channel.

#### Step-by-step assembly & startup

1. Build the `3x2x2` cabinet following the preview and stand one **Atlant** on either side of the front row (right-click the controller to check missing parts).
2. Connect a network pipe to **any block** of the assembled hall (uses 1 channel total).
3. Right-click to load up to **12 Cryo-Arithmometers** (each adds 2 independent CPU cores at 2x speed) plus up to **6 Compressed Cryo-Accelerators** on the right.

>> Uniting twelve arithmometers between two Atlants, I set a clockwork rune wall spinning behind glass doors while twin snowman brigades assemble orders supplied by tiny copper archivists.

### Punch Card Catalog
<!-- {"id": "ac_catalog", "icon": "golem_logix:punch_card_catalog", "x": 2, "y": -1, "parents": ["ac_provider", "ac_cards"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:punch_card_catalog"} -->

Multiblock archive (`5x2x2`) holding up to **1 728 punch cards** for internal CPU recipes (**Crafting, Stonecutting, and Smithing**).

- **Channels:** **1 channel** total | **Expansion:** 1 Gateway = +27 slots (up to 64 Gateways) | **Upgrade:** Redstone Module.

#### Materials
<!-- {"type": "checklist", "variant": "catalog"} -->

Toggle the ghost preview (**Y** lock, **N** clear): set the Catalog at bottom-front center framed by **5 Bookshelves**, **6 Copper Blocks** (any oxidation/wax) behind, and **2 Copper Blocks topped with Copper Golem Statues** on the front flanks.

#### Assembled Catalog
<!-- {"type": "image", "texture": "punch_card_catalog_setup", "size": 126} -->

Up to 1 728 internal CPU cards on 1 channel.

#### Step-by-step assembly & filing

1. Assemble the archive and connect a network pipe to any block (disassembly preserves exact copper patina and wax, keeping cards inside the Catalog block).
2. Open the Catalog and insert regular **Stamping Gateways** into the right expansion slot: each Gateway unlocks **27 card slots** (64 Gateways = **1 728 slots**).
3. Store all **Crafting**, **Stonecutting**, and **Smithing** cards here (keep **Processing** machine cards inside Gateways mounted on their machines). A **Redstone Module** toggles the entire archive by signal.

>> I designed this archive to keep the exact patina of its flanking statues: on assembly they wake waving punch cards, roof letter-drums spin under steam, and a central porthole shows my sorter within.

### Cryo Schematic Concentrator
<!-- {"id": "ac_concentrator", "icon": "golem_logix:schematic_concentrator", "x": 3, "y": -1, "parents": ["ac_catalog"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:schematic_concentrator"} -->

Central pattern console for viewing, searching, and editing punch cards across every Gateway and Catalog on your network from one window.

- **Channels:** 1 | **Beacon ping:** 15-second through-wall Gateway highlight.

#### Remote management diagram
<!-- {"type": "image", "texture": "schematic_concentrator_setup", "size": 126} -->

Remote card access across every Gateway and Catalog.

#### Step-by-step console usage

1. Wire the Concentrator onto your network right beside your **Copper Card Perforator**.
2. Open it to browse all online Gateways and Catalogs grouped by role (**Crafting table**, sections per target **machine or multiblock**, and **No machine** at the bottom to catch misplaced cards).
3. **Shift + LMB** a freshly punched card in your inventory to file it automatically into an open slot, or drag cards across rows. Filter via the bottom search bar, and click **◎** (`Shift+LMB` keeps the GUI open) to highlight any Gateway through walls for 15 s.

>> To spare myself rounds across the shop floor, I built this desk: flipping its twin brass levers fans five glowing punch cards out of the octagonal frost lens.

### Crafting Roster
<!-- {"id": "ac_monitor", "icon": "golem_logix:recipe_monitor", "x": 2, "y": 1, "parents": ["ac_cpu"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:recipe_monitor"} -->

Live dispatch monitor tracking every running Cryo-Arithmometer and stalled crafting job across your network.

- **Channels:** 1 | **Controls:** step inspection, job abort, and 15s beacon locator.

#### Inspecting & locating jobs

1. Select any active **Cryo-Arithmometer** or **Counting Hall** core in the left list.
2. Inspect final output, active sub-step, remaining intermediate counts, and items awaited from external machines on the right.
3. Click **Locate**, the reticle **◎**, or any awaited item slot to project a **15-second through-wall Cryo-Beacon** onto the stalled Gateway or CPU, or click **Abort** to refund reserved items to storage.

>> Into the starry porthole I set active punch cards orbiting; the moment an external machine stalls, its card ticks softly and blinks red once a second.

### Copper Order Ledger (Storekeeper)
<!-- {"id": "ac_stock_requester", "icon": "golem_logix:stock_requester", "x": 3, "y": 2, "parents": ["ac_monitor"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:stock_requester"} -->

Maintains target stock of items and fluids by queuing orders on idle arithmometers.

- **1 channel** | Up to 1 stack or 16 B per batch.

#### Step-by-step quota setup

1. Drag items or fluids from JEI (or click with an item/bucket) into the ledger slots.
2. Adjust target stock via **mouse wheel** right over the slot, or **empty-hand left-click / middle-click** (`0` disables; the **Fluid / Item** toggle switches buckets between raw `mB` and filled containers).
3. Read corner status pips: **green** = quota met, **cyan** = crafting, **yellow** = missing pattern, **red** = missing ingredients.

>> I enchanted the ledger desk so tracked wares draw themselves across its pages, while the poppy on my clerk golem's antenna glows green when full or blinks yellow and red on shortages.

### Machine steps
<!-- {"id": "ac_machines", "icon": "minecraft:blast_furnace", "x": 3, "y": 0, "parents": ["ac_order"]} -->

#### Processing loop diagram
<!-- {"type": "image", "texture": "autocraft_machine_step", "size": 126} -->

Gateway feeds inputs -> Import Bus returns outputs.

#### Step-by-step machine autocrafting

1. Open the **Copper Card Perforator**, pick the **Processing** tab, set inputs and outputs (such as `1 raw iron -> 1 iron ingot`), and punch the card.
2. Mount a **Stamping Gateway** flush against the machine's input face (top of furnaces for ore, side for fuel, or route multiple sides from one Gateway with a [Diamond-Dusted Punch Card](ac_diamond_card)), wire it to your pipes, and insert the card.
3. Mount a **Vacuum Import Bus** on the machine's output face (underneath furnaces) wired to the same network (Golem Logix machines with auto-output return items straight into the Gateway with no Import Bus).
4. Ensure an online **Cryo-Arithmometer** is connected and order the output in your terminal.

### Liquid Cryo-Source
<!-- {"id": "ac_cryo", "icon": "golem_logix:fluid_ghost", "x": 3, "y": 1, "parents": ["ac_machines"]} -->

#### On-demand synthesis rules

**Liquid Cryo-Source** never spawns in the world, cannot be scooped in a bucket, and never sits on fluid disks: the network condenses it on demand from **Source** whenever automation pulls it.

- **Ratio:** **1 Source = 1 mB** (unused surplus from aborted orders evaporates back to the aether).
- **Setting in filters or cards:** drag the fluid ghost from **JEI** or click the slot while holding a **Cryo-Source Jar** / Source Jar (`LMB/RMB` steps by `250 mB`, `MMB` sets exact `mB`).

#### Network output diagram
<!-- {"type": "image", "texture": "cryo_source", "size": 126} -->

Left: continuous Export Bus; right: batched Gateway.

#### Three ways to supply machines

1. **Continuous feed (Injector Export Bus):** mount an Export Bus on a tank or [Cryo-Mixer](cryo_mixer) with Liquid Cryo-Source in its filter.
2. **Recipe batches (Stamping Gateway):** add Liquid Cryo-Source to a **Processing** card's inputs and place it in a Gateway touching the machine (craftable fluids can also return via the Gateway's 3 fluid tanks or an Import Bus).
3. **External pipe buffer (Golem Interface):** set Liquid Cryo-Source in a top Interface stock slot in droplet mode so external fluid pipes can draw it freely.

### Common problems
<!-- {"id": "ac_faq", "icon": "minecraft:barrier", "x": 4, "y": 0, "parents": ["ac_machines"]} -->

#### Quick troubleshooting checklist

- **Stuck on "Waiting for machine":** verify an Import Bus with an active channel sits on the machine's output face and the produced item matches the card's output exactly.
- **"No gateway" / missing recipe:** confirm the card sits in an online Gateway or Catalog with a channel (**Processing** cards do not run inside Catalogs).
- **"Invalid pattern":** a modpack recipe changed; re-stamp the card in the Perforator.
- **"Delivering":** storage disks are full; add cassettes to a cabinet and the order finishes automatically.
- **"Paused by redstone":** check Redstone Module settings on the CPU, Gateway, or Catalog.

## Chronometer and late game
<!-- {"id": "endgame", "icon": "golem_logix:portable_chronometer", "color": "c08cff"} -->
> wireless access and the eternal aether

### Portable Chronometer
<!-- {"id": "eg_chrono", "icon": "golem_logix:portable_chronometer", "x": 0, "y": 0, "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:portable_chronometer"} -->

Wireless pocket terminal with a built-in `3x3` crafting grid, JEI recipe transfer, and precrafting.

- **Channels:** 0 | **Buffer:** **10 000 Source** (**20 Source** to open, **2 Source/s** open) | **Base range:** 64 blocks.

#### Step-by-step binding & use

1. **Shift + Right-Click your Atlas Core** with the Chronometer to bind it (keep the Core's chunk loaded and powered).
2. **Right-click any Cryo-Source Jar** (or Ars Source Jar) to recharge its buffer. Attaching an [Eternal Frost Source Resonator](eg_resonator) to the network drops battery drain to **0**.
3. Open storage via **Right-Click in air** or press **Ctrl + E** from anywhere in your inventory or Curios slot without holding it.

>> To reach the Core through solid stone, I sealed a wither-skull shard inside the escapement chamber; behind the green pocket glass, a tiny Wither's shadow still fumes.

### Aetherial Aspirator
<!-- {"id": "eg_aspirator", "icon": "golem_logix:aetherial_aspirator", "x": 0, "y": 1, "parents": ["eg_chrono"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:aetherial_aspirator"} -->

Vacuum drop collector for a [Chronometer](eg_chrono) or [Golem Interface](bus_interface) right tab.

- **Radius 1..11 m** | **54 slots**, **1 Source/stack** (0 with Resonator / in Interface).

#### Setup in Chronometer & Interface

1. Insert into the right brass tab of your **Chronometer** (collects around you while in network range) or a **Golem Interface** (stationary 1-channel Magnet-Collector with zero charge cost; suspends regular pipe I/O while slotted).
2. Click the tab's **gear button** to configure **Radius (`1..11 m`)**, **Allow / Deny** mode (empty Allow collects all), **Fuzzy** / `#tags`, and **Golem: ON / OFF**.
3. **Loss protection:** checks free disk capacity before pulling, respects other players' targeted drops, and skips pickup-delayed items (pedestals and fresh `Q` throws).

>> To gather scattered spoils, I bound a phantom copper companion with walnut bellows and twin cryo-coils who hovers nearby, spiraling quarry into a tiny Telegraph mirror.

### Range and upgrades
<!-- {"id": "eg_tiers", "icon": "minecraft:ender_eye", "x": 1, "y": 0, "parents": ["eg_chrono"]} -->

#### Chronometer range tiers
<!-- {"type": "table", "widths": [86, 62]} -->

| Tier | Operating range |
|---|---|
| Local | 64 blocks, same world |
| Dimension | entire current world |
| Cross-dimension | across all dimensions |

Upgrade sequentially without skipping tiers; Core binding, Source charge, and slotted Aspirators carry over intact.

#### Tier 2: Full dimension
<!-- {"type": "crafting", "grid": ["golem_logix:portable_chronometer", "minecraft:ender_eye", "golem_logix:flattened_copper_matrix", "", "", "", "", "", ""], "result": "golem_logix:portable_chronometer"} -->

Shapeless upgrade extending range across the entire bound dimension.

#### Tier 3: Cross-dimension
<!-- {"type": "crafting", "grid": ["golem_logix:portable_chronometer", "golem_logix:interdimensional_occult_matrix", "", "", "", "", "", "", ""], "result": "golem_logix:portable_chronometer"} -->

Requires a **Dimension-tier** Chronometer and an **Interdimensional Occult Matrix**.

### Eternal Frost Source Resonator
<!-- {"id": "eg_resonator", "icon": "golem_logix:eternal_frost_resonator", "x": 2, "y": 0, "parents": ["eg_tiers"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:eternal_frost_resonator"} -->

Beams infinite wireless power to every **Portable Chronometer** (and its Aspirator) bound to this network, across all dimensions.

- **Channels:** 0 | **Note:** **does not power the Atlas Core** or fill Source jars (adds **+0.25** Infusion Altar stability per symmetric pair in Thaumaturge).

#### Step-by-step setup

1. Place **one Resonator** touching any pipe, bushing, or block on your powered network.
2. Chimney snowflakes confirm the link: bound Chronometers never need manual charging.

>> Inside this frosted chimney I spun an endless snow vortex that draws free chill from the void for my watches beyond any realm.

### Creative Source Jar
<!-- {"id": "eg_creative", "icon": "golem_logix:creative_source_jar", "x": 3, "y": 0, "parents": ["eg_resonator"]} -->

#### Infinite testing supply

Creative-mode only (**0 channels**).

- Powers any touching network endlessly.
- Pours **10 000 Source/s** into adjacent jars and recharges Forge Hammers and Chronometers instantly on right-click.

## Secret Knowledge
<!-- {"id": "secrets", "icon": "minecraft:nether_star", "color": "b070ff"} -->
> not for everyone

### Secret knowledge
<!-- {"id": "secret_hint", "icon": "minecraft:nether_star", "x": 0, "y": 0, "secret": "partial"} -->

#### Nether Star clue
<!-- {"when": "wither"} -->

First half unlocked by slaying the Wither: to complete the discovery, **try opening a bound Portable Chronometer inside another dimension** (such as the Nether).

>> Holding the cooling star, I still heard the hum of those opening seconds before the Wither's body finishes hardening out of ash and souls.

#### Border between worlds clue
<!-- {"when": "dimension"} -->

First half unlocked at the dimensional boundary: to pierce the wall between worlds and complete the discovery, **defeat a Wither**.

>> Beyond the world's seam my watch needle went dead; piercing that veil takes the raw violence of a creature that tears reality at its birth.

#### Two trials to unlock recipes
<!-- {"type": "tasks", "tasks": [{"id": "wither", "text": "Defeat the Wither"}, {"id": "dimension", "text": "Try to open a Chronometer in another dimension"}]} -->

Complete both trials in either order to unlock the hidden entries in this chapter.

#### Secret unlocked
<!-- {"when": "both"} -->

Both trials are complete! Open [The Wither's secret](wither), [Interdimensional Occult Matrix](matrix), and [Plasma Temper](plasma_temper) beside this node on the map.

### The Wither's secret
<!-- {"id": "wither", "icon": "minecraft:nether_star", "x": 1, "y": 0, "parents": ["secret_hint"], "secret": "full"} -->

#### Overview & step-by-step ritual

Collapses a newly summoned Wither into **Imploded Wither Plasma** before its birth explosion or boss fight begins.

- **Timing window:** strictly within the **first 4 seconds** of summoning (while blue and invulnerable).
- **Step-by-step:**
  1. Build a vertical drop chute directly above the center skull block and rest an **Anvil** on a temporary support block overhead.
  2. Place the third Wither Skeleton Skull and **immediately break the support block** so the falling Anvil crushes the forming Wither into plasma.

#### Breaking the summoning
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:nether_star"], "outputs": ["golem_logix:imploded_wither_plasma"]} -->

> Hit with a falling Anvil during the first 4 s of a Wither summoning.

Used to forge the [Interdimensional Occult Matrix](matrix) and craft [Plasma Temper](plasma_temper).

>> Had I missed that four-second window, the Wither would have shrugged my anvil off; striking in its first heartbeat folded all that fury into cold plasma.

### Plasma Temper
<!-- {"id": "plasma_temper", "icon": "golem_logix:plasma_temper", "x": 2, "y": 1, "parents": ["wither"], "secret": "full"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:plasma_temper"} -->

Ultimate tool upgrade for [Hewer's Annihilation Bus](bus_annihilation).

#### Three upgrade bonuses

Insert **Plasma Temper** into the Hewer's upgrade slot:

- **Unbreakable durability:** any tool, shears, or weapon in the Hewer's slot **never loses durability** (even at 1 durability remaining, keeping all enchants).
- **Netherite harvest tier:** upgrades mining tier to Netherite regardless of tool material (base mining speed stays native to the tool).
- **+1 Fortune & +1 Looting:** adds one bonus level to any slotted tool or modded weapon (**Silk Touch** tools keep Silk Touch cleanly without adding Fortune).

>> Clamping imploded Wither plasma in a brass ferrule halted decay itself in whatever tool my iron hewer grips.

### Interdimensional Occult Matrix
<!-- {"id": "matrix", "icon": "golem_logix:interdimensional_occult_matrix", "x": 2, "y": 0, "parents": ["wither", "saturator"], "secret": "full"} -->

#### Forging in the Saturator
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["golem_logix:imploded_wither_plasma"], "outputs": ["golem_logix:interdimensional_occult_matrix"]} -->

> 2 500 Source inside an assembled 3x3x2 Mana Saturator (yields 1 matrix).

Fourth and highest-tier plate in Golem Logix. Unlocks four endgame crafts:

- [Cross-dimension Chronometer upgrade](eg_tiers);
- [Aetherial Channel Expander](array_expanders) (+32 channels per line);
- [Eternal Frost Source Resonator](eg_resonator);
- [Void-Glass Prism](telegraph_prism) for cross-dimension Telegraphs.

### Void-Glass Prism
<!-- {"id": "telegraph_prism", "icon": "golem_logix:void_glass_prism", "x": 3, "y": 0, "parents": ["matrix"], "secret": "full"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:void_glass_prism"} -->

Unlimited range card for the [Cryo-Source Telegraph](net_telegraph), bridging your home network to outposts in **any dimension** (Nether, End, or modded worlds).

#### Connection rules

1. Slot **one prism** into the range slot on **either** the base or outpost Telegraph (a second prism on the paired station is unnecessary).
2. Keep both stations chunk-loaded to extend up to 64 channels (80 with a Reactor) across dimensions.

## Community
<!-- {"id": "community", "icon": "minecraft:writable_book", "color": "38d9d6"} -->
> feedback & ideas

### Feedback & Balance
<!-- {"id": "community_feedback", "icon": "minecraft:writable_book", "x": 0, "y": 0, "gold": true} -->

#### Feedback & TPS profiling

Golem Logix evolves directly from player feedback. Whenever a GUI feels clunky, a recipe feels off, or a mechanic is unclear, let us know:

- Experiencing server lag? Run `/golemlogix_buses` (OP) and share the profiler numbers.
- One detailed player comment turned into full **Thaumaturge** integration in 48 hours.

#### Community links
<!-- {"type": "links", "links": [{"label": "Open Discord", "url": "https://discord.gg/qJ8fvNzFkA"}, {"label": "Open GitHub Issues", "url": "https://github.com/NiceClown/golem-logix/issues"}]} -->

- **Discord:** ideas, balance discussion, base screenshots, and quick help.
- **GitHub Issues:** bug reports, crash logs, and TPS timings.

## Botania
<!-- {"id": "botania", "icon": "golem_logix:logical_mana_receiver", "color": "58c964", "side": "right"} -->
> living flora, sparks and frost

### Overgrown Atlas Core
<!-- {"id": "bot_overgrown_core", "icon": "golem_logix:overgrown_atlas_core", "x": 0, "y": 0, "requires": "botania_source", "gold": true} -->

#### Pure Daisy transmutation
<!-- {"type": "ritual", "station": "botania:pure_daisy", "inputs": ["golem_logix:atlas_core"], "outputs": ["golem_logix:overgrown_atlas_core"]} -->

> Beside a Pure Daisy, ~60 s (0 Source).

Crafting component required to assemble the [Logical Mana Receiver](bot_mana_receiver).

- **Channels:** 0 (inert on its own) | **Power:** none required.
- **Setup:** place a spare **Atlas Core** in any of the 8 cells around a **Pure Daisy** and collect it once transmuted.

>> Left beside a Pure Daisy, living moss wove gently over my brass frame while sparing the crystal spire for floral mana.

### Logical Mana Receiver
<!-- {"id": "bot_mana_receiver", "icon": "golem_logix:logical_mana_receiver", "x": 1, "y": 0, "parents": ["bot_overgrown_core"], "requires": "botania_source", "gold": true} -->

#### Runic Altar ritual
<!-- {"type": "ritual", "station": "botania:runic_altar", "inputs": ["golem_logix:overgrown_atlas_core", "botania:hopperhock", "botania:rune_of_winter", "botania:rune_of_mana"], "outputs": ["golem_logix:logical_mana_receiver"]} -->

> 12 000 Mana, finish with Livingrock (both runes are returned).

Two-block converter (`1x2x1`) turning Botania Mana losslessly into Cryo-Source. Accepts any **Hopperhock** variant (regular, floating, or petite).

#### Specs & step-by-step wiring

- **Channels:** 0 | **Buffer:** 10 000 Mana | **Ratio:** **25 Mana = 1 Source** | **Upgrades:** up to 4 accelerators, Redstone Module.

1. **Mana input:** aim any **Mana Spreader** at the lower Livingrock basin, or attach a **Mana Spark** directly onto the lower block (input halts cleanly with zero waste when full or paused; read fill via Wand of the Forest or Jade).
2. **Source output:** place a [Cryo-Source Jar](src_jars) touching the lower basin, or connect a **Frost Pipe strictly to its bottom face** to charge remote [Giga Jars & Reactors](src_multiblocks) (sides and top do not accept pipes).

#### Upgrade scaling
<!-- {"type": "table", "widths": [38, 52, 58]} -->

| Accel | Mana/s | Source/s |
|---|---|---|
| 0 | 750 | 30 |
| 1 | 1 500 | 60 |
| 2 | 2 250 | 90 |
| 3 | 3 000 | 120 |
| 4 | 3 750 | 150 |

Holds up to **4 Compressed Cryo-Accelerators** (+30 Source/s each, cap **150 Source/s**).

>> By the basin I set twin leaf-caped copper golems to chill the mana swirl, and hung golden gimbal rings around the Winter Rune that spin under a Spark.

## Thaumaturge
<!-- {"id": "thaumaturge", "icon": "golem_logix:vis_condenser", "color": "a06be8", "side": "right"} -->
> aura, essentia & altars

### Vis Condenser
<!-- {"id": "vis_condenser", "icon": "golem_logix:vis_condenser", "x": 0, "y": 0, "requires": "thaumaturge_source", "gold": true} -->

#### Overview & step-by-step setup

Early two-block generator (`1x2x1`) combing ambient chunk **Vis** into Cryo-Source.

- **Channels:** 0 | **Output:** **15 Source/s** for **6 Vis/s** | **Flux floor:** stay above **10% Vis** (draining below 10% spawns Flux).

1. Place the condenser and touch a [Cryo-Source Jar](src_jars) (or Ars jar) to either block, or link it by pipe to a [Giga Jar / Reactor](src_multiblocks).
2. **Right-click the condenser** to tune its **stop floor**: percentage mode `0..95%` (default **25%**, resumes at `+5%`) or exact mode `0..500 Vis` (resumes at `+5 Vis`). Redstone pauses cleanly with zero Flux.

<!-- {"type": "crafting", "recipe": "golem_logix:vis_condenser"} -->

Two-block-tall Vis Condenser tower.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_jar"} -->

10 000-Source vessel pairing with condensers and cauldrons.

>> Beneath spinning gold rings, my goggled copper lookout sweeps a brass antenna across the sky while watching the plinth's aura manometer needle.

### Essentia Cryo-Cauldron
<!-- {"id": "essentia_cauldron", "icon": "golem_logix:essentia_cryo_cauldron", "x": 1, "y": 0, "parents": ["vis_condenser"], "requires": "thaumaturge_source", "gold": true} -->

#### Step 1: Hollow Golem Head
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["golem_logix:flattened_iron_core"], "outputs": ["golem_logix:hollow_golem_head"]} -->

> 20 Vacuos, 20 Gelum, 15 Auram in a Crucible (no research gate).

Upper half of the Essentia Cryo-Cauldron.

#### Step 2: Salis Mundus assembly
<!-- {"type": "ritual", "station": "thaumaturge:salis_mundus", "inputs": ["thaumaturge:jar_normal", "golem_logix:hollow_golem_head"], "outputs": ["golem_logix:essentia_cryo_cauldron"]} -->

> Stack Hollow Golem Head atop a Warded Jar + right-click Salis Mundus.

Awakens the two-block (`1x2x1`) essentia generator.

#### Specs & sided essentia feed

- **Channels:** 0 | **Ratio:** `1 Auram + 2 Gelum` per 4 s = **160 Source** (**40 Source/s** base) | **Scaling:** up to **28 Compressed Cryo-Accelerators** (+20 Source/s each, up to **600 Source/s**).

1. Facing the cauldron's front, connect an **Auram** tube to the **left nozzle** on the lower block and a **Gelum** tube to the **right nozzle** (64 buffer each; right-clicking with Essentia Phials works too).
2. Touch a [Cryo-Source Jar](src_jars) to the cauldron or run a network pipe to a [Giga Jar / Reactor](src_multiblocks).

#### Ice cooling & Flux prevention

Keep a block of ice directly underneath the cauldron; brewing thaws it tier by tier:

- **Blue Ice** (9 000 Source) -> **Packed Ice** (3 000 Source) -> **Ice** (1 000 Source) -> **Water**.
- **Automation:** aim a [Mason's Formation Bus](bus_formation) under the ice slot with Ice filtered and fluid replacement enabled.
- **Flux warning:** if ice melts or Gelum runs out while Auram remains inside, after 2 s the cauldron boils off `1 Auram / 2 s` as **Flux**. A redstone signal pauses brewing safely with zero Flux.

>> Atop the crucible-scoured iron skull I perched a robed copper archmage, who stirs the frosted brew until turbulent aura settles into clear Cryo-Source.

### Infusion Stabilization
<!-- {"id": "thaum_stabilization", "icon": "golem_logix:eternal_frost_resonator", "x": 2, "y": 0, "parents": ["essentia_cauldron"], "requires": "thaumaturge"} -->

#### Altar stabilization specs

Two Golem Logix builds stabilize a Thaumaturge **Infusion Altar**:

- **Charged Reactor (3x3):** ~**+1.0 stability** with zero symmetry risk (empty/off-axis = `0`, no penalty).
- **Eternal Frost Resonators:** **+0.25** for the first symmetric pair (tapers on extra pairs). Single and `2x2` Giga Jars never affect balance.

#### Under-matrix layout
<!-- {"type": "image", "texture": "reactor_stabilization", "size": 126} -->

Centered 3x3 Reactor (+1.0) and symmetric Resonator pair (+0.25).

#### Step-by-step installation

1. Build a `3x3` [Antigravity Reactor](src_multiblocks) under the altar with its center block **strictly on the vertical axis under the Runic Matrix**, **4 to 7 blocks** below it (from the reactor's base layer).
2. Pipe Source into the Reactor so it stays charged during infusions.
3. Optionally add symmetric pairs of [Resonators](eg_resonator) across the Matrix plane.

### Crucible: Ethical Plates
<!-- {"id": "thaum_ethical_plates", "icon": "thaumaturge:crucible", "x": 0, "y": 1, "parents": ["vis_condenser"], "requires": "thaumaturge"} -->

#### Harm-free starter plates

Once you unlock **Basic Alchemy**, brew starter plates directly in a boiling **Crucible** (**1 plate** per raw block, no anvil needed). Build the [Mana Saturator](saturator) later to double yield to **2 plates** per block for pure Source.

#### Flattened Iron Core
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["minecraft:iron_block"], "outputs": ["golem_logix:flattened_iron_core"]} -->

> 25 Cognitio, 20 Spiritus, 20 Machina, 10 Ordo (Basic Alchemy).

Iron Block in Crucible -> 1 Flattened Iron Core.

#### Flattened Copper Matrix
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["minecraft:copper_block"], "outputs": ["golem_logix:flattened_copper_matrix"]} -->

> 20 Cognitio, 15 Spiritus, 15 Permutatio, 10 Machina (Basic Alchemy).

Copper Block in Crucible -> 1 Flattened Copper Matrix.

#### Flattened Cryo-Substrate
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["minecraft:blue_ice"], "outputs": ["golem_logix:flattened_cryo_substrate"]} -->

> 20 Gelum, 15 Cognitio, 10 Spiritus, 10 Ordo (Basic Alchemy).

Blue Ice in Crucible -> 1 Flattened Cryo-Substrate.

### Thaumaturge in the Saturator
<!-- {"id": "thaum_saturator", "icon": "thaumaturge:ingot_brass", "x": 1, "y": 1, "parents": ["thaum_ethical_plates"], "requires": "thaumaturge"} -->

#### Zero-Flux Source alchemy

An assembled `3x3x2` [Mana Saturator](saturator) presses core Thaumaturge staples for **Source** alone with zero Crucible slops or Flux (cannot be hammered manually; automates cleanly with a Stamping Gateway and roof coolers).

#### Alchemical Brass Ingot
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:copper_ingot"], "outputs": ["thaumaturge:ingot_brass"]} -->

> 1 000 Source, 5 s (assembled 3x3x2 Saturator).

Copper Ingot -> 1 Alchemical Brass Ingot.

#### Thaumium Ingot
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:iron_ingot"], "outputs": ["thaumaturge:ingot_thaumium"]} -->

> 2 500 Source, 6 s (assembled 3x3x2 Saturator).

Iron Ingot -> 1 Thaumium Ingot.

#### Alumentum
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:coal"], "outputs": ["thaumaturge:alumentum"]} -->

> 3 500 Source, 7 s (coal or charcoal; 3x3x2 Saturator).

Coal or Charcoal -> 1 Alumentum.

#### Yellow Nitor
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:glowstone_dust"], "outputs": ["thaumaturge:nitor_yellow"]} -->

> 4 000 Source, 7 s (assembled 3x3x2 Saturator).

Glowstone Dust -> 1 Yellow Nitor.

## Occultism
<!-- {"id": "occultism", "icon": "golem_logix:prometheus_cage", "color": "9e80f8", "side": "right"} -->
> spirits, wormholes and fire

### Storage Actuator & Periscope
<!-- {"id": "occ_storage", "icon": "golem_logix:periscope_storage_bus", "x": 0, "y": 0, "requires": "occultism", "gold": true} -->

#### Overview & step-by-step link

Bridges an **Occultism Dimensional Storage Actuator** straight into Golem Logix terminals and autocrafting via a [Periscope](st_periscope).

- **Channels:** 1 per Periscope | **Deep stacks:** reports exact oversize stack totals well past 64.

1. Aim a **Periscope** flush against a **Dimensional Storage Actuator** or any bound **Stable Wormhole** (including across dimensions).
2. If multiple Periscopes view the same Actuator and its Wormholes simultaneously, the network deduplicates the shared room automatically so **item counts never double** (removing the matrix hides the vault until reinserted).

>> The copper watcher inside my Periscope recognizes the same folded vault behind every Wormhole, never counting an ingot twice.

### Prometheus Cage
<!-- {"id": "occ_prometheus", "icon": "golem_logix:prometheus_cage", "x": 1, "y": 0, "parents": ["occ_storage"], "requires": "occultism_source", "gold": true} -->

#### Binding the first cage
<!-- {"type": "ritual", "station": "occultism:golden_sacrificial_bowl", "inputs": ["golem_logix:flattened_iron_core", "golem_logix:flattened_copper_matrix", "golem_logix:flattened_cryo_substrate", "occultism:otherstone_frame", "occultism:spirit_attuned_gem", "minecraft:iron_bars*2"], "outputs": ["golem_logix:prometheus_cage"]} -->

> Foliot Craft Pentacle, bound Book of Binding (0 Source).

Cryo-Source generator powered by replaceable [Spirit Gems](occ_gems).

#### Specs & setup

- **Channels:** 0 | **Output:** **20..250 Source/s** (by gem tier) | **Scaling:** up to **28 Compressed Cryo-Accelerators** (+100% rate and wear each).

1. Place a [Cryo-Source Jar](src_jars) (or Ars jar) flush against the cage, or wire cryogenic pipes to a networked [Giga Jar / Reactor](src_multiblocks) - with no receiving jar, the cage pauses.
2. Feed Spirit Gems by hand, hopper, or Export Bus: the **active slot** generates Source (locked against premature pipe extraction), while a spare gem in the **queue slot** swaps in seamlessly the instant the first shatters.

>> Behind frost-rimmed iron bars, my twin copper wardens ground the captive spirit's lightning arcs into calm Cryo-Source.

### Spirit Gems
<!-- {"id": "occ_gems", "icon": "golem_logix:marid_spirit_gem", "x": 2, "y": 0, "parents": ["occ_prometheus"], "requires": "occultism_source"} -->

#### Four spirit fuel tiers
<!-- {"type": "table", "widths": [34, 35, 33, 46]} -->

| Tier | Rate | Dur. | Source |
|---|---|---|---|
| Foliot | 20/s | 150 | 15 000 |
| Djinni | 50/s | 500 | 50 000 |
| Afrit | 120/s | 1 500 | 150 000 |
| Marid | 250/s | 5 000 | 500 000 |

Every 100 Source drains 1 durability. **Unbreaking** extends gem lifespan; Mending, anvils, and grindstones cannot repair Spirit Gems.

#### Crafting each tier

1. **Foliot Spirit Gem:** bound directly in a Foliot Craft Pentacle at `0 Source` (Spirit-Attuned Gem, Cryo-Substrate, Copper Ingot, Quartz).
2. **Djinni, Afrit & Marid:** temper the matching **Cryo-Shackle** first on the [Ouija Spirit Board](occ_ouija), then bind the spirit in its Craft Pentacle.

### Ouija Spirit Board
<!-- {"id": "occ_ouija", "icon": "golem_logix:ouija_board", "x": 1, "y": 1, "parents": ["occ_prometheus"], "requires": "occultism"} -->

#### Spirit Board ritual
<!-- {"type": "ritual", "station": "occultism:golden_sacrificial_bowl", "inputs": ["occultism:otherstone_pedestal", "golem_logix:flattened_copper_matrix", "golem_logix:flattened_cryo_substrate", "occultism:spirit_attuned_gem*2", "minecraft:dark_oak_slab"], "outputs": ["golem_logix:ouija_board"]} -->

> Djinni Craft Pentacle, bound Book of Binding.

Automates all Occultism **Spirit Fire** conversions plus the three **Cryo-Shackles** without open floor flames (remains active even if Spirit Gem power is disabled in config).

#### Specs & fueling

- **0 channels** | **200 Source**, **1 lighter dur.**, **1/16 Demon's Dream Fruit** | **5 s** (1 s with 4 accel.).

1. Load **Flint & Steel** (Unbreaking works) and **Demon's Dream Fruit** (16 charges/fruit).
2. Feed **Source** from a touching jar or pipe. Auto-outputs into an adjacent **Gateway** or chest; redstone pauses.

#### Cryo-Shackle recipes
<!-- {"type": "ritual", "station": "golem_logix:ouija_board", "rows": [{"inputs": ["golem_logix:flattened_cryo_substrate"], "outputs": ["golem_logix:djinni_cryo_shackle"]}, {"inputs": ["golem_logix:aether_resonance_core"], "outputs": ["golem_logix:afrit_cryo_shackle"]}, {"inputs": ["golem_logix:compressed_coprocessor"], "outputs": ["golem_logix:marid_cryo_shackle"]}]} -->

> 200 Source, 1 lighter durability & 1 fire charge each.

- Cryo-Substrate -> **Djinni Cryo-Shackle**;
- Aether Resonance Core -> **Afrit Cryo-Shackle**;
- Compressed Cryo-Accelerator -> **Marid Cryo-Shackle**.

>> To keep open Spirit Fire off my shop floor, I set two copper golems and a goggled snow golem guiding the planchette through blue flame on carved oak.

## Ars Nouveau
<!-- {"id": "ars_nouveau", "icon": "ars_nouveau:source_gem", "color": "c462e8", "side": "right"} -->
> jars, imbuement & dispel

### Ars Source Jars & Bridge
<!-- {"id": "ars_source_bridge", "icon": "ars_nouveau:source_jar", "x": 0, "y": 0, "requires": "ars_nouveau", "gold": true} -->

#### Direct power & jar siphoning

Native **Ars Nouveau Source** powers every Golem Logix machine directly:

1. Place any **Ars Source Jar** (`ISourceTile`) touching a pipe, bushing, cabinet, or core (feed with any **Sourcelink** or Relay).
2. Set a [Cryo-Source Jar](src_jars) beside it (1 000/s) or link a [Giga Jar](src_multiblocks) (**-7%** cost) and **Reactor** (**+25%** channels) via pipes to siphon Source automatically.

#### Bonus integration recipes

- [Source Gems in the Saturator](saturator_gems): high-speed Source Gem forging.
- [Imbuement: Blue Ice](ars_substrate): early cryo-substrates before building a Saturator.
- [Dispel: the Mind of Metal](dispel): double plate yield from wounded golems via `Dispel` (unlocks after your first anvil plate).

### Source Gems in the Saturator
<!-- {"id": "saturator_gems", "icon": "ars_nouveau:source_gem", "x": 1, "y": 0, "parents": ["ars_source_bridge"], "requires": "ars_nouveau"} -->

#### Accelerated imbuement specs

An assembled `3x3x2` [Mana Saturator](saturator) presses Source Gems **2x faster** than an Imbuement Chamber (at **+33% Source**), scaling further with roof coolers and automating cleanly via a Stamping Gateway.

#### Source Gem
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:amethyst_shard"], "outputs": ["ars_nouveau:source_gem"]} -->

> 665 Source, 2.5 s (chamber: 500 Source, 5 s).

Accepts either Amethyst Shards or Lapis Lazuli.

#### Source Gem Block
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:amethyst_block"], "outputs": ["ars_nouveau:source_gem_block"]} -->

> 2 660 Source, 5 s (chamber: 2 000 Source, 10 s).

The Saturator's 5 000-Source internal buffer refills automatically from connected jars.

### Imbuement: Blue Ice
<!-- {"id": "ars_substrate", "icon": "minecraft:blue_ice", "x": 2, "y": 0, "parents": ["saturator_gems"], "requires": "ars_nouveau"} -->

#### Cryo-Substrate in the chamber
<!-- {"type": "ritual", "station": "ars_nouveau:imbuement_chamber", "inputs": ["minecraft:blue_ice", "minecraft:amethyst_shard*3"], "outputs": ["golem_logix:flattened_cryo_substrate*2"]} -->

> 1 000 Source; 3 Amethyst Shards or Quartz on pedestals (not consumed).

Early golem-free route yielding **2 Cryo-Substrates** before assembling a [Mana Saturator](saturator). Costs more ice (1 Blue Ice = 9 Packed Ice, whereas the Saturator presses 2 substrates from 1 Packed Ice).

### Dispel: the Mind of Metal
<!-- {"id": "dispel", "icon": "golem_logix:raw_copper_mind", "x": 1, "y": 1, "parents": ["ars_source_bridge"], "secret": "mind", "requires": "ars_nouveau"} -->

#### Overview & step-by-step method

Early double yield (**2 plates** per golem instead of 1) before building a `3x3x2` [Mana Saturator](saturator):

1. Lower a golem to **1-4 HP** (Iron/Copper) or **1-3 HP** (Snow).
2. Cast Ars Nouveau **Dispel** on it to drop a **Raw Mind**.
3. Press the Raw Mind with **6 ingots / snow blocks** and **1 000 Source** in an **Enchanting Apparatus**.

#### Iron Golem -> Raw Iron Mind
<!-- {"type": "ritual", "station": "ars_nouveau:glyph_dispel", "inputs": ["minecraft:iron_block"], "outputs": ["golem_logix:raw_iron_mind"]} -->

> Iron Golem at 1-4 HP (out of 100).

Lower health with lava, fall damage, or harming potions before casting.

#### Copper Golem -> Raw Copper Mind
<!-- {"type": "ritual", "station": "ars_nouveau:glyph_dispel", "inputs": ["minecraft:copper_block"], "outputs": ["golem_logix:raw_copper_mind"]} -->

> Copper Golem at 1-4 HP (out of 12).

Copper golems come from Copper Age Backport or another mod.

#### Snow Golem -> Raw Snow Mind
<!-- {"type": "ritual", "station": "ars_nouveau:glyph_dispel", "inputs": ["minecraft:snow_block"], "outputs": ["golem_logix:raw_snow_mind"]} -->

> Snow Golem at 1-3 HP (out of 4).

One bare-handed tap puts it in range before casting.

#### Pressing an Iron Mind
<!-- {"type": "ritual", "station": "ars_nouveau:enchanting_apparatus", "inputs": ["golem_logix:raw_iron_mind", "minecraft:iron_ingot*6"], "outputs": ["golem_logix:flattened_iron_core*2"]} -->

> 6 Iron Ingots on pedestals, 1 000 Source.

Yields 2 Flattened Iron Cores.

#### Pressing a Copper Mind
<!-- {"type": "ritual", "station": "ars_nouveau:enchanting_apparatus", "inputs": ["golem_logix:raw_copper_mind", "minecraft:copper_ingot*6"], "outputs": ["golem_logix:flattened_copper_matrix*2"]} -->

> 6 Copper Ingots on pedestals, 1 000 Source.

Yields 2 Flattened Copper Matrices.

#### Pressing a Snow Mind
<!-- {"type": "ritual", "station": "ars_nouveau:enchanting_apparatus", "inputs": ["golem_logix:raw_snow_mind", "minecraft:snow_block*6"], "outputs": ["golem_logix:flattened_cryo_substrate*2"]} -->

> 6 Snow Blocks on pedestals, 1 000 Source.

Yields 2 Flattened Cryo-Substrates.

>> I found that a Dispel bolt unthreads a weakened golem's frame gently, letting me bind its pure imprint into fresh metal on surrounding pedestals.

## Neo Vitae
<!-- {"id": "neovitae", "icon": "golem_logix:cryo_distillation_tower", "color": "c93b4b", "side": "right"} -->
> blood & cryo-distillation

### Cryo-Distillation
<!-- {"id": "distillation", "icon": "golem_logix:cryo_distillation_tower", "x": 0, "y": 0, "requires": "distillation_source", "gold": true} -->

#### Overview & tower specs

The **Cryo-Distillation Tower** (`1x3x1`) distills **Essentia Vitae** from an **Ara Vitae** into Source.

- **0 channels** | Base **20 mB/s -> 30 Source/s** (**8 000 mB** tank).
- **Scaling:** up to **28 Compressed Accelerators** -> **580 mB/s -> 870 Source/s** and a **20 000 mB** tank (+2 000 mB per 4 extra past 4).

#### Step-by-step connection

1. Feed **Essentia Vitae** into any of the 3 blocks via pipes, Export Bus, or buckets.
2. Place single [Cryo-Source Jars](src_jars) (or Ars jars) **flush against the ground plinth** for direct output.
3. Or connect by cryogenic pipe to a network with a [Giga Jar or Reactor](src_multiblocks). Pauses automatically when jars fill.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_distillation_tower"} -->

Three-block-tall Cryo-Distillation column.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_jar"} -->

10 000-Source vessel (merges into 2x2 Giga Jars and 3x3 Reactors).

>> Inside my column's frosted coil, hot blood sheds its pulse and fury until clear, motionless Cryo-Source settles into the Tabula Rasa plinth below.

### Essentia Vitae Supply
<!-- {"id": "vitae_blood_pipeline", "icon": "golem_logix:copper_tank", "x": 1, "y": 0, "parents": ["distillation"], "requires": "distillation_source"} -->

#### Buffered blood pipeline

1. Attach a Vacuum Import Bus to your **Ara Vitae** altar (or pipe blood into a [Copper Tank](st_tank)) to buffer Essentia Vitae onto a **Cryo Fluid Disk**.
2. Feed one or more [Cryo-Distillation Towers](distillation) from storage via Injector Export Buses (accepts any fluid tagged `golem_logix:cryo_distillable`).

#### Throughput table
<!-- {"type": "table", "widths": [38, 52, 58]} -->

| Accel | Blood/s | Source/s |
|---|---|---|
| 0 | 20 mB | 30 |
| 4 | 100 mB | 150 |
| 12 | 260 mB | 390 |
| 28 | 580 mB | 870 |

Pair with a [Giga Jar](src_multiblocks) (-7% network cost) and **Antigravity Reactor** (+25% channels).

## Create
<!-- {"id": "create", "icon": "golem_logix:torn_copper_mind", "color": "d9a04e", "side": "right"} -->
> mixers, presses & belts

### Create: Torn Minds
<!-- {"id": "create_minds", "icon": "golem_logix:torn_copper_mind", "x": 0, "y": 0, "requires": "create", "gold": true} -->

#### Two-step automated plates

Golem-free base plate production using Create machinery before building a [Mana Saturator](saturator) (**1 plate** per **250 mB Liquid Cryo-Source** = **250 Source**).

1. **Step 1 (Mechanical Mixer + Basin):** raw block + `250 mB` [Liquid Cryo-Source](ac_cryo) -> **Torn Mind** (supply fluid via Stamping Gateway or Export Bus).
2. **Step 2 (Mechanical Press):** Torn Mind -> **1 finished plate** (return via Import Bus).

#### Torn Iron Mind
<!-- {"type": "ritual", "station": "create:mechanical_mixer", "inputs": ["minecraft:iron_block", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:torn_iron_mind"]} -->

> Mix in Basin -> Mechanical Press -> 1 Flattened Iron Core.

250 Source per Flattened Iron Core.

#### Torn Copper Mind
<!-- {"type": "ritual", "station": "create:mechanical_mixer", "inputs": ["minecraft:copper_block", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:torn_copper_mind"]} -->

> Mix in Basin -> Mechanical Press -> 1 Flattened Copper Matrix.

250 Source per Flattened Copper Matrix.

#### Torn Snow Mind
<!-- {"type": "ritual", "station": "create:mechanical_mixer", "inputs": ["minecraft:packed_ice", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:torn_snow_mind"]} -->

> Mix in Basin -> Mechanical Press -> 1 Flattened Cryo-Substrate.

250 Source per Flattened Cryo-Substrate.

>> With shafts and presses at hand, I wrenched dormant minds from cold metal in frost and stamped them flat.

### Create: Cryo-Accelerator Line
<!-- {"id": "create_assembly", "icon": "golem_logix:incomplete_compressed_coprocessor", "x": 1, "y": 0, "parents": ["create_minds"], "requires": "create", "gold": true} -->

#### Sequenced belt specs

Sequenced belt assembly crafting **Compressed Cryo-Accelerators** without tying up a [Mana Saturator](saturator):

- **Sequence:** **3 passes** of 4 steps (12 steps total) starting from a **Cryo-Accelerator**.
- **Cost per attempt:** **750 mB Liquid Cryo-Source** (750 Source), **3 Iron Sheets**, **3 Popped Chorus Fruits**.
- **Yield:** **90%** Compressed Cryo-Accelerator, **10%** scrap.

#### Single belt pass
<!-- {"type": "ritual", "station": "create:spout", "inputs": ["golem_logix:incomplete_compressed_coprocessor", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:incomplete_compressed_coprocessor"]} -->

> Spout (250 mB) -> Deployer (Iron Sheet) -> Deployer (Popped Chorus) -> Press (x3 loops).

Mount an **Injector Export Bus** filtered to Liquid Cryo-Source directly against the **Spout** to keep it filled from your network.

#### Belt line vs Saturator

- **Create belt:** frees your Saturator for plates and scales across parallel belts at 750 Source + sheets and chorus fruit.
- **3x3x2 Mana Saturator:** spends **1 000 Source** with zero extra items and **100% success** (and remains the exclusive route for **2x double-yield plates**).
