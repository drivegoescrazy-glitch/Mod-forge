# Mod Forge Studio

An in-game Minecraft mod development environment for **Minecraft 1.21.2 / NeoForge 21.2.1-beta /
Java 21**. Author items, paint 16×16 textures, apply them to a live world, script them in JavaScript,
and export a buildable standalone NeoForge project — inside the game.

The compiled mod, its source, a demo project and the documentation are in [`release/`](release/):

- `release/modforgestudio-1.0.1.jar` — installable mod
- `release/source/` — full source tree with Gradle wrapper
- `release/demo-project/` — a real project, its exported standalone mod and the jar built from it
- `release/README.md`, `INSTALL.md`, `BUILD.md`, `FEATURES.md`, `LIMITATIONS.md`, `VERIFICATION.md`

## Screenshot

![The in-game item editor](docs/screenshots/item-editor.png)

The real client (Minecraft 1.21.2, NeoForge 21.2.1-beta, Java 21) showing the Items section of the
studio: item list with page controls, display name, max stack, rarity, creative-tab toggle and the
live texture preview, with the status bar and section rail.

Start with [`release/README.md`](release/README.md). Read
[`release/LIMITATIONS.md`](release/LIMITATIONS.md) before relying on the interface: the item editor
was captured from a live client session (headless X server plus Mesa software rendering at
1280×800, GUI scale 2) and one layout defect it revealed was fixed, but the other sections and
other GUI scales were not viewed, while the runtime, scripting, persistence and export paths were
exercised on a live dedicated server (see [`release/VERIFICATION.md`](release/VERIFICATION.md)).

## Development

```bash
cd source
./gradlew build        # jar in build/libs/
./gradlew runServer    # accepts EULA in run/eula.txt first
./gradlew runClient    # opens the studio in-game; default keybind is M
```

## Commands

```
/modforge list | paths | demo | apply <project> | give <item> [n]
/modforge script <js> | scriptfile <path> | export <project> | build <project>
```
