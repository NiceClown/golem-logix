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

#### Cold, copper, and golems

Golem Logix is the craft of teaching the world to store, remember, and build things on its own. Nothing electrical lives here: only the turn-of-the-century warmth of polished copper, brass, clockwork gears, frosted glass, punch cards, and the icy breath of snow golems.

The mod gives you **network storage** (disks and cabinets), **terminals** to browse it, **buses** that move items between chests and the network automatically, and **autocrafting** driven by punch cards.

##### The triad of golems

- **Iron:** the heart (the network core, the colossal Atlants, and the Saturator's smith).

- **Copper:** the hands (buses, disks, and punch cards).

- **Snow:** the chill (pipes, channels, and cryo-arithmometers).

#### How this book works

Left tabs switch between core Golem Logix chapters; right tabs cover installed mod integrations. Open [Cryo-Source Generators](cryo_gen_overview) to see every Source route active in your pack.

On the map, each entry is a node and lines show how topics link. Newly added entries pulse white. Drag to pan, scroll to zoom, and press **Tab** or **/** to search.

Inside an entry, turn pages with corner arrows, mouse wheel, or **← →**. Press **Backspace** or **Esc** to return to the map.

To go straight from zero to your first storage screen, open [Quick start](quickstart).

### No Magic Mods
<!-- {"id": "free_mode", "icon": "golem_logix:cryo_pump", "x": 0, "y": -1, "parents": ["intro"], "requires": "no_source_mod", "gold": true} -->

#### Standalone Cryo-Source

&6None of **Ars Nouveau**, **Neo Vitae**, **Thaumaturge**, **Occultism**, or **Botania** are installed.&r Golem Logix has no hard dependencies and runs completely standalone.

The network still runs on **Source**: craft a [Cryo-Pump](cryo_pump) and [Cryo-Source Jars](src_jars) to turn water and snow or ice into Cryo-Source.

#### Optional Magic Mods

Optional magic mods add their own Source generators and rituals:

- **Ars Nouveau:** Source Jars, Saturator gems, and Dispel.

- **Neo Vitae:** blood Cryo-Distillation and large jars.

- **Thaumaturge:** Vis Condenser, Essentia Cryo-Cauldron, and altar stability.

- **Occultism:** **Prometheus Cage** (Spirit Gems), **Ouija Spirit Board**, and shared Wormhole storage.

- **Botania:** **Logical Mana Receiver** converting Mana Spreaders and Sparks into Cryo-Source.

*Installing any of them disables the Cryo-Pump in AUTO mode.*

### Source, the Only Energy
<!-- {"id": "source", "icon": "golem_logix:creative_source_jar", "x": 1, "y": 0, "parents": ["intro"]} -->

#### Standalone Cryo-Pump
<!-- {"when": "no_source_mod"} -->

&6No magic Source mod (**Ars Nouveau**, **Neo Vitae**, **Thaumaturge**, **Occultism**, or **Botania**) is installed.&r

Source is still required for every network, Saturator, hammer, and Chronometer. Craft the [Cryo-Pump](cryo_pump) and [Cryo-Source Jars](src_jars).

*Adding a magic mod later disables the Cryo-Pump in AUTO mode.*

#### Powering the network

No RF or FE exists here. The network runs on magical **Source**, the same power bound in runes, blood, aura, spirits, and living mana. Valid supplies include:

- a [Cryo-Source Jar](src_jars) filled by any active generator in [Cryo-Source Generators](cryo_gen_overview),

- a Source Jar from Ars Nouveau (or any Ars Nouveau block holding Source),

- the **Creative Source Jar** (infinite power for testing).

The supply must touch **any block of the network** (a bushing, bus, pipe, cabinet, or core).

*The Eternal Frost Source Resonator does not power the network itself; it beams Source through the aether to Portable Chronometers.*

#### What it costs

Once a second, the **Atlas Core** draws from attached supplies:

**1 Source** for the core itself and **1/4 Source** per active channel (rounded up).

For example, 40 used channels cost 1 + 10 = 11 Source per second.

An infinite jar never runs dry. If Source runs out, the core goes dark and the whole network sleeps: terminals will not open, buses stop, and arithmometers pause. Once Source returns, everything wakes up on its own.

Every autocrafting step also costs **2 Source**.

Connecting a [Giga Jar](src_multiblocks) cuts total network Source consumption by **7%** (once per network; extra Giga Jars add capacity only).

### Quick start
<!-- {"id": "quickstart", "icon": "golem_logix:analog_terminal", "x": 2, "y": 0, "parents": ["source"], "gold": true} -->

#### The first plates

Nearly everything in the mod is built from three **plates**. Your first ones come from the **anvil ritual**: wound a golem down to 4 HP and drop an anvil on its head.

- an iron golem yields a **Flattened Iron Core**,

- a copper golem yields a **Flattened Copper Matrix**,

- a snow golem yields a **Flattened Cryo-Substrate** (it only has 4 HP, so one bare-handed hit is enough).

Your first network takes **4 cores and 6 matrices (7 with starter tower conduits)**.

*Once you have Nether quartz, build the Mana Saturator: its Forge Hammer presses plates by hand without harming golems.*

#### Power

The network runs solely on **Source**. Set a supply against any block of the network:

- a [Cryo-Source Jar](src_jars) filled by any generator listed in [Cryo-Source Generators](cryo_gen_overview) (Neo Vitae, Thaumaturge, Occultism, Botania, or the standalone Cryo-Pump),

- an Ars Nouveau Source Jar,

- a **Creative Source Jar** for testing.

The core draws 1 Source per second, plus 1/4 per active channel.

*Open the **Cryo-Source Generators** tab right below Basics to pick your power path.*

#### The first network

1. Place the **Atlas Core**. By itself it carries **8 channels**, though it only connects **through its bottom face**.

2. Place a **Cable Bushing** underneath with two **Atlas Conduits** between them to form the starter tower (**16 channels**).

3. Attach a **Copper Reel Cabinet** to the bushing and insert a **1k Magnetic Copper Disk**.

4. Attach a **Mine Hoist Storage Access** to the cabinet or bushing and right-click it.

That is all. Items placed into the storage window sit on the disk. Devices pass channels to neighbors, so you do not need pipes right away.

*Right-click the core to check active channels and see which block to place next.*

#### What next

- **Cryo-Forge Workbench:** storage access with a built-in crafting grid. Craft straight from storage, or pull JEI recipes with **+**.

- **Cryogenic pipes:** spread the network around your base. Basic pipes carry 16 channels; dense ones carry 64.

- **Buses:** import, export, the **Periscope** (turning any chest or tank into storage), and golem buses that place and break blocks. Bulk fluids go into a **Copper Tank**.

- **Atlas Array:** expands the starter tower to 320 channels.

- **Autocrafting:** the Copper Card Perforator, Stamping Gateway, and Cryo-Arithmometer.

- **Late game:** the **Portable Chronometer**, keeping your whole network in your pocket.

*The lines on the book map guide you from simple setups to full automation.*

### Frozen Runes & Golem Will
<!-- {"id": "lore", "icon": "golem_logix:flattened_cryo_substrate", "x": 0, "y": 1, "parents": ["intro"]} -->

#### Cryogenic Aether Fixation

In classical sorcery, **Source** is warm and restless. Runes woven in warm aether tremble like candle flames; bind a hundred together into one pattern and the aether heats up, warps, and tears them apart.

Our breakthrough came from **snow golems**. Around each one sits a pocket of quiet stillness where nearby aether cools and settles.

In that chill, runes carrying an item's memory **freeze into dense ice glyphs**. A frozen rune stops trembling; a single speck of frost can hold a chest's worth of ore. Along frost-lined pipes those glyphs travel faster than sound, letting the network juggle thousands of items without collapsing.

#### Mechanical Will

No human hand can sort thousands of frozen runes. That work belongs to **golems**: flattened plates bind their essence, and the builder's will directs them.

A golem never tires or doubts; it acts as its maker's extended hand.

With copper fingers, golems sort frozen runes and stack them into lattices. A punch card sets the pattern, and in a fraction of a second golems and snowmen **assemble finished items out of raw runes**.

*Source gives the strength, cold preserves the memory, and golems keep the order.*

#### Warm blood, cold Source

Rune jars are not the only vessels for Source. It runs through living blood too, hot and clouded with heartbeat and fear. The **Ara Vitae** altar (Neo Vitae) draws it off as **Essentia Vitae**.

Our network cannot drink power that turbulent; living chaos would thaw its frozen runes. So the blood is **frozen clear**. Inside the Cryo-Distillation Tower, snow golems draw out every trace of heat and turmoil until pure, still **Cryo-Source** settles at the base of the column.

*Ice never asks whose blood it was. It only makes it quiet.*

#### Thin aura, hollow iron

Ambient **Vis** hangs thin and fickle in the sky. Early on, a copper golem with a brass antenna can comb stray strands out of the chunk, yet a busy network drains aura faster than the moon restores it. Push Vis below 10%, and the strained air ruptures into Flux.

Workshop alchemists found a tougher vessel in the boiling Crucible. Steep a **Flattened Iron Core** in Vacuos, Gelum, and Auram, and the plate swells back into an Iron Golem's head with every scrap of mind scoured clean, a dead iron shell that never cracks under boiling aura.

Perched on its brass rim, an Archmage **Copper Golem** stirs Auram and Gelum over Ice to condense pure **Cryo-Source**. Since the brew slowly melts the ice underneath into water, a Mason's Formation Bus can slide fresh ice under the cauldron before it runs dry.

*An empty head remembers no loyalty, only how to hold the cold.*

#### Bound fire, caged spirits

Spirits of the Other Place burn hotter than blood or storm-aura. Workshop masters sealed them inside **Spirit Gems** behind the frosted bars of a **Prometheus Cage**, where two copper guards steady the sparks along lightning rods into calm Cryo-Source.

Stronger spirits shatter ordinary metal, so Djinni, Afrit, and Marid require **Cryo-Shackles** tempered in blue Spirit Fire. Two copper golems and a snow golem slip on Otherworld Goggles and slide the planchette together across the **Ouija Spirit Board**.

Even the folded vaults behind a Storage Actuator and its Wormholes answer to a copper watcher inside a Periscope: it traces every portal back to one distant room so no ingot gets counted twice.

*Behind cold iron, even a spirit's fury flows like meltwater.*

#### About this grimoire

This book is compiled from old workshop notebooks: sketches, channel tallies, and margin notes. Several pages still carry frost along their edges from sitting beside a live array.

The builders left no names, only rules: never cripple a golem without need, never let frost leak from a pipe, and never starve the core.

*New entries pulse white on the map.*

### Glossary
<!-- {"id": "glossary", "icon": "minecraft:writable_book", "x": 1, "y": 1, "parents": ["intro"]} -->

#### Terms
<!-- {"type": "table", "widths": [50, 98]} -->

| Word | Meaning |
|---|---|
| Network | connected blocks |
| Node | one network block |
| Channel | one device's link |
| Line | a bushing's route |
| Array | 3x3x4 multiblock |
| Core | network brain |
| Disk | item storage |
| Pattern | punched recipe |

#### Reading conventions

**Bold** marks block names and key numbers.

*Italics* mark tips and field notes.

## Cryo-Source Generators
<!-- {"id": "cryo_generators", "icon": "golem_logix:cryo_source_jar", "color": "4ae0d2"} -->
> Source & jars

### Cryo-Source Overview
<!-- {"id": "cryo_gen_overview", "icon": "golem_logix:creative_source_jar", "x": 0, "y": 0, "gold": true} -->

#### Reading the columns

Each vertical column on this map is an **independent Cryo-Source route** currently active in your modpack. Follow any column from top to bottom to go from raw input to steady network power.

- **Column 1 (always shown):** [Cryo-Source Jar](src_jars) storage and [Giga Jar & Antigravity Reactor](src_multiblocks) network bonuses.

- **Extra columns:** appear automatically for every installed magic mod (Neo Vitae, Ars Nouveau, Thaumaturge, Occultism, Botania), or the standalone **Cryo-Pump** when no magic Source mod is present.

*Every installed mod also has its own deep-dive tab along the **right edge** of this book.*

#### Adjacent vs networked jars

Every Cryo-Source generator obeys one simple rule for moving power:

- **Single jars** fill when placed **directly touching** a generator (or through connected pipes when supported).

- **Giga Jars (2x2)** and **Antigravity Reactors (3x3)** receive Source from **any generator touching the same pipe network**, anywhere on your base.

In default **AUTO** mode, the built-in Cryo-Pump turns off whenever any magic Source mod is loaded (toggle **Cryo-Pump ON/OFF** under `[pump]` to force it on). See [Source, the Only Energy](source).

### Cryo-Source Jar
<!-- {"id": "src_jars", "icon": "golem_logix:cryo_source_jar", "x": 0, "y": 1, "parents": ["cryo_gen_overview"]} -->

#### Storage vessel

The **Cryo-Source Jar** holds **10 000 Source**. Set it directly against any generator (or an Ars Nouveau Source Jar) to draw Source in, and against your network so the Atlas Core can draw from it.

Right-click a jar to check stored Source; a comparator reads its fill level.

Group jars on one level to form a [Giga Jar or Antigravity Reactor](src_multiblocks) for network-wide bonuses.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_jar", "when": "cryo_jar"} -->

Two blocks tall. Docks onto cryogenic pipes with a brass socket and feeds any adjacent core, Saturator, or forge hammer.

### Giga Jar & Antigravity Reactor
<!-- {"id": "src_multiblocks", "icon": "golem_logix:aether_resonance_core", "x": 0, "y": 2, "parents": ["src_jars"], "gold": true} -->

#### Three sizes

[Cryo-Source Jars](src_jars) placed side by side on the same level merge automatically as soon as the square finishes:

- **Single Jar:** 10 000 Source.

- **Giga Jar (2x2):** 4 jars -> **44 000 Source** (+10% bonus capacity), 4 blocks tall. Cuts total network Source costs by **7%**.

- **Antigravity Reactor (3x3):** 9 jars -> **108 000 Source** (+20% bonus capacity), 5 blocks tall. Raises all network channel limits by **25%**.

Leave clearance overhead; only the bottom two layers are solid. Adding five jars around a Giga Jar upgrades it straight into a Reactor.

#### Giga Jar discount (-7%)

While at least one **Giga Jar** touches your network, **all Source costs drop by 7%**: core upkeep, autocrafting, networked Mana Saturators, and Liquid Cryo-Source pumping alike (fractional savings accrue accurately).

Applies **once per network**; extra Giga Jars add storage only. Keep one beside Reactors, since the Reactor's channel boost does not replace this discount.

*Atop its nodding walking-beam pumpjack, a copper golem crew tends valves and gauges, with the ladder inspector climbing onto the grated catwalk to check the gearbox manometer and jot readings in its logbook.*

#### Reactor field (+25% channels)

While at least one **Antigravity Reactor** touches your network, **every channel limit increases by 25%**: basic pipes and device chains carry 20 channels instead of 16, while dense pipes, telegraphs, and base bushing lines jump from 64 to 80 (a base array grows from 320 to 400, and eight aetherial expanders reach **2 000**).

This boost applies **once per network** and stacks cleanly alongside a Giga Jar's 7% discount.

*With Thaumaturge installed, a charged Reactor centered under an Infusion Altar also adds roughly **+1.0** stability.*

#### Anywhere on the network

Both Giga Jars and Reactors only need to touch your pipes. **Any generator touching the network fills them remotely**, so build them wherever they fit your workshop best.

Breaking any block splits stored Source evenly among the remaining jars up to their individual caps (excess is lost), so drain a full Reactor before relocating it.

### Cryo-Pump
<!-- {"id": "cryo_pump", "icon": "golem_logix:cryo_pump", "x": 1, "y": 0, "requires": "cryo_pump", "gold": true} -->

#### Standalone Cryo-Source

Active when **no magic Source mod** is installed, or **Cryo-Pump ON/OFF** (`cryoPumpForceOn`) is on in config; otherwise magic mods put it to sleep.

Aim its **rear intake** at a 1x3 or 2x2 water pool to fill its 8 000 mB tank (pipes/buckets work too).

Spends **10 mB** water per Source (up to **20 Source/s**) into touching [Cryo-Source Jars](src_jars) or networked [Giga Jars & Reactors](src_multiblocks). Redstone pauses it.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_pump"} -->

Requires no Source to craft your first pump. Pair with [Water & Frost Catalysts](cryo_pump_catalysts) to run continuously.

### Water & Frost Catalysts
<!-- {"id": "cryo_pump_catalysts", "icon": "minecraft:blue_ice", "x": 1, "y": 1, "parents": ["cryo_pump"], "requires": "cryo_pump"} -->

#### Frost catalysts
<!-- {"type": "table", "widths": [84, 64]} -->

| Catalyst | Yield |
|---|---|
| Snowball | 5 Source |
| Snow Block | 20 Source |
| Ice | 80 Source |
| Packed Ice | 720 Source |
| Blue Ice | 6 480 Source |

Feed snow or ice into the [Cryo-Pump](cryo_pump) by hand, hopper, or bus. It never burns catalysts when nearby jars are full.

#### Automating catalysts

A simple snow golem trap with a hopper yields endless snowballs early on. Once your network is running, an Export Bus can feed Ice or Packed Ice directly from storage.

Pair the pump with a [Cryo-Source Jar](src_jars) and upgrade to a 2x2 [Giga Jar](src_multiblocks) to cut every Source bill by 7%.

### Distillable Blood (Essentia Vitae)
<!-- {"id": "gen_vitae_blood", "icon": "golem_logix:copper_tank", "x": 2, "y": 0, "requires": "distillation_source", "gold": true} -->

#### Blood into cold magic

With **Neo Vitae** installed (or any fluid tagged `golem_logix:cryo_distillable`), warm **Essentia Vitae** collected by an **Ara Vitae** altar serves as high-density fuel for your network.

Pipe Essentia Vitae from the altar into a [Cryo-Distillation Tower](gen_vitae_tower) using fluid pipes, a **Copper Tank**, or network fluid buses.

#### Ratio and scaling

Every **20 mB** of Essentia Vitae distills cleanly into **30 Source** (1.5 Source per mB), making even a modest blood altar able to sustain a full Atlas Array.

*See the right-side **Neo Vitae** tab for full piping notes: [Essentia Vitae Supply](vitae_blood_pipeline).*

### Cryo-Distillation Tower
<!-- {"id": "gen_vitae_tower", "icon": "golem_logix:cryo_distillation_tower", "x": 2, "y": 1, "parents": ["gen_vitae_blood"], "requires": "distillation_source"} -->

#### Column generator

The three-block **Cryo-Distillation Tower** freezes incoming [Essentia Vitae](gen_vitae_blood) at **30 Source/s** base rate (20 mB/s), holding 8 000 mB internally.

Slot up to **28 Compressed Cryo-Accelerators** to scale throughput up to **870 Source/s** (580 mB/s) and expand its tank up to 20 000 mB.

Single [Cryo-Source Jars](src_jars) fill when touching the plinth; networked [Giga Jars & Reactors](src_multiblocks) fill from anywhere on the connected network.

*Full recipe and setup details live in the Neo Vitae tab: [Cryo-Distillation](distillation).*

### Ars Sourcelinks
<!-- {"id": "gen_ars_links", "icon": "ars_nouveau:source_gem", "x": 3, "y": 0, "requires": "ars_nouveau", "gold": true} -->

#### Native Source production

With **Ars Nouveau** installed, you do not need a converter machine at all: every native **Sourcelink** (Agronomic, Alchemical, Volcanic, Mycelial, or Vitalic) generates Source directly for Golem Logix.

Point any Sourcelink at nearby [Ars Source Jars](gen_ars_jars) and relay them toward your logistics room with Source Relays.

#### Mix and match

Ars Nouveau Sourcelinks scale cleanly from early crop farms to late-game Volcanic or Potion setups, and their jars work side by side with [Cryo-Source Jars](src_jars) on the same network.

*Open the right-side **Ars Nouveau** tab for full integration details: [Ars Source Jars & Bridge](ars_source_bridge).*

### Ars Source Jars
<!-- {"id": "gen_ars_jars", "icon": "ars_nouveau:source_jar", "x": 3, "y": 1, "parents": ["gen_ars_links"], "requires": "ars_nouveau"} -->

#### Direct network power

Set any **Ars Nouveau Source Jar** (or `ISourceTile`) against any pipe or block of your network: pipes dock onto it and the Atlas Core draws Source directly.

Touching [Cryo-Source Jars](src_jars) and networked [Giga Jars & Reactors](src_multiblocks) also siphon Source from Ars jars for their -7% and +25% bonuses.

*Full details in the Ars Nouveau tab: [Ars Source Jars & Bridge](ars_source_bridge).*

### Vis Condenser
<!-- {"id": "gen_thaum_vis", "icon": "golem_logix:vis_condenser", "x": 4, "y": 0, "requires": "thaumaturge_source", "gold": true} -->

#### Early aura power

The **Vis Condenser** combs ambient chunk **Vis** into **15 Source/s** (6 Vis/s) into adjacent [Cryo-Source Jars](src_jars) or networked [Giga Jars & Reactors](src_multiblocks).

Right-click its plinth to set a **stop floor** (default 25%) safely above the **10% Flux line**.

*See recipe in [Vis Condenser](vis_condenser). To scale higher, see [Essentia Cryo-Cauldron](gen_thaum_cauldron).*

### Essentia Cryo-Cauldron
<!-- {"id": "gen_thaum_cauldron", "icon": "golem_logix:essentia_cryo_cauldron", "x": 4, "y": 1, "parents": ["gen_thaum_vis"], "requires": "thaumaturge_source"} -->

#### High-output essentia brewing

Awaken a **Hollow Golem Head** atop a Warded Jar with Salis Mundus to build the **Essentia Cryo-Cauldron**.

Feed **Auram** into its left nozzle and **Gelum** into its right nozzle over Ice to brew **40 Source/s** with zero Flux, scaling up to **600 Source/s** with 28 Compressed Cryo-Accelerators.

Because brewing melts the ice underneath, pair it with a Mason's Formation Bus to keep cooling continuous.

*See full rituals and Flux safety rules in the Thaumaturge tab: [Essentia Cryo-Cauldron](essentia_cauldron).*

### Spirit Gems & Shackles
<!-- {"id": "gen_occ_gems", "icon": "golem_logix:marid_spirit_gem", "x": 5, "y": 0, "requires": "occultism_source", "gold": true} -->

#### Bound spirit fuel

In **Occultism**, **Spirit Gems** store bound spirit power in four tiers:

- **Foliot:** 20/s (15k total, 0 Source start).
- **Djinni:** 50/s (50k total).
- **Afrit:** 120/s (150k total).
- **Marid:** 250/s (500k total).

Higher tiers need **Cryo-Shackles** from the [Ouija Spirit Board](occ_ouija). See [Spirit Gems](occ_gems).

### Prometheus Cage
<!-- {"id": "gen_occ_prometheus", "icon": "golem_logix:prometheus_cage", "x": 5, "y": 1, "parents": ["gen_occ_gems"], "requires": "occultism_source"} -->

#### Caged spirit generator

Slot [Spirit Gems](gen_occ_gems) into the **Prometheus Cage** (active + queue slot for seamless swap) to ground spirit fire into steady Cryo-Source.

Attach a [Cryo-Source Jar](src_jars) directly or link [Giga Jars & Reactors](src_multiblocks) via cryogenic pipes. Up to **28 Compressed Cryo-Accelerators** multiply output and wear together.

*Read ritual ingredients and upgrade details in the Occultism tab: [Prometheus Cage](occ_prometheus).*

### Overgrown Atlas Core
<!-- {"id": "gen_bot_core", "icon": "golem_logix:overgrown_atlas_core", "x": 6, "y": 0, "requires": "botania_source", "gold": true} -->

#### Botanical starting step

With **Botania** installed, place a spare **Atlas Central Core** beside a **Pure Daisy** for roughly 60 seconds (0 Source) to transmute it into an **Overgrown Atlas Core**.

It carries no network channels on its own; it serves as the living heart required on a Runic Altar to forge the [Logical Mana Receiver](gen_bot_receiver).

*Full Pure Daisy details live in the Botania tab: [Overgrown Atlas Core](bot_overgrown_core).*

### Logical Mana Receiver
<!-- {"id": "gen_bot_receiver", "icon": "golem_logix:logical_mana_receiver", "x": 6, "y": 1, "parents": ["gen_bot_core"], "requires": "botania_source"} -->

#### Mana into Cryo-Source

Craft the **Logical Mana Receiver** on a Runic Altar from an [Overgrown Atlas Core](gen_bot_core), any Hopperhock, a Rune of Winter, and a Rune of Mana (both runes return intact).

Feed Mana via any **Mana Spreader** or a **Mana Spark** attached to its lower basin: it converts **25 Mana -> 1 Source** losslessly, from **30 Source/s** base up to **150 Source/s** with 4 Compressed Cryo-Accelerators.

Output goes either into an adjacent [Cryo-Source Jar](src_jars) or into your network through a **Frost Pipe connected strictly to its bottom face** (pipes do not connect to its sides or top).

*See full Spark behavior and scaling table in the Botania tab: [Logical Mana Receiver](bot_mana_receiver).*

## Golem Rituals
<!-- {"id": "rituals", "icon": "golem_logix:flattened_iron_core", "color": "e0b04a"} -->
> plates from iron, copper and ice

### Anvil ritual
<!-- {"id": "anvil", "icon": "minecraft:anvil", "x": 0, "y": 0, "gold": true} -->

#### A blow to logic

A golem lives while its body holds Source. In a healthy golem that inner matrix is solid; in a badly wounded one (4 HP or less), it cracks.

A falling anvil then collapses the cracked matrix and presses the golem's strength into a dense plate. Drop the anvil from at least one block above its head.

*Healthy golems only bruise: while the matrix holds, no plate drops.*

#### Iron Golem
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:iron_block"], "outputs": ["golem_logix:flattened_iron_core"]} -->

> A golem with 1-4 HP (out of 100).

Cores build the Atlas Core, casings, Atlants, and arithmometers. Each crush also has a **33% chance** to yield a **second** core.

To drop 100 HP down to four, use a harming potion, lava, or a long fall.

#### Copper Golem
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:copper_block"], "outputs": ["golem_logix:flattened_copper_matrix"]} -->

> A golem with 1-4 HP (out of 12).

Matrices form the core of disks, buses, punch cards, and cabinets.

*A copper golem is built from a carved pumpkin atop a copper block.*

#### Snow Golem
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:snow_block"], "outputs": ["golem_logix:flattened_cryo_substrate"]} -->

> A golem with 1-3 HP (out of 4).

A snow golem starts with only 4 HP. Hit it once bare-handed to drop it to 3 HP, then drop the anvil (snowballs do no damage to snow golems).

Substrates go into pipes, cryo blocks, and fluid disks.

### Mana Saturator
<!-- {"id": "saturator", "icon": "golem_logix:mana_saturator", "x": 1, "y": 0, "parents": ["anvil"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:mana_saturator"} -->

Crown of a 3x3x2 alchemical forge: pours Source straight into raw blocks for double plates without harming golems. Alone it works as an anvil; frame it with casings, an End Rod, and a dense pipe to automate.

#### Forging by hand

Before the multiblock is built, the Saturator acts as a **magic anvil**. Right-click places an iron block, a copper block, or packed ice onto its face; **only those three** plates can be forged by hand.

Left-click with the **Forge Hammer** to strike. Each swing draws **100 Source** from the hammer; after **4 strikes**, the blank becomes a plate.

By hand you get **one** plate. Completing the multiblock turns the forge automatic: its smith yields two plates per block without manual hammering.

Right-click with an empty hand to pick up the finished plate (or pull the blank back off).

*Need an End Rod before visiting the End? The unformed anvil can forge one through the [Cryo-Forging ritual](end_rod_ritual).*

#### Materials list
<!-- {"type": "checklist", "variant": "saturator"} -->

Checked against your inventory. The button projects ghost blocks: the center column from bottom to top holds the dense pipe, the End Rod, and the Saturator, while the remaining 15 slots are Atlas Casings.

The preview follows whichever block you look at; **Y** locks it in place and **N** clears it. The front faces toward you.

#### Assembly

The multiblock forms automatically once every block is in place (checked once a second; right-clicking the Saturator reports what is missing).

The **End Rod** sits under the anvil as its pedestal, and the **dense pipe** sits in the middle of the front bottom row.

Once assembled, the blocks fuse into a single forge with Source columns, crystal, and smithy chamber. Break any part and everything reverts to plain blocks.

##### Network connectors

A network pipe attaches on **every side except the roof**: front, back, left, right, and underneath. You can spot each connector by its brass ring with a turquoise rim.

#### How it works

1. Right-click any part of the machine with a blank in hand to place it in the queue on the **left rear deck** (holds up to four blanks of one kind).

2. The crystal weaves **1 000 Source** into the blank while the smith hammers out plates. Right-click with an empty hand to check stored Source.

3. Over **five seconds**, the smith strikes five blows. Two copper carrier golems handle both sides **independently**: one moves finished plates onto the **right deck** while the other fetches the next blank, so the smith rarely waits. Collect finished plates from the right deck by hand, bus, or Stamping Gateway.

##### Double yield: TWO plates

- Iron Block -> 2 Flattened Iron Cores,

- Copper Block -> 2 Flattened Copper Matrices,

- Packed Ice -> 2 Flattened Cryo-Substrates.

A Cryo-Accelerator inserted instead turns into a **Compressed Cryo-Accelerator**, the speed upgrade for buses and arithmometers.

The forge draws Source from any network connector (if connected to a powered core) or directly from jars touching the multiblock. Right-clicking with an empty hand takes finished plates from the right deck (or pulls blanks from the left queue if the right deck is empty). Buses and Stamping Gateways work through any outer block: they feed blanks to the left queue and extract plates from the right deck.

*When idle, the smith stands by the anvil holding out a poppy.*

#### Roof cooling

Five **ventilation grilles** sit along the roof. Hold a **Cryo-Accelerator** and right-click a grille **from above** to mount a roof cooler over it.

Each cryo-accelerator speeds the smith up by **40%**. With all five installed, rituals finish nearly three times as fast, under two seconds, and the carrier golems still keep pace.

Sneak and right-click a roof cooler with an empty hand to remove it. Breaking the multiblock drops all mounted accelerators cleanly.

*Notice how the roof fans spin faster whenever the smith swings.*

#### Redstone Module

Because the Saturator has no GUI, insert a **Redstone Module** straight onto the multiblock by right-clicking any outer block with the module in hand.

Right-clicking again with a module cycles modes (with signal, without signal, per pulse, ignore). Redstone signals work against any side.

Sneak and right-click any wall with an empty hand (away from the roof coolers) to pop the module back out.

#### Auto-output

Finished plates do not sit idle on the right deck: **auto-output** starts **enabled**. Twice a second, the Saturator pushes finished items into a neighboring **Stamping Gateway** first so return slots route them straight into the network with no extra bus or channel.

If no Gateway touches the machine (or its return buffer is full), plates spill into any adjacent inventory such as a chest, hopper, or Golem Interface.

Right-click any wall with the **Forge Hammer** to toggle auto-output; right-click with an empty hand to check its state.

*With auto-output turned off, plates wait neatly on the right deck for you or an Import Bus.*

### Forge Hammer
<!-- {"id": "hammer", "icon": "golem_logix:forge_hammer", "x": 1, "y": 1, "parents": ["anvil"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:forge_hammer"} -->

A heavy frost-iron hammer bound in copper: built for hand-forging plates on an unassembled Mana Saturator anvil.

Its head rests on a flattened iron core or iron sheet.

#### Charge and strikes

The hammer holds an internal **Source** buffer (up to **4 000**) and never draws from jars automatically. **Right-click a Cryo-Source Jar** (or any Source jar) to charge it.

**Left-click the anvil** to strike (100 Source per swing; never breaks the anvil).

*Without magic mods, fill a Cryo-Source Jar from a Cryo-Pump to charge it.*

### End Rod Cryo-Forging
<!-- {"id": "end_rod_ritual", "icon": "minecraft:end_rod", "x": 1, "y": 2, "parents": ["hammer", "saturator"], "gold": true} -->

#### Setup and total cost

An expensive pre-End ritual performed on an **unassembled Mana Saturator anvil**: turns diamond, Nether, and Ender reagents plus deep frost into one **End Rod**, letting you complete the full Saturator before fighting the Ender Dragon.

Clear the four horizontal sides around the anvil, place **4 Blue Ice blocks** touching N, S, E, and W, and charge a Forge Hammer to **4 000 Source** (40 strikes).

Total reagents consumed: 1 Block of Diamond, 2 Eyes of Ender, 2 Ghast Tears, and 1 Netherite Ingot.

#### Three forging phases

- **Phase 1:** Place a Block of Diamond on the empty anvil with right-click, then strike **15 times** with Blue Ice on all 4 sides (thaws to Packed Ice).

- **Phase 2:** Feed 2 Eyes of Ender, then strike **15 times** with Packed Ice or colder on all 4 sides (thaws to Ice).

- **Phase 3:** Feed 2 Ghast Tears and 1 Netherite Ingot in any order, then strike **10 times** with Ice or colder on all 4 sides.

On the fortieth strike, the four Ice blocks melt into water and a finished **End Rod** sits on the anvil.

#### Ice rules and cancelling

Inspect live phase progress, inserted reagents, and missing ice tier through **Jade** or by right-clicking the anvil.

To cancel mid-ritual and recover the diamond block and every inserted reagent, press **Shift + Right-Click** with an empty hand.

### Plates and their uses
<!-- {"id": "plates", "icon": "golem_logix:flattened_copper_matrix", "x": 2, "y": 0, "parents": ["saturator"]} -->

#### Where plates go
<!-- {"type": "table", "widths": [58, 90]} -->

| Plate | Used for |
|---|---|
| Iron core | Atlas Core, casing, Atlant, arithmometer |
| Copper matrix | disks, cabinets, buses, screens, perforator |
| Cryo substrate | pipes, fluid disks, cryo blocks |
| Occult Matrix | chronometer, aetherial expander, resonator |

#### Notes

Plates have no crafting-table recipes. Early on, get them from the anvil ritual. Once you have Nether quartz, build the Saturator and hammer blanks by hand; once you add an End Rod, one iron block yields two cores automatically.

*Packed ice for cryo-substrates can be harvested directly with a Silk Touch pickaxe.*

### Cryo-Mixer
<!-- {"id": "cryo_mixer", "icon": "golem_logix:cryo_mixer", "x": 3, "y": 0, "parents": ["plates"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_mixer"} -->

Two blocks tall: a runed plinth, louvered sides, copper drive box, and two flasks on top (water on the left, Liquid Cryo-Source on the right).

#### Snow and ice from the network

The mixer freezes plain water using **Liquid Cryo-Source**. Pick between two modes in its window:

- **Snow (fast):** makes one snow block every second. Two snow blocks and a carved pumpkin build a snow golem, keeping you supplied in cryo-substrates.

- **Ice (slow):** makes one ice block every 5 seconds. Nine ice pack into Packed Ice by hand or autocraft, ready for the Saturator.

*Finished blocks sit in the front tray and auto-output when enabled.*

#### Filling the flasks

- **Water:** pour by bucket, or pipe it in from any pump or an Export Bus pulling from a fluid disk.

- **Liquid Cryo-Source:** attach an **Export Bus** filtered to Liquid Cryo-Source so the network synthesizes it directly from Source. Cannot be poured by hand.

Either fluid enters through either half of the mixer into its own flask; nothing leaks back out.

#### Upgrades

Slots on the right side of the window hold:

- up to **4 Compressed Cryo-Accelerators**, each adding +100% base speed (four run five times as fast);

- a **Redstone Module** for signal gating, or one block per pulse in pulse mode.

While running, the side copper golem cranks the valve; if another block occupies that side, it shifts to an open face.

#### Auto-output

**Auto-output** is **on by default**: finished snow or ice jumps straight into an adjacent **Stamping Gateway** (returning into network storage through its buffer), or falls back to any touching inventory if no Gateway is nearby.

Click the **hopper** button on the left of the window to toggle it off: switching to a **chest** icon keeps finished blocks in the front tray for manual pickup or an Import Bus.

## Atlas Array
<!-- {"id": "array", "icon": "golem_logix:atlas_core", "color": "7fd0e8"} -->
> from one core to a 3x3x4 monument

### The Atlas Core, Step by Step
<!-- {"id": "array_overview", "icon": "golem_logix:atlas_core", "x": 0, "y": 0, "gold": true} -->

#### A network grows with its core

The **Atlas Core** is the brain of your network. How many devices it supports at once, its **channels**, depends on the support structure built beneath it:

1. **The core alone:** **8 channels** through its bottom face.

2. **Starter tower:** two conduits and a Cable Bushing underneath for **16 channels**.

3. **Full Atlas Array:** a 3x3x4 iron monument with five bushings of **64 channels** each (**320** total).

4. **Channel Expanders:** swapped into the array walls to boost every line.

*Every stage builds directly over the last; nothing needs to be torn down.*

#### The finished monument
<!-- {"type": "image", "texture": "array_full"} -->

The completed array: the Core and crystal on top, copper orbiter golems circling it, and mini-golems hauling crates around the crown of casings.

#### Why Atlants

Memory has weight. A core holding thousands of items presses down on the ground beneath it, and the old builders said they could feel that strain in their fingers.

So they raised the core on a column and set four iron colossi beneath to carry it. The **Atlants** count nothing and conduct nothing; they only bear the weight. As long as they stand, the core's mind does not sink into the stone.

*Some say that at night, standing beside a quiet array, you can hear the Atlants shift their weight from foot to foot.*

### Step 1: the Atlas Core
<!-- {"id": "array_core", "icon": "golem_logix:atlas_core", "x": 1, "y": 0, "parents": ["array_overview"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_core"} -->

The Core runs the network's logic and draws Source to keep it alive.

Its top crystal glows with orbiting copper golems: three around a full array, one over a starter tower.

#### The core alone

Set down on its own, the Core already runs a small **8-channel** network.

It connects **only through its bottom face**: place a pipe, bushing, or device directly beneath it. Sides and top never connect.

Power it by setting a Source jar against any block on the network.

*Once you have two conduits and a bushing, stack them beneath the Core to form the starter tower.*

#### Core rules

- Each network allows **one** core. A second core on the same network stays offline (right-click confirms why).

- In a tower or array, the Core links solely to internal array blocks; channels leave through Cable Bushings at the base (and the outer faces of installed Channel Expanders).

- Once per second, the Core scans the network, draws Source, lights up pipes, and wakes connected cabinets.

##### Right-clicking the core

Prints used/total channels and highlights the next missing block with coordinates and spark particles.

### Step 2: the Starter Tower
<!-- {"id": "array_tower", "icon": "golem_logix:atlas_conduit", "x": 2, "y": 0, "parents": ["array_core"], "gold": true} -->

#### Materials list
<!-- {"type": "checklist", "variant": "tower"} -->

Checked against your inventory. The button toggles ghost blocks for the tower: bushing at the bottom, two conduits above, and the Core on top.

The preview follows your gaze; **Y** locks it in place and **N** clears it.

#### 16 channels

Before you smelt enough iron for the full monument, stack a four-block **starter tower** beneath the Core:

- the Atlas Core on top,

- two Atlas Conduits underneath,

- a Cable Bushing at the bottom,

- a Source supply touching any block in the network.

This column supports **16 channels**, plenty for storage access, a couple of cabinets, and early buses. That single line exits through the bushing.

*Think of this tower as the spine of your future array: build the full monument around it without taking anything down.*

### Step 3: the Full Atlas Array
<!-- {"id": "array_assembly", "icon": "golem_logix:atlas_casing", "x": 3, "y": 0, "parents": ["array_tower"], "gold": true} -->

#### Materials list
<!-- {"type": "checklist", "variant": "full"} -->

Checked against your inventory: a green checkmark means you have everything ready.

The button activates **ghost blocks**: turquoise marks where each block goes, red highlights anything blocking the footprint. Ghosts follow your cursor; press **Y** to lock and **N** to clear. Aiming near an existing Core snaps the blueprint right onto it.

*Both halves of an Atlant place from one item; side conduits can later swap for Channel Expanders.*

#### Exploded view
<!-- {"type": "image", "texture": "array_layers"} -->

Four layers from bottom to top. Your starter tower sits right down the center axis with the Core at the peak.

#### Layer 1: the base
<!-- {"type": "blueprint", "layer": 0} -->

**Bushings** in the four corners and center, **conduits** along the four edges. Wire pipes and machines to the bushings, the array's primary base outlets (pipes and machines can also connect directly to the outer faces of installed Channel Expanders).

#### Layer 2: the Atlants' legs
<!-- {"type": "blueprint", "layer": 1} -->

Corners: **Atlants** (lower half).

Center: a **conduit**. Edges: **conduit** or a **Channel Expander** (cycling in the diagram).

#### Layer 3: the shoulders
<!-- {"type": "blueprint", "layer": 2} -->

Corners: Atlants (upper half).

Center: a conduit. Edges: conduit or expanders.

#### Layer 4: the crown
<!-- {"type": "blueprint", "layer": 3} -->

Corners and edges: **casing** (the crown ring); center: the **Atlas Core**.

The core crystal rises above the bronze-inlaid crown ring.

#### Building hints

Right-click the Core at any point to see the next missing block, its exact coordinates, and spark markers at the spot.

Each Atlant places like a door, two blocks tall from one item. Once the monument completes, all four Atlants pivot outward on their own.

A base array provides **five independent 64-channel lines**, totaling **320 channels**.

*Build the layers in any order you like; only the final shape matters.*

### Step 4: Expanding Channels
<!-- {"id": "array_expanders", "icon": "golem_logix:quantum_channel_expander", "x": 4, "y": 0, "parents": ["array_assembly"], "gold": true} -->

#### More channels

A base array gives 5 lines of 64 channels (320 total). When you outgrow that, swap **Channel Expanders** into the eight side slots across the two middle layers in place of Atlas Conduits.

Each expander boosts **every** one of the five bushing lines:

- **Channel Expander:** +16 channels per line,

- **Aetherial Channel Expander:** +32 channels per line.

#### Expander slots
<!-- {"type": "image", "texture": "array_middle"} -->

The middle layers of the array. Windowed cells on the walls show expanders (turquoise for basic, violet-and-gold for aetherial).

<!-- {"type": "crafting", "recipe": "golem_logix:channel_expander"} -->

Fits any of the eight side slots on layers 2 and 3.

<!-- {"type": "crafting", "recipe": "golem_logix:quantum_channel_expander"} -->

Built from a basic expander, gold, and an **Interdimensional Occult Matrix**.

#### Channel table
<!-- {"type": "table", "widths": [84, 64]} -->

| Expanders | Line / total |
|---|---|
| none | 64 / 320 |
| 4 basic | 128 / 640 |
| 8 basic | 192 / 960 |
| 4 aetherial | 192 / 960 |
| 8 aetherial | 320 / 1600 |
| mix 4+4 | 256 / 1280 |

Total network capacity is the sum of all five bushing lines.

#### Important notes

Expanders only count when built directly into the array wall. If you break any piece of the monument, the Core tells you what is missing and drops back to the starter tower's 16 channels (assuming the central column remains intact) until the wall is repaired.

Pipes and machines can also connect directly to the outer face of any installed Channel Expander (providing **64** channels on a basic expander or **128** on an aetherial expander, or **80** / **160** with an Antigravity Reactor).

Pipes still enforce per-stretch limits: to draw more than 64 channels out of one upgraded bushing, split multiple pipes from different faces of that bushing or use dense trunks.

Connecting an **Antigravity Reactor** boosts every line, pipe, and limit by **25%** (64 -> 80, 128 -> 160, 320 -> 400, up to 2 000 total; once per network).

### Cable Bushings and Lines
<!-- {"id": "array_bushings", "icon": "golem_logix:cable_bushing", "x": 2, "y": -1, "parents": ["array_tower"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cable_bushing"} -->

The array's brass outlet socket. Five bushings at the base form five independent channel lines.

#### Lines

Each bushing supplies **one line**: **64 channels** in an array, or **16** in a starter tower. Every device reached through that bushing shares its line.

Corner bushings have two or three exposed faces so you can run separate pipes from each. The center bushing sits under the shaft, though you can attach a Source jar directly underneath it.

Right-clicking a bushing prints used and total channels for its line and the whole network in chat; a Channel Counter mounted on it reads the exact same counts.

##### Tip

Split heavy workshops across **separate bushings**: the four corners give four clean routes, and network capacity is the sum of all five lines.

#### Capacity
<!-- {"type": "table", "widths": [74, 74]} -->

| Line | Network (5 lines) |
|---|---|
| 64 (base) | 320 |
| +16 (1 exp.) | 400 |
| +128 (8 exp.) | 960 |
| +256 (8 aetherial) | 1600 |

See **Step 4: Expanding Channels** for mixed expander setups.

### Casing and Conduits
<!-- {"id": "array_casing", "icon": "golem_logix:atlas_conduit", "x": 2, "y": 1, "parents": ["array_tower"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_casing"} -->

The iron crown of the monument, forming all eight outer blocks of Layer 4 around the Core. Brass inlay trims the top edge of every casing.

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_conduit"} -->

Copper-and-rune internal bus forming the base edges, the central column up to the Core, and the four vertical side pillars across layers 2 and 3.

#### Conduit quirk

Atlas Conduits connect **only to other array parts**: the Core, bushings, and other conduits. Any pipe, terminal, or cabinet touching a conduit **will not connect**.

That keeps channels routing strictly through Cable Bushings so line limits stay clean.

Casings carry no channels at all; they only enclose the monument.

### Atlants
<!-- {"id": "array_atlants", "icon": "golem_logix:atlas_atlant", "x": 3, "y": -1, "parents": ["array_assembly"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:atlas_atlant"} -->

An iron golem colossus two blocks tall. Four Atlants brace the four corners of the Atlas Array.

#### About the statue

- Places **two blocks tall from a single item**, so clear a 2-block-high corner first.

- Breaking either half breaks both and drops one statue.

- The feet stand on layer 2 of the array and the torso sits on layer 3. Mixing up lower and upper halves breaks assembly.

- When the monument locks together, the Atlants pivot outward on their own: north ones face north, south ones face south.

*Atlants use no channels and carry no connections; they are pure load-bearing stone and iron.*

### When Something Is Wrong
<!-- {"id": "array_diagnosis", "icon": "minecraft:spyglass", "x": 1, "y": 1, "parents": ["array_core"]} -->

#### Core messages
<!-- {"type": "table", "widths": [74, 74]} -->

| Message | Cause |
|---|---|
| Core alone | 8 ch., bottom face |
| Incomplete | block missing |
| Array OFFLINE | no Source |
| Another core | duplicate core |
| No channels | line or pipe full |

Right-click the Core to see the exact missing block name and spark particles at its position.

## Network
<!-- {"id": "network", "icon": "golem_logix:basic_snow_pipe", "color": "9fe3f0"} -->
> pipes and channels

### Channels
<!-- {"id": "net_channels", "icon": "golem_logix:dense_frost_pipe", "x": 0, "y": 0, "gold": true} -->

#### What a channel is

Every network device (storage screen, cabinet, bus, gateway...) uses **1 channel**. A channel is a link routed from the Core to a device across bushings and pipes.

Four limits cap channel capacity:

- **Total network capacity:** set by the Core (alone 8, starter tower 16, Atlas Array 320 and higher).

- **Bushing line:** no bushing can carry more channels than its line limit.

- **Pipes:** a basic pipe carries 16 channels; a dense pipe carries 64.

- **Devices:** chaining through devices carries up to 16 channels, like a basic pipe.

A device with no channel stays **offline**; terminals report “no free channels”.

*An Antigravity Reactor on the network lifts all four limits by 25% (once per network: 16 -> 20, 64 -> 80, 320 -> 400).*

#### Who gets a channel first

Channels route from the Core along the **shortest path** (fewest blocks).

**Dense trunks get priority:** devices on dense pipes claim channels first, then basic pipes, then devices chained behind others.

A device activates only if **every block** on its path has room.

*Each bushing tracks only devices wired to its own line.*

#### Who takes channels

##### Takes 1 channel

- Mine Hoist Storage Access, Cryo-Forge Workbench, Copper Reel Cabinet,

- Vacuum, Injector, and Periscope buses,

- Copper Card Perforator, Stamping Gateway, Cryo-Arithmometer, Crafting Roster.

##### Takes no channels

- Pipes, Cable Bushings, Atlas Conduits,

- Cryo-Accelerators, the Core, the Mana Saturator.

*The Portable Chronometer is not a wired block: it talks straight to the Core and uses no channels.*

#### A channel from inside

A channel is no copper wire; it is a thread of frozen runes stretched between the Core and a device, carrying icy glyphs back and forth.

Each pipe, bushing, and device holds only as many threads as its chill can sustain. One thread too many fails to freeze, leaving the end device silent.

*Inside every pipe, a tiny snowman tends those threads to keep them from thawing.*

### Cryogenic pipes
<!-- {"id": "net_pipes", "icon": "golem_logix:basic_snow_pipe", "x": 1, "y": 0, "parents": ["net_channels"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:basic_snow_pipe"} -->

A frosted glass pipe strapped in brass bands. Carries **16 channels**.

<!-- {"type": "crafting", "recipe": "golem_logix:dense_frost_pipe"} -->

A thick deep-blue ice pipe bound in heavy bronze. Carries **64 channels**. Whenever a basic pipe meets a dense one, a brass reducer collar seals the joint cleanly.

#### How pipes behave

- Pipes connect automatically to every neighboring network pipe or device, sprouting brass cuffs at each joint.

- When powered, the glass along every pipe **glows softly**. It is purely visual and emits no block light to block mob spawns.

- Inside a powered line, a tiny pumpkin-headed snowman scurries along carrying a crate, **one shared runner per connected pipe group**. Thin pipes show just its head; dense pipes reveal the whole figure. Lose Source, and it freezes still as the glow fades.

- Pipes ignore internal array blocks like conduits and the Core.

##### Limit

Every stretch has a channel ceiling. Devices behind an overloaded pipe go silent until you swap in a dense pipe or run a second branch from another bushing.

### Placing devices
<!-- {"id": "net_devices", "icon": "golem_logix:copper_drive_bay", "x": 2, "y": 0, "parents": ["net_pipes"]} -->

#### Devices attach directly

Devices need no connecting pipe when placed flush against a bushing, pipe, or another device, since nodes pass channels along.

You can line terminals and cabinets up side by side, up to **16 channels** per chain (including the first block, matching a basic pipe). The seventeenth device along a bare chain goes offline; run a dense pipe behind large banks instead.

##### Source supply

Source jars only need to touch any network node (not necessarily the Core). Jars take no channels and do not carry channels across themselves. Attach an Eternal Frost Source Resonator the same way, remembering it powers chronometers rather than the network.

#### A sample base
<!-- {"type": "image", "texture": "array_setup"} -->

An array wired to two cabinets, storage access, an arithmometer, a gateway, and a bus, with a Resonator tucked below.

### Planning a network
<!-- {"id": "net_plan", "icon": "minecraft:map", "x": 1, "y": 1, "parents": ["net_channels"]} -->

#### Avoiding the limit

- Count your blocks: screens, cabinets, and buses each claim 1 channel.

- Over 8 devices: upgrade the starter tower into a full Atlas Array (320 channels).

- Too many machines on one branch: split lines across different bushings or lay dense pipes.

- Hitting a bushing cap: slot Channel Expanders into the array walls.

- Hitting the network cap: upgrade to Aetherial Channel Expanders.

*A base Atlas Array comfortably covers most workshops: 30 to 60 devices sit easily inside 320 channels.*

### Diagnostics
<!-- {"id": "net_diagnose", "icon": "minecraft:redstone_lamp", "x": 2, "y": 1, "parents": ["net_plan"]} -->

#### What a message means
<!-- {"type": "table", "widths": [66, 82]} -->

| Message | What to do |
|---|---|
| No Atlas Core | wire to the array |
| No Source | attach a jar |
| No channels | add pipes / expand |
| Waiting for machine | add an import bus |
| No gateway | load the card |
| Paused | check Redstone Mod |

Hover “Ch 12/64” at the bottom of any storage window for a full breakdown.

#### Tallies and counters

- Straight horizontal pipes mount a **clockwork split-flap counter with a snowman cuckoo semaphore** every sixth block: two flaps show channel load up to 99, widening to three flaps up to 999, tinted cyan, amber, and red as traffic rises.

- A **Channel Counter** shows the same load anywhere you mount it: on a bushing, device, or pipe.

- Right-clicking a bushing prints its line and total network load in chat; right-clicking the Core highlights the next block to build.

- A device with no channel stays silent: storage screens will not open, and buses stand still.

### Channel Counter
<!-- {"id": "net_counter", "icon": "golem_logix:channel_counter", "x": 3, "y": 1, "parents": ["net_diagnose"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:channel_counter"} -->

A brass-and-walnut scoreboard booth where a miniature copper golem on a step-stool hangs four numbered plaques (`0000`–`9999`) from brass hooks to show how many channels flow **through the mounted block**, with Golem Logix banners on the flanks. Handy for watching trunk traffic or dressing up a control gallery.

#### Where to mount it

The counter picks its bracket automatically from whatever face you click:
- **on top of a block** (bushing, device, core): a flat pedestal foot;
- **on top of a horizontal pipe:** a straddling brass saddle;
- **on the side** of a block or pipe: a cantilevered shelf bracket.

Takes no channels, and pipes never connect through it.

#### Reading it

The golem manually swaps plaques up front whenever the count or mode changes, while a compact **four-digit rear tally strip** mirrors the readout on the back.

- &3cyan&r means spare room, &6amber&r means filling up, &4red&r means nearly full (brass when zero);

- without a Core or Source, the hooks stay empty while the golem rests.

**Right-click** switches to golden **capacity** plaques: 16 for basic pipes and devices, 64 for dense pipes, 20 and 80 with an Antigravity Reactor, and up to 2 000 on an expanded Atlas Array.

### Pipe Plugs
<!-- {"id": "net_plugs", "icon": "golem_logix:pipe_plug", "x": 2, "y": -1, "parents": ["net_pipes"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:pipe_plug"} -->

A brass cap that seals off one face of a pipe.

#### Keeping lines apart

Pipes link automatically to every touching network block, so side-by-side runs **merge into one**: channels pick the shortest route and can accidentally crowd a single trunk.

**Right-click a pipe** with a plug to cap the face nearest your cursor. A plugged face connects to nothing.

Right-click a plugged face **with a plug in hand** to pull the cap back off.

#### When to plug

- Routes from two different bushings brush past each other: plug between them so each keeps its own line.

- A dense trunk passes devices meant for a thin branch: cap the trunk's side faces.

- A machine needs to stay off a neighboring line: plug the side facing it.

*Plugs consume no channels and never block attached Source jars.*

### Cryo-Frost Valve
<!-- {"id": "net_diode", "icon": "golem_logix:cryo_diode", "x": 2, "y": 2, "parents": ["net_plan"]} -->

#### Two networks, one chill
<!-- {"type": "crafting", "recipe": "golem_logix:cryo_diode"} -->

A pipe valve frozen shut: channel runes stop at the ice barrier, while Source cold still seeps across.

#### A subnet on shared power

Place the valve between two separate networks, each with its own **Atlas Core**. They **stay isolated**, keeping separate channels, disks, and autocrafting without seeing each other's inventories.

Meanwhile, the network on the **outlet** side pulls **Source** straight from the supplies of the **inlet** network. That lets your main base power an isolated farm or workshop without lending a single channel.

An arrow on the housing marks flow direction: Source travels strictly from inlet to outlet.

*Useful on multiplayer servers when a neighbor wants their own starter network powered off your Source tanks.*

### Cryo-Source Telegraph
<!-- {"id": "net_telegraph", "icon": "golem_logix:cryo_source_telegraph", "x": 3, "y": 0, "parents": ["net_devices"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_telegraph"} -->

A weathered 2x2 copper station rising three blocks to an octagonal lantern pavilion: one item places the whole rig facing you. Carries 64 channels, with pipes joining anywhere along its base.

#### Linking two telegraphs

1. Put blank **Aetherial Linkages** in the base telegraph's **Write** slot to stamp a stack at once.

2. Place a stamped card in a distant telegraph's **Memory** slot to link the outpost to your network.

- Write and Memory lock each other while occupied.

- One base telegraph serves any number of outposts: write one card per outpost.

#### Range
<!-- {"type": "table", "widths": [76, 72]} -->

| Card | Range |
|---|---|
| none | 200 blocks |
| Aether Resonance Core | same dimension |
| Void-Glass Prism | any dimension |

Whichever end holds the stronger range card sets the limit. Both stations must stay chunk-loaded.

#### Reset and upkeep

Pressing the big **RESET** button clears Memory and stamps the telegraph with a fresh seal, invalidating every old card bound to it.

Every active link draws **2 Source** per second from the Atlas Core.

*While linked, the copper operator downstairs keys Morse as pulses climb the crystal mast, and a top-hatted snowman in the upper lantern pantomimes into a gimbaled portal-mirror.*

<!-- {"type": "crafting", "recipe": "golem_logix:aetherial_linkage"} -->

Crafts two cards at a time. Blank linkages bind to whichever telegraph holds them in its Write slot, up to 16 at once.

<!-- {"type": "crafting", "recipe": "golem_logix:aether_resonance_core"} -->

Range card that extends telegraph links anywhere across the same dimension.

## Storage
<!-- {"id": "storage", "icon": "golem_logix:copper_drive_bay", "color": "e08c4a"} -->
> disks, cabinets, terminals

### Magnetic disks
<!-- {"id": "st_disks", "icon": "golem_logix:copper_disk_16k", "x": 0, "y": 0, "gold": true} -->

#### Pure capacity

Disk capacity counts **total items**: a 1k disk stores 1 000 items of any mix, whether one item type or a thousand different ones. There is no cap on distinct item types.

**Equipment is the exception: see “Equipment on disks”.**

##### Capacities

- **1k:** 1 000 items, **4k:** 4 000, **16k:** 16 000, **64k:** 64 000, **256k:** **256 000**.

Pull a disk out and slot it into another cabinet whenever you like; all stored items travel with it.

*Magnetic tape stores frozen item runes rather than physical bulk, so a chest full of iron weighs no more than a feather on a spool.*

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_1k"} -->

The starter tier.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_4k"} -->

Three 1k disks and copper.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_16k"} -->

Three 4k disks, copper, and matrices.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_64k"} -->

Three 16k disks, gold, and matrices.

<!-- {"type": "crafting", "recipe": "golem_logix:copper_disk_256k"} -->

Three 64k disks, diamonds, and cores.

### Equipment on disks: read this!
<!-- {"id": "st_gear", "icon": "minecraft:diamond_chestplate", "x": 0, "y": 1, "parents": ["st_disks"], "gold": true} -->

#### 4 000 pieces each

**Any worn, enchanted, or custom-tagged piece of gear takes 4 000 units of space on a disk.** Terminals flag these items with a **yellow exclamation mark**.

One 256k disk holds **64** such pieces; 1k and 4k disks each take **one** item at most, no matter how empty they are.

*Magnetic tape holds one rune imprint plus a tally. An item scarred with its own history has no clean template, so the golem freezes it onto the tape whole, claiming room enough for four thousand plain runes.*

#### What counts

- **Counts:** anything damaged or enchanted (including fluid tools and stackable gear), plus non-stackable items with custom data such as renamed gear or filled shulker boxes.
- **Does not count:** fresh unenchanted tools or armor, **empty or unworn buckets and fluid tanks**, potions, and enchanted books.

Existing fuller disks from older worlds lose nothing: you can always withdraw items, though new inserts wait until space opens up.

##### Why it works this way

Network scans scale with distinct item templates rather than stack counts. Mob farms dumping thousands of mismatched damaged swords would drag server tick times down.

Store prized gear in chests behind a **Periscope**, and trash junk drops before they enter your network.

### Cryo Fluid Disks
<!-- {"id": "st_fluid", "icon": "golem_logix:fluid_disk_16k", "x": 1, "y": -1, "parents": ["st_disks"]} -->

#### Cold disks

The same five sizes (1k, 4k, 16k, 64k, **256k**), measured in **millibuckets** (mB). One bucket equals 1 000 mB.

Fluid disks glow blue; item disks reject fluids and fluid disks reject items.

Store as many fluid types together as you like: water, lava, oil, milk, or modded fluids.

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_1k"} -->

Glass and cryo-substrate.

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_4k"} -->

Three 1k disks and packed ice.

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_16k"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_64k"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:fluid_disk_256k"} -->

### Copper Reel Cabinet
<!-- {"id": "st_bay", "icon": "golem_logix:copper_drive_bay", "x": 1, "y": 0, "parents": ["st_disks"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_drive_bay"} -->

A tall copper cabinet with twin hinged glass doors and **10 cassette bays** for item and fluid disks. Occupies 4 blocks and uses 1 channel.

#### What it looks like

The cabinet spans **2x2 blocks**: two wide, two tall, one deep. Placed like a door from one item, the clicked cell sets the bottom-left block while the rest builds up and to the right, facing you. Connecting a pipe to **any of the four blocks** joins it to the network.

Behind the frosted glass, **each inserted disk becomes a spinning cassette** tagged with a colored tier label and a **frosted cryo sight-tube fill gauge**.

##### Label color = capacity

- **Item disks:** copper (1k), iron (4k), gold (16k), diamond (64k), amethyst (256k).

- **Fluid disks:** sky blue (1k), ice (4k), blue ice (16k), lapis (64k), purpur (256k).

##### Sight-tube fill gauge

&3Cyan&r below 65% full, &6amber&r up to 85%, and &4red&r over 85%; an empty bay keeps a dark unlit glass trough.

#### Archivists

When powered, **copper archivist golems** carry crates through miniature saloon doors along the shelves while cassette reels wind and violet runes pulse. Opening the menu swings out the **glass display and gauge doors**. Without Source, everything freezes in place.

##### Controls

- Right-click opens the 2x5 disk bays and **priority** setting (higher stores items first, lower gives them up first).

- Shift-click inserts or removes disks fast; breaking the cabinet drops every disk intact with all items inside.

### Cryo-Void Relief Valve
<!-- {"id": "st_void_valve", "icon": "golem_logix:cryo_void_valve", "x": 1, "y": 1, "parents": ["st_bay"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_void_valve"} -->

A brass-and-obsidian relief valve that doubles as a **54-slot cassette partitioning bench** and a strict whitelist-only overflow vent. Uses **0 channels**.

#### Partitioning cassettes

Insert any item or fluid magnetic disk into the bench slot to open its **9x6 filter grid** (54 filter slots). Click with items or fluid containers, or drag ingredients directly from JEI.

- **Allow / Deny** switches between **Whitelist** (accepts only listed types) and **Blacklist** (rejects listed types and accepts everything else). In **Deny** mode, Void Overflow and Equal Quotas stay permanently locked off for safety.

- **Equal** reserves an even `1/k` capacity quota for each filled whitelist slot so fast bulk drops never starve rarer items or fluids on the same cassette.

- **Disk** copies everything already stored on the cassette into empty filter slots.

- **Fuzzy** ignores item components on item disks; middle-clicking a filter slot cycles through its item tags.

- **Clear** wipes every filter slot, mode, quota, void mark, and fuzzy flag so the disk accepts all items again.

- **Brass Nameplate (✎)** renames the inserted cassette directly in the bench without an anvil; custom names persist on the disk and appear in Jade tooltips on valves and **Copper Reel Cabinets**.

#### Overflow voiding

In **Allow** mode, right-click any filled whitelist slot with an empty hand to mark it for **Void Overflow** (or use **Void**). Marked slots glow with a violet-cyan border.

Mount the valve flush against any horizontal side wall of a **Copper Reel Cabinet** to arm overflow venting. When a partitioned cassette inside that cabinet fills completely, incoming excess of **marked whitelisted types only** is safely vented instead of stalling farms.

Blacklisted disks, unmarked slots, unpartitioned disks, and detached benches never void anything.

### Copper Reel Rewinder
<!-- {"id": "st_rewinder", "icon": "golem_logix:copper_reel_rewinder", "x": 0, "y": -1, "parents": ["st_disks"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_reel_rewinder"} -->

An open-deck copper tape machine for bulk cassette migration across your storage network. Uses **1 channel** and never mounts its loaded cassettes as live network storage.

#### Directions & policies

- **Cassette -> Network** drains the active disk into the network's Drive Bays and Storage Buses.

- **Network -> Cassette** writes matching network stock onto the disk, honoring any **Cryo-Void Relief Valve** partition without voiding overflow.

- **When Done** ejects when 100% empty or full; **When Idle** also ejects once a pass moves nothing.

#### Speed & automation

Insert up to **28 Compressed Cryo-Accelerators** to scale throughput from a gentle trickle up to **65 536 items or 256 000 mB per tick**, plus an optional **Redstone Module**.

Pipes and hoppers automatically feed queued cassettes into the **3 input slots** and pull finished reels from the **4 output slots**. A protruding cassette slides out of the front bezel whenever an output waits to be collected.

### Mine Hoist Storage Access
<!-- {"id": "st_terminal", "icon": "golem_logix:analog_terminal", "x": 2, "y": 0, "parents": ["st_bay"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:analog_terminal"} -->

A brass-and-walnut mine hoist console showing everything across your network, wired at 1 channel. A miniature copper golem works the winch and pulley lever while wooden crates travel up and down the frosted shaft.

#### Controls
<!-- {"type": "table", "widths": [66, 82]} -->

| Action | Result |
|---|---|
| LMB on item | take a stack |
| RMB on item | take half |
| MMB on item | take one |
| Shift+LMB | stack to inventory |
| Click with item | insert all |
| RMB with item | insert one |
| Shift+click inv. | send to network |
| Ctrl+LMB | order crafting |

#### Search and sorting

The search bar supports:

- **plain text:** matches item names,

- **@mod:** filters by mod ID (for example `@minecraft`),

- **#text:** searches item tooltips.

Buttons down the right edge control **sort mode** (name, quantity, mod), **direction**, **list filter** (both, items, fluids), and **craftable only**.

Along the bottom sits the disk fill gauge beside “Ch used/capacity”; hover for total items, fluids, channels, and active arithmometers.

Scroll with the wheel or side scrollbar. Press **Tab** or **/** to focus search right away.

#### Window size

Click the **Size** button on the right to cycle window height: normal, tall, or **full screen**, expanding the grid to fit more rows at once. Your choice persists across all storage windows and the Chronometer.

With a recipe viewer installed, hover any item or fluid in the grid and press **R** for recipes or **U** for uses.

### Cryo-Forge Workbench
<!-- {"id": "st_crafting", "icon": "golem_logix:crafting_terminal", "x": 3, "y": 0, "parents": ["st_terminal"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:crafting_terminal"} -->

Combines the storage window with a 3x3 crafting grid and output slot (1 channel). Below the sloped preview tray, a copper golem smith hammers clamped workpieces beside a pulsing Cryo-Source core.

#### Conveniences

- Consumed ingredients **refill automatically** from network storage after each craft.

- The **v** button clears the crafting grid back into storage.

- Shift-clicking the result slot crafts as many batches as available stock allows.

- Closing the window returns grid items to storage (with overflow landing in your inventory).

*In a recipe viewer, **+** loads ingredients from storage and your inventory (Shift pulls full stacks); anything missing flashes red.*

#### Precraft

When an item is missing from storage but your network **holds a pattern for it**, the recipe viewer's **+** button glows turquoise.

Press **Ctrl + “+”** to queue all missing intermediates in a single order (add **Shift** for a full stack's worth). Anything without a pattern lists in chat.

Once finished, an **“Order ready”** toast chimes in the corner of your view; hit **+** again to assemble the craft.

#### Blueprint Arbiter

When two or more mods register **conflicting recipes** for the exact same 3x3 layout, a small brass split-arrow button lights up above the output slot (**Blueprint Arbiter**); when there is no conflict, it stays hidden.

- **Click the Arbiter button** to open a floating brass strip of all matching results. Move your mouse onto the strip, **scroll the wheel** if there are many variants, and **left-click** any icon to pick it (right-click the button to pin the strip open).

- Hold **Shift** and **scroll the mouse wheel** directly over the output slot to cycle variants on the fly.

- Pressing **+** in JEI automatically locks the Arbiter onto the exact output you chose, and your choice holds across network auto-refills.

### Gatekeeper's Vault Booth
<!-- {"id": "st_security", "icon": "golem_logix:security_terminal", "x": 3, "y": 1, "parents": ["st_terminal"]} -->

#### Who is let in
<!-- {"type": "crafting", "recipe": "golem_logix:security_terminal"} -->

On shared servers, you can lock your network down. Inside this arched brass vault booth stands the **Gatekeeper**, a monocled copper golem guard with a brass key, combination wheel, and iron semaphore flags, keeping track of who gets in and what they can touch.

Whoever places the booth becomes its **owner** with full access. Everyone else needs a registered **identity punch card** inside the booth; without one they cannot open terminals, inspect cabinets, or break network blocks.

With no Gatekeeper connected to the network, access stays open to everyone as normal.

#### The identity punch card
<!-- {"type": "crafting", "recipe": "golem_logix:identity_punch_card"} -->

Hold a blank card and **right-click** to punch your name onto it. Hand it to the booth's owner so they can slot it in and set permissions.

#### Rights

Select any card in the booth and toggle its four flags:

- **hopper:** insert into the network;
- **dropper:** extract items and fill crafting grids;
- **crafting table:** place autocrafting orders;
- **pickaxe:** place and break network blocks.

*Creative operators bypass the Gatekeeper.*

### Fluids in the terminal
<!-- {"id": "st_fluids_ui", "icon": "minecraft:bucket", "x": 3, "y": -1, "parents": ["st_terminal", "st_fluid"]} -->

#### Fluids in the list

By default, storage windows list items and fluids **together**. Fluids display in **buckets** (1 000 mB = 1 unit, marked with a droplet icon); hover for exact mB totals. Switch the **Both/Items/Fluids** button to **Fluids** to read exact millibuckets inline.

##### Filling and pouring

- Click a fluid row while holding an **empty bucket** to fill it from storage.

- Click a fluid row while holding a **full bucket** to deposit its fluid and keep the empty bucket (in item mode, **right-clicking** with a full bucket does the same).

Works with tanks, cisterns, and any other fluid-handling item.

Buses transfer fluids automatically (see the **Buses** chapter).

### Copper Tank
<!-- {"id": "st_tank", "icon": "golem_logix:copper_tank", "x": 2, "y": -1, "parents": ["st_fluid"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_tank"} -->

A copper chest, hollowed from the block left behind when a copper golem wakes, set behind four glass panes. Holds **16 000 mB** of a single fluid.

#### Filling and emptying

- Right-click with any **bucket** or fluid container to fill or drain it.

- Network **buses** and pipes from other mods connect on all sides: Export Buses fill it, Import Buses drain it.

- Right-click with an empty hand to inspect contents; a comparator outputs fill strength.

- **Keeps its fluid when mined:** the dropped tank carries both fluid and capacity intact until placed back down.

*Stack tanks into columns; fluid level rises visibly behind the glass.*

#### Bucket mode

**Sneak + right-click** while holding a tank to toggle **bucket mode**.

Right-clicking then scoops liquid straight from source blocks or cauldrons instead of placing the tank, or pours a bucket out into open space.

Even one tank holds sixteen buckets; combined tanks hold far more.

*Handy for moving ponds or lava pools without pipe mods.*

#### Joining tanks
<!-- {"type": "crafting", "grid": ["golem_logix:copper_tank", "golem_logix:copper_tank", "", "", "", "", "", "", ""], "result": "golem_logix:copper_tank"} -->

Craft two to nine Copper Tanks together in any grid layout to merge them into **one larger tank** holding their combined capacity (up to 1 024 000 mB) and stored fluid. Non-empty tanks must share the same fluid; empty tanks merge freely with any.

### Periscope
<!-- {"id": "st_periscope", "icon": "golem_logix:periscope_storage_bus", "x": 2, "y": 1, "parents": ["st_bay"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:periscope_storage_bus"} -->

A compact brass housing with a runed monocle lens out front and an icy star on top. Uses 1 channel.

#### Containers as memory

Point the periscope's **lens flush against a chest**, barrel, or tank, and its contents appear inside your network storage just like items on a disk.

- Terminals pull from and insert straight into the linked container.

- Sees **fluid tanks** the same way when aimed at a tank block.

- Right-click the periscope to set **priority**: higher priority takes incoming items first (sharing one scale with Reel Cabinets) and gives them up last.

- Slotting a **Redstone Module** lets a signal toggle that container on or off.

- The periscope moves nothing on its own; it simply exposes external storage to the network.

*Ideal for wiring old chest rooms straight into your network without tearing them down.*

#### Filter and access options

Inside its window sits a **9-slot filter**, matching other buses (place a bucket to match a fluid; leave empty to match everything).

- The **allow / deny** toggle on the left swaps between allow-list (only listed items) and deny-list (everything except listed items).

- The **access** button cycles two-way (chest), **insert only** (hopper: network pushes items in without listing them back, great for trash sinks), or **extract only** (dropper: drains existing contents without inserting more).

- Insert a **Fuzzy Card** to match tags or ignore durability/NBT, just like on other buses.

*Aim a high-priority periscope filtered to cobblestone at a chest, and every quarry drop lands right inside.*

## Buses
<!-- {"id": "buses", "icon": "golem_logix:vacuum_import_bus", "color": "d4a017"} -->
> vacuum and pneumatics

### Interaction buses
<!-- {"id": "bus_intro", "icon": "golem_logix:vacuum_import_bus", "x": 0, "y": 0, "gold": true} -->

#### How buses work

Buses link the network to outside blocks such as chests, furnaces, and modded machines. Each takes 1 channel.

Point the bus **front straight at its target container**. Un-upgraded buses transfer up to 16 items or 1 000 mB of fluid per move, two and a half times per second.

Each bus sits compactly against the container face, with **pipe sockets** on its remaining sides that extend neat mini-tubes to touching network nodes.

Buses and pipes both act as **steps**, letting you walk over them without jumping.

Three main buses:

- **Vacuum Import Bus:** pulls items or fluids from a container into the network;

- **Injector Export Bus:** pushes items or fluids from the network into a container;

- **Periscope:** exposes a container as part of network storage (see the **Storage** chapter).

*Items never loop in circles: a bus never drops items back into the same container it pulled from, even when linked with a Periscope.*

### Vacuum import bus
<!-- {"id": "bus_import", "icon": "golem_logix:vacuum_import_bus", "x": 1, "y": -1, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:vacuum_import_bus"} -->

A compact brass box with a front suction funnel and a turquoise rune star on top.

#### Takes what is needed

- Scans container slots and pulls items into network disks while room exists.

- Works on tanks too, pumping fluids straight onto Cryo Fluid Disks.

- **Empty filter:** pulls everything. Filled slots match listed items only, or switch the left **deny-list** button (barrier icon) to import everything except listed entries.

- Item-only filters ignore fluids, and fluid filters ignore items.

- Autocrafting orders take priority: awaited machine outputs route straight to the active cryo-arithmometer, even when network storage is full.

- Set **priority** inside the window so higher-priority import buses pull first.

*Place one on a furnace output to pull finished ingots straight back into storage or waiting craft orders.*

### Injector export bus
<!-- {"id": "bus_export", "icon": "golem_logix:injector_export_bus", "x": 1, "y": 0, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:injector_export_bus"} -->

A compact brass box with a steel front nozzle and a violet rune star on top.

#### Outputs only by list

- With an empty filter, the bus **outputs nothing**, protecting your storage from accidental dumps.

- Add items to its filter slots to supply them continuously while the container has space.

- Place a bucket in a filter slot to pump that fluid out instead.

- Checks target inventory space before moving items so leftovers remain safely in storage.

- Priority controls order across multiple export buses: higher numbers fire first.

- Add an **Autocraft Module** so the bus automatically orders missing filter items from your arithmometers and exports them once finished.

*Example: filter coal on top of a furnace to keep it fueled forever.*

The **order** button on the left picks **in order** (first stocked filter slot wins), **round robin** (advances one slot per cycle), or **random**.

##### The slot window

**Middle-click (mouse wheel) any filled filter slot** to open its slot config dialog (shared across all buses and Golem Interface gear buttons).

Set a **stock target** to cap how many items remain in the target container, such as 16 coal in a furnace or 64 bread in a chest. Setting **0** exports without limit.

Type a number directly or click the step/preset buttons (in mB or buckets up to 16B for fluids). Press Enter to apply or **Clear** to wipe the slot; the active cap renders in the slot corner.

### Mason's Formation Bus
<!-- {"id": "bus_formation", "icon": "golem_logix:formation_bus", "x": 2, "y": -1, "parents": ["bus_export"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:formation_bus"} -->

A full copper block with a **copper golem built straight into the front face**. It pulls listed blocks from storage and **places them in front**, one at a time, whenever the space clears. Uses 1 channel.

#### How it works

- Aim it toward the spot where blocks belong (its front faces away from you); pipes connect on every side except the front.

- The golem feeds blocks out of its brass chute, reaching several placements per second with **four Compressed Cryo-Accelerators**.

- If the target spot fills before placement finishes, it holds onto the block and waits. Unplaceable blocks bounce cleanly back into storage.

- Supports standard Export upgrades: **Autocraft Module** (craft missing blocks), **Redstone Module**, and **Fuzzy Card**.

- The **order** button on the left sets **in order**, **round robin**, or **random**.

- The **fluids** toggle on the left swaps between **replace fluids** (default, places into water or other replaceable fluids, great for swapping melted Ice under an Essentia Cryo-Cauldron) and **respect fluids** (places only into dry air or dry replaceable cover, sparing water and lava).

*Built right into its housing, the golem never strays from its post and lays blocks truer than any mason.*

### Hewer's Annihilation Bus
<!-- {"id": "bus_annihilation", "icon": "golem_logix:annihilation_bus", "x": 2, "y": -2, "parents": ["bus_import"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:annihilation_bus"} -->

A miniature **iron golem** inside a brass alcove working the space in front of it: **mining** blocks into storage or **clicking** with whatever tool it holds. Uses 1 channel.

#### The tool

The window includes a **tool slot**. Left empty, the golem strikes with the **strength of standard iron tools** (pickaxe, axe, shovel, hoe, and sword matched per block) without wearing down.

Insert a real tool and the golem applies its enchants (Fortune, Silk Touch, Efficiency) and durability. Just before breaking, an un-upgraded tool stops at 1 durability instead of shattering.

- With an **Autocraft Module**, the slot **restocks itself** from storage with whatever item you last placed inside: bone meal refills stack by stack, and worn tools swap cleanly once used up. Missing items queue **one at a time** from arithmometers (crafting bone meal from bones on demand, for instance). Pulling the item out by hand clears auto-refill.

*Blocks above the tool's harvest tier, such as obsidian on bare iron, remain untouched.*

#### Clicks

Left-side buttons configure interaction like a mechanical clicker:

- **Left click:** breaks the block in front at tool speed (Efficiency applies; cryo-accelerators do not fit here, so bring faster tools). Drops go straight into storage; if storage fills up, the golem pauses.

- **Right click:** uses the held item or empty hand on the target block on a steady timer (switches, shearing pumpkins, hoeing dirt, bone meal), routing any drops to storage.

- **Attack:** swings the held tool (or an iron sword if empty) at creatures in front at full attack strength without knockback, pulling loot straight into storage. Never harms players, pets, or named mobs; place spawn eggs in the filter to target specific mobs, and toggle **grown only** to spare babies.

- **Sneaking**, **allow/deny filter** (starts as an empty deny-list hitting everything; an empty allow-list pauses work until populated), **grown only** (harvests ripe crops only), and **Redstone Module**.

### Filters
<!-- {"id": "bus_filters", "icon": "minecraft:hopper", "x": 2, "y": 0, "parents": ["bus_import", "bus_export"]} -->

#### Setting up a filter

Opening a bus reveals **9 ghost slots**. Setting items here never consumes real items.

##### Controls

- Click with a carried item to copy it into the slot.

- Left-click with an empty hand adds +1 (exact stack counts do not matter for filtering).

- Right-click subtracts 1 or clears the slot.

- Shift-click clears the slot.

- Shift-clicking an item in your inventory copies it into the first open filter slot.

- **Middle-click (mouse wheel)** a filled slot to open the **slot window**: choose fuzzy matching options (ignore components/NBT, or match an item tag with preview count) when a Fuzzy Card is installed, clear the slot, or set container stock limits on an Export Bus.

Dropping a **bucket or fluid container** into a filter slot registers its **fluid**, so a water bucket filters Water rather than the bucket item itself.

### Bus upgrades
<!-- {"id": "bus_upgrades", "icon": "golem_logix:compressed_coprocessor", "x": 2, "y": 1, "parents": ["bus_import", "bus_export"], "gold": true} -->

#### Upgrade slots

Along the right side of every bus window sits a column of **upgrade slots**, each marked by a faint icon showing what fits. Shift-clicking any valid upgrade from your inventory drops it straight in.

- **Compressed Cryo-Accelerator:** boosts speed; fits up to **28** stacked in one slot on import/export buses.

- **Autocraft Module:** export buses only; orders missing filter items from arithmometers.

- **Redstone Module:** signal gating (see **Redstone**).

- **Fuzzy Card:** enables NBT-ignoring and tag filters.

The Periscope takes two upgrades: a Redstone Module and a Fuzzy Card.

#### Compressed Cryo-Accelerator
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["golem_logix:cooling_coprocessor"], "outputs": ["golem_logix:compressed_coprocessor"]} -->

> 1 000 Source per ritual.

The Mana Saturator's smith compresses a Cryo-Accelerator into high-pressure twin cryo-bellows clamped in brass bands for buses and arithmometers.

#### Bus speed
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

Upgraded buses pulse every 0.25 s instead of 0.4 s. All up to 28 upgrades stack in a **single slot**.

Fluids scale too: 1 000 mB per cycle bare, 12 500 mB with four upgrades, and 83 750 mB with 28.

Four upgrades already handle most workshops; higher stacks serve megabases.

#### Smart throttling

Buses scale their tick rate to actual workload without dropping speed, moving items accrued since the last pass:

- **Steady stream:** hits full speed within a couple of moves.
- **Light trickle:** pauses up to one second between batches.
- **Idle container:** sleeps up to two seconds, waking instantly on block updates in front or (for export buses) storage changes in the network.

#### For server admins

**/golemlogix_buses** prints live bus operations per second and tick time used.

**busMaxMillisPerTick** (default 10 ms per 50 ms tick; 0 disables) defers excess bus ticks to the next tick and catches up smoothly.

**craftMaxMillisPerTick** (default 10 ms) applies the same cap to autocrafting work.

<!-- {"type": "crafting", "recipe": "golem_logix:autocraft_module"} -->

On export buses, queues crafting when a filtered item runs out (at most once every 2 s per slot) and delivers the batch once ready. Waits if an order is already active.

<!-- {"type": "crafting", "recipe": "golem_logix:redstone_module"} -->

Redstone Module: adds a mode cycle button along the left edge of supported windows.

<!-- {"type": "crafting", "recipe": "golem_logix:fuzzy_card"} -->

Enables fuzzy filters in buses, Periscopes, and Golem Interfaces: match any item components (`≈`) or pick item tags (`#`) in the slot dialog (Ctrl+click cycles tags).

### Redstone
<!-- {"id": "bus_redstone", "icon": "golem_logix:redstone_module", "x": 3, "y": 1, "parents": ["bus_upgrades"]} -->

#### Module modes
<!-- {"type": "table", "widths": [66, 82]} -->

| Mode | Runs when |
|---|---|
| Ignore | always |
| With signal | redstone on |
| Without signal | redstone off |
| Per pulse | once per pulse |

Decides when a device runs. With a module inserted, click the mode button on the left side of the GUI to cycle behaviors.

#### Machine behavior

- **Import and export buses:** gate movement by signal, or push one batch per pulse.

- **Periscope:** toggles storage visibility by signal (no pulse mode).

- **Stamping Gateway:** loads recipes on signal, or pushes one batch per pulse.

- **Cryo-Arithmometer:** advances craft steps on signal (“Paused by redstone” otherwise), or runs one cycle per pulse.

- **Mana Saturator:** starts rituals on signal; right-click any outer block to insert a module, and right-click with another module to cycle modes.

### Brass Stock Manometer (Warden)
<!-- {"id": "bus_manometer", "icon": "golem_logix:stock_manometer", "x": 4, "y": 1, "parents": ["bus_redstone"]} -->

#### A needle on the stock
<!-- {"type": "crafting", "recipe": "golem_logix:stock_manometer"} -->

Watches **the total stock of one item or fluid** in storage and emits a redstone signal across set thresholds. Takes 1 channel.

Place an item, bucket, or JEI ghost ingredient into its target slot.

#### Trigger modes

Pick a mode with the left-side button:

- **torch (above threshold):** emits while stock stays at or above the mark;
- **lever (below threshold):** emits while stock stays at or below the mark (handy for kicking farms back on);
- **comparator (proportional):** scales output strength 0 to 15 from empty up to the threshold.

**Switch on** sets the turn-on mark; **Switch off** sets where it turns off (leaving it blank or 0 uses the same mark).

##### Example

Keep logs between 500 and 2 000: set mode to **below**, Switch on to **500**, and Switch off to **2 000**. The farm kicks on at 500 logs and runs uninterrupted until 2 000, preventing threshold chatter.

*Insert an Autocraft Module to have the Warden emit while the network is actively crafting that item, powering machines only during orders.*

#### Copper bridges

Thin copper bridges stretch out from the clock dial toward adjacent redstone receivers: dust, rear repeaters, lamps, pistons, doors, and modded blocks. Neighbors without a bridge appear non-reactive to the Warden.

While emitting, a tiny copper golem scurries across each bridge carrying redstone dust, pacing faster with stronger signals and resting at the clock when off.

#### When auto-detection guesses wrong

Because Minecraft cannot always report whether modded blocks read redstone, the Warden can miss a receiver or wire an inert block. For each occupied side, click its block-icon button on the left to cycle **auto**, **always**, or **never**.

These buttons only toggle visible bridges; actual redstone power still emits on every side.

### Layouts
<!-- {"id": "bus_examples", "icon": "minecraft:furnace", "x": 3, "y": 0, "parents": ["bus_filters"]} -->

#### A furnace on autopilot

##### Self-feeding furnace

1. Point an export bus filtered to ore downward into the top of the furnace.

2. Point a second export bus filtered to coal into the side for fuel.

3. Attach an import bus under the furnace to pull finished ingots back into storage.

##### Production line

Push inputs into a machine with a Stamping Gateway and pull finished outputs with an import bus: this loop drives all **machine autocrafting**.

*Remember each bus uses 1 channel; keep spare line headroom before wiring large banks of furnaces.*

### Golem Interface
<!-- {"id": "bus_interface", "icon": "golem_logix:golem_interface", "x": 1, "y": 1, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:golem_interface"} -->

A copper cube exposing both an intake hopper and a network socket on **every side**. Combines an import and export bus in a single block on **1 channel**.

#### Stock and intake

- The top row sets items to **keep in stock**: drop a stack in to lock that count (left/right-click adjusts ±1).

- Automatically draws shortages from storage and returns any surplus; other pipes and hoppers can extract that stocked supply from any side.

- Anything **pushed into** the block enters network storage right away, prioritizing waiting autocraft jobs.

#### Fluids

Place a filled bucket in a stock slot to maintain **that fluid directly** (1 bucket = 1 000 mB, up to 256 buckets), drainable by pipes from any side.

The button beneath each slot switches between **droplet** (maintain fluid) and **square** (maintain the actual bucket item).

Fluids piped or poured in from outside feed straight into network fluid storage.

#### Upgrades

Holds up to four **Compressed Cryo-Accelerators**, an **Autocraft Module** (queues crafting for missing stock), a **Fuzzy Card**, and a **Redstone Module**. Speed upgrades only accelerate restocking; incoming items and fluids enter storage instantly regardless.

While active, side turbines spin and brass metronomes tick in time, beating faster with speed upgrades.

#### Magnet-Collector mode

Slotting an [Aetherial Aspirator](eg_aspirator) into the right-hand brass tab converts the Interface into a stationary **Magnet-Collector** on its **1 channel**.

- **Interface I/O off:** stock-keeping and external pipe or hopper item and fluid access disable completely; any buffered items or fluids flush straight into the network.

- **Vacuum golem:** enabled by default, a stationary **Phantom Vacuum Copper Golem** vacuums drops within **1..11m** into storage; **Golem: ON/OFF** hides the 3D animation while keeping magnetic pull into the block.

- **Filters & reset:** uses the **54-slot** Allow/Deny, Fuzzy, and **#tag** filter window plus an optional **Redstone Module**. Remove it to restore normal stock and pipe I/O at once.

### Brass Setting Caliper
<!-- {"id": "bus_caliper", "icon": "golem_logix:brass_setting_caliper", "x": 0, "y": 1, "parents": ["bus_intro"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:brass_setting_caliper"} -->

A precision brass vernier tool with a rolled punch-tape drum that **copies and pastes machine configurations** across your base in one click.

#### Usage

- **Shift + Right-Click** any supported device to record its settings, modes, directions, filters, priorities, and installed upgrades onto the punch tape.

- **Right-Click** another compatible device to apply every recorded setting immediately.

- **Shift + Right-Click air** to wipe the tape clean before starting a fresh copy.

#### Rotating blocks in place

Hold the Caliper in hand and press **R** (rebindable) while aiming at a block to open the **Vernier Gimbal Dial**. Move the mouse or scroll to pick any valid orientation, then release **R** or left-click to turn the block in place (right-click cancels).

Rotates directional machines, buses, **Cryo-Frost Valves**, **Stamping Gateway** output faces, **Cryo-Void Relief Valves** (snapping cleanly onto adjacent cabinets), and standard vanilla directional or axis blocks while preserving every stored item, setting, and upgrade.

#### Supported devices & upgrades

Copy and paste works across **Import, Export, Formation, Annihilation, and Periscope Storage Buses**, **Golem Interfaces**, **Stamping Gateways** (preserving output face and blocking mode), **Copper Reel Rewinders**, **Brass Stock Manometers**, **Copper Order Ledgers**, **Copper Reel Cabinets**, **Cryo-Source Telegraphs**, and **Cryo-Pumps**.

In Survival mode, pasting automatically **pulls required upgrades** (including full 28-stack accelerators and Redstone Modules) from your inventory and **returns surplus upgrades** removed from the target machine.

## Autocrafting
<!-- {"id": "autocraft", "icon": "golem_logix:cryo_calculator", "color": "5ec8ff"} -->
> punch cards and cryo-arithmometers

### From recipe to result
<!-- {"id": "ac_overview", "icon": "golem_logix:cryo_calculator", "x": 0, "y": 0, "gold": true} -->

#### The path of an order

Autocrafting works across four steps:

1. The **Copper Card Perforator** punches a recipe onto a copper punch card.

2. The **Stamping Gateway** holds cards and feeds ingredients into machines.

3. The **Cryo-Arithmometer** breaks an order down into steps and builds it.

4. Queue the item in a **terminal** and collect the result in storage.

#### What it can do

- Crafting-table 3x3 recipes run straight inside the arithmometer with no extra block needed.

- “Machine” recipes (furnaces, crushers, altars) route through a Stamping Gateway and return via an import bus.

- The planner walks the full recipe tree automatically, pulling stored intermediates first and crafting whatever is missing from other cards.

- When an order finishes, you get a toast alert in the corner.

- Orders always craft **the requested count**, even if you already have spares in storage.

#### The language of punch cards

Golems cannot read words. They read holes.

Each punched hole encodes one rune of a recipe. A golem reads the card with copper fingers, much like raised type, and follows the pattern to the letter.

*That is why the masters guard their Card Perforator carefully: a single stray hole ruins a batch of a thousand.*

### Punch cards and the Card Perforator
<!-- {"id": "ac_cards", "icon": "golem_logix:pattern_encoder", "x": 1, "y": -1, "parents": ["ac_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:copper_punch_card"} -->

Blank cards: 24 crafted from paper and a Flattened Copper Matrix.

<!-- {"type": "crafting", "recipe": "golem_logix:pattern_encoder"} -->

The Copper Card Perforator uses 1 channel when connected, though encoding cards works standalone with no network needed.

#### How to encode

Four mode tabs sit below the grid: **Crafting**, **Processing**, **Stonecutting**, and **Smithing**.

##### Crafting & Processing

In **Crafting**, lay out a 3x3 recipe; output fills automatically. In **Processing**, set counts (left +1, right -1, **middle-click** a filled cell to open its slot window for exact item counts or fluid mB, Shift clears) and up to 3 outputs. Switching into **Processing** carries over current inputs and output.

##### Buttons

**Punch** encodes, **Read** loads a card for editing, **Clear** resets. Dropping an already-stamped card into either the **input** or **output** card slot unpacks its full recipe into the grid automatically. In **Processing** mode, **x2** and **/2** atomically double or halve every item and fluid quantity while keeping ratios exact. In JEI, **+** picks the matching mode automatically.

#### Stonecutting & Smithing

Both modes execute directly inside a **Cryo-Arithmometer** or **Cryo-Mainframe** with no external machine, and their cards store cleanly in a **Punch Card Catalog**.

##### Stonecutting

Place 1 input in the center cell and pick any output variant from the grid on the right (or click the output slot to cycle).

##### Smithing

Fill the middle row (**Template**, **Base**, **Addition**) to encode Netherite upgrades or armor trims while preserving enchantments and durability.

#### Fuzzy mode

The **≈** toggle enables **fuzzy matching**, letting the card accept item variants or substitutes alongside the exact item. Exact matches always pull first; substitutes kick in once exact stock runs out.

##### Crafting table

Each crafting slot accepts anything valid in that vanilla or modded recipe slot, such as any wood planks for a chest.

#### Fuzzy machine inputs

An input matches the item regardless of NBT/components when **≈** is active on that slot.

**Middle-click** opens the slot window with a list of item tags (`#`) to pick from, such as `#c:glass_blocks` for any glass, while **Ctrl+click** cycles tags right on the slot.

The card's tooltip shows every active tag override.

#### Blueprint Arbiter

When multiple mods share the same input layout in **Crafting**, **Smithing**, or single-input **Furnace / Blast / Smoker / Campfire** recipes (in **Processing** mode), the **Blueprint Arbiter** brass split-arrow button appears beside the primary output slot.

- Click the button to open the floating recipe strip, **scroll with the mouse wheel** through long conflict lists, and **left-click** the blueprint you want (or **Shift+scroll** right over the output slot).

- Transferring a recipe with **+** from JEI selects its exact output automatically.

- Stamped punch cards record the chosen output, so **Cryo-Arithmometers** and **Cryo-Counting Halls** craft that exact variant even with **Fuzzy (`≈`)** tag substitutes.

### Diamond-Dusted Punch Card
<!-- {"id": "ac_diamond_card", "icon": "golem_logix:diamond_punch_card", "x": 1, "y": -2, "parents": ["ac_cards"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:diamond_punch_card"} -->

Craft a blank or already-encoded **Copper Punch Card** with a **Diamond** to inlay its copper plate with diamond dust. Upgrading an encoded card keeps its full recipe intact.

#### Per-ingredient side routing

Hold an encoded **Diamond-Dusted Punch Card** and press **Shift+right-click in air** to open its directional routing window.

Each of the 9 processing input slots displays a color-coded target face badge: **Auto** (Gateway default), **Up**, **Down**, **North**, **South**, **East**, or **West**.

- **Left-click** advances the target face, **right-click** steps backward, and **middle-click** resets a slot to **Auto**.

- A single **Stamping Gateway** holding this card atomically feeds every ingredient into its chosen face of the same sided machine, rolling back cleanly if any side is full.

#### Resetting and re-stamping

Click **Reset Sides** inside the routing window to return all inputs to **Auto**, or click **Clear Pattern** to wipe the recipe and recover a blank stackable card.

Re-stamping an encoded **Diamond-Dusted Punch Card** in the **Copper Card Perforator** preserves existing side assignments for matching slots, while standard copper cards always reset to default routing.

*Ideal for blast furnaces, brewing stands, and sided machinery: ore enters from the top while fuel slides cleanly into a side face from one Stamping Gateway.*

### Stamping Gateway
<!-- {"id": "ac_provider", "icon": "golem_logix:pattern_provider", "x": 1, "y": 0, "parents": ["ac_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:pattern_provider"} -->

Holds up to **9 punch cards** and feeds ingredients into touching machines. Uses 1 channel.

#### How it feeds

- Insert encoded cards to register recipes across the network at once.

- For machine patterns, the Gateway pushes one full batch into an adjacent **non-network** storage (furnace, chest, machine, or Mana Saturator).

- Multiple touching machines cycle in turn; if one is full, it retries shortly.

- The left button locks **output direction** (all faces or one side); housing arrows mark the locked side.

- Items entering the right-hand **return slots** go straight to orders or storage. Golem Logix machines auto-output here; external ones can push back or use a **Vacuum Import Bus**.

- **Fluid outputs** enter the three 16-bucket **return tanks** from any touching pipe or machine.

*Crafting recipes skip gateways: arithmometers assemble them directly.*

#### Waiting for the result

Click the left-side **clock** button to enable blocking mode: the Gateway **waits until the previous batch's result returns** (through return slots or an import bus) before pushing the next batch.

Use blocking mode for machines that jam when ingredients from two batches mix, or only process one craft at a time.

When switched off (hopper icon), the Gateway keeps feeding new batches as fast as the machine accepts them.

The slot on the right accepts a **Redstone Module**.

Click the **✎** Brass Nameplate button in the header to rename the gateway in place without an anvil. Custom names survive breaking and replacing, display in Jade tooltips, and label the gateway in the **Cryo Schematic Concentrator** and **Crafting Roster**.

### Cryo-Arithmometer
<!-- {"id": "ac_cpu", "icon": "golem_logix:cryo_calculator", "x": 1, "y": 1, "parents": ["ac_overview"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_calculator"} -->

A brass-and-copper clockwork arithmometer with spinning counting drums and interlocking side cogwheels. Runs **one crafting order** at a time on 1 channel.

<!-- {"type": "crafting", "recipe": "golem_logix:cooling_coprocessor"} -->

The **Cryo-Accelerator** is a walnut, brass, and leather cryo-forge bellows pumped via a walking-beam by a goggled copper golem. Uses no channels; boosts any **adjacent** arithmometer.

#### Speed

A bare arithmometer runs at **2 crafts/s** (10 ticks per craft). Each adjacent external **Cryo-Accelerator** adds **+1 craft/s** (up to 4 blocks, 6 crafts/s), and each internal **Compressed Cryo-Accelerator** in its 4 slots adds **+2 crafts/s** (10 crafts/s, 2 ticks per craft; combined ceiling **14 crafts/s**).

Each crafting step spends **2 Source**.

##### The arithmometer window

Right-clicking displays the current item, “steps/total” progress, status, nearby accelerators, queued items, and an **Abort** button. Right-hand slots take Compressed Cryo-Accelerators and a Redstone Module.

#### Co-processing

Multiple arithmometers run separate orders in parallel, and any **idle arithmometer helps automatically**, lending its steps to the busiest active order. One big craft runs at the combined speed of every free arithmometer.

Incoming orders pull helping arithmometers back to their own work at once; open a helper to see which job it assists.

Orders waiting on external machines cannot speed up with helpers. An arithmometer with a **Redstone Module** stays isolated too, ticking strictly to its signal.

Order size has no hard cap, so watch your Source supply and machine throughput before queuing megacrafts.

#### You can see it think

While a job is active:

- a **miniature model** of the current step's output spins overhead;

- a **crew of small snowmen** gathers on the roof to pick up frost parts and toss them into the spinning build;

- brass counting drums and copper side cogwheels turn smoothly behind the glazed bays.

Once the craft ends, the model thaws, the snowmen stop working, and the crew wanders around hopping, waving, and nodding off.

##### The foreman

Whenever cryo-accelerators **actively boost** a job above the base 2 crafts/s pace, a snowman wearing a **black atlant mask** climbs up to hurry the crew along, waving its stick arm at the model. Once work slows to unboosted pace, the foreman vanishes.

#### Job states
<!-- {"type": "table", "widths": [70, 78]} -->

| State | Meaning |
|---|---|
| Computing | running |
| Waiting for machine | needs import bus |
| No gateway | missing card |
| No machine | no target block |

#### Job states (more)
<!-- {"type": "table", "widths": [70, 78]} -->

| State | Meaning |
|---|---|
| Not enough Source | out of power |
| Invalid pattern | recipe removed |
| Delivering | storage full |
| Paused | Redstone Module |

*Whenever an entire order finishes (or any single step batch of 16 or more completes), the arithmometer rings a bright typewriter bell.*

### Ordering in the terminal
<!-- {"id": "ac_order", "icon": "golem_logix:crafting_terminal", "x": 2, "y": 0, "parents": ["ac_cards", "ac_provider", "ac_cpu"], "gold": true} -->

#### How to order

1. Toggle the **Craft** filter button in any storage screen to show craftable patterns only.

2. **Ctrl+LMB** an item (or plain click an out-of-stock entry marked “C”) to open the order dialog.

3. Type a count or click ±1, ±10, ±64.

4. Click **Preview** to inspect required stock and shortages in chat, or **Start** to launch immediately.

Completed items land in storage and trigger an **“Order ready”** toast with item icon and count in the corner of your view (multiple completions queue cleanly).

*From a recipe viewer, **Ctrl + “+”** queues all missing ingredients in one click (see **Cryo-Forge Workbench**).*

#### How the plan is built

The planner walks down the recipe tree:

- draws required items from network stock first (reusing surplus intermediates produced by earlier branches);

- schedules punch cards for whatever is missing, expanding sub-recipes automatically;

- flags loops or excessively deep chains as missing.

Once started, raw ingredients are **reserved** straight into the arithmometer so nothing else can steal them mid-craft. Aborting returns everything cleanly to storage.

*Massive requests spanning tens of thousands of crafting steps are rejected; split enormous batches into smaller runs.*

### Cryo-Counting Hall
<!-- {"id": "ac_mainframe", "icon": "golem_logix:cryo_mainframe", "x": 2, "y": 2, "parents": ["ac_cpu"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_mainframe"} -->

A cabinet housing **12 Cryo-Arithmometers**, built for bases that outgrow long walls of loose arithmometers and cryo-bellows. The entire multiblock takes **1 channel**.

#### Materials
<!-- {"type": "checklist", "variant": "mainframe"} -->

Checked against your inventory. Toggles ghost blocks: Cryo-Counting Hall at bottom-center, glass around it, Atlas Casings behind, and Atlants framing both flanks.

Ghosts follow your cursor; **Y** locks the preview and **N** clears it. Front faces toward you.

#### Assembly

A 3x2x2 monument braced by two flanking Atlants:

- **Front:** Cryo-Counting Hall at bottom-center with **5 glass blocks** filling the rest of the face.

- **Back row:** **6 Atlas Casings**.

- **Flanks:** one **Atlant** on either side of the front row.

The hall forms automatically once built (checked once a second; right-click an incomplete frame to inspect missing blocks). Upon assembly, both Atlants **fuse into the sides**: one arm braces the front pillar, the other rests along the roof crest, and their iron heads track you as you walk past.

Break any part and the monument disassembles with all blocks returning intact (Atlants drop whole). Wire pipes to any block of the structure.

#### Cores and the multiplier

Open the cabinet to see two shelves of six Cryo-Arithmometer slots beside a column of upgrade slots on the right.

- Each arithmometer adds **2 cores** (independent CPUs), up to 24 parallel orders on one channel.

- The cabinet multiplies base and upgrade speed by **x2** on every core: **4 crafts/s** bare (5 ticks) and **+4 crafts/s** per **Compressed Cryo-Accelerator** across all cores (**20 crafts/s** with 4, **28 crafts/s** at 6).

Idle cores pitch in automatically on active orders anywhere in the network, while any new craft claims an idle core at once.

The **Crafting Roster** lists every core inside the cabinet individually (`#1`, `#2`, and so on).

*An icy manifold keeps the calculations of twelve arithmometers from warming and entangling one another.*

#### Behind the glass

Opening the cabinet swings out its **hinged glass doors**; closing the GUI shuts them cleanly.

Inside, a clockwork brass gear and glowing rune wall turns behind your slotted arithmometers while **two snowman crews** build items on shelves out front. Whenever cryo-accelerators speed work up, the black-masked atlant foreman appears below to spur them on.

Meanwhile, a **copper golem** on the roof cranks the red valve wheel beside a rotating frieze rune drum, brass gears, and twin analog gauges as miniature archivists carry crates across the shelves.

### Punch Card Catalog
<!-- {"id": "ac_catalog", "icon": "golem_logix:punch_card_catalog", "x": 2, "y": -1, "parents": ["ac_provider", "ac_cards"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:punch_card_catalog"} -->

A filing vault for hundreds of **crafting, stonecutting, and smithing** punch cards, replacing entire banks of Stamping Gateways for just **1 channel**.

#### Materials
<!-- {"type": "checklist", "variant": "catalog"} -->

Checked against your inventory. Toggles ghost blocks: the Catalog at bottom-center framed by bookshelves, copper blocks behind, and copper blocks topped with copper golem statues at the flanks.

Ghosts follow your cursor; **Y** locks them and **N** clears them. Front faces toward you.

#### Assembly

A 3x2x2 archive tended by two copper golems on the flanks:

- **Front:** Punch Card Catalog at bottom-center, surrounded by **5 bookshelves**.

- **Back row:** **6 copper blocks** (any oxidation or wax state).

- **Flanks:** two **copper blocks**, each topped by a **copper golem statue** (any oxidation).

Assembles automatically every second once complete; right-click an unfinished build to see missing pieces. On assembly, both statues animate, leaning into the sides with one hand bracing the roof corner and the other clutching a punch card while keeping their exact oxidation patina.

Breaking any block restores all parts (keeping exact oxidation and wax state), with stored cards staying safely inside the Catalog block.

#### Slots and gateways

Its GUI displays a scrolling grid of card slots on the left, with a Redstone Module slot and a **Stamping Gateway slot** on the right.

- Load ordinary Stamping Gateways into that slot (up to a full stack of 64): **each gateway unlocks 27 card slots**, reaching **1 728 crafting cards** in a single catalog.

- Unpowered or missing gateway tiers show locked slots behind iron bars. Gateways currently backing filled cards cannot be pulled until those slots are emptied.

- Accepts **crafting, stonecutting, and smithing** patterns (all internal-CPU recipes). Keep machine processing cards inside Stamping Gateways mounted against their machines.

- Search matches recipe outputs; scroll with the mouse wheel, scrollbar, or PageUp/PageDown.

*Each inserted Stamping Gateway builds out another tier of archive drawers.*

#### Redstone and drawers

Slotting a **Redstone Module** lets redstone signals toggle all recipes in the Catalog (with signal, without signal, or ignore).

Opening the archive pulls drawers out in sequence to reveal packed punch cards while letter drums spin on the roof, chimney steam rises, and side golems wave cards in the air.

At the center, a frosted crystal cryo-sphere framed in aged brass serves as an enchanted porthole on both the front console and rear archive, letting you watch the sorting golem inside above a frosted cryo sight-tube fill gauge.

### Cryo Schematic Concentrator
<!-- {"id": "ac_concentrator", "icon": "golem_logix:schematic_concentrator", "x": 3, "y": -1, "parents": ["ac_catalog"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:schematic_concentrator"} -->

A copper-and-brass optical cabinet with an octagonal cryo-crystal lens. Lists **every punch card across your network** from all gateways and catalogs, grouped by machine with live search and remote editing (1 channel).

#### Categories

Opening the cabinet lists every channel-powered Stamping Gateway and every Punch Card Catalog slot, organized by role:

- **Crafting table:** crafting-only gateways, empty standalone gateways, and all Catalogs;

- **By machine:** grouped by the touching machine's icon and name (all furnace gateways share one heading). Multiblock parts, fluid-only machines, and assembled **Mana Saturators**, **Cryo-Mixers**, **Cryo-Distillation Towers**, and **Essentia Cryo-Cauldrons** resolve automatically to their controller icon and title;

- **No machine:** gateways holding machine cards with no adjacent machine (easy to spot mistakes).

Hover the icon on any row's left margin to check exact coordinates and target machine.

#### Working with cards

Every slot shown here links live to its real gateway or catalog, letting you **insert, pull, or swap cards remotely**.

Shift-click any punch card in your inventory to file it straight into the first matching crafting or machine row.

Search at the bottom filters rows by recipe output, machine category, or custom gateway name.

Click the brass reticle (**◎**) on any row to project a **15-second through-wall Cryo-Beacon** onto that gateway or catalog (Click highlights and closes; **Shift+Click** highlights while keeping the cabinet open).

*Opening the cabinet flips both brass toggle levers and fans five illuminated punch cards out from the frost lens.*

### Crafting Roster
<!-- {"id": "ac_monitor", "icon": "golem_logix:recipe_monitor", "x": 2, "y": 1, "parents": ["ac_cpu"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:recipe_monitor"} -->

A brass dispatch cabinet with a wide porthole swirling with violet runes. Uses 1 channel.

#### A desk for every order

Open it to browse **every Cryo-Arithmometer on the network** down the left column (current output, progress, state) and inspect full job details on the right:

- requested item and total count,

- what is assembling right now,

- remaining steps per intermediate,

- items still awaited from machines,

- the **Abort** button to cancel and return reserved items,

- **Locate**, the CPU reticle (**◎**), and waiting-item slots to project a **15s through-wall Cryo-Beacon** onto a stalled gateway or arithmometer.

*One punch card orbits inside the porthole for each running craft.*

*Whenever a job stalls on missing items or a blocked machine output, its indicator blinks red and ticks softly once per second.*

### Copper Order Ledger (Storekeeper)
<!-- {"id": "ac_stock_requester", "icon": "golem_logix:stock_requester", "x": 3, "y": 2, "parents": ["ac_monitor"]} -->

#### Keeping shelves stocked
<!-- {"type": "crafting", "recipe": "golem_logix:stock_requester"} -->

A copper ledger desk where the Storekeeper tracks target stock levels. Whenever storage dips below a mark, it queues a fresh order on an arithmometer automatically. Uses 1 channel.

#### Keeping the ledger

- Drop items into cells or drag ghosts directly from JEI.
- **Middle-click** to set target stock count (0 or empty disables that row).
- Filled buckets track **whole buckets** by default; click the fluid toggle to specify exact **mB** instead.

Places orders up to 64 items or 16 buckets per batch, never running duplicate jobs for the same item.

#### Cell status corners

- **green:** stock target met;
- **cyan:** craft order running;
- **yellow:** no pattern available;
- **red:** missing ingredients.

#### Live ledger display

Every tracked item draws directly across the ledger's open pages like a storage drawer label, readable without opening the GUI.

The poppy bulb on the clerk's antenna signals overall status:

- **blinking red:** missing ingredients;
- **blinking yellow:** missing pattern;
- **green:** all quotas filled.

### Machine steps
<!-- {"id": "ac_machines", "icon": "minecraft:blast_furnace", "x": 3, "y": 0, "parents": ["ac_order"]} -->

#### To the machine and back

When a job reaches a machine card, the arithmometer passes a batch to the Stamping Gateway, which loads ingredients into the touching machine and waits for **that exact batch's output**.

Attach a **Vacuum Import Bus** to collect the machine's output: once an awaited item arrives, the bus hands it straight back to the running craft, bypassing regular storage.

##### Example: smelting ingots

1. Encode `1 raw iron -> 1 iron ingot` in **Processing** mode.

2. Place the Gateway beside a furnace and an Import Bus against its output (or bottom) face.

3. Order `64 iron ingots`: the Gateway feeds ore, the Import Bus catches ingots, and the arithmometer tracks progress to completion.

### Liquid Cryo-Source
<!-- {"id": "ac_cryo", "icon": "golem_logix:fluid_ghost", "x": 3, "y": 1, "parents": ["ac_machines"]} -->

#### The network's own fluid

**Liquid Cryo-Source** is never stored in tanks or disks: the network condenses it on the fly from Source at **1 mB per 1 Source** whenever automation pulls it.

Fluid disks reject it, storage screens hide it, and **no bucket** can scoop it by hand. Only network automation can draw it out.

#### Pumping it out
<!-- {"type": "image", "texture": "cryo_source", "size": 128} -->

Export Bus -> tank, Gateway -> machine.

#### Who pumps it

**Injector Export Bus:** filtered to Liquid Cryo-Source, pours straight into the facing tank or machine.

**Stamping Gateway:** feeds Liquid Cryo-Source alongside solid items whenever a machine punch card asks for it.

**Golem Interface:** setting a Cryo-Source stock slot holds that volume buffered for external pipes and machines.

#### Setting the fluid

Click any filter, stock, or pattern slot while holding a **Cryo-Source Jar** (any Source jar works) to stamp Liquid Cryo-Source in. You can also drag it straight from a recipe viewer.

Fluid counts step in millibuckets: left-click adds **250 mB**, right-click subtracts 250 mB, Shift-click clears the slot.

#### Fluids in patterns

In **Processing** mode, clicking **+** in a recipe viewer copies fluid inputs and **fluid outputs** with exact mB counts automatically. You can set fluid outputs manually too. (Crafting-table patterns never accept fluids.)

Craftable fluids appear in terminals marked with a **“C”** and order in **mB**. Machines return output fluids into the Gateway's 3 return tanks or through an Import Bus.

The Gateway pours fluids into the **same side** as solid ingredients and waits if the target tank cannot fit the entire batch. The order planner displays fluid steps in mB.

Unused Liquid Cryo-Source (from an aborted order or lowered Interface stock) evaporates cleanly rather than returning as Source.

### Common problems
<!-- {"id": "ac_faq", "icon": "minecraft:barrier", "x": 4, "y": 0, "parents": ["ac_machines"]} -->

#### What to check if...

- **Stuck on “Waiting for machine”:** make sure an Import Bus pulls from the machine's output face and the produced item matches the card's output exactly.

- **“No pattern”:** check that the card sits inside a powered Stamping Gateway or Punch Card Catalog with an active channel.

- **“No arithmometer”:** add another Cryo-Arithmometer or verify existing ones have channels.

- **“Not enough resources”:** run **Preview** to see the exact shortfall in chat.

- **Storage full:** the craft stalls on “Delivering” and finishes automatically once disk space opens up.

- **“Paused by redstone”:** verify the redstone signal or adjust the installed Redstone Module mode.

*You can abort any order inside the arithmometer or Crafting Roster to return all reserved items straight to storage.*

## Chronometer and late game
<!-- {"id": "endgame", "icon": "golem_logix:portable_chronometer", "color": "c08cff"} -->
> wireless access and the eternal aether

### Portable Chronometer
<!-- {"id": "eg_chrono", "icon": "golem_logix:portable_chronometer", "x": 0, "y": 0, "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:portable_chronometer"} -->

A brass pocket watch with a frost-glass viewport: portable access to your entire network and crafting grid. The wither skeleton skull fuels its dark chamber, leaving a tiny Wither silhouette fuming inside the bezel.

#### Binding and use

1. **Shift+right-click the Atlas Core** to bind the watch (the tooltip logs coordinates and dimension).

2. **Right-click in open air** to open your storage list **with a built-in crafting grid**, carrying every feature of the Cryo-Forge Workbench including **+** and precraft.

- Uses no channels.

- Range is checked continuously while open; stepping out of range closes the window automatically.

- The bound network must remain powered and chunk-loaded.

*Across the green pocket glass, a flat Wither keeps trying to launch skulls right back at your face.*

#### Source charge

The watch draws from its own **10 000 Source** reserve: 20 Source to open, then 2 Source per second while open. Check remaining charge via the item bar or the violet gauge beside the crafting grid.

**Right-click any Cryo-Source Jar** (or Ars Nouveau Source Jar) with the watch to recharge it.

Once an **Eternal Frost Source Resonator** joins the network, you never need to refill the watch manually: the resonator beams Source through the aether wherever you wander.

*Playing without magic mods? Top it off from a Cryo-Source Jar fed by your Cryo-Pump.*

#### Hotkey

Press **Ctrl+E** to open the Chronometer from anywhere in your inventory or curio/accessory slot without holding it. Rebind the key anytime in Minecraft Controls under Golem Logix.

*With an accessory mod installed, it equips in its own dedicated slot, leaving your hotbar completely clear.*

### Aetherial Aspirator
<!-- {"id": "eg_aspirator", "icon": "golem_logix:aetherial_aspirator", "x": 0, "y": 1, "parents": ["eg_chrono"]} -->

<!-- {"type": "crafting", "recipe": "golem_logix:aetherial_aspirator"} -->

A glass escapement module housing a bound spectral golem spirit. Slot it into a [Portable Chronometer](eg_chrono) or [Golem Interface](bus_interface) right-hand brass tab to vacuum nearby drops straight into storage.

#### Chronometer tab & controls

The Chronometer's external brass tab holds one **Aetherial Aspirator** alongside a quick **ON/OFF** power switch and a gear button that opens the module's separate **54-slot (9x6)** configuration window.

- **Active / Paused** toggles collection without removing the module.

- **Radius (1..11m)** sets the horizontal pickup reach (Shift+click jumps to `1m` or `11m`).

- **Allow / Deny** switches between whitelist (empty collects all items) and blacklist filtering across 54 ghost slots with **Fuzzy**, **#tag** cycling (middle-click or Ctrl+click), and recipe-viewer drag-and-drop.

- **Golem: ON / OFF** toggles the 3D companion while keeping vacuum collection active.

#### Phantom Vacuum Copper Golem

While active and within network range, an intangible **Phantom Vacuum Copper Golem** hovers at your side carrying a walnut bellows pack, twin cryo-coils, and a miniature **Telegraph** portal-mirror.

Drops first drift magnetically in front of its wide brass nozzle before swirling straight into your storage network through the mirror.

- **Safe pickup delay:** skips items with active pickup delay, leaving decorative pedestals and freshly thrown **Q** drops untouched.

- **Zero item loss:** checks network capacity before suction and draws **1 Source** per ingested stack (free when an **Eternal Frost Source Resonator** is attached).

#### Stationary Magnet-Collector

Slot the Aspirator into a [Golem Interface](bus_interface) to turn it into a pure stationary **Magnet-Collector** on its **1 channel**.

Normal stock-keeping and pipe I/O turn off while installed. A stationary **Phantom Vacuum Golem** continuously vacuums drops within **1..11m** into the network - **no Chronometer charge needed**.

### Range and upgrades
<!-- {"id": "eg_tiers", "icon": "minecraft:ender_eye", "x": 1, "y": 0, "parents": ["eg_chrono"]} -->

#### Tiers
<!-- {"type": "table", "widths": [86, 62]} -->

| Tier | Range |
|---|---|
| Local | 64 blocks, same world |
| Dimension | anywhere in same world |
| Cross-dimension | across all dimensions |

#### Chronometer: dimension
<!-- {"type": "crafting", "grid": ["golem_logix:portable_chronometer", "minecraft:ender_eye", "golem_logix:flattened_copper_matrix", "", "", "", "", "", ""], "result": "golem_logix:portable_chronometer"} -->

Shapeless crafting upgrade. Keeps both your Core binding and stored Source charge intact.

#### Chronometer: cross-dimension
<!-- {"type": "crafting", "grid": ["golem_logix:portable_chronometer", "golem_logix:interdimensional_occult_matrix", "", "", "", "", "", "", ""], "result": "golem_logix:portable_chronometer"} -->

Requires a **Dimension**-tier Chronometer; you cannot skip straight past it. As for where the Occult Matrix comes from, that secret awaits discovery.

### Eternal Frost Source Resonator
<!-- {"id": "eg_resonator", "icon": "golem_logix:eternal_frost_resonator", "x": 2, "y": 0, "parents": ["eg_tiers"], "gold": true} -->

<!-- {"type": "crafting", "recipe": "golem_logix:eternal_frost_resonator"} -->

Weathered copper and brass housing with a turquoise dial under a snow-vortex chimney. Faces you; pairs a clock with an **Interdimensional Occult Matrix**.

#### Source through the aether

The resonator siphons ambient frost from the void and **beams Source across the aether straight into Portable Chronometers** bound to its network, keeping them topped off even across dimensions.

Set it against any network block: gentle snowflakes begin swirling around the chimney once the link activates.

- **Does not power the network:** the Core still draws from Source jars as normal.

- **Does not fill jars.**

- With Thaumaturge installed, matching pairs across an **Infusion Altar** also add **+0.25** stability per pair.

*One resonator supplies every Chronometer bound to the same network.*

### Creative Source Jar
<!-- {"id": "eg_creative", "icon": "golem_logix:creative_source_jar", "x": 3, "y": 0, "parents": ["eg_resonator"]} -->

#### For testing

A corked bottle brimming with turquoise Source. Creative mode only.

Acts as an infinite Source supply for any touching network and pours 10 000 Source per second into adjacent jars. Recharges Chronometers and Forge Hammers instantly on right-click.

Useful for testing large layouts in Creative without wiring Source generation first.

## Secret Knowledge
<!-- {"id": "secrets", "icon": "minecraft:nether_star", "color": "b070ff"} -->
> not for everyone

### Secret knowledge
<!-- {"id": "secret_hint", "icon": "minecraft:nether_star", "x": 0, "y": 0, "secret": "partial"} -->

#### What the star whispered
<!-- {"when": "wither"} -->

The Wither lies defeated, yet its star still hums with the echo of its summoning. You can catch that force not in battle, but in the opening heartbeat while the Wither is still assembling.

Half the puzzle remains: where can power that violent go? Ask anyone who has outgrown a single dimension.

*Try opening a Portable Chronometer in another dimension, beyond the reach of your home Core.*

#### A voice beyond the border
<!-- {"when": "dimension"} -->

The Chronometer fell silent: the wall between worlds swallows ordinary signals. Punching across dimensions demands a force strong enough to crack reality at its seam.

Only one creature carries that violence inside it: the Wither.

*Slay a Wither, and the missing half of the secret opens.*

#### Two trials
<!-- {"type": "tasks", "tasks": [{"id": "wither", "text": "Defeat the Wither"}, {"id": "dimension", "text": "Try to open a Chronometer in another dimension"}]} -->

Complete them in either order. Each trial uncovers half the secret; finishing both unlocks the full craft.

#### The secret is revealed
<!-- {"when": "both"} -->

Both halves lock together at last. Read **The Wither's secret**, **Interdimensional Occult Matrix**, and **Plasma Temper**, now unlocked beside this entry on the map.

### The Wither's secret
<!-- {"id": "wither", "icon": "minecraft:nether_star", "x": 1, "y": 0, "parents": ["secret_hint"], "secret": "full"} -->

#### Imploded plasma

The strangest plate in Golem Logix comes from its deadliest boss. During the first moments after summoning, while the Wither flashes blue and remains invulnerable, its core can be **imploded**.

Drop a falling anvil onto the forming Wither within its first 4 seconds. Instead of an explosion and a boss fight, the Wither collapses on the spot and drops **Imploded Wither Plasma**.

*Wait too long and the anvil just bounces harmlessly off a live Wither.*

Plasma is the key ingredient behind the **Interdimensional Occult Matrix**.

#### Breaking the summoning
<!-- {"type": "ritual", "station": "minecraft:anvil", "inputs": ["minecraft:nether_star"], "outputs": ["golem_logix:imploded_wither_plasma"]} -->

> During the opening seconds of a Wither summoning.

Bring spare anvils and build a tight overhead chute so the falling anvil drops dead center.

### Plasma Temper
<!-- {"id": "plasma_temper", "icon": "golem_logix:plasma_temper", "x": 2, "y": 1, "parents": ["wither"], "secret": "full"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:plasma_temper"} -->

Wither plasma keeps matter from decaying. Bound into a brass ferrule on a tempered steel rod, it shares that resilience with whatever tool a hewer holds.

#### The tool that never wears

Insert Plasma Temper into **Hewer's Annihilation Bus**.

The slotted tool **never loses durability**: mining, clicking, and fighting leave every point and enchant intact, even with 1 durability left.

It also raises any held tool to **netherite harvest level** and grants **+1 Fortune and +1 Looting** (wooden tools still mine slowly).

**Works on any slotted item:** swords gain extra Looting, picks gain Fortune, and modded tools work automatically without whitelists.

*Fortune and Silk Touch stay mutually exclusive: Silk Touch tools will not gain Fortune.*

*One tempered Fortune netherite pickaxe runs forever.*

### Interdimensional Occult Matrix
<!-- {"id": "matrix", "icon": "golem_logix:interdimensional_occult_matrix", "x": 2, "y": 0, "parents": ["wither", "saturator"], "secret": "full"} -->

#### A gate between worlds
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["golem_logix:imploded_wither_plasma"], "outputs": ["golem_logix:interdimensional_occult_matrix"]} -->

> 2 500 Source per ritual.

Forges imploded plasma into **one** matrix, needed for:

- the Chronometer's cross-dimension upgrade,
- the **Aetherial Channel Expander**,
- the **Eternal Frost Source Resonator**,
- the telegraph's **Void-Glass Prism**.

### Void-Glass Prism
<!-- {"id": "telegraph_prism", "icon": "golem_logix:void_glass_prism", "x": 3, "y": 0, "parents": ["matrix"], "secret": "full"} -->

<!-- {"type": "crafting", "recipe": "golem_logix:void_glass_prism"} -->

Removes range limits altogether: a Cryo-Source Telegraph holding this prism links with its twin in **any dimension**.

#### An outpost beyond the border

Outposts in the Nether or End join your home network seamlessly over a linked pair of telegraphs; their terminals, buses, and cabinets act as if standing next to your Core.

Only one prism is needed on either end, though both telegraphs must stay chunk-loaded whenever the remote link is active.

## Community
<!-- {"id": "community", "icon": "minecraft:writable_book", "color": "38d9d6"} -->
> feedback & ideas

### Feedback & Balance
<!-- {"id": "community_feedback", "icon": "minecraft:writable_book", "x": 0, "y": 0, "gold": true} -->

#### Feedback & Balance

Golem Logix grows out of player feedback. If anything feels awkward, overturned, or confusing, speak up; blunt feedback helps most.

One player suggestion turned into full **Thaumaturge** integration (Vis Condenser, Cryo-Cauldron, and altar stability) in roughly **48 hours**.

Running into lag? Run **/golemlogix_buses** (OP) and share the timings.

#### Discord & GitHub
<!-- {"type": "links", "links": [{"label": "Open Discord", "url": "https://discord.gg/qJ8fvNzFkA"}, {"label": "Open GitHub Issues", "url": "https://github.com/NiceClown/golem-logix/issues"}]} -->

- **Discord:** ideas, balance talks, screenshots, and quick help.

- **GitHub Issues:** bug reports, crash logs, and profiler numbers.

*We read every message; your idea might be next.*

## Botania
<!-- {"id": "botania", "icon": "golem_logix:logical_mana_receiver", "color": "58c964", "side": "right"} -->
> living flora, sparks and frost

### Overgrown Atlas Core
<!-- {"id": "bot_overgrown_core", "icon": "golem_logix:overgrown_atlas_core", "x": 0, "y": 0, "requires": "botania_source", "gold": true} -->

#### Pure Daisy transmutation
<!-- {"type": "ritual", "station": "botania:pure_daisy", "inputs": ["golem_logix:atlas_core"], "outputs": ["golem_logix:overgrown_atlas_core"]} -->

> Beside a Pure Daisy, ~60 s (0 Source).

Set an **Atlas Central Core** next to a **Pure Daisy**. Living vines and moss slowly creep over its brass lantern cage and crystal spire until it becomes an **Overgrown Atlas Core**.

#### Inert intermediate

An Overgrown Atlas Core carries **no network channels** and needs no Source. It acts purely as the botanical heart for crafting a [Logical Mana Receiver](bot_mana_receiver) on a Runic Altar.

*You can also place it as a decorative relic: its full crystal spire stays intact beneath the vines.*

### Logical Mana Receiver
<!-- {"id": "bot_mana_receiver", "icon": "golem_logix:logical_mana_receiver", "x": 1, "y": 0, "parents": ["bot_overgrown_core"], "requires": "botania_source", "gold": true} -->

#### Runic Altar ritual
<!-- {"type": "ritual", "station": "botania:runic_altar", "inputs": ["golem_logix:overgrown_atlas_core", "botania:hopperhock", "botania:rune_of_winter", "botania:rune_of_mana"], "outputs": ["golem_logix:logical_mana_receiver"]} -->

> 12 000 Mana, finalize with Livingrock.

Infuse an [Overgrown Atlas Core](bot_overgrown_core) with any **Hopperhock** (standard, floating, or petite), a **Rune of Winter**, and a **Rune of Mana**. Both runes are returned intact when the altar finishes.

#### Spreaders, Sparks & rings

Aim any **Mana Spreader** at the lower Livingrock basin, or attach a **Mana Spark** directly onto the lower block to stream Mana from nearby pools (such as pools with Recessive Sparks).

When a **Mana Spark** is attached, miniature **orbital gimbal rings** spin around the hovering Winter Rune snowflake inside the trellis arch.

- **Buffer (10 000 Mana):** Spreaders and Sparks halt automatically when the basin is full or paused, wasting zero Mana.

- **Controls:** check buffer fill with a **Wand of the Forest** or **Jade**, and slot a **Redstone Module** in the GUI to pause on signal.

#### Cryo-Source output

Two leaf-caped copper golems condense **25 Mana into 1 Source** twice per second with lossless remainder.

Set a [Cryo-Source Jar](src_jars) beside the lower basin (an overhead pipe links automatically). For networks or remote [Giga Jars & Reactors](src_multiblocks), attach a **Frost Pipe strictly to its bottom face** (sides and top do not link).

#### Upgrade scaling
<!-- {"type": "table", "widths": [38, 52, 58]} -->

| Accel | Mana/s | Source/s |
|---|---|---|
| 0 | 750 | 30 |
| 1 | 1 500 | 60 |
| 2 | 2 250 | 90 |
| 3 | 3 000 | 120 |
| 4 | 3 750 | 150 |

Slot up to **4 Compressed Cryo-Accelerators** (+30 Source/s each, hard cap **150 Source/s**). Conversion ratio and caps can be tuned under `[botania]` in config.

## Thaumaturge
<!-- {"id": "thaumaturge", "icon": "golem_logix:vis_condenser", "color": "a06be8", "side": "right"} -->
> aura, essentia & altars

### Vis Condenser
<!-- {"id": "vis_condenser", "icon": "golem_logix:vis_condenser", "x": 0, "y": 0, "requires": "thaumaturge_source", "gold": true} -->

#### Source from the aura

The **Vis Condenser** is the early Thaumaturge bridge into Golem Logix. Two blocks tall, its goggled copper golem sweeps a brass Vis antenna beneath spinning armillary rings, combing raw Vis from the chunk aura into **Cryo-Source**.

Every second it converts **6 Vis** into **15 Source**. Place a [Cryo-Source Jar](src_jars) (or Ars Nouveau jar) directly against either block, or reach [Giga Jars & Reactors](src_multiblocks) over network pipes (it waits if no jar has room).

*Keep an eye on the brass manometer on its plinth: the needle tracks current chunk Vis against its natural baseline.*

#### Safety floor and Flux

Right-click the condenser to open its control dial. Because chunk aura recovers slowly, you can set a **stop floor** so the condenser rests before bleeding the sky dry:

- **Percentage (`%`):** stops between 0% and 95% of base Vis (default **25%**) and waits until aura rises **+5%** above that mark before resuming.

- **Exact (`Vis`):** stops between 0 and 500 Vis and restarts once aura climbs **+5 Vis** above the floor (lowering the threshold below current Vis resumes right away).

The red arc marks **10% Vis**: pulling aura below that line strains the chunk and spills **Flux**. A redstone signal pauses the condenser cleanly.

<!-- {"type": "crafting", "recipe": "golem_logix:vis_condenser"} -->

Two blocks tall: an Arcane Stone plinth with copper lattice, frosted glass condenser, Salis Mundus focus, and gold rings.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_jar"} -->

Holds **10 000 Source** beside the condenser or cauldron. Merges into a [Giga Jar or Antigravity Reactor](src_multiblocks).

### Essentia Cryo-Cauldron
<!-- {"id": "essentia_cauldron", "icon": "golem_logix:essentia_cryo_cauldron", "x": 1, "y": 0, "parents": ["vis_condenser"], "requires": "thaumaturge_source", "gold": true} -->

#### Hollow Golem Head
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["golem_logix:flattened_iron_core"], "outputs": ["golem_logix:hollow_golem_head"]} -->

> 20 Vacuos, 20 Gelum, 15 Auram (no research gate).

To scale past thin chunk Vis, steep a Flattened Iron Core in a boiling **Crucible** (20 Vacuos, 20 Gelum, 15 Auram) to form a **Hollow Golem Head**. That scoured iron skull becomes the upper half of the Essentia Cryo-Cauldron.

#### Salis Mundus assembly
<!-- {"type": "ritual", "station": "thaumaturge:salis_mundus", "inputs": ["thaumaturge:jar_normal", "golem_logix:hollow_golem_head"], "outputs": ["golem_logix:essentia_cryo_cauldron"]} -->

> Stack the Hollow Golem Head on a Warded Jar, then dust with Salis Mundus.

The cauldron has no crafting-table recipe. Place a **Warded Jar** on the floor, stack the **Hollow Golem Head** on top, and right-click with **Salis Mundus** to awaken the two-block machine.

#### Sided Essentia and brewing

Hook Thaumaturge essentia tubes to the lower block's side nozzles (facing the front of the cauldron):

- **Left nozzle:** draws Auram only (holds up to 64).

- **Right nozzle:** draws Gelum only (holds up to 64). Other aspects are ignored; right-clicking with filled **Essentia Phials** tops up either side too.

Over ice, the Archmage brews **1 Auram + 2 Gelum** every 4 s into **160 Source** (**40 Source/s**) with zero Flux. Set a [Cryo-Source Jar](src_jars) right beside it, or connect [Giga Jars & Reactors](src_multiblocks) via network pipes.

Up to **28 Compressed Cryo-Accelerators** fit in its upgrade slot (+20 Source/s each, reaching **600 Source/s**).

#### Ice cooling and automation

Brewing heats the block directly **underneath** the cauldron, thawing it tier by tier as Source flows:

- **Blue Ice** (9 000 Source) melts to Packed Ice;

- **Packed Ice** (3 000 Source) melts to Ice;

- **Ice** (1 000 Source) melts to Water.

Aim a **Mason's Formation Bus** under the cauldron with Replace fluids on and Ice filtered: the instant Ice turns to water, the bus slides a fresh block underneath.

**Flux boil-off:** if Ice or Gelum runs out while Auram remains inside, the Archmage waits 2 seconds and then boils 1 Auram into **Flux** every 2 seconds. A redstone signal pauses the cauldron cleanly with zero Flux.

### Infusion Stabilization
<!-- {"id": "thaum_stabilization", "icon": "golem_logix:eternal_frost_resonator", "x": 2, "y": 0, "parents": ["essentia_cauldron"], "requires": "thaumaturge"} -->

#### Eternal Frost Resonators

Two Golem Logix blocks calm the Thaumaturge **Infusion Altar**, steadying delicate infusions straight from your cryo-network.

Place **Eternal Frost Source Resonators** in matching pairs across the **Runic Matrix**. Each pair adds **+0.25** stability, tapering with extra pairs just like standard altar stabilizers.

#### Antigravity Reactor
<!-- {"type": "image", "texture": "reactor_stabilization"} -->

3x3 Antigravity Reactor centered beneath an Infusion Altar (4 to 7 blocks from reactor base to Matrix), flanked by symmetric Resonators.

Build a 3x3 [Antigravity Reactor](src_multiblocks) centered straight under a valid Infusion Altar so the Runic Matrix sits **4 to 7 blocks** above the reactor's base layer, and keep Source stored inside it.

- While charged, the reactor grants roughly **+1.0** stability without throwing off symmetry; two inverted copper golems brace the levitating core beneath the altar.

- If the reactor runs empty (0 Source) or sits off-center, it adds no stability and incurs no penalty.

- Single Cryo-Source Jars and 2x2 Giga Jars never count as stabilizers, so Source storage next to your altar will not unbalance infusions.

### Crucible: Ethical Plates
<!-- {"id": "thaum_ethical_plates", "icon": "thaumaturge:crucible", "x": 0, "y": 1, "parents": ["vis_condenser"], "requires": "thaumaturge"} -->

#### Plates without harm

With Thaumaturge's **Basic Alchemy** research, you do not need to crush a living golem for your first plates. Steep the raw block straight in a boiling **Crucible** with aspects of mind, spirit, and order.

Each bath yields **1 plate** cleanly without harming anything. Once you build the [Mana Saturator](saturator), its forge still doubles output to **2 plates** per block for Source alone.

#### Flattened Iron Core
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["minecraft:iron_block"], "outputs": ["golem_logix:flattened_iron_core"]} -->

> 25 Cognitio, 20 Spiritus, 20 Machina, 10 Ordo (Basic Alchemy).

Drop an Iron Block into the boiling Crucible to extract a Flattened Iron Core.

#### Flattened Copper Matrix
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["minecraft:copper_block"], "outputs": ["golem_logix:flattened_copper_matrix"]} -->

> 20 Cognitio, 15 Spiritus, 15 Permutatio, 10 Machina (Basic Alchemy).

Drop a Copper Block into the boiling Crucible to extract a Flattened Copper Matrix.

#### Flattened Cryo-Substrate
<!-- {"type": "ritual", "station": "thaumaturge:crucible", "inputs": ["minecraft:blue_ice"], "outputs": ["golem_logix:flattened_cryo_substrate"]} -->

> 20 Gelum, 15 Cognitio, 10 Spiritus, 10 Ordo (Basic Alchemy).

Drop Blue Ice into the boiling Crucible to extract a Flattened Cryo-Substrate.

### Thaumaturge in the Saturator
<!-- {"id": "thaum_saturator", "icon": "thaumaturge:ingot_brass", "x": 1, "y": 1, "parents": ["thaum_ethical_plates"], "requires": "thaumaturge"} -->

#### Source-forged alchemy

With Thaumaturge installed, the **assembled** [Mana Saturator](saturator) presses core alchemical materials for pure **Source** alone, skipping the Crucible and keeping Flux out of your workshop.

These recipes require the full 3x3x2 multiblock and cannot be hammered by hand. Roof coolers, buses, and Stamping Gateways automate them just like plates.

#### Alchemical Brass Ingot
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:copper_ingot"], "outputs": ["thaumaturge:ingot_brass"]} -->

> 1 000 Source, 5 s (assembled Saturator only).

Turns a Copper Ingot straight into an Alchemical Brass Ingot.

#### Thaumium Ingot
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:iron_ingot"], "outputs": ["thaumaturge:ingot_thaumium"]} -->

> 2 500 Source, 6 s (assembled Saturator only).

Turns an Iron Ingot into a Thaumium Ingot.

#### Alumentum
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:coal"], "outputs": ["thaumaturge:alumentum"]} -->

> 3 500 Source, 7 s (coal or charcoal; assembled Saturator only).

Presses Coal or Charcoal into Alumentum.

#### Yellow Nitor
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:glowstone_dust"], "outputs": ["thaumaturge:nitor_yellow"]} -->

> 4 000 Source, 7 s (assembled Saturator only).

Condenses Glowstone Dust into Yellow Nitor.

## Occultism
<!-- {"id": "occultism", "icon": "golem_logix:prometheus_cage", "color": "9e80f8", "side": "right"} -->
> spirits, wormholes and fire

### Storage Actuator & Periscope
<!-- {"id": "occ_storage", "icon": "golem_logix:periscope_storage_bus", "x": 0, "y": 0, "requires": "occultism", "gold": true} -->

#### A vault in the Other Place

An Occultism Dimensional Storage Actuator folds an entire warehouse inside a single crystal matrix. Point a **Periscope** at the Actuator or any Stable Wormhole to browse and autocraft straight from that vault.

Hundreds of distinct item types and deep oversize stacks report their exact totals in your terminals.

#### Two windows, one room

Every Stable Wormhole opens back onto the exact same distant Actuator, even across dimensions.

Point multiple Periscopes at the same vault (through the Actuator or through Wormholes) and the network recognizes that they share one room, so item totals never double up.

*Pull the Dimensional Matrix out of the Actuator and the vault closes until a matrix is slotted back in.*

### Prometheus Cage
<!-- {"id": "occ_prometheus", "icon": "golem_logix:prometheus_cage", "x": 1, "y": 0, "parents": ["occ_storage"], "requires": "occultism_source", "gold": true} -->

#### Binding the first cage
<!-- {"type": "ritual", "station": "occultism:golden_sacrificial_bowl", "inputs": ["golem_logix:flattened_iron_core", "golem_logix:flattened_copper_matrix", "golem_logix:flattened_cryo_substrate", "occultism:otherstone_frame", "occultism:spirit_attuned_gem", "minecraft:iron_bars*2"], "outputs": ["golem_logix:prometheus_cage"]} -->

> Foliot Craft Pentacle, bound Book of Binding. 0 Source.

The **Prometheus Cage** holds a bound spirit while copper guards ground its spark into calm Cryo-Source. This first Foliot ritual costs 0 Source.

#### Active gem, jar, and pace

Place a [Cryo-Source Jar](src_jars) (or Ars Nouveau jar) directly against the cage, or connect [Giga Jars or Reactors](src_multiblocks) with **cryogenic pipes**: the cage holds no internal buffer and pauses without a jar.

- **Active & queue slots:** the active gem generates Source while a spare in the queue swaps in the instant the first shatters, keeping power unbroken (pipes cannot pull the active gem prematurely).

- **Cryo-Accelerators:** hurry the guards along, scaling both Source output and gem wear rate together (+100% each per upgrade by default).

### Spirit Gems
<!-- {"id": "occ_gems", "icon": "golem_logix:marid_spirit_gem", "x": 2, "y": 0, "parents": ["occ_prometheus"], "requires": "occultism_source"} -->

#### Four tiers of bound spirits
<!-- {"type": "table", "widths": [34, 35, 33, 46]} -->

| Tier | Rate | Dur. | Source |
|---|---|---|---|
| Foliot | 20/s | 150 | 15 000 |
| Djinni | 50/s | 500 | 50 000 |
| Afrit | 120/s | 1 500 | 150 000 |
| Marid | 250/s | 5 000 | 500 000 |

Every 100 Source generated costs 1 gem durability (configurable). **Unbreaking** extends each spirit's lifespan; Mending, anvils, and grindstones cannot repair a cracked gem.

#### From Foliot to Marid

- **Foliot Spirit Gem:** bound in a Foliot Craft Pentacle with Spirit-Attuned Gem, Cryo-Substrate, Copper Ingot, and Quartz (0 Source).

- **Djinni, Afrit, Marid:** temper a **Cryo-Shackle** over Spirit Fire on the [Ouija Spirit Board](occ_ouija) first, then bind the higher spirit in its Craft Pentacle.

*Even with Spirit Gem power disabled in config, the Ouija Board keeps running.*

### Ouija Spirit Board
<!-- {"id": "occ_ouija", "icon": "golem_logix:ouija_board", "x": 1, "y": 1, "parents": ["occ_prometheus"], "requires": "occultism"} -->

#### Spirit Fire ritual
<!-- {"type": "ritual", "station": "occultism:golden_sacrificial_bowl", "inputs": ["occultism:otherstone_pedestal", "golem_logix:flattened_copper_matrix", "golem_logix:flattened_cryo_substrate", "occultism:spirit_attuned_gem*2", "minecraft:dark_oak_slab"], "outputs": ["golem_logix:ouija_board"]} -->

> Djinni Craft Pentacle, bound Book of Binding.

Two goggled copper golems and a snow golem guide a planchette across **Spirit Fire**, automating all Spirit Fire crafts alongside three Cryo-Shackles.

Remains active even if Spirit Gem generation is disabled.

#### Fire, fruit, and pace

- **Igniter:** **Flint & Steel** (or another lighter) takes 1 durability damage per craft (Unbreaking applies).

- **Catalyst:** 1 **Demon's Dream Fruit** fuels the Spirit-Fire bar for 16 crafts.

- **Source & output:** draws 200 Source from an adjacent jar or cryogenic pipe over 5 s (down to 1 s with 4 Cryo-Accelerators). Auto-outputs into a **Stamping Gateway** or chest; **Redstone** pauses cleanly.

#### Cryo-Shackle recipes
<!-- {"type": "ritual", "station": "golem_logix:ouija_board", "rows": [{"inputs": ["golem_logix:flattened_cryo_substrate"], "outputs": ["golem_logix:djinni_cryo_shackle"]}, {"inputs": ["golem_logix:aether_resonance_core"], "outputs": ["golem_logix:afrit_cryo_shackle"]}, {"inputs": ["golem_logix:compressed_coprocessor"], "outputs": ["golem_logix:marid_cryo_shackle"]}]} -->

> 200 Source, 1 lighter & 1 fire charge.

- Cryo-Substrate -> **Djinni Shackle**
- Aether Resonance Core -> **Afrit Shackle**
- Compressed Accelerator -> **Marid Shackle**

## Ars Nouveau
<!-- {"id": "ars_nouveau", "icon": "ars_nouveau:source_gem", "color": "c462e8", "side": "right"} -->
> jars, imbuement & dispel

### Ars Source Jars & Bridge
<!-- {"id": "ars_source_bridge", "icon": "ars_nouveau:source_jar", "x": 0, "y": 0, "requires": "ars_nouveau", "gold": true} -->

#### Direct network bridge

Any **Ars Nouveau Source Jar** (or other `ISourceTile` block) powers a Golem Logix network directly the moment it touches a pipe, bushing, cabinet, or core.

Feed it with any **Sourcelink** or Source Relay. Touching [Cryo-Source Jars](src_jars) and pipe-linked [Giga Jars & Reactors](src_multiblocks) siphon Source from Ars jars automatically.

#### Imbuement & Dispel

Beyond direct Source sharing, Ars Nouveau unlocks three extra logistics recipes:

- faster Source Gems in the assembled [Mana Saturator](saturator_gems),

- Blue Ice into cryo-substrates via [Imbuement: Blue Ice](ars_substrate),

- unbinding battered golem minds with **Dispel** (revealed after your first anvil plate).

### Source Gems in the Saturator
<!-- {"id": "saturator_gems", "icon": "ars_nouveau:source_gem", "x": 1, "y": 0, "parents": ["ars_source_bridge"], "requires": "ars_nouveau"} -->

#### Faster than the chamber

With Ars Nouveau installed, the assembled [Mana Saturator](saturator) also runs **Imbuement Chamber** recipes for Source Gems using amethyst shards, amethyst blocks, or lapis.

It finishes **twice as fast** as the chamber, though each craft uses **a third more Source**. Roof fans speed it up as usual, and buses or Stamping Gateways automate it just like plates.

#### Source Gem
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:amethyst_shard"], "outputs": ["ars_nouveau:source_gem"]} -->

> 665 Source, 2.5 s (chamber: 500 Source, 5 s).

Lapis Lazuli works the same way.

#### Source Gem Block
<!-- {"type": "ritual", "station": "golem_logix:mana_saturator", "inputs": ["minecraft:amethyst_block"], "outputs": ["ars_nouveau:source_gem_block"]} -->

> 2 660 Source, 5 s (chamber: 2 000 Source, 10 s).

The Saturator's buffer holds 5 000 Source and refills automatically.

### Imbuement: Blue Ice
<!-- {"id": "ars_substrate", "icon": "minecraft:blue_ice", "x": 2, "y": 0, "parents": ["saturator_gems"], "requires": "ars_nouveau"} -->

#### Cryo-Substrate
<!-- {"type": "ritual", "station": "ars_nouveau:imbuement_chamber", "inputs": ["minecraft:blue_ice", "minecraft:amethyst_shard*3"], "outputs": ["golem_logix:flattened_cryo_substrate*2"]} -->

> 1 000 Source; three amethyst shards or quartz on pedestals.

The Imbuement Chamber infuses one Blue Ice block into two cryo-substrates.

#### Before the Saturator

No golem and no multiblock needed, just an early Ars Nouveau Imbuement Chamber.

The catch is ice cost: one Blue Ice costs nine packed ice, whereas the [Mana Saturator](saturator) turns a single packed ice into two cryo-substrates for the exact same Source.

### Dispel: the Mind of Metal
<!-- {"id": "dispel", "icon": "golem_logix:raw_copper_mind", "x": 1, "y": 1, "parents": ["ars_source_bridge"], "secret": "mind", "requires": "ars_nouveau"} -->

#### Unbinding a mind

Your first anvil-forged plate hinted at what binds a golem together. Cast Ars Nouveau's **Dispel** at a **battered** golem to unbind its mind: the golem vanishes and drops a **raw mind** of its kind.

"Battered" follows the same rule as the anvil: 4 HP or less for iron or copper golems, or anything below full 4 HP for a snow golem. A healthy golem's mind refuses to let go.

#### Iron Golem
<!-- {"type": "ritual", "station": "ars_nouveau:glyph_dispel", "inputs": ["minecraft:iron_block"], "outputs": ["golem_logix:raw_iron_mind"]} -->

> A golem with 1-4 HP (out of 100).

Lower its health first with a harming potion or a long fall.

#### Copper Golem
<!-- {"type": "ritual", "station": "ars_nouveau:glyph_dispel", "inputs": ["minecraft:copper_block"], "outputs": ["golem_logix:raw_copper_mind"]} -->

> A golem with 1-4 HP (out of 12).

Build a copper golem by placing a carved pumpkin on a copper block.

#### Snow Golem
<!-- {"type": "ritual", "station": "ars_nouveau:glyph_dispel", "inputs": ["minecraft:snow_block"], "outputs": ["golem_logix:raw_snow_mind"]} -->

> A golem with 1-3 HP (out of 4).

One bare-handed tap puts it in range.

#### Pressing an iron mind
<!-- {"type": "ritual", "station": "ars_nouveau:enchanting_apparatus", "inputs": ["golem_logix:raw_iron_mind", "minecraft:iron_ingot*6"], "outputs": ["golem_logix:flattened_iron_core*2"]} -->

> Six ingots on the pedestals, 1 000 Source.

Place the raw mind in the Enchanting Apparatus with six iron ingots on surrounding Arcane Pedestals.

#### Pressing a copper mind
<!-- {"type": "ritual", "station": "ars_nouveau:enchanting_apparatus", "inputs": ["golem_logix:raw_copper_mind", "minecraft:copper_ingot*6"], "outputs": ["golem_logix:flattened_copper_matrix*2"]} -->

> Six ingots on the pedestals, 1 000 Source.

Place six copper ingots on the pedestals around the Apparatus.

#### Pressing a snow mind
<!-- {"type": "ritual", "station": "ars_nouveau:enchanting_apparatus", "inputs": ["golem_logix:raw_snow_mind", "minecraft:snow_block*6"], "outputs": ["golem_logix:flattened_cryo_substrate*2"]} -->

> Six snow blocks on the pedestals, 1 000 Source.

Use snow blocks on the pedestals here instead of ingots.

#### Anvil, Dispel, Saturator

Dispel doubles your output over the anvil: **two** plates from one battered golem instead of one.

Even so, every pair still costs a golem, a manual spell cast, and six ingots, whereas the assembled [Mana Saturator](saturator) forges two plates straight from a single block around the clock.

## Neo Vitae
<!-- {"id": "neovitae", "icon": "golem_logix:cryo_distillation_tower", "color": "c93b4b", "side": "right"} -->
> blood & cryo-distillation

### Cryo-Distillation
<!-- {"id": "distillation", "icon": "golem_logix:cryo_distillation_tower", "x": 0, "y": 0, "requires": "distillation_source", "gold": true} -->

#### Source from blood

Blood collected by the **Ara Vitae** altar (Neo Vitae), **Essentia Vitae**, carries plenty of Source, though warm and volatile.

The **Cryo-Distillation Tower** freezes living heat and turbulence out of it until clean, icy **Cryo-Source** settles for the network to burn.

*If Ars Nouveau is installed alongside it, Source Jars and Cryo-Source Jars feed the same network together.*

#### How it works

Feed **Essentia Vitae** into any of the tower's three blocks through pipes from an Ara Vitae, network buses, or buckets. The tower holds **8 000 mB**.

Every second it distills **20 mB** of blood into **30 Source** and sends it to [Cryo-Source Jars](src_jars) (or Source Jars) placed **directly against it**; a lone jar even one block away gets nothing. [Giga Jars & Reactors](src_multiblocks) receive flow from anywhere on the connected network. If all jars are full, the tower waits.

Set jars against the plinth on ground level so a transfer pipe reaches from the tower head into each jar's vent. Any face works; the tower's copper golem shifts to a clear side on its own.

Each jar stores **10 000 Source**. Place it against any block of the network, and a pipe docks onto it with a brass socket.

#### Speeding the tower up

Slide up to **28 Compressed Cryo-Accelerators** into the upgrade slot. Each adds **20 mB/s** blood throughput: four process 100 mB (150 Source/s); all 28 distill 580 mB (870 Source/s).

Past four accelerators, every four extra add **2 000 mB** tank capacity, up to 20 000 mB.

See [Essentia Vitae Supply](vitae_blood_pipeline) for piping and bulk storage layouts.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_distillation_tower"} -->

Three blocks tall: a runed plinth, a glass column around the cooling coil, and a snowy brass cap. A Tabula Rasa from the Ara Vitae seals the plinth.

<!-- {"type": "crafting", "recipe": "golem_logix:cryo_source_jar"} -->

Two blocks tall. Right-click to inspect stored Source; a comparator reads its fill level.

### Essentia Vitae Supply
<!-- {"id": "vitae_blood_pipeline", "icon": "golem_logix:copper_tank", "x": 1, "y": 0, "parents": ["distillation"], "requires": "distillation_source"} -->

#### Piping blood cleanly

Pull **Essentia Vitae** from an Ara Vitae altar into a **Copper Tank** or directly into a Cryo Fluid Disk with a Vacuum Import Bus, then feed your [Cryo-Distillation Tower](distillation) via an Export Bus.

Any fluid tagged `golem_logix:cryo_distillable` works in the tower, so modpacks can add custom blood or vitality fluids seamlessly.

#### Throughput benchmarks
<!-- {"type": "table", "widths": [38, 52, 58]} -->

| Accel | Blood/s | Source/s |
|---|---|---|
| 0 | 20 mB | 30 |
| 4 | 100 mB | 150 |
| 12 | 260 mB | 390 |
| 28 | 580 mB | 870 |

Pair an upgraded tower with a [Giga Jar](src_multiblocks) (-7% network Source cost) and an **Antigravity Reactor** (+25% channels).

## Create
<!-- {"id": "create", "icon": "golem_logix:torn_copper_mind", "color": "d9a04e", "side": "right"} -->
> mixers, presses & belts

### Create: Torn Minds
<!-- {"id": "create_minds", "icon": "golem_logix:torn_copper_mind", "x": 0, "y": 0, "requires": "create", "gold": true} -->

#### Mixer and press

With Create installed, a **Mechanical Mixer** rips the mind straight out of a block: combine the block with **250 mB of Liquid Cryo-Source** in a Basin to form a **torn mind**.

A **Mechanical Press** then flattens that torn mind into a plate. Both steps automate cleanly with Stamping Gateways.

#### Torn Iron Mind
<!-- {"type": "ritual", "station": "create:mechanical_mixer", "inputs": ["minecraft:iron_block", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:torn_iron_mind"]} -->

> Then press into one Flattened Iron Core.

Mix in a Basin under the Mechanical Mixer.

#### Torn Copper Mind
<!-- {"type": "ritual", "station": "create:mechanical_mixer", "inputs": ["minecraft:copper_block", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:torn_copper_mind"]} -->

> Then press into one Flattened Copper Matrix.

Mix in a Basin under the Mechanical Mixer.

#### Torn Snow Mind
<!-- {"type": "ritual", "station": "create:mechanical_mixer", "inputs": ["minecraft:packed_ice", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:torn_snow_mind"]} -->

> Then press into one Flattened Cryo-Substrate.

Mix in a Basin under the Mechanical Mixer.

#### As an autocraft chain

Encode two machine cards: block + 250 mB cryo-source -> torn mind, and torn mind -> plate.

Return outputs with an Import Bus. The network synthesizes Liquid Cryo-Source on demand (see [Liquid Cryo-Source](ac_cryo)).

### Create: Cryo-Accelerator Line
<!-- {"id": "create_assembly", "icon": "golem_logix:incomplete_compressed_coprocessor", "x": 1, "y": 0, "parents": ["create_minds"], "requires": "create", "gold": true} -->

#### An assembly line

With Create, a **Cryo-Accelerator** can be compressed on a belt instead of inside the [Mana Saturator](saturator): a **Spout** pours Liquid Cryo-Source, two **Deployers** apply an iron sheet and a popped chorus fruit, and a **Mechanical Press** flattens the stack.

Three loops round (12 steps total) give a 90% chance at a **Compressed Cryo-Accelerator** and 10% scrap.

#### One pass
<!-- {"type": "ritual", "station": "create:spout", "inputs": ["golem_logix:incomplete_compressed_coprocessor", "fluid:golem_logix:cryo_source*250"], "outputs": ["golem_logix:incomplete_compressed_coprocessor"]} -->

> Then Deployers with an iron sheet and popped chorus fruit, then a Press.

Place an Export Bus beside the Spout to supply Liquid Cryo-Source from the network.

#### Line or Saturator?

The Saturator needs **1 000 Source** per accelerator and no extra items.

The belt line spends 750 mB cryo-source (**750 Source**), three iron sheets, and three popped chorus fruits per try (10% fail chance). It frees your Saturator for plates and scales across parallel belts.

*Double-yield plates remain Saturator-exclusive.*
