# How Golem Logix Is Made

Golem Logix is designed, directed, and maintained by **NiceClown**. **Most of the Java codebase** (game logic, renderers, automated tests, and the procedural asset-generator scripts in `tools/*.java`) is written by AI coding assistants from the author's specifications, design reviews, and in-game testing.

**No AI image, 3D-mesh, or audio generators** (such as Midjourney, Stable Diffusion, DALL-E, or Meshy) are used for any textures, models, icons, screenshots, or sounds shipped in the mod.

## At a Glance

| Part of the mod | How it is made | AI image / 3D / audio generators used? |
|---|---|---|
| **Game design, balance, visual direction & testing** | Human (**NiceClown**) | No |
| **Mod Java code & automated tests (320+ per MC version)** | Written mostly by AI coding assistants under the author's direction and review | No (code only) |
| **In-game textures, item icons & block models** | Drawn by deterministic, open-source Java scripts (`tools/*.java`) written mostly with AI coding assistants | **No** (no diffusion / image / 3D models) |
| **In-game sounds** | Vanilla Minecraft sounds with pitch and volume adjustments | **No** |
| **Guide book, tooltips & docs (EN / RU)** | Drafted with AI assistants, reviewed by the author (native Russian speaker) | No (text only) |

## How Textures and Models Work (In Plain English)

Readers sometimes ask how a mod can both have "no AI-generated art" and list "procedural textures and models" under AI assistance. Here is the exact difference:

- **What is NOT used:** neural image or 3D generators trained on artwork datasets (Midjourney, Stable Diffusion, DALL-E, Meshy, etc.). No image or mesh produced by an AI art generator is shipped in the mod JAR or used as an in-game screenshot.
- **What IS used:** every block/item texture and JSON model is produced by deterministic Java code (`tools/*.java`) that paints pixels and builds cube coordinates mathematically using explicit palettes and rules. Anyone can read those scripts and re-run them to get the exact same output. Custom 3D machine animations are standard Minecraft/NeoForge `BlockEntityRenderer` classes.
- **Why it is disclosed here:** because most of those Java generator scripts were written by AI coding assistants under the author's art direction and iterated against in-game screenshots, we disclose them openly instead of claiming the visuals were hand-drawn pixel by pixel.

## Author's Role

- **Concept and game design:** the identity of *cold, occult, analog logistics*, progression routes, plate economy, channel system, autocrafting architecture, and mod integration balance (Ars Nouveau, Occultism, Thaumaturge, Neo Vitae, Create, and standalone play).
- **Art direction:** silhouettes, proportions, materials, animations, and golem crews for every machine, reviewed and refined iteratively in game until they fit the mod's visual style.
- **Testing and acceptance:** playtesting in singleplayer and multiplayer, bug reproduction, performance profiling, balance tuning, port decisions, and final sign-off on every release.

## Where AI Coding Assistants Are Used

- **Java code and refactoring:** AI coding assistants write most of the mod's Java implementation, bug fixes, performance optimizations, and cross-version porting (`1.21.1` / `26.1.2`) from the author's specifications and reviews. Earlier commit history also explicitly marks AI co-authorship via `Co-Authored-By` trailers.
- **Procedural asset-generator code (`tools/*.java`):** deterministic Java scripts that output the mod's pixel textures, icons, and block/item JSON models as described above.
- **Automated tests:** JUnit and NeoForge GameTest suites (320+ automated tests per Minecraft version) developed alongside features to verify real gameplay behaviour, network mechanics, and integrations.
- **Documentation and localization:** AI assistants help draft English and Russian text for the in-game guide book, tooltips, README, and changelogs; the author checks mechanical accuracy and proofreads the Russian localization as a native speaker.

## What Is Not AI

- **No AI-generated in-game artwork:** no textures, models, icons, or in-game gallery screenshots come from AI image or 3D generators. Occasional private concept mood boards or external promo ideas were used solely as human visual reference and are never shipped in the mod.
- **No AI-generated audio:** all sounds are vanilla Minecraft sounds with pitch and volume adjustments.
- **No AI inside the running mod:** golems, machines, and logistics networks run purely on standard Minecraft/NeoForge game logic with zero external AI services or network calls.

## Quality and Transparency

Golem Logix is open source under the MIT license. The author takes full responsibility for the mod's design, code quality, security, and ongoing maintenance.
