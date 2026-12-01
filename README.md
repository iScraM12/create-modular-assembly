# Create: Modular Assembly

A Create addon for Minecraft 1.21.1 (NeoForge) that splits sequenced assembly lines into stations on Create's package network.

An **Assembly Packager** at each station reads which step an incomplete item needs next and addresses its package to the station that does that step. Frogports, chain conveyors and train Postboxes carry it there. Stations can be shared between recipes, rearranged and spread across a base instead of one fixed belt per recipe.

**Status:** early development (M0: project setup). Not playable yet.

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
