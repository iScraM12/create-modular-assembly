# Create: Modular Assembly

**Split Create's sequenced assembly lines into stations anywhere on your package network.**

Instead of one long belt per recipe, every step gets its own station. An **Assembly Packager** at each station reads which step an unfinished item needs next, packs it and addresses the package to the station that does that step. Create's Frogports, chain conveyors and train Postboxes carry it there. One Cogwheel station can serve every recipe with a "deploy a Cogwheel" step, stations can sit in different buildings, on trains or on airships, and you can rearrange them at any time.

> **Beta:** it has been tested in a large modpack, but please back up your world and report problems on [GitHub](https://github.com/iScraM12/create-modular-assembly/issues).
>
> **Feedback is welcome:** bug reports, ideas, questions, or just how you use it. Open an [issue on GitHub](https://github.com/iScraM12/create-modular-assembly/issues); every report helps shape the next version.

## How a station works

A station is a **Depot** with Create's machine for one step above it (Deployer, Mechanical Press, Spout, ...), an **Assembly Packager** facing away from the Depot, and a **Frogport** on top of the packager.

- **Set it up:** click the packager with what the step uses (the Cogwheel a Deployer step deploys, a filled bucket for a Spout step, the Mechanical Press for pressing), or pick the step in the packager's screen. The station gets an address like `deploy/cogwheel` or `press`, and the Frogport on top takes it automatically.
- **Routing:** the packager unpacks a package when its Depot is free, leaves the item there while its machine still has work on it, then sends it to the station of its next step. Finished items go to `output/<item>`, failed ones to `scrap/<item>`; collect them with a Frogport set to `output/*`.
- **Start station:** an Assembly Packager in front of a chest with base items and a recipe picked in its screen sends base items about once a second. A redstone signal pauses it.
- **Batches:** a start station can put up to 9 base items in one package. Every station works through the whole batch and sends it on together, so far fewer packages travel (and fewer Frogports croak). A start station can also wait for full batches only, with a **Send now** button for the leftovers.
- **Status at a glance:** a rose-quartz lens in the hatch and the redstone lamps on the sides light up while a station is running, and go dark when it is not set, paused, blocked or missing something. Engineer's Goggles and the screen say what is going on.
- **Choices:** steps that take one of several items (the Train Track takes iron or zinc nuggets) get a station address per choice, and a start station picks which one its recipe uses.
- **Cutting:** the Mechanical Saw cannot cut on a Depot, so a cutting station puts each item into the Saw and catches what it pushes out: one Assembly Packager with a Saw spinning back into it, or two packagers with the Saw between them.
- **Lines:** machines over a belt can do several steps in a row. An Assembly Packager facing the start of the belt is the line's entry, one where it ends its exit. In the Address Book's Lines tab you name the line and pair entry and exit by clicking them; the book follows the belt, ticks the steps of the machines it finds, and every station with the book sends those steps to the line for every recipe that uses at least two of them; recipes that need only one of its steps still go to the separate station for that step. The exit sends each item on by its progress, and if an item comes off unchanged (a Deployer with the wrong item, a machine standing still) it stops with a status and flashing lamps until the line is fixed.
- **Ponder:** hold W over the Assembly Packager or the Address Book to watch how stations, start stations, cutting stations, lines and the book work.
- **JEI:** drag an item from JEI onto a station's screen to pick the step it is used in; R and U work on the screen's items.

## Address Book

Crafted from a Book and Cardboard and clicked into packagers (it is not used up). One book names a whole factory:

- a prefix and suffix for every address (`north/deploy/cogwheel`),
- renames for whole step types (`deploy` → `dep`) or single steps,
- where finished items and scrap go (`storage/{item}`),
- a default address for items that are not part of any assembly,
- lines (see above),
- an address of its own for one step of one recipe (the Precision Mechanism's Cogwheel step to `pm_cog`, while other recipes' Cogwheel steps keep their station).

## Trains and airships

Tested in Freight & Flight, the modpack this addon was made for:

- **Create trains** carry assembly packages between Postboxes like any other package.
- **Loconautics** physics trains work as well, with their post office schedules.
- **Create Aeronautics / Sable ships:** stations work on a ship, standing still and in flight. A ship's Frogport linked to a chain on the ground hands packages over whenever the ship is docked in range.

## For pack makers and addon authors

- **Datapack step types** (`data/<namespace>/modular_assembly/step_types/*.json`) give other mods' steps short names and the machine that sets a station.
- **KubeJS (optional):** server scripts can name steps, change or cancel a package's address, and look addresses up (`ModularAssemblyEvents.route`, `ModularAssemblyEvents.stepTypes`, `ModularAssembly` helpers). An example script is on GitHub.
- **Java API:** name steps from code and change or cancel any package's address with a NeoForge event.
- **Create: Enchantment Industry:** its Printer (2.5.4b) loses Create's assembly progress when it does a step; stations put it back, so Printer steps work at a station (on belts they do not).

## Requirements

- Minecraft 1.21.1, NeoForge 21.1
- Create 6.0.10 or newer (6.0.x)
- Optional: JEI, KubeJS 2101.7

## Made with AI

Create: Modular Assembly is written with the help of Claude, an AI assistant by Anthropic. Its textures are AI-made too: drawn pixel by pixel by scripts, not copied from Create. The author tests every version in game before it is released.

Source code and full documentation: [GitHub](https://github.com/iScraM12/create-modular-assembly) · License: MIT
