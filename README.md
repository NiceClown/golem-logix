# Golem Logix

*Cold, occult, analog logistics for Minecraft **1.21.1** (NeoForge 21.1) and **26.1.2** (NeoForge 26.1).*

This branch (`mc-1.21.1`) targets **Minecraft 1.21.1**; the **Minecraft 26.1.2** branch lives at [`main`](https://github.com/NiceClown/golem-logix/tree/main) with full feature parity. Join our [Discord](https://discord.gg/qJ8fvNzFkA) for feedback, balance discussions, and support.

A Refined Storage / AE2 style storage network built from brass, copper, glass and ice instead of circuits: a multiblock
**Atlas Array** powers the network, **cassette cabinets** store items and fluids, **frost pipes** carry the channels (watch the
snowmen run inside them), **buses** move items between chests and the network, **terminals** give access, and a **cryo calculator**
crafts things automatically from punch-card patterns. The whole network always runs on **Source**: from Ars Nouveau jars, distilled
from Neo Vitae blood by the **Cryo-Distillation Tower**, condensed from **Thaumaturge** chunk Vis and Essentia via the
**Vis Condenser** and **Essentia Cryo-Cauldron**, or channeled from bound **Occultism** spirits in the **Prometheus Cage** into **Cryo-Source Jars** (merging into **Giga Jars** and **Antigravity Reactors**). No third-party mods are required: when no magic Source mod is installed, the built-in **Cryo-Pump** generates Cryo-Source standalone from water and snow or ice, and when no copper-golem mod is present, the built-in **Chilled Copper Golem** handles Copper Matrices automatically (though pairing with a magic mod and **Copper Age Backport** is strongly recommended for the full intended occult-logistics progression). The late-game **Eternal Frost Resonator** keeps your Portable Chronometers charged through the aether.

Everything comes with an illustrated, searchable **guide book** (Russian and English) that remembers the page you left it on. Its whole text can be read here too, without the game: [docs/guidebook](docs/guidebook/en_us.md). Looking for server TPS and client FPS numbers against AE2, Refined Storage 2, and Tom's Simple Storage at 5,000,000 items? See [Performance Benchmarks](docs/BENCHMARKS.md).

## Features

- **Atlas Core and Array** - the network grows with what stands under its core: the core alone gives 8 channels (through its bottom
  face), a starter tower (two conduits and a Cable Bushing under it) 16, and the whole Atlas Array, a 3x3x4 multiblock with five
  bushings at the base, a 64-channel line per bushing (320 total); Channel and Aetherial Channel Expanders in the walls raise every
  line (up to 1600, or up to 2000 with an Antigravity Reactor).
  The guide book can project ghost blocks showing what to place where (`Y` confirms, `N` cancels).
- **Cryo-Distillation & Cryo-Source Jars** - the **Cryo-Distillation Tower** distills Neo Vitae blood into **Cryo-Source Jars** (10 000 Source),
  which automatically merge into **2x2 Giga Jars** (44 000 Source, non-stacking **-7%** network Source consumption discount) and
  **3x3 Antigravity Reactors** (108 000 Source, non-stacking **+25%** network channel capacity boost: e.g. 16 -> 20, 64 -> 80, 128 -> 160,
  320 -> 400, up to 2000). Extra Giga Jars and Reactors still stack Source storage, and both network bonuses apply independently.
- **Thaumaturge Integration (Vis Condenser, Essentia Cryo-Cauldron, Rituals & Stabilization)** - strongly recommended (optional) integration with **Thaumaturge** (plus custom Thaumaturge aspects for all Golem Logix items):
  - **Vis Condenser** - early two-block brass-and-frost tower where a goggled copper golem drains chunk Vis (6 Vis/s -> 15 Source/s) into adjacent jars and networked Giga Jars / Reactors, with configurable `%` or exact `Vis` stop floor + hysteresis to avoid Flux (<10% Vis emits Flux) and redstone pause.
  - **Essentia Cryo-Cauldron** - craft a **Hollow Golem Head** in a Thaumaturge Crucible (`Flattened Iron Core` + `20 Vacuos` + `20 Gelum` + `15 Auram`, no research gate), place it on top of a **Warded Jar**, and awaken the two-block cauldron with **Salis Mundus**. Pipes `Auram` on the left and `Gelum` on the right (`1 Auram + 2 Gelum / 4s -> 160 Source`, `40 Source/s` base with 0 Flux, up to 28 Compressed Co-Processors -> 600 Source/s) over **Ice** underneath (`Blue Ice -> Packed Ice -> Ice -> Water`, easily automated with a Mason's Formation Bus). Missing Ice or Gelum triggers a 2 s grace window before Flux boil-off; redstone pauses safely.
  - **Mana Saturator, Ethical Crucible & Infusion Stabilization** - forge Brass, Thaumium, Alumentum, and Yellow Nitor in the Mana Saturator; transmute Flattened Iron Cores, Copper Matrices, and Cryo-Substrates peacefully in a Crucible (research-gated); and stabilize Runic Matrix infusions with symmetric pairs of **Eternal Frost Source Resonators** or a charged **3x3 Antigravity Reactor** centered beneath the altar (braced by upside-down copper golems).
- **Occultism Integration (Prometheus Cage, Ouija Spirit Board & Dimensional Storage)** - strongly recommended (optional) integration with **Occultism**:
  - **Prometheus Cage & Spirit Gems** - 1x2 chained frost cage crafted in a Foliot Craft Pentacle for 0 Source where two copper golem guards drain bound **Spirit Gems** (`Foliot` 20/s, `Djinni` 50/s, `Afrit` 120/s, `Marid` 250/s; `100` Source per durability) into adjacent jars and networked Giga Jars / Reactors. Supports Active + Queue same-tick rollover with zero power gap, Compressed Co-Processor scaling (+100% rate and wear each), and **Unbreaking** (Mending, anvil merge, and grindstone repair are blocked).
  - **Ouija Spirit Board** - Djinni Craft Pentacle machine tended by two goggled copper golems and a snow golem that automates all `occultism:spirit_fire` recipes plus three **Cryo-Shackles** (`Djinni`, `Afrit`, `Marid`) using Flint & Steel (`1` durability = `16` crafts), Demon's Dream Fruit, and `200` Source (`5 s`, down to `1 s` with 4 Co-Processors), with built-in **Auto-Output** (Pattern Provider first, then adjacent inventory), Redstone Module support, and JEI/Jade integration.
  - **Dimensional Storage & Stable Wormhole Periscopes** - Periscope Storage Buses read deep (>64) stacks from Occultism's Dimensional Storage Actuator and linked Stable Wormholes and deduplicate shared vaults automatically (even across dimensions via Cryo-Source Telegraph).
- **Standalone Cryo-Pump & Chilled Copper Golem Fallback** - when no magic Source mod (Ars Nouveau, Neo Vitae, Thaumaturge, or Occultism) is installed, the **Cryo-Pump** provides built-in Source generation: it draws water through its rear intake (a 1x3 or 2x2 infinite water pool keeps it fed, or water can be piped/bucketed) and consumes snow or ice catalysts (`Snowball`, `Snow Block`, `Ice`, `Packed Ice`, `Blue Ice`) to pump Cryo-Source through an overhead connector pipe into adjacent **Cryo-Source Jars** and networked Giga Jars / Reactors, pausing cleanly on Redstone. Automatically disabled whenever a magic Source mod is present. When no copper-golem mod (such as Copper Age Backport) is installed on 1.21.1, you can craft a **Chilled Copper Golem** from copper ingots and ice and crush it under a falling anvil into a **Flattened Copper Matrix**.
- **Copper Reel Cabinet (2x2)** - one item, four blocks, **10 cassette slots** with a priority setting. Behind the glass every disk is a
  cassette with a colored label (color = capacity) and frosted fill sight-tubes, reels spin and tape winds while the network is powered, copper
  archivist golems carry crates along the shelves.
- **Disks** - item disks and cryo fluid disks, 1k to 256k; contents are stored on the server, the disk itself only carries an id.
- **Frost pipes** - basic (16 channels) and dense (64 channels). Straight runs are smooth translucent tubes with brass bands, brass
  sleeves appear only where a pipe meets a device; a snowman with a pumpkin head and a crate runs through every connected pipe network.
- **Channel Counter** - a brass-and-walnut tally booth tended by a miniature copper golem swapping up to 4 hanging numbered plaques (up to 2,000 channels) showing how many channels run through the block it is fixed to (a pipe, a bushing, a device), cyan to red as it fills; right-click switches to that block's capacity. It takes no channel of its own.
- **Channels like AE2** - channels go from the core along the shortest routes, dense runs first; a device gets one only if every
  block on its route has room, and a device itself passes on as many as a basic pipe (16). Jade shows "Device Online", "Device
  Missing Channel" (and the full block that stopped it) and "X of Y Channels", with the numbers from the server. Pipe Plugs close
  a pipe's side to keep neighbouring lines apart.
- **Cryo-Source Telegraph** - a 2x2 relay with a three-block mast that links a distant outpost to the base network. Aetherial
  Linkage cards are written in one telegraph's Write slot (a whole stack at once) and read in the other's Memory slot; range cards reach the whole dimension
  or, with the secret Void-Glass Prism, any dimension. The golem operator keys Morse, the desk lamp blinks, pulses run up the mast.
- **Buses** - Vacuum Import Bus, Injector Export Bus and Periscope Storage Bus (turns any chest or tank into network storage, items and
  fluids). Compact bodies with a pipe socket on every side that grows into a mini tube next to a neighbour; filters, per-bus priorities.
  The faces are alive: the vacuum turbine turns, the injector's dot blinks, the periscope's ender eye looks around.
  Upgrade slots: up to 28 Compressed Co-Processors (self-pacing, up to 128 items/tick), an Autocraft Module (the export bus orders what is missing), a Redstone Module and a
  Fuzzy Card (filters take the same item with any components, or any item of a tag chosen on the filter with a middle-click). Server admins can inspect bus load with `/golemlogix_buses`.
- **Golem buses & Plasma Temper** - Mason's Formation Bus (a copper golem fused into a copper block sets blocks from the network down in front, with a **Replace / Respect fluids** toggle for automating melted Ice under Essentia Cryo-Cauldrons)
  and Hewer's Annihilation Bus (an iron golem in a brass niche mines the block in front into the network, or right-clicks it,
  with the tool you give it or the strength of every iron tool; clicker-like settings and allow / deny filters). Upgrade the Hewer's Annihilation Bus with **Plasma Temper** so the held tool never loses durability and harvests at Netherite tier with **+1 Fortune** and **+1 Looting** (Silk Touch tools keep Silk Touch instead of gaining Fortune).
- **Golem Interface** - a copper cube combining stock-keeping export and unthrottled network intake on **one channel**, supporting both items and fluids (up to 256 buckets per stock slot), with up to four Compressed Co-Processors, an Autocraft Module, a Redstone Module, and a Fuzzy Card.
- **Redstone control** for buses, periscopes, pattern providers, calculators and the Mana Saturator: ignore / with signal / without
  signal / one action per pulse, as in AE2 and Refined Storage.
- **Terminals** - Mine Hoist Storage Access & Cryo-Forge Workbench (search, sorting, items and fluids in one list with fluids counted in buckets, bucket support),
  Copper Card Perforator; animated mechanisms; windows stretch to the full screen height; JEI R/U and "+" transfer.
- **Autocrafting** - punch-card patterns (with a **fuzzy mode** like RS and AE2: a crafting recipe takes what each cell accepts, a
  processing input takes any components or a chosen tag), a Cryo-Arithmometer with Cryo-Accelerators around it and Compressed Cryo-Accelerators in its
  upgrade slots (it shows what it is making and its accelerators pump like flywheels), Stamping Gateways that feed machines (with a waiting mode) and take the results back through their return slots, crafting tree planning with intermediates and a resource planner in the order window, precraft from
  JEI (Ctrl + "+"), "order ready" notifications and the **Crafting Roster** to watch and abort every job of the network.
  - **Cryo-Counting Hall** - a 3x2x2 brass counting-hall multiblock framed by two iron Atlants housing up to **12 Cryo-Arithmometers** (**24 independent crafting cores** on a single channel) and up to 6 Compressed Cryo-Accelerators that accelerate every core simultaneously (up to 49 steps/cycle per core), with animated snowman crews and opening glass doors.
  - **Punch Card Catalog** - a 3x2x2 archival filing cabinet with copper golem statues at the sides that holds up to 64 Stamping Gateways (**1 728 crafting-table punch-card slots** on one channel), with a frosted cryo-sphere porthole, Redstone Module control, and animated sliding drawers.
  - **Cryo Schematic Concentrator** - a single-channel holographic console listing every punch card across all network Stamping Gateways and Punch Card Catalogs, grouped by target machine with search and remote card swapping.
- **Rituals** - flattened plates by dropping an anvil on damaged iron / copper / snow golems, by hand on the **Mana Saturator** anvil,
  or with the assembled Saturator, a 3x3x2 multiblock where a small iron golem forges blocks into plates (roof coolers speed it up). A secret recipe opens after two trials.
  With Ars Nouveau, the first anvil plate opens the **Dispel method** (a battered golem's raw mind, pressed into two plates on an
  Enchanting Apparatus), and the assembled Saturator makes **Source Gems** (the Imbuement Chamber's recipes, twice as fast for a
  third more Source) and the Imbuement Chamber charges Blue Ice into cryo-substrates; with Create, a Mixer tears a block's mind in
  Liquid Cryo-Source and a Press makes a plate of it, and an assembly line (Spout, Deployers with an iron sheet and a popped chorus fruit,
  Press, three passes) finishes Compressed Co-Processors. The Saturator (Nether quartz: its unassembled anvil forges plates by hand from the Nether, and the full 3x3x2 machine assembles on an End Rod) stays the cheapest way to
  make plates; before it they come from golems, the Dispel or Create's mixer.
  - **End Rod Cryo-Forging Ritual (pre-End)** - need an End Rod before reaching the End? Surround an unassembled Mana Saturator anvil with **4 Blue Ice** blocks (N/S/E/W) and strike it **40 times** with a charged Forge Hammer (4 000 Source total) across three phases: **Phase 1** - Block of Diamond (15 strikes, Blue Ice -> Packed Ice); **Phase 2** - 2 Eyes of Ender (15 strikes, Packed Ice -> Ice); **Phase 3** - 2 Ghast Tears + 1 Netherite Ingot (10 strikes, Ice -> Water), leaving a forged End Rod on the anvil (Shift + Right-Click with an empty hand cancels and returns reagents).
- **Liquid Cryo-Source and fluid autocrafting** - the network's own fluid, made from Source when an Export Bus, a Pattern Provider
  or an Interface pumps it out (no bucket, never stored). Patterns can have fluid ingredients in mB (JEI "+" carries them over), and
  the Pattern Provider pours them into the machine together with the items.
- **Cryo-Mixer** - a two-block machine with two flasks that freezes water with Liquid Cryo-Source: **snow** fast (for snow golems
  and the plates for pipes) or **ice** slow (for Packed Ice and Cryo-Substrate). Up to four Compressed Co-Processors and a Redstone
  Module; fluids go in through either block.
- **Copper Tank** - a vanilla copper chest (what a copper golem leaves behind) in glass: one fluid, 16 000 mB,
  filled and emptied by buckets, buses and other mods' pipes, the fluid shown behind the glass. Broken, it keeps its fluid; tanks
  joined in a crafting grid hold as much as all of them (up to 1 024 000 mB); in **bucket mode** (sneak + right-click) the item
  scoops up and pours out fluids a bucket at a time.
- **Auto-output** - the Mana Saturator, the Cryo-Mixer, and the Ouija Spirit Board hand out what they make by themselves (on by default): into a neighbouring
  Pattern Provider first, whose return slots send it into the network (no Import Bus, no extra channel), otherwise into any
  neighbouring inventory.
- **Stock Manometer** - a level emitter with an animated needle dial: monitors an item or fluid on the network and outputs redstone (Above, Below, Analog 0..15). Supports hysteresis bands and autocraft module triggers.
- **Stock Requester** - automated stock keeper: a 3x3 ledger keeping target item and fluid quantities through network autocrafting in batches of up to 64, avoiding duplicate pending orders.
- **Cryo-Frost Valve (Cryo-Diode)** - a directional subnet isolator: passes **Source power** from the inlet network to the outlet subnet without merging their channel topologies, storage, or autocrafting.
- **Gatekeeper's Vault Booth & Identity Punch Card** - network protection for multiplayer: configure permissions (Insert, Extract, Craft, Build) per player card with Creative operator bypass.
- **Mechanical ASMR** - typewriter bell sounds upon completing craft orders and soft warning ticks for blocked jobs in the Crafting Roster.
- **Extras** - Portable Chronometer (a brass handheld with a frosted viewport where a Wither keeps firing at you; a wireless crafting
  terminal with its own Source charge; **Ctrl+E** opens it from anywhere on you, and with Curios it has its own Chronometer slot),
  Jade tooltips, JEI categories, server settings in `golem_logix-common.toml` (including `[source_providers]` toggles to enable/disable Ars Nouveau, Cryo-Distillation, Thaumaturge, Occultism, and Cryo-Pump `AUTO`/`ALWAYS`/`NEVER` per modpack).

## Performance & Benchmarks

Automated 10-player server stress benchmarks (**5,000,000 items**, `1,000` distinct item types, `360` active transport lanes across `10` bases):

- **Lowest Server Tick Load (11-mod clean comparison):** `2.88 ms` average MSPT (`20.00 TPS`), outperforming AE2 (`3.44-3.62 ms`) and Refined Storage 2 (`3.35 ms`) with only `4.28%` active server CPU used by `golem_logix`.
- **Fastest Terminal Open:** `80.9 ms` open latency (`77.1 ms` frame spike) at 1,000 item types, `2.2x` faster than RS2 (`177.1 ms`) and `2.7-2.8x` faster than AE2 (`214.9-227.4 ms`).
- **Large `2.4.1` FPS Uplift:** `+81.1%` Idle FPS (`179.5 -> 325.0`) and `+62.5%` Overall FPS (`136.1 -> 221.2`) over `2.4.0`, cutting the Idle FPS gap to AE2 by `67%` while beating AE2's `1% low` frame stability (`115.9` vs. `101.4-114.3`).
- **415-Mod Modpack Stress Survival (Dragoncraft 2):** holds a locked `20.00 TPS` (`5.42 ms` average MSPT) at `17,270 items/s` where chest-based Tom's Simple Storage drops the server to `10.35 TPS` (`96.58 ms` MSPT, `5,113 items/s`).

Full comparison tables, methodology, and takeaways: [docs/BENCHMARKS.md](docs/BENCHMARKS.md).

## Requirements

- **Required:** Minecraft 1.21.1, NeoForge 21.1.x (tested with 21.1.256), Java 21. Zero third-party mods are required.
- **Strongly Recommended (not required):** at least one magic power mod (**Ars Nouveau** for Source jars, the Dispel method, Source Gems in the Saturator, and Blue Ice imbuement; **Thaumaturge** for the Vis Condenser, Essentia Cryo-Cauldron Salis Mundus ritual, Mana Saturator & Ethical Crucible recipes, Infusion Altar stabilization, Cryo-Source Jars, and full item aspects; **Occultism** for the Prometheus Cage, Spirit Gems, Ouija Spirit Board Spirit Fire automation, and Dimensional Storage Actuator / Stable Wormhole Periscope deduplication; or **Neo Vitae** for Essentia Vitae blood cryo-distillation) AND **Copper Age Backport** `0.1.5+` (for real copper golems & statues; a modpack can also supply `#golem_logix:copper_golems`). Without Copper Age Backport, the built-in **Chilled Copper Golem** fallback handles Copper Matrices automatically, and without any magic mod the built-in **Cryo-Pump** provides standalone Source, though installing them gives the full intended occult-logistics progression.
- **Optional:** **Create** (Mixer, Press, and Sequential Assembly recipes), **Curios** (dedicated Portable Chronometer slot), **JEI** (EMI + JEI also works on 1.21.1), **Jade**.

## Installing

Put `golem_logix-<version>.jar` into the `mods` folder (client and server). On a dedicated server nothing else is needed.

## Quick start

1. Craft the **Guide Book**: a book and a copper ingot, shapeless.
2. Place the Atlas Core with a pipe or a device right under it (8 channels), or build the starting tower under it (bushing, two
   conduits, core: 16 channels), and put a Source jar against any block of the network.
3. Attach a Copper Drive Cabinet and a Terminal to the bushing, put a disk in the cabinet.

## Building from source

```
gradlew build              # build/libs/golem_logix-1.21.1-2.5.0.jar (JAVA_HOME must point at JDK 21)
gradlew runGameTestServer  # game tests on a real server with Ars Nouveau, Thaumaturge & Occultism (add -PtestMods for Create, JEI, Jade, Curios;
                           # -Pvitae for Neo Vitae; -PnoThaumaturge, -PnoOccultism, -PnoArs, or -PnoBackport to omit them)
```

Art (textures and block models) is generated by code: compile `tools/*.java` (except `Audit.java`) and run `ArtForge` from the
project root, or `powershell -File tools\devshots.ps1 art`. See `tools/README.md` for details. `gradle runDevShots` starts a development client that
takes screenshots from the game itself (`run/devshots`); that harness is not part of the release jar.

## For modpacks

The rituals are data, so a modpack can change or add them with a data pack or KubeJS:

- `golem_logix:saturator` - the Mana Saturator: `ingredient`, `result`, optional `hand_result` (forging by hand on the anvil),
  `source` (default 1000), `ticks` without coolers (default 100), `secret` (hidden in JEI until the secrets are known).
- `golem_logix:anvil_crushing` - a falling anvil on a battered golem: `entity` (an id, a `#tag` or a list), optional
  `entity_id_contains` (any mob whose id contains a word), `min_health` (default 0.5), `max_health`, `result`, optional `icon` for JEI.
- Tags: `golem_logix:copper_golems` (entity types that count as copper golems), `golem_logix:copper_golem_statues` (blocks for the
  Punch Card Catalog), `golem_logix:iron_plates` (the Forge Hammer's centre: the Flattened Iron Core and any `c:plates/iron`).
- Fluid tag `golem_logix:cryo_distillable`: the blood the Cryo-Distillation Tower turns into Source (Essentia Vitae by default; add
  another mod's blood to use it). The rate, jar sizes, and Giga Jar / Reactor network bonuses are in the config (`distillation`).
- Thaumaturge balance (`[thaumaturge]` in `golem_logix-common.toml`): Vis Condenser drain rate, Source/Vis conversion, hysteresis, low-Vis Flux threshold, Essentia Cryo-Cauldron aspect IDs/costs, Ice tier charges, Co-Processor bonus, and Flux boil-off settings; item aspects live in `data/thaumaturge/data_maps/item/base_aspects.json`.
- Occultism balance (`[occultism]` in `golem_logix-common.toml`): Prometheus Cage Source per durability, Spirit Gem tier rates and max durabilities (Foliot, Djinni, Afrit, Marid), Co-Processor multiplier, and Ouija Spirit Board base ticks, Source per craft, and crafts per igniter durability.
- Standalone Cryo-Pump (`[pump]` in `golem_logix-common.toml`): pump rate (default 20 Source/s) and water per Source (default 10 mB).

The defaults live in `data/golem_logix/recipe/saturator` and `data/golem_logix/recipe/anvil_crushing`.

## Translations

English and Russian: every block, item and message, and the whole guide book. When you change player-facing text, update both
`en_us` and `ru_ru` (the lang files and `docs/guidebook/*.md`, which the build turns into the game's JSON); the `bookDataIsValid`
game test checks that both books have the same structure.

## Credits and license

Golem Logix is licensed under the [MIT + NO CLAUDE License (MITNC-1.0)](LICENSE). Section 2 excludes Anthropic and related parties as defined there. Releases through 3.0.3a retain their original MIT license.

Third-party assets retain their own terms. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The copper golem model and textures come from *Copper Age Backport* (CC0).

Community & feedback: [Discord](https://discord.gg/qJ8fvNzFkA) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/golem-logix) · [Issue Tracker](https://github.com/NiceClown/golem-logix/issues).

How the mod is made, what the author did and where generative AI was used: see [AI_DISCLOSURE.md](AI_DISCLOSURE.md).

The channel system follows the design of [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2)
by AlgorithmX2 and TeamAppliedEnergistics (its code is LGPL-3.0): channels are handed out from the controller along the shortest
routes with dense cables first, a device carries as much as a normal cable, and the Jade tooltips use the same wording
("Device Online", "Device Missing Channel", "X of Y Channels"). Golem Logix contains no AE2 code: `system/ChannelCalculation`
is an independent implementation written for this mod's blocks. Thanks to the AE2 team for the reference design.

