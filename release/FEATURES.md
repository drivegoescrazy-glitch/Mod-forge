# How Mod Forge Studio works

## The shell

One screen (`StudioScreen`) with a left rail: **Overview, Items, Texture, Code, Build, Projects,
Settings**. Beginner mode hides registry ids, tooltips and layer controls; Advanced mode shows them.
Esc saves and closes, and the project autosaves every 60 seconds while dirty.

The whole interface is built from flat dark panels (`Theme`, `StudioButton`, `PixelCanvas`), not the
vanilla inventory style.

## Item Forge

Each item is a `core.ItemDef` record-like object: registry id, display name, max stack (1–64),
rarity (COMMON/UNCOMMON/RARE/EPIC), tooltip lines, creative-tab visibility, layers, and an optional
script.

**Why a pool exists.** Minecraft freezes its item registry at startup; a mod cannot add items later.
Mod Forge Studio therefore registers **80 generic item slots** at startup
(`modforgestudio:dynamic_0` … `dynamic_79`), each with its own model and placeholder texture. A
project's item *n* uses slot *n*. The slot supplies the model, while the stack itself carries the
authored identity:

- `modforgestudio:item_id` — custom data component holding the project item id
- `minecraft:custom_name`, `minecraft:rarity`, `minecraft:max_stack_size`, `minecraft:lore`
- `minecraft:item_model` pointing at the slot model

So an authored item is a real `ItemStack` with its own name, rarity, stack size and tooltip, without
any post-startup registration.

## Texture Forge

A 16×16 editor over RGBA int arrays with layers:

- Tools: pencil, eraser, fill (scanline flood), line (Bresenham), rectangle, colour picker
- 16-swatch palette, per-layer visibility and opacity, add/duplicate/delete layer, undo stroke
- PNG import (any square image, nearest-neighbour resampled to 16×16) and export, by file path
- A live composite preview and a checkerboard canvas

Rendering to the world uses the standard resource-pack pipeline: **Apply** writes
`resourcepacks/modforge_studio/assets/modforgestudio/textures/item/dynamic_<slot>.png` plus a
`pack.mcmeta`, enables the pack in `options.resourcePacks`, and calls
`Minecraft.reloadResourcePacks()`. Unused slot textures are deleted so stale art never lingers.

No AI generation and no external service is involved anywhere in this path.

## Live apply

`Overview → Apply to world` does four things:

1. Saves the project (atomic write, previous version kept as `.bak`).
2. Writes the texture resource pack and reloads resources.
3. Sends `modforgestudio:apply_project` (the full project JSON) to the server.
4. The server stores it under `config/modforgestudio/server/`, makes it the active project, and the
   creative tab + `/modforge give` immediately build stacks from it.

Item behaviour runs **server-authoritatively**: `DynamicItem.use` looks the item up in the
server-side project and executes its script there.

## Code Studio

Two panels:

- **JavaScript** — one script per item, stored in the project. The engine is Mozilla Rhino in
  interpreted mode with a class shutter that denies every Java class, `Packages`/`java`/`javax`/`org`/
  `com` removed from the scope, a maximum interpreter depth, and a **400 ms wall-clock budget**
  enforced by an instruction observer. Scripts get `log()`, `player`, `level`, `stack`, `api`
  (`message`, `give`, `heal`, `health`, `playerName`, `itemId`, `itemName`). They run on the server
  thread when a player right-clicks the item.
- **Java** — "Preview Java" runs the real generator and shows the resulting `ItemRegistry.java`.
  Java is **exported and compiled by Gradle**, never executed inside the running game. That boundary
  is deliberate: unrestricted Java in a live game can corrupt a world.

## Build

**Export mod** turns the project into a complete NeoForge project:

```
build.gradle, settings.gradle, gradle.properties, gradlew, gradlew.bat, gradle/wrapper/*
README.md, src/main/java/<pkg>/*.java, src/main/resources/{META-INF,assets}/...
```

Generated Java: a `@Mod` entry class, an `ItemRegistry` with `DeferredRegister.Items`, one
registered item per authored item (properties: stack size, rarity), an optional `StudioItem` for
tooltips, lang entries, item models and the composited texture PNGs.

**Build jar** runs that project's `gradlew build` through `ProcessBuilder` on a background thread and
streams the log into the Build screen. The game thread only reads job state, so a long Gradle build
never blocks rendering or the server tick.

## Projects

Every project lives in its own folder with an atomic `project.json`, a `.bak` from the previous save
and `last-opened.txt`. Opening a project that fails to parse quarantines the damaged file as
`project.json.corrupt-<epoch>` and restores the previous good save instead of losing work.

## Server commands

`/modforge` provides the headless surface used for verification: `list`, `paths`, `demo`, `apply`,
`give`, `script`, `scriptfile`, `export`, `build`. See `README.md` for the list.
