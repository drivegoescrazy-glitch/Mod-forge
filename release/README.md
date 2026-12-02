# Mod Forge Studio 1.0.1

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
| `modforgestudio-1.0.1.jar` | The compiled, installable mod (Rhino scripting runtime shaded in). |
| `source/` | Complete source tree: `src/`, `build.gradle`, `settings.gradle`, `gradle.properties`, Gradle wrapper. |
| `demo-project/project.json` | A real studio project ("Demo Forge", 3 items) produced by the tool. |
| `demo-project/standalone-mod/` | That project exported by the generator (buildable NeoForge project). |
| `demo-project/demoforge-1.0.0.jar` | The jar built from that exported project, verified to load in a modded server. |
| `INSTALL.md` | Installation and first steps. |
| `BUILD.md` | Building the mod from source. |
| `FEATURES.md` | How each feature works. |
| `screenshots/item-editor.png` | The item editor captured from a real game client. |
| `screenshots/item-texture-before.png` | A live item in the hotbar showing the jar's placeholder texture, before Apply. |
| `screenshots/item-texture-after-apply.png` | The same item after pressing Apply, showing its authored texture. |
| `LIMITATIONS.md` | Exactly what does not work yet. |
| `VERIFICATION.md` | What was actually tested, with commands and results. |

## Changelog

- **1.0.1** — custom textures now display on live items after Apply (resource-pack repository
  reload + selection), verified in a real client.
- **1.0.0** — first release.

## Quick start

1. Install NeoForge 21.2.1-beta for Minecraft 1.21.2 and Java 21.
2. Drop `modforgestudio-1.0.1.jar` into `.minecraft/mods/`.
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
wired to the same code paths as the commands. Real 1.21.2/NeoForge clients have been run against a
headless X server with Mesa's software rasterizer: the **Items** section was rendered and
screenshotted in a connected world (`screenshots/item-editor.png`), and 1.0.1 pressed **Apply to
world** on the **Overview** section and watched a live item's texture change in the hotbar
(`screenshots/item-texture-before.png`, `screenshots/item-texture-after-apply.png`). The Texture
(pixel canvas), Code, Projects and Settings sections are still **not** seen on screen. See
`LIMITATIONS.md` before relying on the UI.

## What changed in 1.0.1

**Custom textures now appear on items.** Apply wrote the generated resource pack to
`resourcepacks/modforge_studio`, selected it in `options.txt` and reloaded resources, but the pack
folder is created *after* the game scans its resource-pack directory, so the pack was never in the
repository: it could not be selected, and items kept the placeholder texture shipped in the jar.
Apply now reloads the pack repository first, resolves the pack id, selects it and reloads resources.
Verified in a real client: before Apply the hotbar item is the grey placeholder, after Apply it is
the painted texture, and the log shows the reload with `file/modforge_studio`.
