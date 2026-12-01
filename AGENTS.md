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

- Automatic addresses `<step>/<ingredient>` with short words for Create's steps (`deploy/cogwheel`, `fill/lava`, `press`, `cut`), finished items `output/<item>`, scrap `scrap/<item>`; no prefix by default (config). **Create's address fields hold 25 characters** (Frogport/Postbox screen and `AddressEditBox`; the Frogport screen saves its cut text on close), so step addresses are capped at 25 by `Tokens.fit` (cut + `~` + 2-char hash). Output/scrap addresses stay whole and are collected with wildcards (`output/*`). Decided by Marc 2026-12-01 after the first M2 test, replacing `assembly/<step>/<ingredient>`. All lookups go through an `AddressResolver`: automatic, or a packager's Address Book (M4; the reserved `addressMode` config was dropped).
- Assigning a station: click the packager with the step's item (a filled bucket for fluids; the machine for steps without an ingredient, e.g. the Mechanical Press). Each click cycles through the steps the item fits. A screen with JEI drag and drop comes later.
- A Frogport placed on an Assembly Packager takes the station's address automatically: on placement, when the station is set, and every second if its address is empty. The last one is needed because Create opens the Frogport window right after a linked Frogport is placed; in singleplayer it can open before the address reaches the client and then saves its empty field on close (seen at Marc's press station in 0.3.3). A typed non-empty address is never overwritten.
- One item per package for now; a batch mode option later.
- **M3 decisions (2026-12-01):** start station recipe chosen in a **screen** (JEI drag and drop later); start rate nonstop (about one per second) with **redstone pausing** it; crafting recipe shapeless **Packager + Electron Tube**; look: Create's Packager model with a **brass frame** (AI-made texture, labelled; if Create's license does not clearly allow recolouring its texture, paint the frame from scratch and reference Create's other textures instead of copying them); goggles show address, state, last address sent, and the recipe on a start station.
- Output and scrap addresses: one global pattern in the config for v1, a per-station setting later.
- Tags become their path with `/` replaced by `_` (`#c:nuggets/iron` -> `nuggets_iron`); nicer names later.
- Depot-only stations for v1. Keep belt support in mind; it is probably only useful in table mode.
- **Cutting does not work at a Depot** (checked in Create 6.0.10 sources, 2026-12-01): Depots run `BeltProcessingBehaviour` of the block two above (Press, Deployer, Spout), but the Mechanical Saw has none; it processes items inserted into its own `ProcessingInventory` (which refuses extraction) and pushes results along its blade in the direction it spins (`getItemMovementVec`), into a `DirectBeltInputBehaviour` such as a Depot, or out as item entities.
- **Cutting station = two packagers** (Marc's choice, 2026-12-01, over one packager reading a Depot behind the Saw): Packager A (station `cut`, Frogport with that address) feeds the Saw; Saw -> Depot -> Packager B. B is detected automatically (`feedingSaw()`: its target is a Depot and a horizontal neighbour is an upward Saw whose exit is that Depot). B never unpacks, never gives its Frogport an address, and routes in exit mode (`StationRouter.Role.exit`): every incomplete item is sent on, also back to `cut` for repeated cuts; finished items by `LastRecipe` (read from the Saw's inventory) or the last-step fallback for any address the Saw's steps have.

## Building and testing

- Since 2026-12-01 the agent's workspace has network access (Marc enabled it), so `./gradlew build` works locally (first run about 3 minutes, then seconds). Build and run the unit tests locally before pushing. The shell on Marc's PC still has no internet.
- **GitHub Actions builds every push** (`.github/workflows/build.yml`); its jar is the reference build.
- Through the agent's proxy, the Actions API can list runs and read run logs, but artifact downloads (served from Azure storage) and settings endpoints are blocked. The workflow therefore also pushes its results to branches that plain git can fetch:
  - `builds`: the latest jar plus `BUILD.txt` with the commit it was built from.
  - `build-logs`: `build.log` and `RESULT.txt` of the latest run, also when it failed.
  - Fetch with `git fetch --depth 1 origin +builds:refs/remotes/origin/builds +build-logs:refs/remotes/origin/build-logs` (a shallow clone only tracks `main`) and read them with `git show origin/build-logs:RESULT.txt`.
- To test, copy the jar into the `mods` folder of Marc's Freight & Flight test instance (`D:\006_Minecraft\Instances\...`, the folder name changes between pack versions) and ask Marc for a round in game. Read `logs/latest.log` and any crash report afterwards.
  - Deleting files there needs Marc's permission, so an older jar is moved to `_to_delete/` in the instance folder instead; Marc can empty it.
  - `mod_version` goes up with each milestone (M0 0.1.0, M1 0.2.0, M2 0.3.0), and the patch number with each fix inside one (M2 ended at 0.3.2), so the log shows which build ran.
- **Headless smoke test:** `./gradlew runServer` with `run/eula.txt` (`eula=true`) and `run/server.properties` containing `enable-rcon=true`, `rcon.password=test`, `rcon.port=25575`, `online-mode=false`. Once the log says "RCON running", run `python3 tools/rcon.py tools/smoke/m2-station.txt`; each `data get` has its expected result in the comment above it. Stations are set up with `/data merge` (`StationAddress`, `LastRecipe`), items placed on Depots via their `HeldItem` NBT, and a Hopper stands in for a Frogport. Recipe IDs in item data are the full IDs (`create:sequenced_assembly/sturdy_sheet`). The cutting test `tools/smoke/m2-saw.txt` needs the datapack `tools/smoke/datapack/ma_smoke` copied into `run/world/datapacks/` before the server starts (Create alone has no sequenced recipe with a cut step).
- **Call `REGISTRATE.registerEventListeners(modEventBus)` before building any entry.** Registrate's `OneTimeEventReceiver` parks mod-bus listeners added while the registrate has no bus and flushes them only for the first registrate in the game that gets one (a static `seenModBus` flag); Create is always first. 0.4.0 built its entries first, so the Flywheel visual (and with it the packager's hatch and tray) was never registered.
- Stay on Create's public classes where possible (subclass `PackagerBlockEntity` rather than mixins). The Create version range is `[6.0.10,6.1)`.

## How the station works (M2, 0.3.4)

- `AssemblyPackagerBlock`/`AssemblyPackagerBlockEntity` subclass Create's Packager like Create's Repackager does (no `LINKED` state, own block entity type, Create's renderer and Flywheel visual). Registered through `CreateRegistrate`; blockstate, item model, loot table and pickaxe tag are hand-written resources reusing Create's packager models.
- `unwrapBox` refuses unless the target inventory is completely empty; Frogports retry on their lazy tick. `attemptToSend` is a no-op (redstone and stock requests do nothing).
- Every 4 ticks, when idle, `StationRouter` looks at each slot of the target inventory: incomplete item -> stay if its next step's address is the station's, else send there; base item -> stay if a recipe it starts begins here; otherwise, if it is in the result pool of the recipe last seen here (`LastRecipe`), send the main result to output and the rest to scrap; otherwise the main result of a recipe whose last step is this station still goes to output; anything else is left alone (and blocks the station). One item per package.
- `LastRecipe` is set from the package contents the moment a package is unpacked (`StationRouter.recipeOnArrival`), because a fast Deployer can finish the last step during the 20-tick unpack animation, before the station looks again; 0.3.1 lost finished products that way. It is also updated while the packager animates, and cleared when the inventory is empty, so scrap is only recognised for items made at this station.
- Config `[debug] logRoutes` (default true while testing) logs every send and every blocking item.

## M3 (0.4.0)

- **Start station:** `StartRecipe` set (screen or `/data merge`) -> `start()` every 4 ticks: counts base items (`recipe.getIngredient()`) in the target inventory, sends one when idle and not `POWERED` (redstone pause; Create's Packager keeps `POWERED` up to date), to the first step's address. Refuses packages, never addresses its Frogport, and takes back its old step address from the Frogport when it becomes a start station (`releaseFrogport`).
- **Screen:** `client/AssemblyPackagerScreen` (catnip `AbstractSimiScreen`) on Create's `FROGPORT_HEADER`/`FROGPORT_BG` textures with Create's `IconButton`s: target = steps, play = recipes, 9x2 grid (mouse wheel scrolls), status line, confirm. Opened by an empty-hand click on the client via `client/ClientHooks` (never loaded on a server). Sends `network/ConfigurePackagerPayload` (pos, station, optional start recipe) on close if anything changed; the server checks distance (8 blocks) and that the recipe is a sequenced one.
- **Status:** the server works out one status line every 4 ticks (`setStatus`) and sends it to clients only when it changes (`Status` in the client packet, as component JSON). The screen and the goggles (`IHaveGoggleInformation`) show it, so the client never runs the routing.
- **Recipe:** `data/create_modular_assembly/recipe/assembly_packager.json`, shapeless Packager + Electron Tube.
- **Look:** own models in `models/block/assembly_packager/` inherit Create's packager models and only replace texture `#0` (the top frame and inner walls) with `assembly_packager_frame.png`, painted from scratch by `tools/textures/paint_frame.py`. Create's license is a custom one ("LicenseRef-Create-Mod-License"), so no Create texture is copied or recoloured. The sides use texture `#2` (Create's side panels with the redstone lights), so from the side the block still looks like Create's; brass side panels would need new `#2`/`#5` textures painted the same way.
- Smoke test `tools/smoke/m3-start.txt` (start, redstone pause, resume, no unpacking).

## M4 (0.5.0)

- **Address Book** (Marc, 2026-12-01: not one table per world, which would force everyone onto one naming scheme; a book clicked into packagers and not used up; plus a simple prefix/suffix mode): `book/AddressBookItem` carries a UUID (`MADataComponents.BOOK_ID`, assigned on first use); its `BookTable` (name, prefix, suffix, renames keyed by automatic step address) lives in world saved data (`book/AddressBooks`, overworld) and a client copy synced at login, after `/reload` and on every change (`network/BookPayloads`). Click links a packager (`Book` UUID in its NBT), sneak-click unlinks (handled in the item's `useOn`; the block passes books through). Right-click opens `client/AddressBookScreen` (Create's clipboard background; name, prefix, suffix, a rename box per step address). Recipe Book + Cardboard (Marc did not pick; assumed).
- Stations store the **automatic** step address; `effectiveStation()` applies the book (`AddressResolver.fromAutomatic`: rename, else prefix + address + suffix, then `Tokens.fit`). Output/scrap get prefix and suffix, not fitted. The packager remembers what it last gave its Frogport (`FrogportGiven`), so a book edit updates the Frogport but a typed address stays.
- **Datapack step types:** `naming/StepTypes` loads `data/<ns>/modular_assembly/step_types/*.json` (`recipe_type`, optional `word`, `ingredient`, `machine`); naming order: Java namer > datapack > automatic. Synced to clients. `StationAssignment` matches the definition's machine, and only machines when `ingredient` is false.
- **API:** `api/ModularAssemblyApi` (register step namers, read step keys and automatic addresses) and `api/AssemblyRouteEvent` (cancellable, posted before every pack in `route()` and `start()`, address changeable).
- `/modularassembly book <id> ...` (op level 2) edits books from the console; used by the smoke test `tools/smoke/m4-book.txt` (needs datapack `ma_smoke_m4`, which renames Create's filling step to `spout`).
- Gate: `tools/gate/ma_printer_test` is a datapack with a test recipe (paper -> print with a Book template and 100 mB water -> press -> map) and a step type renaming EI's printing step to `print` (machine: Printer). EI's `PrintingRecipe` takes two item inputs (input, template from the Printer's filter slot) and one fluid; the Printer uses `BeltProcessingBehaviour`, so it works over a Depot like a Spout.

## Design pass (later)

- **Hatch with an Electron Tube** (Marc's wish, 2026-12-01): show the Electron Tube that went into the recipe on the hatch, e.g. a glowing rose-quartz lens in the iris, open and closed. Create picks the hatch in `PackagerRenderer.getHatchModel` (shared with `PackagerVisual`), so this needs our own partial models (Flywheel `PartialModel.of`), textures painted from scratch, and our own renderer and visual (subclasses or small copies) registered instead of Create's.
- **Brass side panels:** new textures for `#2`/`#5` painted the same way, with the redstone lights.
- **Screen:** a look of its own instead of Create's Frogport window.

## Milestones

M0 repo and build · M1 step reading and automatic names (`/modularassembly next`) · M2 working station (passed 2026-12-01: Precision Mechanisms through three Deployer stations with 0.3.2, the Engine Assembly through the cutting and press stations with 0.3.3; 0.3.4 fixes Frogport naming) · M3 playable (passed 2026-12-01 with 0.4.1: start station, screen, goggles, recipe, brass frame) · M4 hooks (datapack step types, Java API, route event, Address Book; 0.5.0 in test) · M5 ships, trains, release.
