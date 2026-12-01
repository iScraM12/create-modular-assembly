# Create: Modular Assembly

A Create addon for Minecraft 1.21.1 (NeoForge) that splits sequenced assembly lines into stations on Create's package network.

An **Assembly Packager** at each station reads which step an incomplete item needs next and addresses its package to the station that does that step. Frogports, chain conveyors and train Postboxes carry it there. Stations can be shared between recipes, rearranged and spread across a base instead of one fixed belt per recipe.

**Status:** early development (M1: step reading). Not playable yet; there is no block so far.

## Commands (M1)

- `/modularassembly next` shows the next step of the item in your main hand and the address its package would get, for example `assembly/deploying/cogwheel`. Click the address to copy it.
- `/modularassembly recipes` lists every sequenced assembly recipe with the address of each step and of the finished item. The list is also written to the log.

## Addresses

`<prefix>/<step>/<ingredient>`: the step word is the recipe type (`deploying`, `pressing`, `filling`, `cutting`, or another mod's step type), the ingredient word is the item, fluid or tag the step uses. Finished items go to `<prefix>/output/<item>`, scrap to `<prefix>/scrap/<item>`. The prefix (`assembly`) and both patterns are in `config/create_modular_assembly-server.toml`.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.219 or newer
- Create 6.0.10 (not 6.1)

## Building

```bash
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push to `main`; the latest jar is also kept on the `builds` branch and the latest build log on the `build-logs` branch.

## Made with AI

This mod is written with the help of Claude, an AI assistant by Anthropic, under the direction of iScraM12. Code, documentation and any textures are AI-assisted; every release is tested in game before it ships.

## License

[MIT](LICENSE). The Gradle wrapper is Gradle's own (Apache 2.0).
