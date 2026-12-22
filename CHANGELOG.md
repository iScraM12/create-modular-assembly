# Changelog

## Unreleased

Nothing yet.

## 0.12.0 (beta)

- **Per-recipe addresses:** the Address Book's new Recipes tab gives one step of one recipe an address of its own; stations can serve it (click with the step's item, or pick it in the screen).
- **Full batches only:** a start station can wait until its storage holds a whole batch instead of sending what it has after a moment (button left of the recipe list); **Send now** sends a part batch once.
- **Lines take only their own recipes:** a line now takes a step only for recipes that use at least two of its steps. Other recipes keep the plain step address, so a separate station for that step with the same book keeps its own address (before, a press station linked to a book whose line had a press got the line's name).
- **KubeJS integration (optional):** `ModularAssemblyEvents.route` (change or cancel a package's address), `ModularAssemblyEvents.stepTypes` (name steps from scripts) and `ModularAssembly` helpers to look up addresses. Example in `docs/kubejs-example.js`.
- **Ponder:** the start station scene shows full batches, the line scene which recipes a line takes, and the Address Book scene the Recipes tab.

## 0.11.0 (beta)

- **Catching items:** an Assembly Packager now takes items handed to it by a Mechanical Saw or the end of a belt, and sends them on by their progress.
- **Shorter cutting stations:** packager + Saw spinning back into it (two blocks), or packager, Saw, packager (three blocks); the Depot layout still works.
- **Belt entries:** a station facing a belt puts its items onto the belt.
- **Lines in the Address Book:** a Lines tab with a name and steps per line; Pair picks a line's entry and exit packagers by clicking them and ticks the steps of the machines found along the belt. The entry announces each batch to its exit.
- **Stopping on no progress:** a paired exit follows each item along the line; one that comes off unchanged stops the exit (status, flashing side lamps) until a machine on the line does its step again.
- **Ponder scenes:** cutting stations, and lines (entry, belt, exit, pairing with the book, the stop). The line scene also shows up on the Address Book.

## 0.10.0 (beta)

- **Batch mode:** a start station sends up to 9 base items per package (the package button in its screen). Every station works through the whole batch one item at a time and sends it on together, so far fewer packages travel. Finished items and scrap leave in separate packages.
- **JEI:** drag an item from JEI onto a station's screen to pick its step; JEI's recipe (R) and uses (U) keys work on the screen's items.
- **Ponder scenes:** setting up a station, a start station, and naming a factory with the Address Book. Both items also show up in Create's High Logistics Ponder tag.
- Cutting stations keep batches together, and the packager behind the Mechanical Saw now keeps the iron/zinc choice of the items it sends on.

## 0.9.0 (beta) - first public release

- **Assembly Packager** (Packager + Electron Tube): turns a Depot and one of Create's machines into a station for one sequenced assembly step and sends every item on to the station of its next step through Create's package network.
- Automatic station addresses that fit Create's 25-character address fields (`deploy/cogwheel`, `press`, `fill/lava`, `cut`), finished items to `output/<item>`, scrap to `scrap/<item>`; a Frogport on a station takes its address by itself.
- Start stations send base items from a chest, about one a second, paused by redstone.
- Station screen to pick a step or a start recipe, status line, Engineer's Goggles information.
- Cutting stations with two packagers around a Mechanical Saw.
- Steps that take one of several items (Train Track: iron or zinc nuggets) get an address per choice; a start station picks one.
- **Address Book** (Book + Cardboard): prefix and suffix, renames for step types and single steps, output and scrap addresses, a default address for other items.
- Brass look with a rose-quartz lens in the hatch; lens and side lamps light up while a station runs.
- Datapack step types, a Java API and a route event for other mods.
- Works around Create: Enchantment Industry 2.5.4b's Printer dropping assembly progress.
- Tested with Create trains and Postboxes, Loconautics physics trains, and stations on Create Aeronautics (Sable) ships, including docking a ship's Frogport to a chain on the ground.
