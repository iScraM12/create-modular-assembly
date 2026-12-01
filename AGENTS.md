# AGENTS.md

Guidance for AI agents working on Create: Modular Assembly.

## Project

- A Create addon for Minecraft 1.21.1 on NeoForge, owned by Marc (GitHub: iScraM12). Mod ID `create_modular_assembly`, Java package `io.github.iscram12.modularassembly`, MIT license.
- Idea: an **Assembly Packager** packs incomplete sequenced-assembly items and addresses each package to the station that does the item's next step. Create's Frogports, chain conveyors and train Postboxes do the transport. Modular Assembly only routes; Create's machines do the work.
- The design doc is Marc's Claude doc "Modular Assembly — Design" (https://claude.ai/artifact/TVvcWjKGxVGqcVN17VvLq1). It holds the address scheme, scope, survey of the Freight & Flight mods, hooks and milestones. Read it before larger changes.
- First target pack: Marc's modpack Freight & Flight (repo `iScraM12/freight-and-flight`), Create 6.0.10.

## Working with Marc

- Marc writes German or English; reply in either. Minecraft terms stay in English, even in German replies.
- **Everything in this repository is in English:** code, comments, commit messages, docs.
- **AI disclosure:** source files, scripts and workflows start with a header line "Written with the help of Claude, an AI assistant by Anthropic." Keep the notice in the README and the mod description (`neoforge.mods.toml`). Any AI-made texture or image is labelled as such where it is shown.
- Clarify first, build later; Marc tests every milestone in game.

## Decisions so far (from the design doc, 2026-12-01)

- Automatic addresses `assembly/<step>/<ingredient>`; all lookups go through an `AddressResolver` so a manual table can be switched on later (`addressMode = automatic | table`). The table will live in an in-game **Address Book** item.
- Assigning a station: click the packager with the step's item (a filled bucket for fluids). A screen with JEI drag and drop comes later.
- A Frogport placed on an Assembly Packager takes the station's address automatically.
- One item per package for now; a batch mode option later.
- Output and scrap addresses: one global pattern in the config for v1, a per-station setting later.
- Tags become their path with `/` replaced by `_` (`#c:nuggets/iron` -> `nuggets_iron`); nicer names later.
- Depot-only stations for v1. Keep belt support in mind; it is probably only useful in table mode.

## Building and testing

- Since 2026-12-01 the agent's workspace has network access (Marc enabled it), so `./gradlew build` works locally (first run about 3 minutes, then seconds). Build and run the unit tests locally before pushing. The shell on Marc's PC still has no internet.
- **GitHub Actions builds every push** (`.github/workflows/build.yml`); its jar is the reference build.
- Through the agent's proxy, the Actions API can list runs and read run logs, but artifact downloads (served from Azure storage) and settings endpoints are blocked. The workflow therefore also pushes its results to branches that plain git can fetch:
  - `builds`: the latest jar plus `BUILD.txt` with the commit it was built from.
  - `build-logs`: `build.log` and `RESULT.txt` of the latest run, also when it failed.
  - Fetch with `git fetch --depth 1 origin +builds:refs/remotes/origin/builds +build-logs:refs/remotes/origin/build-logs` (a shallow clone only tracks `main`) and read them with `git show origin/build-logs:RESULT.txt`.
- To test, copy the jar into the `mods` folder of Marc's Freight & Flight test instance (`D:\006_Minecraft\Instances\...`, the folder name changes between pack versions) and ask Marc for a round in game. Read `logs/latest.log` and any crash report afterwards.
  - Deleting files there needs Marc's permission, so an older jar is moved to `_to_delete/` in the instance folder instead; Marc can empty it.
  - `mod_version` goes up with each milestone (M0 0.1.0, M1 0.2.0), so the log shows which build ran.
- Stay on Create's public classes where possible (subclass `PackagerBlockEntity` rather than mixins). The Create version range is `[6.0.10,6.1)`.

## Milestones

M0 repo and build · M1 step reading and automatic names (`/modularassembly next`) · M2 working station · M3 playable (start station, recipe selector, goggles, recipe, model) · M4 hooks (datapack step types, Java API, route event, table mode) · M5 ships, trains, release.
