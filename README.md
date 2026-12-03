# Create: Modular Assembly

A Create addon for Minecraft 1.21.1 (NeoForge) that splits sequenced assembly lines into stations on Create's package network.

An **Assembly Packager** at each station reads which step an incomplete item needs next and addresses its package to the station that does that step. Frogports, chain conveyors and train Postboxes carry it there. Stations can be shared between recipes, rearranged and spread across a base instead of one fixed belt per recipe.

**Status:** 0.12.0, beta. Tested in the Freight & Flight modpack, also with Create trains, Loconautics physics trains and Create Aeronautics ships. Back up your world before trying it. Download it from [GitHub releases](https://github.com/iScraM12/create-modular-assembly/releases) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/create-modular-assembly).

**Feedback is welcome:** bug reports, ideas, questions, or just how you use it. Open an [issue](https://github.com/iScraM12/create-modular-assembly/issues); every report helps shape the next version.

## The Assembly Packager

Crafted shapeless from Create's Packager and an Electron Tube. It looks like Create's Packager in brass, with the Repackager's tray and a rose-quartz lens in the hatch's iris for the Electron Tube. The lens and the redstone lamps on the side panels light up while the station is set up and running, and go dark when it is not set, paused by redstone, out of base items, blocked by an item it does not know, or has a setup problem.

A station is a Depot with Create's machine for one step (a Deployer, Mechanical Press or Spout above it), an Assembly Packager facing away from the Depot, and a Frogport on top of the packager.

- **Set the station:** click the packager with what the step uses: the item a Deployer step deploys (a Cogwheel), a filled bucket for a Spout step, or the Mechanical Press for pressing. If the item fits several steps, click again to cycle. A Frogport on top takes the station's address, also when it is placed later.
- **The screen:** click with an empty hand. The target button lists every step address (hover for the recipes that use it), the play button every recipe; click one to pick it, click it again to clear. The bottom line shows what the packager is doing. Sneak-click with an empty hand clears the station.
- **Goggles:** Engineer's Goggles show the station or start recipe, what it is doing and the last address it sent to.
- **How it works:** the packager unpacks the next package only when the Depot is empty, leaves the item there while the station's machine still has work on it (also for repeated steps, like the Sturdy Sheet's two presses), then packs it alone and addresses it to the station of its next step. Finished items go to the output address, failed ones to the scrap address.
- **Start station:** an Assembly Packager in front of a chest or vault with base items, its recipe picked in the screen (play button). It sends base items to the recipe's first step, about one package a second; a redstone signal pauses it, so a Threshold Switch at your output storage can stop it. Its Frogport needs no address. Base items put by hand on the first station's Depot work too.
- **Ponder:** hold W over the Assembly Packager or the Address Book for scenes on setting up a station, a start station, cutting stations, lines and an Address Book.
- **With JEI:** drag an item from JEI's list onto a station's screen to pick the step it is used in, like clicking the packager with it (a fluid picks its filling step; drop again to go to the next step the item fits). JEI's R and U keys work on the items in the screen's grid.
- **Batches:** the package button right of the recipe list sets how many base items go into one package, up to 9 (a package has nine slots, and unfinished items don't stack). Every station takes the whole batch, puts the items on its Depot one at a time and sends them on together once all are done, so far fewer packages travel. A station takes the next package only after the batch before has left. When the storage holds fewer base items than a batch, the start station waits until it stops filling up for a moment and then sends what it has. To send full batches only, turn on the button left of the recipe list (Create's full-requests icon): the station then waits until the storage holds a whole batch, and **Send now** below it sends the rest once (for example at the end of a run). Redstone still only pauses the station. At the end of a recipe, finished items and scrap leave in separate packages.
- **Choosing an ingredient:** some steps take one of several items, like the Track's Deployer steps (iron or zinc nuggets). Each choice is a station address of its own (`deploy/nuggets_iron`, `deploy/nuggets_zinc`); click a packager with zinc nuggets to make it the zinc station. On a start station, the button under the batch size picks which one the recipe uses; the choice travels with each package, so every station along the way sends the item to the chosen station. Without a choice (items put down by hand) the first one is used, and a station takes any item it can do.
- **Cutting station:** Create's Mechanical Saw does not cut on a Depot, so a cutting station puts items into the Saw and catches what it pushes out. Two layouts work:
  - **Two blocks:** an Assembly Packager and a Mechanical Saw facing up, spinning so it pushes items back into the packager. Click the packager with the Mechanical Saw (station `cut`) and put a Frogport on it: it puts each item into the Saw, catches the cut item and sends it on.
  - **Three blocks:** Assembly Packager A (station `cut`, with a Frogport), the Saw, then Assembly Packager B where the Saw pushes items out. B needs no setting; it never takes packages in, and its own Frogport (needed to send) stays without an address. The older four-block layout with a Depot between the Saw and B still works.
- **Belt lines:** a station whose packager faces a belt puts its items onto the belt one after another instead of onto a Depot. Any Assembly Packager at the end of a belt (or where a Saw pushes items out) catches what arrives and sends it on by its progress: to its next step, or to output or scrap once finished; items that come out together leave in one package. An item it cannot place stays at the end of the belt, and the status says which. A belt that runs back into its own entry packager is refused with a status.
- **Lines with several steps:** the Address Book's second tab, **Lines**, lists the book's lines. A line has a name, which becomes the address of its steps for every recipe that uses at least two of them, so those packages go to the line's entry. A recipe that needs only one of the line's steps keeps the plain step address, so a separate station for that step (with the same book) still gets its work; for example a line with `deploy/andesite_alloy` and `press` takes the andesite items, and a press station next to it keeps `press` for everything else. Press **Pair** next to a line (the book glints), click the entry packager (where items go onto the belt), then the exit packager (where they come off): the entry takes the line's name for its Frogport, and the book follows the belt from the entry and ticks the steps of the machines it finds (Deployers by their held item, Mechanical Presses, Spouts by their fluid, Mechanical Saws in line, and other mods' machines named by datapack step types). The steps button next to a line shows all steps to tick or untick by hand; a step belongs to one line. Sneak-use the book to cancel pairing. A paired entry tells its exit how many items each package brings, so a batch leaves the exit together, with the iron/zinc choice it came with.
- **When a line does nothing:** a paired exit knows every item its entry put on the belt. If an item comes off the line exactly as it went on (a Deployer holds the wrong item, a Spout the wrong fluid, a machine stands still, or no machine on the line does the step), the exit leaves it at the end of the belt and stops: its status names the item and the step that was not done, and its side lamps flash. Every two seconds it looks along the line again; once a machine does that step, the item goes round again and the line carries on. Taking the item off the belt also ends the stop. An empty Deployer or Spout does not stop the line: Create holds the item under it until it gets something.
- **One recipe's step to its own station:** the Address Book's third tab, **Recipes**, lists the sequenced recipes. Open one and give any of its steps an address of its own: that step of that recipe only goes there (for example the Precision Mechanism's Cogwheel step to `pm_cog`), while other recipes with the same step keep their station. Such an address wins over lines and renames. A packager linked to the book can serve it: click it with the step's item until the address shows up, or pick it in the station screen (its tooltip names the recipe).
- **KubeJS (optional):** server scripts can name steps (`ModularAssemblyEvents.stepTypes`), change or cancel any package's address right before it leaves (`ModularAssemblyEvents.route`), and look addresses up with the `ModularAssembly` helpers (`nextStep`, `firstSteps`, `recipeSteps`, `stationAddress`, `addressAt`). See [docs/kubejs-example.js](docs/kubejs-example.js).

## Address Book

Crafted shapeless from a Book and Cardboard. Right-click it to open it. It has three tabs: **Rename** (described here), **Lines** and **Recipes** (both described under the Assembly Packager above). The Rename tab's left page holds:

- a name;
- a **prefix** and **suffix** for every address the book makes (the simple mode: prefix `f1/` turns `deploy/cogwheel` into `f1/deploy/cogwheel` and output into `f1/output/...`);
- **Output** and **Scrap**: where finished items and scrap go, with `{item}` standing for the item (`storage/{item}`, or just `storage`); empty uses the server's patterns;
- **Others**: where a station sends items that are not part of any assembly it knows; empty leaves them on the Depot, where they block the station;
- examples of the resulting addresses.

The right page renames: first whole step types (`deploy` -> `dep` turns every Deployer step into `dep/...`), then single steps (`deploy/cogwheel` -> `gears`, which wins over the type). An empty box keeps the name; its grey hint shows the address as it is now.

Click an Assembly Packager with the book to link it; the book is not used up, so one book can be clicked into every packager of a factory. Linked packagers use the book's names, and editing the book changes them all at once, including the Frogports they named. Sneak-click a packager with the book to unlink it. Packagers without a book keep the automatic addresses. All stations of one line need the same book, or their names will not match.

Operators can also edit books from the console: `/modularassembly book <id> show|name|prefix|suffix|output|scrap|default|rename|unrename|word|unword|recipe|unrecipe|line|pair` (the id is in the book's tooltip with F3+H).

## Trains and ships

- **Create trains:** packages ride between Postboxes like any other package. At a station's train stop, get its packages into a Postbox (a Frogport named like the next station sitting on the Postbox, or a funnel); at the next station, a Postbox with that station's address feeds its Assembly Packager through a hopper or funnel.
- **Loconautics** physics trains work the same way with their post office schedules.
- **Create Aeronautics (Sable) ships:** stations work on a ship, standing still and in flight. Chain conveyors cannot connect a ship to the ground or to another ship, but a Frogport on the ship can be linked to a chain on the ground: it hands packages over whenever the ship is docked within the Frogport's range.

## For pack makers: datapack step types

Another mod's step type gets an automatic name from its recipe type (`create_enchantment_industry:printing` -> `printing/<ingredient>`). A JSON file under `data/<namespace>/modular_assembly/step_types/` changes that without code:

```json
{
  "recipe_type": "create_enchantment_industry:printing",
  "word": "print",
  "ingredient": false,
  "machine": "create_enchantment_industry:printer"
}
```

`word` replaces the step word, `ingredient: false` leaves the ingredient out of the address, and `machine` is the item that sets a station to this step when clicked. Only `recipe_type` is required.

### Machines that drop the assembly progress

Some machines find the right step of a sequenced assembly but hand back the recipe's in-between item without Create's assembly progress, so it belongs to no recipe any more and gets stuck. Create: Enchantment Industry 2.5.4b's Printer does this. An Assembly Packager station knows what it left for its machine, so when the machine returns that recipe's bare in-between item, the station replaces it with what Create's own machines would have made: the in-between item with the next step's progress, or after the last step a roll of the recipe's results. This only works at a station, not on belts. The log names such a step type once per run; `repairProgress` under `[compat]` in the server config turns the repair off.

## For mod authors: API

- `ModularAssemblyApi.registerStepNamer(recipeType, namer)` names the steps of your recipe type yourself (it wins over datapack files and the automatic name).
- `AssemblyRouteEvent` fires on `NeoForge.EVENT_BUS` right before an Assembly Packager addresses a package. Change the address with `setAddress`, or cancel to keep the item for now. It tells you the item, the kind (step, output, scrap, start), the packager and its station. KubeJS can listen to it as a native event.

## Commands

- `/modularassembly next` shows the next step of the item in your main hand and the address its package would get, for example `deploy/cogwheel`. Click the address to copy it.
- `/modularassembly recipes` lists every sequenced assembly recipe with the address of each step and of the finished item. The list is also written to the log.

## Addresses

`<step>/<ingredient>`, for example `deploy/cogwheel`, `deploy/large_cogwheel`, `fill/lava` or `press`. Create's own steps are `deploy`, `press`, `fill` and `cut`; other mods' step types use their recipe type's name. The ingredient word is the item, fluid or tag the step uses (a tag such as `c:nuggets/iron` becomes `nuggets_iron`).

Finished items go to `output/<item>`, scrap to `scrap/<item>`. A Frogport at your storage set to `output/*` collects every finished product, one set to `scrap/*` all scrap.

Create's address fields (Frogport, Postbox, Stock Keeper) hold only 25 characters, so every step address is kept within 25. A longer one is cut and ends in `~` and two characters that keep it unique. Output and scrap addresses stay whole; collect them with wildcards. An optional prefix and both patterns are in `config/create_modular_assembly-server.toml`.

## Credits

- The brass frame texture and the Address Book texture are AI-made: painted by scripts (`tools/textures/`) written with Claude. The rest of the Assembly Packager uses Create's own models and textures by reference.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.219 or newer
- Create 6.0.10 (not 6.1)
- Optional: JEI (pick steps by dragging items onto the station screen), KubeJS 2101.7 (script events and helpers)

## Building

```bash
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push to `main`; the latest jar is also kept on the `builds` branch and the latest build log on the `build-logs` branch.

## Made with AI

This mod is written with the help of Claude, an AI assistant by Anthropic, under the direction of iScraM12. Code and documentation are AI-assisted; every release is tested in game before it ships. The textures (the brass frame and side panels, the hatch lens, the Address Book item and screen, and the station screen) are AI-made: drawn pixel by pixel from scratch by the scripts in `tools/textures/`, not copied from Create.

## License

[MIT](LICENSE). The Gradle wrapper is Gradle's own (Apache 2.0).
