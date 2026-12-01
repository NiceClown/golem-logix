# Golem Logix

![Golem Logix Overview](https://media.forgecdn.net/attachments/description/1735911/description_fadc55db-807e-4742-a03e-f6f528aafb15.gif)

**Cold, occult, analog logistics.** An autonomous storage and autocrafting network built not from modern electronic circuits, but from brass, copper, glass, and frosted ice - powered by golems, cryogenic logic, and Source.

Available for **Minecraft 1.21.1** (`NeoForge 21.1.x`, Java 21) and **Minecraft 26.1.2** (`NeoForge 26.1.2.x`, Java 25) - full feature parity on both versions.

- **vs. AE2:** same channel routing, subnets, and deep autocrafting trees - rebuilt from brass, frost pipes, punch cards, and Source instead of silicon circuits.
- **vs. Ars Nouveau Storage Lectern:** full cassette-disk storage, multi-step recursive autocrafting, and channel logistics built natively around Source power.
- **vs. Create 6 Stock Network:** instant high-throughput disk storage and recursive punch-card autocrafting, with animated golem crews and optional Create recipes.

> **Feedback & balance critique welcome:** share ideas, rough edges, or integration requests in the comments, on [GitHub](https://github.com/NiceClown/golem-logix/issues), or in Discord.

[![Join the Golem Logix Discord](https://media.forgecdn.net/attachments/description/1735911/description_8e877321-8c84-4048-98b7-33fc950e6121.png)](https://discord.gg/qJ8fvNzFkA)

---

## What is it?

Golem Logix gives you a full logistics network:

- **Storage:** cassette cabinets hold item and cryo-fluid disks, backed up by server-side storage.
- **Network:** frosted glass pipes carry resonant logistical channels; a tiny snowman runs inside them.
- **Buses & automation:** import, export, periscope storage, Mason's Formation, Hewer's Annihilation, and Golem Interfaces.
- **Terminals:** analog CRT terminals, crafting terminals, and wireless Portable Chronometers.
- **Autocrafting:** punch-card patterns, Cryo-Calculators, Cryo-Mainframes, Order Ledgers, and Recipe Monitors.
- **Source, Cryo-Distillation, Thaumaturge, Occultism & Standalone Cryo-Pump:** always powered by Source, with strongly recommended magic integrations for **Ars Nouveau** Source jars, **Neo Vitae** blood distilled into Cryo-Source Jars, Giga Jars, and Antigravity Reactors, **Thaumaturge** chunk Vis & Essentia condensed via the **Vis Condenser** and **Essentia Cryo-Cauldron** (with full item aspects, Crucible recipes, and Infusion Altar stabilization), and **Occultism** bound spirits in the **Prometheus Cage**, **Ouija Spirit Board** automation, and deduplicated Dimensional Storage / Wormhole Periscopes. Zero third-party mods are required: if no magic Source mod is installed, the built-in **Cryo-Pump** keeps your network running standalone.

Everything is steampunk-and-frost: polished copper, CRT screens, vacuum tubes, violet runes, nixie counters, and animated golems everywhere.

## Features

### The Atlas Array

- **Three core stages:** the **Atlas Core** alone runs 8 channels through its bottom face; a starter tower (conduits + bushing) gives 16; the full **3×3×4 Atlas Array** features animated iron Atlants carrying the core on their shoulders.
- **Channels:** five Cable Bushings at the base give 5 lines × 64 = **320 channels**.
- **Expanders:** Channel Expanders and Quantum Channel Expanders in the walls raise capacity up to **1,600 channels** (or **2,000** with an Antigravity Reactor).
- **Ghost projection:** the in-game grimoire projects ghost blocks showing what to place where (`Y` confirms, `N` cancels).

![Atlas Array](https://media.forgecdn.net/attachments/description/1735911/description_9a796bb1-5a1c-46f8-876a-6b37b7e0fc0d.gif)

### Storage & Disks

- **Copper Drive Bay:** a 2×2 cabinet with **10 cassette slots** and priorities.
    - Every disk is a cassette with a color-coded capacity label and fill LEDs.
    - Reels wind tape as it fills, and copper archivist golems carry crates along the shelves.
- **Disks:** item disks and cryo-fluid disks from 1k to 256k. Contents are stored server-side by UUID so stacks never bloat.
    - Equipment (worn, enchanted, or customized items) counts as 4,000 pieces per disk (`1k` and `4k` disks still hold one item); tools, armor, and items in `#golem_logix:not_gear` rules are explained right in the grimoire.

![Copper Drive Bay and Disks](https://media.forgecdn.net/attachments/description/1735911/description_98ed4d96-3595-482d-8198-e2000dfe1f89.gif)

- **Periscope Storage Bus:** turns any chest, barrel, or fluid tank into prioritized network storage with deny lists and fuzzy matching.

![Periscope Storage Bus](https://media.forgecdn.net/attachments/description/1735911/description_0fb030b5-751d-439a-9a53-8aff66817620.gif)

- **Copper Tank:** a glass-enclosed copper tank holding 16,000 mB (craft multiple together up to 1,024,000 mB), retaining contents when broken, plus sneak-right-click bucket mode.

![Copper Tank](https://media.forgecdn.net/attachments/description/1735911/description_bede022b-55a0-4e86-8b5c-8dd719351ada.png)

### Frost Pipes & Channel Management

- **Basic pipe:** 16 channels. **Dense pipe:** 64 channels. **Pipe Plugs** isolate adjacent runs.
- **Channel routing:** channels route from the core along the shortest path (dense pipes first), with Jade tooltips (`Device Online`, `Device Missing Channel`, `X of Y Channels`).
- **Glow:** pipes emit a soft glow (`light level 6`) with emissive frost accents that work cleanly alongside shaders.

![Frost Pipes and Channel Routing](https://media.forgecdn.net/attachments/description/1735911/description_5b10cf59-686b-4d01-bdda-11182e8bb769.gif)

- **Channel Counter:** three nixie tubes on a walnut base fixed directly to a pipe, bushing, or device; shows live channel load (or capacity on right-click) without using a channel.

![Channel Counter](https://media.forgecdn.net/attachments/description/1735911/description_f375f2e9-0aea-4af9-864e-a9ff63792867.png)

- **Cryo-Diode:** directional subnet isolator passing **Source power** from the inlet network to the outlet subnet without merging their channel topologies, storage, or autocrafting.

![Cryo-Diode](https://media.forgecdn.net/attachments/description/1735911/description_d33b0d1f-3cb1-4eab-b832-629dd4a03c83.gif)

### Cryo-Source Telegraph & Security

- **Cryo-Source Telegraph:** a 2×2 relay with a three-block mast linking distant outposts across the base network (200 blocks, whole dimension with an **Aether Resonance Core**, or cross-dimension with the **Void-Glass Prism**).

![Cryo-Source Telegraph](https://media.forgecdn.net/attachments/description/1735911/description_c470a4c0-5bd4-44f9-b4f2-ab7db58fa15b.gif)

- **Security Terminal & Identity Punch Card:** per-player network permissions (`Insert`, `Extract`, `Craft`, `Build`) guarding all connected blocks and terminals in multiplayer, with a CRT sweep display.

![Security Terminal and Identity Punch Card](https://media.forgecdn.net/attachments/description/1735911/description_fa617a39-6643-4341-a334-bb895677ec67.gif)

### Buses & Interfaces

- **Vacuum Import Bus**, **Injector Export Bus**, **Periscope Storage Bus**, **Mason's Formation Bus** (places blocks, with a **Replace / Respect fluids** toggle for re-freezing melted Ice under Essentia Cryo-Cauldrons), and **Hewer's Annihilation Bus** (breaks/interacts with blocks using a held tool or iron-tier strength; upgradeable with **Plasma Temper** for Netherite-tier harvesting plus +1 Fortune and +1 Looting).
- **Upgrades & Pacing:** buses hold up to **28 Compressed Co-Processors** in a single stack slot (up to 128 items/tick), plus Autocraft Modules, Redstone Modules (`Ignore`, `High`, `Low`, `Pulse`), and Fuzzy Cards (match any NBT/components or a chosen tag). Self-pacing buses sleep when idle and admins can monitor or cap server impact with `busMaxMillisPerTick` and `/golemlogix_buses`.

![Vacuum Import and Injector Export Buses](https://media.forgecdn.net/attachments/description/1735911/description_49426555-10e3-4c8c-aa3b-b28fd530c12a.gif)

![Mason's Formation and Hewer's Annihilation Buses](https://media.forgecdn.net/attachments/description/1735911/description_2b289306-9e28-40f2-a40d-b00d55dedc4c.gif)

- **Golem Interface:** keeps stocked items and fluids, pushes incoming items/fluids directly to storage without throttling, and supports fuzzy filters and redstone pulse mode.

![Golem Interface](https://media.forgecdn.net/attachments/description/1735911/description_be370a63-88b3-4c87-8977-d94f750fd9f5.gif)

### Terminals & Wireless

- **Analog CRT Terminal & Crafting Terminal:** unified searchable item + fluid list (`@mod`, `#tooltip`), sorting, fluid bucket filling/pouring, resizable window heights, JEI `R`/`U`/`+` recipe transfer, and **Ctrl + "+"** precrafting.

![Analog CRT and Crafting Terminals](https://media.forgecdn.net/attachments/description/1735911/description_d84694c9-b4b9-4a9f-a5d4-8b7afe67accb.gif)

- **Portable Chronometer:** wireless crafting terminal in three range tiers (up to cross-dimension), **Ctrl+E** hotkey, Curios slot support, and a tiny animated Wither on its CRT screen. Recharged automatically through the **Eternal Frost Resonator**.

![Portable Chronometer and Eternal Frost Resonator](https://media.forgecdn.net/attachments/description/1735911/description_7d81a982-2851-4fb7-a96c-94f243ed9439.gif)

![Portable Chronometer GUI](https://media.forgecdn.net/attachments/description/1735911/description_19f942ff-a46a-4413-afa0-a88642f626a8.png)

### Autocrafting

- **Punch Card Catalog:** a 3×2×2 archival filing cabinet housing punch-card patterns with sliding drawers and a live CRT search screen.

![Punch Card Catalog](https://media.forgecdn.net/attachments/description/1735911/description_4e0d6e72-6bec-4be8-a239-f69bec420da4.gif)

- **Cryo-Calculator:** plans arbitrarily large dependency trees cleanly (including cyclic patterns and catalysts), with idle calculators lending steps to busy jobs. **Cooling Co-Processors** beside calculators pump like flywheels for parallel speedup.

![Cryo-Calculator and Cooling Co-Processors](https://media.forgecdn.net/attachments/description/1735911/description_b69d1e5c-9429-404c-9bfe-af3b5a29ac9e.gif)

- **Cryo-Mainframe:** multi-tier server rack multiblock framed by iron Atlants for high-throughput parallel autocrafting.

![Cryo-Mainframe](https://media.forgecdn.net/attachments/description/1735911/description_a6ab0cbc-f36b-40bd-9dc5-baf019222f1b.gif)

- **Pattern Encoder, Pattern Provider & Recipe Monitor:** encodes crafting and processing recipes (with fluids in mB and fuzzy tag matching), feeds machines, retrieves results through return slots, and monitors active jobs with optional typewriter bells on completion and warning ticks for blocked jobs.

![Pattern Bench and Pattern Encoder](https://media.forgecdn.net/attachments/description/1735911/description_a7ee746e-0a43-467e-b6cc-0f5d86fdc011.gif)

![Pattern Provider and Recipe Monitor](https://media.forgecdn.net/attachments/description/1735911/description_4de83d51-f18a-44ce-b85b-4ec26f8d0632.gif)

- **Order Ledger (Stock Requester):** a brass-and-copper ledger with 9 target stock slots and a copper golem clerk that automatically maintains target item/fluid stock levels via network autocrafting.

![Order Ledger](https://media.forgecdn.net/attachments/description/1735911/description_ca2777bf-e8a2-4b69-8c99-fc265a23788a.gif)

- **Stock Manometer (Warden):** a clockwork redstone level emitter (Above, Below, Analog `0..15`, hysteresis, Autocraft Module trigger) with miniature redstone-carrying golems on copper bridges to neighbouring receivers.

![Stock Manometer](https://media.forgecdn.net/attachments/description/1735911/description_e419b3ad-4047-4d13-8277-03f43fa0bbda.gif)

### Golem Rituals, Cryo-Distillation & Cryo-Mixer

- **Anvil Stamping & Plates:** drop anvils on damaged iron, copper, or snow golems, or forge by hand on an unassembled anvil. Supports datapack recipes (`golem_logix:saturator`, `golem_logix:anvil_crushing`).

![Anvil Stamping Ritual](https://media.forgecdn.net/attachments/description/1735911/description_fb4a8e40-f0aa-4315-9fa1-d8eda9b044bc.gif)

- **Mana Saturator:** 3×3×2 industrial forge where an iron golem smith hammers ingots into infused plates with up to five roof coolers.

![Mana Saturator](https://media.forgecdn.net/attachments/description/1735911/description_1fa44607-e18a-45aa-8cb0-68c17fb09d4c.gif)

- **End Rod Cryo-Forging Ritual (pre-End):** need an End Rod to assemble the Mana Saturator before slaying the Ender Dragon? Surround an unassembled Saturator anvil with **4 Blue Ice** (N/S/E/W) and strike it 40 times with a charged Forge Hammer (4,000 Source total) across three phases to cryo-forge an End Rod: **Phase 1:** Block of Diamond (15 strikes, Blue Ice -> Packed Ice); **Phase 2:** 2 Eyes of Ender (15 strikes, Packed Ice -> Ice); **Phase 3:** 2 Ghast Tears + 1 Netherite Ingot (10 strikes, Ice -> Water).

- **Cryo-Distillation Tower & Cryo-Source Jars:** distills Essentia Vitae (or any `#golem_logix:cryo_distillable` fluid) into Source stored in Cryo-Source Jars, which automatically merge into **2×2 Giga Jars** (non-stacking -7% network Source consumption discount) and **3×3 Antigravity Reactors** (non-stacking +25% network channel capacity boost, e.g. 64 -> 80, 128 -> 160). Extra Giga Jars and Reactors still stack Source storage, and both bonuses work independently.

![Cryo-Distillation Tower and Cryo-Source Jars](https://media.forgecdn.net/attachments/description/1735911/description_2e8fd469-236d-4aad-946f-c3bb97306cb8.gif)

![Antigravity Reactor](https://media.forgecdn.net/attachments/description/1735911/description_5986760c-2b52-43c5-8521-92c3d0ead43e.gif)

- **Cryo-Mixer:** freezes Water and Liquid Cryo-Source into Snow or Ice blocks with automatic neighbour output.

![Cryo-Mixer](https://media.forgecdn.net/attachments/description/1735911/description_dd70b3e9-c4ed-41ce-bb7c-82ccf8903ff8.gif)

- **Standalone Cryo-Pump & Chilled Copper Golem Fallback:** when no magic Source mod is installed, build the **Cryo-Pump** to draw water from a pool or pipe and freeze snow or ice into Cryo-Source for adjacent jars and networked Giga Jars / Reactors. On Minecraft 1.21.1, when no mod adds copper golems (such as Copper Age Backport), craft a **Chilled Copper Golem** statue from copper ingots and ice and drop an anvil on it for a **Flattened Copper Matrix**.

![Standalone Cryo-Pump](https://media.forgecdn.net/attachments/description/1735911/description_c0269f05-34fd-4e95-8d7e-8706e08f888e.gif)

### Thaumaturge Integration

- **Vis Condenser:** early two-block aura condenser where a goggled copper golem pulls ambient chunk Vis (`6 Vis/s -> 15 Source/s`) into adjacent Cryo-Source Jars and networked Giga Jars / Reactors, complete with a live brass manometer, configurable `%` / exact `Vis` stop floor + hysteresis, redstone pause, and `<10%` low-Vis Flux risk.

![Thaumaturge Vis Condenser](https://media.forgecdn.net/attachments/description/1735911/description_b92056c6-1348-48d5-913b-dfad9e9cf343.gif)

- **Essentia Cryo-Cauldron:** forge a **Hollow Golem Head** in a Thaumaturge Crucible (`Flattened Iron Core` + `20 Vacuos` + `20 Gelum` + `15 Auram`, no research gate), place it on top of a **Warded Jar**, and sprinkle **Salis Mundus** to awaken a two-block iron-skull cauldron tended by an Archmage copper golem. Pipes `Auram` on the left and `Gelum` on the right (`1 Auram + 2 Gelum -> 160 Source`, `40 Source/s` base, 0 Flux, up to 28 Compressed Co-Processors -> `600 Source/s`) over **Ice** (`Blue Ice -> Packed Ice -> Ice -> Water`, easily automated with a Mason's Formation Bus); missing Ice or Gelum triggers Flux boil-off after a 2 s grace window unless paused by redstone.

![Thaumaturge Essentia Cryo-Cauldron](https://media.forgecdn.net/attachments/description/1735911/description_ae66c9f2-ce7b-40f5-b7a2-a957b6195b2d.gif)

- **Mana Saturator, Ethical Crucible & Infusion Stabilization:** forge Brass, Thaumium, Alumentum, and Yellow Nitor in the Mana Saturator; craft golem plates peacefully in a research-gated Crucible; stabilize Runic Matrix infusions with symmetric pairs of **Eternal Frost Source Resonators** or a charged **3×3 Antigravity Reactor** centered under the altar; plus full Thaumaturge item aspect coverage (`base_aspects.json`).

![Antigravity Reactor Stabilizing Thaumaturge Infusion Altar](https://media.forgecdn.net/attachments/description/1735911/description_6caec07a-8729-469d-87cc-1546a97f53b9.gif)

### Occultism Integration

- **Prometheus Cage & Spirit Gems:** a 1×2 frosted glass prison powered by four bound Spirit Gem tiers (`Foliot` 20/s, `Djinni` 50/s, `Afrit` 120/s, `Marid` 250/s; `100` Source per durability) bound via Occultism Craft Pentacle rituals. Features Active and Queue gem slots with seamless same-tick rollover on shatter, up to `28` Compressed Co-Processors scaling both output and durability drain, Unbreaking support (Mending and anvil repair blocked), and two copper golem guards channeling Cryo-Source into adjacent jars and networked Giga Jars / Reactors.
- **Ouija Spirit Board & Cryo-Shackles:** a 1×1 ritual table tended by two goggled copper golems and a snow golem guiding a glowing planchette through blue Spirit Fire. Automates all Occultism `spirit_fire` recipes and three **Cryo-Shackles** (`Djinni`, `Afrit`, `Marid`) using an Igniter (`1` durability = `16` crafts), `Demon's Dream Fruit`, and `200` Source (`5 s` base, `1 s` with `4` Compressed Co-Processors), with Redstone control, built-in Auto-Output, JEI recipes, and Jade tooltips.
- **Dimensional Storage Actuator & Stable Wormhole Periscopes:** attach Periscope Storage Buses to Actuators or Stable Wormholes (even across dimensions) with full deep-stack (`>64`) support and automatic shared-vault deduplication so items are never double-counted.

### Mod Integrations & Guide Book

- **Strongly Recommended Magic Power Integrations (not required):** **Thaumaturge** (Vis Condenser, Essentia Cryo-Cauldron Salis Mundus ritual, Mana Saturator & Ethical Crucible recipes, Infusion Altar stabilization, Cryo-Source Jars, and full item aspects), **Occultism** (Prometheus Cage Spirit Gem Source generation, Ouija Spirit Board Spirit Fire & Cryo-Shackle automation, and deduplicated Dimensional Storage Actuator / Stable Wormhole Periscopes), **Neo Vitae** (*Essentia Vitae* blood cryo-distillation via the Cryo-Distillation Tower), and **Ars Nouveau** (Source jars, Dispel rituals, Saturator Source Gems, and Blue Ice imbuement on 1.21.1; built-in and activates automatically once ported to 26.1.2). None are required: without any magic Source mod installed, Golem Logix still works completely standalone via the built-in **Cryo-Pump**, though pairing it with at least one magic mod gives the full intended occult-logistics progression.
- **Strongly Recommended on 1.21.1 (not required):** **Copper Age Backport** `0.1.5+` adds real copper golems & statues (vanilla on 26.1.2); without it, the built-in **Chilled Copper Golem** fallback handles Copper Matrices automatically.
- **Optional Integrations:** **Create** (Mixer, Press, and Sequential Assembly recipes on 1.21.1; built-in for 26.1.2 once ported), **Curios** (dedicated Portable Chronometer slot), **JEI** (EMI + JEI also works on 1.21.1), and **Jade**.
- **Occult Grimoire of Logistics:** built-in illustrated, searchable research map with multiblock checklists and ghost projections in **English and Russian**.

## Requirements

Zero third-party mod dependencies are required on either Minecraft version.

### Minecraft 1.21.1

- **Required:** Minecraft `1.21.1`, NeoForge `21.1.x`, Java `21` (no required third-party mods).
- **Strongly Recommended (not required):** at least one magic power mod (**Ars Nouveau**, **Thaumaturge**, **Occultism**, or **Neo Vitae**) AND **Copper Age Backport** `0.1.5+` (for real copper golems & statues). Without Copper Age Backport, the built-in **Chilled Copper Golem** fallback handles Copper Matrices automatically, and without any magic mod the built-in **Cryo-Pump** provides standalone Source, though installing them gives the full intended occult-logistics progression.
- **Optional:** **Create** (Mixer, Press, and Sequential Assembly recipes), **Curios** (dedicated Portable Chronometer slot), **JEI** (EMI + JEI also works on 1.21.1), **Jade**.

### Minecraft 26.1.2

- **Required:** Minecraft `26.1.2`, NeoForge `26.1.2.x`, Java `25` (no required third-party mods; copper golems & statues are vanilla on 26.1.2).
- **Strongly Recommended (not required; pick at least one magic power mod):** **Thaumaturge** (Vis Condenser, Essentia Cryo-Cauldron Salis Mundus ritual, Mana Saturator & Ethical Crucible recipes, Infusion Altar stabilization, and full item aspects), **Occultism** (Prometheus Cage Spirit Gem generator, Ouija Spirit Board automation, and deduplicated Dimensional Storage / Stable Wormhole Periscopes), or **Neo Vitae** (*Essentia Vitae* blood cryo-distillation). Without any of them, Golem Logix still works completely standalone via the built-in **Cryo-Pump**, but pairing it with a magic mod gives the full intended occult-logistics progression.
- **Optional:** **Curios** (dedicated Portable Chronometer slot), **JEI**, **Jade**. *(Create and Ars Nouveau integrations are already built in and activate automatically once those mods are ported to 26.1.2.)*

Install on both client and server.

## Getting Started

1. Open the **Guide Book** you receive on first join (or craft a replacement with `Book` + `Copper Ingot`, shapeless, if lost).
2. Follow **Quick start** to forge your first plates, set up an Atlas Core + Cable Bushing + Copper Drive Bay + Terminal, and power the network with Source.

---

*Licensed under MIT. Source code and issue tracker on [GitHub](https://github.com/NiceClown/golem-logix) · Join our [Discord](https://discord.gg/qJ8fvNzFkA).*
