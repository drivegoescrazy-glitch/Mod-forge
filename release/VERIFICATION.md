# Verification log

Environment: headless Linux container, Temurin JDK 21.0.13, Gradle 8.10.2, no display/GPU.
Every result below is a real command output from this build, not an expectation.

## 1. Compile and package

```
$ ./gradlew build
BUILD SUCCESSFUL
$ ls -l build/libs
-rw-r--r-- 1 ... 1605294 modforgestudio-1.0.0.jar
$ unzip -l build/libs/modforgestudio-1.0.0.jar | grep -c org/mozilla/javascript
559
```

The scripting runtime is shaded into the mod jar; the jar also contains 80 item models, 80 textures,
lang entries and the bundled Gradle wrapper used by exports.

## 2. Mod loads in a real Minecraft 1.21.2 / NeoForge 21.2.1-beta server

`./gradlew runServer` (EULA accepted):

```
[Server thread/INFO] [minecraft/DedicatedServer]: Done (1.672s)! For help, type "help"
[Server thread/INFO] [co.mo.st.ModForgeStudio]: Mod Forge Studio server ready; active project: (none)
```

No mod loading errors. Commands were driven through RCON, because Gradle does not forward console
stdin to the launched JVM.

## 3. Project creation, apply and slots

```
> /modforge demo
Demo project 'Demo Forge' saved to .../run/config/modforgestudio/projects/demo_forge/project.json
and applied: 3 item(s) live.

> /modforge list
Project 'Demo Forge' (demo_forge), namespace demoforge, 3 item(s):
  'ruby' -> dynamic_0 (Ruby, RARE, stack 64)
  'emerald_blade' -> dynamic_1 (Emerald Blade, EPIC, stack 1)
  'gold_coin' -> dynamic_2 (Gold Coin, UNCOMMON, stack 16)
Studio projects on disk: demo_forge
```

## 4. Item component round trip (server parsed a real stack)

```
> /execute run summon minecraft:item 0 100 0 {Item:{id:"modforgestudio:dynamic_0",
  count:1,components:{"modforgestudio:item_id":"ruby"}}}
Summoned new Forge Slot 1
```

The custom data component, its codec and network codec are accepted by a live server.

## 5. Script sandbox

```
> /modforge script var t=0; for (var i=1;i<=6;i++) t+=i; log('sum=' + t); t*2;
[out] sum=21
[out] => 42
Script finished in 1 ms.

> /modforge script try { Java.type('java.lang.Runtime'); 'ESCAPED' } catch (e) { 'blocked: ' + e }
[out] => blocked: ReferenceError: "Java" is not defined.

> /modforge script typeof this.java + ' / ' + typeof Packages
[out] => undefined / undefined

> /modforge script while(true){}
[error] Script stopped after 400 ms: the 400 ms budget was exceeded.
```

Real JavaScript evaluation, no Java escape hatch, enforced time budget.

## 6. Standalone export

```
> /modforge export Demo Forge
Generated 21 file(s) in .../config/modforgestudio/exports/demo_forge
[warning] Script for 'ruby' is exported as a data file only...
```

Generated `ItemRegistry.java` (excerpt):

```java
public static final DeferredItem<Item> RUBY =
        ITEMS.registerItem("ruby", properties -> new StudioItem(properties,
            "A red gem extracted from the demo."), new Item.Properties().stacksTo(64).rarity(Rarity.RARE));
public static final DeferredItem<Item> GOLD_COIN =
        ITEMS.registerSimpleItem("gold_coin", new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
```

Building the generated project with its own wrapper, in a separate process:

```
$ cd .../exports/demo_forge && ./gradlew build
BUILD SUCCESSFUL in 7s
$ ls build/libs
demoforge-1.0.0.jar        (8388 bytes)
$ unzip -l build/libs/demoforge-1.0.0.jar
  com/example/demoforge/DemoForgeMod.class
  com/example/demoforge/ItemRegistry.class
  com/example/demoforge/StudioItem.class
  assets/demoforge/textures/item/{ruby,emerald_blade,gold_coin}.png
  assets/demoforge/models/item/*.json
  assets/demoforge/lang/en_us.json
```

## 7. The exported mod actually loads and registers its items

The built jar was copied into a dev server's `mods/` folder and the server restarted:

```
Demo Forge 1.0.0 (demoforge)
[Server thread/INFO]: Done (1.672s)!
> /execute run summon minecraft:item 5 100 5 {Item:{id:"demoforge:emerald_blade",count:1}}
Summoned new Emerald Blade
> /execute run summon minecraft:item 6 100 5 {Item:{id:"demoforge:gold_coin",count:3}}
Summoned new Gold Coin
```

Two bugs were found and fixed by this test, which is why it was run:

1. `BuildCreativeModeTabContentsEvent` was registered on the game bus; it is a mod-bus event and
   crashed mod loading.
2. Tooltip items used `DeferredRegister.register`, which does not set the item id on
   `Item.Properties`; 1.21 requires it, so item construction threw `NullPointerException: Item id not
   set`. The generator now emits `registerItem(...)`.

The same fix was needed once in the mod's own 80-slot pool.

## 8. Core engine smoke test (plain JVM, 16 assertions)

```
PASS png round trip preserves pixels
PASS png has signature
PASS composite keeps base shape
PASS invisible layer ignored
PASS project file written
PASS backup written
PASS corrupt file recovered from backup
PASS corrupt file quarantined
PASS generator wrote build.gradle
PASS generator wrote gradle wrapper
PASS generator wrote mods.toml
PASS generator wrote item class
PASS generator wrote texture png
PASS generator wrote lang file
PASS id normalised
PASS unique ids
ALL CHECKS PASSED
```

This covers PNG encode/decode fidelity, layer compositing, project persistence, the `.bak` backup,
corruption quarantine and recovery, generator output and id normalisation.

## 9. The GUI, rendered by a real client

No display or GPU exists here, so `runClient` was run against a userspace X server: Xvfb (from the
Ubuntu packages, unpacked into the workspace, `xkbcomp` and the XKB data bind-mounted into the
namespaces of the server process) plus Mesa 25.2.8 with `LIBGL_ALWAYS_SOFTWARE=1` and the
`llvmpipe` driver. `glxinfo` reports **OpenGL 4.5 core, Mesa llvmpipe (LLVM 20.1.2)**, which is above
the 3.2 core profile the game requires.

The client used `--username ShotDev --quickPlayMultiplayer 127.0.0.1:25565 --width 1280
--height 800` and joined the same dedicated server used for the tests above (offline mode, so no
Mojang session):

```
[Render thread/INFO] [minecraft/TextureAtlas]: Created: 1024x512x0 minecraft:textures/atlas/gui.png-atlas
[Render thread/ERROR] [minecraft/SoundEngine]: Error starting SoundSystem. Turning off sounds & music
[Render thread/INFO] [minecraft/ConnectScreen]: Connecting to 127.0.0.1, 25565
[Server thread/INFO] [minecraft/PlayerList]: ShotDev[/127.0.0.1:54794] logged in with entity id 9
[Server thread/INFO] [minecraft/MinecraftServer]: ShotDev joined the game
```

(the sound error is expected without an audio device and does not affect rendering)

Pressing the studio key in the world opened `StudioScreen` on the Items section, which was
captured from the window itself (`xwd`), not drawn by anything else:

```
input:  xdotool key --clearmodifiers m
capture: xwd -id <minecraft window> | xwdtopnm | pnmtopng > screenshots/item-editor.png
```

The capture shows the section rail, the item list (`0 ruby`, `1 emerald_blade`, `2 gold_coin`), the
form (display name `Ruby`, max stack `64`, `Rarity: RARE`, `Creative tab: shown`), the texture
preview of the selected item and the `Ready` status bar. This is the image committed to the
repository at `docs/screenshots/item-editor.png`.

Rendering it found a real layout bug: the `live slot: dynamic_0 | layers: 1` line was drawn at
`y + 4`, directly on top of the `Display name` label at `y + 6`, garbling both strings. It is now
drawn on the section heading row, and the re-captured screenshot shows both lines cleanly. The
window was 1280×800 with `guiScale: 2`; at the automatic scale for that resolution (3) the form
extends past the right edge, which is recorded in `LIMITATIONS.md`.

## Not tested

- **Every other GUI section.** Overview, Texture, Code, Build, Projects and Settings, the pixel
  canvas, other GUI scales and the in-client resource reload were not observed. See
  `LIMITATIONS.md`.
- **Giving items to a player** (`/modforge give`): there was no connected player. The stack factory
  it uses is the same one exercised by the summon test above.
- **The Build screen's live log**: the out-of-process Gradle runner was exercised from the command
  line and by `/modforge build`'s job plumbing, but its scrolling panel was never rendered.
