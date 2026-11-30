# How Golem Logix Is Made

Golem Logix is designed, directed, and maintained by **NiceClown**. AI coding assistants are used throughout development to help implement features, write automated tests, and draft documentation based on the author's specifications, reviews, and in-game testing. **No AI-generated artwork, textures, models, icons, screenshots, or audio are shipped in the mod.**

## Author's Role

- **Concept and game design:** the identity of *cold, occult, analog logistics*, progression routes, plate economy, channel system, autocrafting architecture, and integration balance (Ars Nouveau, Thaumaturge, Neo Vitae, Create, and standalone play).
- **Art direction:** silhouettes, proportions, materials, animations, and golem crews for every machine, refined iteratively in game until they fit the mod's visual style.
- **Testing and acceptance:** playtesting in singleplayer and multiplayer, bug reproduction, balance tuning, port decisions, and final sign-off on every release.

## Where AI Tools Assist

- **Code and refactoring:** AI coding assistants help write and maintain Java code, bug fixes, performance optimizations, and cross-version porting under the author's direction. Earlier commit history explicitly marks AI co-authorship via `Co-Authored-By` trailers.
- **Procedural textures and models:** block, item, and entity visuals are produced by the project's own procedural Java generators (`tools/*.java`) and renderers, written with AI assistance and iterated against in-game screenshots.
- **Automated tests:** JUnit and NeoForge GameTest suites (320+ automated tests per Minecraft version) are developed alongside features to verify real gameplay behaviour, network mechanics, and integrations.
- **Documentation and localization:** AI helps draft English and Russian text for the in-game guide book, tooltips, README, and changelogs; the author reviews mechanical accuracy and proofreads the Russian localization as a native speaker.

## What Is Not AI

- **No AI-generated in-game artwork:** no AI-generated images are used as textures, models, icons, or project gallery screenshots. Occasional private concept mood boards were used solely as visual reference and are not shipped in the mod.
- **No AI-generated audio:** all sounds are vanilla Minecraft sounds with pitch adjustments.
- **No AI inside the mod:** golems, machines, and logistics networks run purely on standard Minecraft game logic with no external AI services or network calls.

## Quality and Transparency

Golem Logix is open source under the MIT license. The author takes full responsibility for the mod's design, code quality, security, and ongoing maintenance.
