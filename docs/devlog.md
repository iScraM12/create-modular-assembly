# Devlog

Complete timeline of all changes, newest first. Format: see the global AGENTS.md.
Entries from 2026-12-01 to 2026-12-04 were written retroactively from the Git history (commit subjects and release tags). Commit hashes are in the titles; "Why" is only given where the commit message states it.

## 2026-12-22: Changelog, devlog, local OpenCode setup, branching (4dcf924, 9545197, d1efebb, a06fcc9, 62f84f1, d476c1b)
- What: `CHANGELOG.md` gets an `Unreleased` section filled by every feature or fix PR; this devlog added; AGENTS.md section for local OpenCode work; `.gitignore` extended; `next` renamed to `dev`; feature branches into `dev` through pull requests and `/merge-pr` with a review first; `gh` moved to `E:\004_Tools\gh` (d1efebb wrote the path wrong, fixed in 9545197).
- Commits: d476c1b, 62f84f1, a06fcc9, d1efebb, 9545197, 4dcf924.

## 2026-12-04: README and mod description feedback note (0ef0863, 55e7c49)
- What: README and mod description ask for feedback; README status set to 0.12.0; old gallery pictures removed from AGENTS.md.
- Commits: 55e7c49, 0ef0863.

## 2026-12-03: 0.12.0: per-recipe addresses, KubeJS integration, full batches, lines fix (edd7cc4..1fdbc17)
- What: Recipes tab in the Address Book (per-recipe addresses); KubeJS integration with route and step type events and address helpers; start stations can wait for full batches, "Send now" for a partial batch (0.12.3); lines only take steps for recipes that use two or more of them (0.12.2); release 0.12.0.
- Commits: edd7cc4 (per-recipe addresses, planned in 99451e6 on 2026-12-02), 21ce2bb (KubeJS), e913a1e (0.12.2), 9b4fe7f (0.12.3), 1fdbc17 (release 0.12.0), a9d609e (screenshot, release notes in AGENTS.md). Tag v0.12.0 = 4ddbda2.
- Next / open: the Postbox convenience (issue #1) stays open.

## 2026-12-02: 0.10.0 and 0.11.0: batch mode, JEI, Ponder, line stations (6dc73f6..dc43cd9)
- What: 0.10.0 adds batch mode (a start station sends up to 9 base items per package), JEI support for the station screen, and Ponder scenes. 0.11.0 adds line stations in three parts: packagers catch items from Saws and belts and feed belts; Lines tab in the Address Book with pairing of entry and exit; an in-flight list, and a line stops when it makes no progress. Ponder scenes for cutting stations and lines.
- Commits: 6dc73f6 (batch mode), df710d7 (JEI), 8825fd5 and a693f51 (Ponder), ab0fbc3 and ec31721 (0.10.0 prep and notes), cfe1273, 87a91ed, bc04dd9 (line stations parts 1-3), 68e119f (Ponder for cutting and lines, 0.11.0), dc43cd9 (0.11.0 notes), 99451e6 (plan for next version). Tags: v0.10.0 = 64dbe70, v0.11.0 = 5c2a107.

## 2026-12-01: 0.9.0 beta release and planning (c1bb7be..ab3002f)
- What: first public beta (0.9.0), published as GitHub release and on CurseForge; CI publishes GitHub releases on a new version; release notes are CurseForge only; the next version (batch mode, JEI, Ponder) and line stations planned.
- Commits: c1bb7be (prepare 0.9.0), cc314b3 (release notes: CurseForge only, GitHub releases), 25c5eca (CI publishes GitHub releases; tag v0.9.0), 49d6c5b (record release), 85814f1 (plan next version), ab3002f (plan line stations).

## 2026-12-01: M5: trains and Sable ships pass (01762c6, 9c9210b)
- What: milestone 5 passed: Create and Loconautics trains, and Sable ship stations and docking.
- Commits: 01762c6, 9c9210b.

## 2026-12-01: Design pass: hatch lens, brass panels, screen, lamps, nugget choice (0cc3523, b7c3bd1, d1fbe25)
- What: design pass for 0.6.0 (hatch lens, brass side panels, own screen) and 0.6.1 (lamps lit only while running, Address Book word renames and patterns, default address for unknown items, iron or zinc nugget choice carried with packages, client step names from the server). Design pass marked as passed.
- Commits: 0cc3523 (0.6.0), b7c3bd1 (0.6.1), d1fbe25.

## 2026-12-01: M4: Address Book, datapack step types, API, progress repair (8101430..d6e4d38)
- What: M4 (0.5.0): Address Book, datapack step types, API and cancellable route event. 0.5.1: stations put back assembly progress a machine dropped (bug in Enchantment Industry's Printer). Printer gate datapack fix for the sound field.
- Commits: 8101430 (0.5.0), 04d18d6 (printer gate datapack), eeacfcc (0.5.1), d6e4d38 (M4 passed).

## 2026-12-01: M3: start station, screen, goggles, recipe, brass frame (b221aab..ea6e56e)
- What: M3 (0.4.0): start stations send packages on a timer and pause on redstone; a station screen with steps, recipes and status; goggles show address and state; crafting recipe; brass-framed model. 0.4.1: event bus registered first so the hatch and tray render. M3 marked as passed with the Electron Tube hatch.
- Commits: b221aab (M3 decisions), 2d8dbac (0.4.0), b440772 (0.4.1), ea6e56e (M3 passed).

## 2026-12-01: M2: Assembly Packager station, cutting with two packagers (afb1ebb..e5f605b)
- What: M2 (0.3.0): the Assembly Packager as a station. 0.3.1: addresses fit Create's 25-character fields. 0.3.2: finished items leave the last station. 0.3.3: cutting station with two packagers. 0.3.4: stations fill in an empty Frogport address. M2 marked as passed with 0.3.2.
- Commits: afb1ebb, 7c1f26a, f305ee5, 0585799, 4743460, e5f605b.

## 2026-12-01: M1: step reader, automatic addresses (b2a63ff, 29eca80)
- What: M1: reads sequenced-assembly recipes into steps and automatic addresses; `/modularassembly` command. 0.2.1: fixes after the first test round.
- Commits: b2a63ff, 29eca80.

## 2026-12-01: M0: project setup and build workflow (db547cb..73be364)
- What: Gradle project for NeoForge and Create; GitHub Actions build; AGENTS.md notes on the build branches, local builds and test deployment.
- Commits: db547cb, 2e56d6e, 73be364.

## 2026-12-01: Project created (898fd8b)
- What: initial commit of the mod's design and repository files.
- Commits: 898fd8b.
