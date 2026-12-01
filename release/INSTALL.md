# Installation

## Requirements

| Component | Version |
| --- | --- |
| Minecraft | 1.21.2 |
| NeoForge | 21.2.1-beta (21.2.x only) |
| Java | 21 (Temurin, Microsoft OpenJDK or similar) |
| RAM | 2 GB minimum for the game; 3 GB recommended |

## Install the mod

1. Install Minecraft 1.21.2 through the official launcher.
2. Download the **NeoForge 21.2.1-beta** installer for 1.21.2 from `https://neoforged.net/` and run it.
3. Open your Minecraft folder (`%appdata%\.minecraft` on Windows, `~/.minecraft` on macOS/Linux).
4. Create the `mods` folder if it does not exist and copy `modforgestudio-1.0.0.jar` into it.
5. Start the NeoForge profile. The main menu should show *Mod Forge Studio* in the mod list.

## First run

Press **M** in-game (or while sitting in a world) to open the studio. The first launch creates a
starter project with one item (`ruby`) so the interface is never empty.

If **M** conflicts with another mod, rebind *Open Mod Forge Studio* under
`Options → Controls → Key Binds → Mod Forge Studio`.

## Where things are stored

| Folder | Contents |
| --- | --- |
| `config/modforgestudio/projects/<name>/project.json` | Projects, with `project.json.bak` backup |
| `config/modforgestudio/projects/last-opened.txt` | Last opened project |
| `config/modforgestudio/exports/<name>/` | Generated standalone mod projects |
| `config/modforgestudio/server/` | Server-side copy of applied projects |
| `resourcepacks/modforge_studio/` | Generated textures (auto-enabled on first apply) |

The **Projects → Reveal projects folder** button opens that directory in your file manager.

## Applying items to a world

1. Open the studio (M) → **Items** → select or create an item.
2. **Texture** → paint, or **Import** a 16×16 PNG from a path.
3. **Overview → Apply to world**.
   This saves the project, writes the textures into `resourcepacks/modforge_studio/`, enables the
   pack, triggers a resource reload, and sends the project to the server.
4. The items appear in the **Mod Forge Studio** creative tab, and `/modforge give <item>` works.

On a dedicated server, apply server-side with `/modforge apply <project>` (the project must exist in
that server's `config/modforgestudio/projects/`), or copy a project there first.

## Exports

**Overview → Export mod** writes a complete NeoForge project to
`config/modforgestudio/exports/<name>/`. **Build → Build jar** runs that project's Gradle wrapper in
a **separate OS process**, so the game stays responsive. The finished jar lands in
`<export>/build/libs/<namespace>-<version>.jar`.

The first export build downloads the Gradle distribution and NeoForge artifacts, so it needs an
internet connection and several minutes; later builds reuse the Gradle cache and take seconds.

## Uninstalling

Remove the jar from `mods/`. Projects and exports stay in `config/modforgestudio/` and the generated
resource pack stays in `resourcepacks/modforge_studio/`; delete those folders to remove all data.
