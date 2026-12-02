# Known limitations

These are real gaps, not polish items.

## Only partly seen on screen

The build was produced without a display or GPU. A real client was later run in a headless X
server with Mesa's software rasterizer (`llvmpipe`), which is enough to render and screenshot the
GUI but is not a normal graphics stack. What that covered and what it did not:

- **Seen:** the Items section, rendered in-game by pressing the studio key (M) in a connected
  world, at 1280×800 with GUI scale 2. The capture is in `screenshots/item-editor.png`. Two layout
  defects showed up this way — the “Display name” label collided with the “live slot: … | layers: …”
  line, and the form overflowed the window at GUI scale 3 (the auto scale chosen at 1280×800) — the
  first is fixed in this build, the second is worked around by using scale 2 or a larger window.
- **Seen (1.0.1):** the Overview section (project fields, the Save/Apply/Export/Open buttons) and
  the Build section (the buttons, paths, build state and log panel). Apply was pressed for real and
  the item texture in the hotbar changed from the jar's placeholder to the authored image
  (`screenshots/item-texture-before.png` before, `screenshots/item-texture-after-apply.png` after).
- **Not seen:** the Texture (pixel canvas), Code, Projects and Settings sections, brush behaviour,
  GUI scale 1/4/auto layouts, and the Export/Build buttons being pressed on screen (the export and
  Gradle build behind them were driven from the console instead). Everything compiles and every
  control calls the same model methods that were verified from the console, but a rendering or
  layout bug in those places remains possible.
- The client-side apply path (resource-pack write, repository reload, selection, reload of
  resources) is exercised in a real client as described above. It has not been tried with a second
  client connected, and it still only affects the machine that pressed Apply.

## Live items are limited to 80 per applied project

Minecraft's registry is frozen at startup, so the mod pre-registers 80 slots. Items in slots 0–79
become live items; items beyond 80 are still exported normally but have no live preview. The
creative tab and `/modforge give` only know applied items.

## Live apply is client-driven

The client sends its project to the server. On a **dedicated server** there is no client studio, so
the server must already have the project (`/modforge apply <name>`, or copy
`config/modforgestudio/projects/` first). Textures are per-client: a texture you paint is applied on
your machine, and other players get the textures only if they generate the same resource pack (in
practice: single-player and LAN use).

## Item slots are shared, not individual registry entries

Two authored items cannot share a slot; deleting an item shifts the slot numbers of the items after
it, so already-given stacks keep their old model. Names, rarity and tooltips travel with the stack,
so only the texture model can go stale.

## Scripts

- JavaScript only. There is no live Java execution by design.
- A script gets 400 ms per run; heavier work is cut off with an explanatory error.
- The sandbox denies Java classes entirely. There is no file, network or reflection access, and no
  event hooks other than right-click use.
- Exported mods do **not** execute scripts. Scripts are copied into the generated project under
  `data/<namespace>/modforge/scripts/` for reference, and the generated README says so; scripted
  behaviour has to be re-implemented in Java for the standalone jar.

## Export and build

- The generated project targets NeoForge 21.2.1-beta / Minecraft 1.21.2 only.
- The first Gradle build needs internet access (Gradle distribution + NeoForge artifacts).
- Generated items are plain items: no blocks, armour, tools, recipes, advancements or loot tables.
- Building requires a `JAVA_HOME`/`java` that Gradle can find; the build log reports the failure if
  not.

## Texture editing specifics

- Fixed 16×16 canvas; imported PNGs are nearest-neighbour resampled.
- No animation frames, no `.mcmeta` animation files.
- Opacity is per layer; individual pixels are fully opaque or fully transparent.
- Undo covers the last stroke only, and layers do not have per-layer undo.

## Not implemented

- Multiplayer collaboration, project import/export as a single file, version control integration,
  custom block/entity/recipe editors, and any AI generation (deliberately excluded).
