# Mod Forge Studio 1.0.0

An in-game Minecraft mod development environment. Create items, paint their textures, apply them to
a live world, write JavaScript behaviour, and export a complete standalone NeoForge mod project with
a Gradle wrapper — all without leaving the game.

- **Minecraft:** 1.21.2
- **NeoForge:** 21.2.1-beta (the final NeoForge release for 1.21.2)
- **Java:** 21
- **Mod id:** `modforgestudio`

## What is in this folder

| Path | What it is |
| --- | --- |
| `modforgestudio-1.0.0.jar` | The compiled, installable mod (Rhino scripting runtime shaded in). |
| `source/` | Complete source tree: `src/`, `build.gradle`, `settings.gradle`, `gradle.properties`, Gradle wrapper. |
| `demo-project/project.json` | A real studio project ("Demo Forge", 3 items) produced by the tool. |
| `demo-project/standalone-mod/` | That project exported by the generator (buildable NeoForge project). |
| `demo-project/demoforge-1.0.0.jar` | The jar built from that exported project, verified to load in a modded server. |
| `INSTALL.md` | Installation and first steps. |
| `BUILD.md` | Building the mod from source. |
| `FEATURES.md` | How each feature works. |
| `screenshots/item-editor.png` | The item editor captured from a real game client. |
| `LIMITATIONS.md` | Exactly what does not work yet. |
| `VERIFICATION.md` | What was actually tested, with commands and results. |

## Quick start

1. Install NeoForge 21.2.1-beta for Minecraft 1.21.2 and Java 21.
2. Drop `modforgestudio-1.0.0.jar` into `.minecraft/mods/`.
3. Launch the game and press **M** to open Mod Forge Studio.
4. Add an item, paint a texture, press **Apply to world**, then **Export mod** and **Build jar**.

The studio writes its work to `config/modforgestudio/` and generates a companion resource pack at
`resourcepacks/modforge_studio/`.

## Commands (server / single-player cheats)

```
/modforge list              list applied projects and their live slots
/modforge demo              create, save and apply a 3-item demo project
/modforge apply <project>   apply a stored project
/modforge give <item> [n]   give an applied item to a player
/modforge script <source>   run a sandboxed JavaScript line (server thread)
/modforge export <project>  generate a standalone mod project
/modforge build <project>   generate and compile it in a separate Gradle process
/modforge paths             print every studio folder
```

## Honest status

Everything listed in `VERIFICATION.md` was run for real. The graphical interface compiles and is
wired to the same code paths as the commands. A real 1.21.2/NeoForge client was later run against a
headless X server with Mesa's software rasterizer and the **Items** section was rendered and
screenshotted in a connected world (`screenshots/item-editor.png`); that run found and fixed two
layout defects. The other sections — Texture (pixel canvas), Code, Build, Projects, Settings — were
still **not** seen on screen. See `LIMITATIONS.md` before relying on the UI.
