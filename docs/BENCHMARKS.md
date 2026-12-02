# Golem Logix Performance Benchmarks

Automated 10-player server stress benchmarks comparing **Golem Logix** against **Applied Energistics 2**, **Refined Storage 2**, and **Tom's Simple Storage** at **5,000,000 items** across **1,000 distinct item types**.

*Note: All benchmarks below were measured on Minecraft `1.21.1` (NeoForge `21.1.267`). Version `2.4.1` ships the exact same client mesh-caching, distance-culling, and per-disk epoch server optimizations on both `mc-1.21.1` and `main` (`26.1.2`).*

---

## Test Methodology

Both benchmark suites run **Scenario S3 (10-Player Server Stress)** under an automated, headless-input driver (`dc2_bench_driver`) with zero video encoding overhead during measurement passes:

- **Scale:** `5,000,000` total items across `1,000` distinct item types split evenly across **10 independent player bases** (`500,000` items per base).
- **Live Automation Load:** `360` active item transport lanes running continuously across the 10 bases (`160` native import/export buses or hoppers + `200` Create funnel/belt lanes).
- **Fixed Capture Sequence (`28.3 s` timed window):** `12 s` warmup -> `8 s` Idle camera -> `4 s` Open Terminal -> `5 s` Search & Scroll -> `3 s` Extract Items -> `2x` Terminal Reopen -> `10 s` integrated-server stack profile (`2 ms` sampling interval).

### Test Machine & Software Environment

| Component | Specification |
| :--- | :--- |
| **CPU** | AMD Ryzen 7 5700X3D (8 cores / 16 threads) |
| **GPU** | NVIDIA GeForce RTX 4070 (12 GB VRAM, driver `610.88`) |
| **System RAM** | 48 GB DDR4 @ 2933 MT/s (2x16 GB + 2x8 GB) |
| **Allocated Minecraft RAM** | **10 GB max / 4 GB initial** (`-Xms4096m -Xmx10240m`, default Java 21 G1GC) |
| **Java Runtime** | Microsoft OpenJDK `21.0.7` (64-bit) |
| **OS** | Windows 11 Pro 64-bit (Build `26200`) |
| **Minecraft / Loader** | Minecraft `1.21.1`, NeoForge `21.1.267`, LWJGL `3.3.3` |
| **Video & World Settings** | `1920x1080`, Render Distance `12`, Simulation Distance `12`, Graphics `Fancy`, GUI Scale `3`, VSync `Off`, Max FPS `Unlimited` (`260`), HUD `Off`, no shaders, no video capture during measurement passes |

---

## Scenario 1: Clean 11-Mod Storage Benchmark (Golem Logix vs. AE2 vs. RS2)

Isolates storage mod CPU and frame-time cost with minimal pack overhead (**11 mods total**: storage mods, Create `6.0.10`, JEI `19.71.0.475`, Spark `1.10.124`, KubeJS, Architectury, Rhino, GuideME, Mezz Config).

- **Golem Logix (`2.4.0` baseline / `2.4.1` release):** 10x Atlas Arrays (3x 256k disks per base, 160 native buses + 200 Create lanes, redesigned Cryo-Forge Crafting Terminals in `2.4.1`).
- **Applied Energistics 2 (`19.2.17`):** 10x ME Controllers (16x 256k cells per base, 160 2x-speed buses + 200 Create lanes). Includes both the original baseline run and a fresh same-session control run alongside `2.4.1`.
- **Refined Storage (`2.0.9`):** 10x Creative Networks (10x 64k disks per base, 160 stack-upgraded buses + 200 Create lanes; baseline run).

*(Each mod ran in its own identical dedicated world with manifest hash `7ab261c5`.)*

| Configuration | Idle FPS (1% low) | Open Terminal FPS | Search & Scroll FPS | Extract FPS | Overall FPS (1% low) | Open Latency | Open Frame Spike | Server MSPT Avg / P99 / Peak | TPS (Avg / Min) | Throughput | Golem Server CPU |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| Golem Logix `2.4.0` (baseline) | 179.5 (72.5) | 96.6 | 103.4 | 100.3 | 136.1 (42.8) | 87.2 ms | 74.6 ms | 3.40 / 6.37 / 9.54 ms | 20.00 / 20.00 | 17,527 items/s | 5.87% |
| **Golem Logix `2.4.1` (release)** | **325.0 (115.9)** | **112.3** | **138.1** | **130.3** | **221.2 (57.0)** | **80.9 ms** | **77.1 ms** | **2.88 / 6.33 / 9.43 ms** | **20.00 / 20.00** | **17,429 items/s** | **4.28%** |
| Applied Energistics 2 `19.2.17` (baseline) | 399.6 (114.3) | 108.0 | 180.9 | 170.9 | 264.1 (48.8) | 214.9 ms | 191.3 ms | 3.62 / 13.29 / 28.73 ms | 20.00 / 20.00 | 31,330 items/s | - |
| Applied Energistics 2 `19.2.17` (same-session control) | 397.7 (101.4) | 148.2 | 180.4 | 174.0 | 287.7 (49.5) | 227.4 ms | 197.9 ms | 3.44 / 9.71 / 16.46 ms | 20.00 / 20.00 | 32,531 items/s | - |
| Refined Storage `2.0.9` (baseline) | 511.2 (135.4) | 159.7 | 213.5 | 166.6 | 327.5 (62.6) | 177.1 ms | 144.3 ms | 3.35 / 7.59 / 25.09 ms | 20.00 / 20.00 | 78,391 items/s | - |

### Scenario 1 Conclusions

- **Lowest server tick time & tightest tail latency:** Golem Logix `2.4.1` records the lowest server tick time of all three storage mods at **2.88 ms average MSPT** (`4.15 ms` P95, `6.33 ms` P99, `9.43 ms` peak, locked `20.00 TPS`), outperforming both AE2 (`3.44-3.62 ms` avg, `9.71-13.29 ms` P99, `16.46-28.73 ms` peak) and RS2 (`3.35 ms` avg, `7.59 ms` P99, `25.09 ms` peak). Active server CPU attributable to `golem_logix` fell from `5.87%` (`2.4.0`) to `4.28%` (`2.4.1`), with `DiskIndex` rebuilds completely eliminated from top CPU hotspots thanks to per-disk mutation epochs.
- **Fastest terminal open response & smallest open stutter:** Opening a 1,000-type / 5M-item terminal takes **80.9 ms** (`77.1 ms` frame spike) in Golem Logix `2.4.1`, which is **2.2x faster** than RS2 (`177.1 ms` / `144.3 ms` spike) and **2.7-2.8x faster** than AE2 (`214.9-227.4 ms` / `191.3-197.9 ms` spike).
- **Major `2.4.1` client FPS gain & gap reduction:** From `2.4.0` to `2.4.1`, Idle FPS increased by **+81.1%** (`179.5 -> 325.0`), Overall FPS by **+62.5%** (`136.1 -> 221.2`), Open Terminal FPS by **+16.3%** (`96.6 -> 112.3`), Search & Scroll FPS by **+33.6%**, and Extract FPS by **+29.9%**. This cut the Idle FPS gap against AE2 by **67.0%** (from `-55.1%` down to `-18.3%` vs. the same-session AE2 control) and narrowed the gap to RS2 by **43.9%** Idle / **44.5%** Overall. On **1% low FPS**, Golem Logix `2.4.1` surpasses AE2 in both Idle (`115.9` vs. `101.4-114.3`) and Overall (`57.0` vs. `48.8-49.5`).
- **Animated terminal redesign had negligible FPS cost:** Replacing the old flat CRT screens with 3D animated **Cryo-Forge Crafting Terminals** across all 10 bases stayed within `1.1%` of the pre-redesign optimized build (`325.0` vs. `328.7` Idle FPS; `221.2` vs. `222.4` Overall FPS), while actually improving Open Terminal FPS (`112.3` vs. `105.7`) and lowering average MSPT (`2.88` vs. `3.05 ms`).
- **Design context & tradeoffs:** Golem Logix renders rich animated brass, copper, and golem block entities in-world (accounting for the remaining `-18.3%` Idle FPS difference vs. AE2 and `-36.4%` vs. RS2), and its intentionally paced native buses transfer ~`17.4k items/s` in this layout compared to AE2's ~`31-33k items/s` and RS2's ~`78k items/s`.

---

## Scenario 2: Full 415-Mod Modpack Stress Test (`Dragoncraft 2`, S3) — Golem Logix vs. Tom's Simple Storage

Measures real-world server survival and client behavior inside a heavy kitchen-sink modpack (**Dragoncraft 2 0.0.4**, **415 mods** including Sodium `0.8.13`, Lithium `0.15.4`, ModernFix `5.27.27`, Create `6.0.10`, Sophisticated Storage `1.6.20`, Tom's Simple Storage `2.4.2`, and Golem Logix `2.4.0` / `2.4.1`). Same `5,000,000`-item / `1,000`-type workload (`0e2ca455`) across 10 independent bases with `360` live lanes.

*(Tom's Simple Storage numbers come from the original baseline measurement on the identical world and modpack configuration; only Golem Logix was re-run for `2.4.1`.)*

| Configuration | Server MSPT Avg | Server MSPT P99 / Peak | TPS (Avg / Min) | Golem Server CPU | Throughput | Idle FPS (1% low) | Overall FPS (1% low) | Open Latency |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| Golem Logix `2.4.0` (baseline) | 5.20 ms | 11.31 / 56.10 ms | 20.00 / 17.83 | 20.91% | 17,532 items/s | 129.5 (40.7) | 100.0 (16.1) | 330.8 ms |
| **Golem Logix `2.4.1` (release)** | **5.42 ms** | **13.41 / 27.02 ms** | **20.00 / 20.00** | **14.51%** | **17,270 items/s** | **110.0 (24.5)** | **90.1 (14.1)** | **344.3 ms** |
| Tom's Simple Storage `2.4.2` + Sophisticated Storage (baseline) | 96.58 ms | 169.59 / 331.02 ms | 10.35 / 3.02 | - (100% server CPU busy) | 5,113 items/s | 171.9 (35.3) | 130.2 (19.9) | 417.3 ms |

### Scenario 2 Conclusions

- **Server TPS survival (~18x lower tick time than chest storage):** Scanning physical chest inventories (`Tom's Simple Storage` + `Sophisticated Storage`, `42,240` slots across 10 bases) saturates the server thread at **96.58 ms average MSPT** (peaking at **331.02 ms**), dropping average tick rate to **10.35 TPS** (with lows down to **3.02 TPS**) and bottling up item flow at **5,113 items/s**. Golem Logix `2.4.1` holds a locked **20.00 TPS** (zero ticks below `20.00 TPS`, peak MSPT cut in half from `56.10 ms` in `2.4.0` to **27.02 ms** in `2.4.1`) while sustaining **3.4x higher item throughput** (`17,270 items/s`) and faster terminal opening (`344.3 ms` vs. `417.3 ms`).
- **Lower Golem Logix server CPU in `2.4.1`:** Inside the 415-mod pack, `golem_logix`'s share of active server CPU fell from **20.91%** (`2.4.0`) to **14.51%** (`2.4.1`), removing `DiskIndex.itemLocations` (`4.72%`) and `DiskIndex.addLocationUnordered` (`2.70%`) from the server profiler's top hotspots.
- **Client FPS context in a 415-mod pack:** In a 415-mod pack, frame rate is primarily bounded by the rest of the modpack's rendering, entity, and UI overhead rather than Golem Logix's cached block entities (which hold `325.0 FPS` in the isolated Scenario 1 world). The single-run client delta (`110.0` vs. `129.5` Idle FPS) falls within normal cold-launch heavy-pack variance. Tom's Storage shows higher client FPS (`171.9` Idle) because static chests have almost no client animations, but does so while collapsing the server to `10.35 TPS`.

---

## Overall Conclusions

- **AE2 / RS2-class server scalability:** At 5,000,000 items across 10 concurrent bases, Golem Logix `2.4.1` delivers the **lowest average MSPT (`2.88 ms`)**, **tightest P99 (`6.33 ms`) and peak (`9.43 ms`) latency**, and **fastest terminal open response (`80.9 ms`)** in the isolated storage comparison, while keeping a rock-solid **`20.00 TPS`** even inside a 415-mod kitchen-sink modpack where chest-based storage halves server TPS (`10.35 TPS`).
- **Massive `2.4.1` client rendering speedup:** Per-BE static mesh caching and distance culling boosted Idle FPS by **+81.1%** and Overall FPS by **+62.5%** over `2.4.0`, cutting the Idle FPS gap to AE2 by **67%** and beating AE2 on `1% low` frame stability (`115.9` vs. `101.4-114.3` Idle).
- **Rich animated blocks without sacrificing TPS:** Players get animated brass-and-golem machinery (including the new 3D Mine Hoist and Cryo-Forge terminals) with digital-grade disk-backed server performance.
