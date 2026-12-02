# Building from source

The project targets **Minecraft 1.21.2 / NeoForge 21.2.1-beta / Java 21** using
[ModDevGradle](https://github.com/neoforged/ModDevGradle) 2.0.91 and Gradle 8.10.2.

## Requirements

- JDK 21 (`JAVA_HOME` must point at it)
- Internet access on the first build (NeoForge and Mojang artifacts)
- Gradle 8.10.2 or the bundled wrapper (`./gradlew`)

## Build

```bash
cd source
./gradlew build           # Linux / macOS
gradlew.bat build         # Windows
```

The jar is written to `source/build/libs/modforgestudio-1.0.1.jar`.

The build shades the Mozilla Rhino scripting runtime into the jar (`org.mozilla:rhino:1.7.15`), so the
released mod has no extra mod dependencies.

## Run a development client / server

```bash
./gradlew runClient
./gradlew runServer
```

`runServer` writes a test world to `source/run/`. Accept the EULA once by writing `eula=true` to
`source/run/eula.txt`.

The dev runs get Rhino through each run's `additionalRuntimeClasspath` configuration, because
ModDevGradle builds run classpaths separately from the compile classpath. Without that line,
`/modforge script` would fail at runtime with `NoClassDefFoundError: org/mozilla/javascript/ContextFactory`.

## Layout

```
src/main/java/com/modforge/studio/
  ModForgeStudio.java     mod entry: registries, creative tab, payloads, events
  core/                   Minecraft-independent model, JSON, texture engine, project store
  items/                  data component, 80-slot item pool, stack factory, dynamic item
  script/                 Rhino sandbox and the ScriptApi capability object
  net/                    client → server apply payload
  server/                 server-side project registry and /modforge commands
  build/                  standalone project generator and out-of-process Gradle runner
  client/                 client state (autosave, apply, export) and the studio screen
  client/ui/              dark theme, buttons, pixel canvas
src/main/resources/
  META-INF/neoforge.mods.toml, pack.mcmeta
  assets/modforgestudio/  80 item models, 80 placeholder textures, lang
  modforge/wrapper/       Gradle wrapper copied into every exported project
```

## Notes

- `gradle.properties` pins `org.gradle.jvmargs=-Xmx1400m` for this project; raise it if your machine
  allows, the NeoForge decompile step is the memory-hungry part of the first build.
- Configuration cache is disabled on purpose: ModDevGradle's run tasks and the shaded jar task do not
  support it in this setup.
