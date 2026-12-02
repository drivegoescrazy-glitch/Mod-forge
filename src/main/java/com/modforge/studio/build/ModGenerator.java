package com.modforge.studio.build;

import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Json;
import com.modforge.studio.core.Project;
import com.modforge.studio.core.ProjectStore;
import com.modforge.studio.core.TextureOps;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Writes a standalone NeoForge project for a studio project: Gradle files, wrapper, item registry,
 * models, textures and lang entries. Everything it emits is ordinary mod source, not a lock-in
 * format.
 */
public final class ModGenerator {
    private static final String[] WRAPPER_FILES = {
            "gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.properties",
            "gradle/wrapper/gradle-wrapper.jar"
    };

    private ModGenerator() {
    }

    public static Result generate(Project project, Path outputRoot) throws IOException {
        project.migrate();
        String ns = Project.sanitizeNamespace(project.getNamespace());
        String pkg = project.getPackageName() == null || project.getPackageName().isBlank()
                ? "com.example." + ns : project.getPackageName();
        Path dir = outputRoot.resolve(ProjectStore.slug(project.getName()));

        List<String> files = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Path javaRoot = dir.resolve("src/main/java").resolve(pkg.replace('.', '/'));
        Path resRoot = dir.resolve("src/main/resources");
        Path assets = resRoot.resolve("assets").resolve(ns);
        Files.createDirectories(javaRoot);
        Files.createDirectories(assets);

        write(dir.resolve("gradle.properties"), gradleProperties(project, ns), files);
        write(dir.resolve("settings.gradle"), settingsGradle(project), files);
        write(dir.resolve("build.gradle"), buildGradle(project, ns), files);
        copyWrapper(dir, files, warnings);

        String mainClass = pascal(project.getName()) + "Mod";
        write(javaRoot.resolve(mainClass + ".java"), mainClass(project, ns, pkg, mainClass), files);
        write(javaRoot.resolve("ItemRegistry.java"), itemRegistry(project, ns, pkg, warnings), files);
        if (project.getItems().stream().anyMatch(i -> !i.getTooltip().isBlank())) {
            write(javaRoot.resolve("StudioItem.java"), studioItem(pkg), files);
        }

        write(resRoot.resolve("META-INF/neoforge.mods.toml"), modsToml(project, ns), files);
        write(resRoot.resolve("pack.mcmeta"), "{\n  \"pack\": {\n    \"description\": \""
                + escape(project.getName()) + " resources\",\n    \"pack_format\": 42\n  }\n}\n", files);

        Map<String, Object> lang = new LinkedHashMap<>();
        lang.put("itemGroup." + ns, project.getName());
        for (ItemDef item : project.getItems()) {
            lang.put("item." + ns + "." + item.getId(), item.getName());
        }
        write(assets.resolve("lang/en_us.json"), Json.write(lang) + "\n", files);

        for (int i = 0; i < project.getItems().size(); i++) {
            ItemDef item = project.getItems().get(i);
            Map<String, Object> model = new LinkedHashMap<>();
            model.put("parent", "minecraft:item/generated");
            model.put("textures", Map.of("layer0", ns + ":item/" + item.getId()));
            write(assets.resolve("models/item/" + item.getId() + ".json"), Json.write(model) + "\n", files);

            Path png = assets.resolve("textures/item/" + item.getId() + ".png");
            Files.createDirectories(png.getParent());
            Files.write(png, TextureOps.toPng(item.composite()));
            files.add(rel(dir, png));

            if (i >= 80) {
                warnings.add("Item '" + item.getId()
                        + "' is beyond the live-preview pool but is exported normally.");
            }
            if (!item.getScript().isBlank()) {
                Path script = resRoot.resolve("data").resolve(ns).resolve("modforge/scripts")
                        .resolve(item.getId() + ".js");
                write(script, item.getScript() + "\n", files);
                warnings.add("Script for '" + item.getId()
                        + "' is exported as a data file only: Java-side behaviour must be added by hand"
                        + " in the generated mod.");
            }
        }

        write(dir.resolve("README.md"), exportedReadme(project, ns, mainClass), files);
        return new Result(dir, files, warnings);
    }

    private static String gradleProperties(Project project, String ns) {
        return "org.gradle.jvmargs=-Xmx2g\n"
                + "org.gradle.daemon=false\n"
                + "org.gradle.parallel=false\n"
                + "org.gradle.configuration-cache=false\n"
                + "\n"
                + "minecraft_version=1.21.2\n"
                + "minecraft_version_range=[1.21.2,1.22)\n"
                + "neo_version=21.2.1-beta\n"
                + "neo_version_range=[21.2.0-beta,)\n"
                + "\n"
                + "mod_id=" + ns + "\n"
                + "mod_name=" + project.getName() + "\n"
                + "mod_version=" + project.getVersion() + "\n"
                + "mod_group_id=" + project.getPackageName() + "\n"
                + "mod_authors=" + oneLine(project.getAuthor()) + "\n"
                + "mod_description=" + oneLine(project.getDescription()) + "\n";
    }

    private static String settingsGradle(Project project) {
        return "pluginManagement {\n"
                + "    repositories {\n"
                + "        gradlePluginPortal()\n"
                + "        maven { url = 'https://maven.neoforged.net/releases' }\n"
                + "    }\n"
                + "}\n"
                + "\n"
                + "plugins {\n"
                + "    id 'org.gradle.toolchains.foojay-resolver-convention' version '1.0.0'\n"
                + "}\n"
                + "\n"
                + "rootProject.name = '" + project.getName().replace("'", "") + "'\n";
    }

    private static String buildGradle(Project project, String ns) {
        return "plugins {\n"
                + "    id 'java-library'\n"
                + "    id 'net.neoforged.moddev' version '2.0.91'\n"
                + "}\n"
                + "\n"
                + "version = mod_version\n"
                + "group = mod_group_id\n"
                + "\n"
                + "base {\n"
                + "    archivesName = mod_id\n"
                + "}\n"
                + "\n"
                + "java.toolchain.languageVersion = JavaLanguageVersion.of(21)\n"
                + "\n"
                + "neoForge {\n"
                + "    version = project.neo_version\n"
                + "\n"
                + "    runs {\n"
                + "        client {\n"
                + "            client()\n"
                + "        }\n"
                + "        server {\n"
                + "            server()\n"
                + "            programArgument '--nogui'\n"
                + "        }\n"
                + "        configureEach {\n"
                + "            logLevel = org.slf4j.event.Level.INFO\n"
                + "        }\n"
                + "    }\n"
                + "\n"
                + "    mods {\n"
                + "        \"${mod_id}\" {\n"
                + "            sourceSet(sourceSets.main)\n"
                + "        }\n"
                + "    }\n"
                + "}\n"
                + "\n"
                + "tasks.withType(JavaCompile).configureEach {\n"
                + "    options.encoding = 'UTF-8'\n"
                + "}\n"
                + "\n"
                + "jar {\n"
                + "    manifest {\n"
                + "        attributes([\n"
                + "                'Specification-Title'   : mod_id,\n"
                + "                'Specification-Vendor'  : mod_authors,\n"
                + "                'Specification-Version' : '1',\n"
                + "                'Implementation-Title'  : mod_name,\n"
                + "                'Implementation-Version': mod_version,\n"
                + "                'Implementation-Vendor' : mod_authors\n"
                + "        ])\n"
                + "    }\n"
                + "}\n";
    }

    private static void copyWrapper(Path dir, List<String> files, List<String> warnings) {
        for (String name : WRAPPER_FILES) {
            Path target = dir.resolve(name);
            try (InputStream in = ModGenerator.class.getResourceAsStream("/modforge/wrapper/" + name)) {
                if (in == null) {
                    warnings.add("Missing bundled Gradle wrapper file: " + name);
                    continue;
                }
                Files.createDirectories(target.getParent() == null ? dir : target.getParent());
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                if (!name.endsWith(".bat")) {
                    target.toFile().setExecutable(true);
                }
                files.add(rel(dir, target));
            } catch (IOException e) {
                warnings.add("Could not write wrapper file " + name + ": " + e.getMessage());
            }
        }
    }

    private static String mainClass(Project project, String ns, String pkg, String mainClass) {
        StringBuilder creative = new StringBuilder();
        for (ItemDef item : project.getItems()) {
            if (!item.isInCreativeTab()) {
                continue;
            }
            creative.append("            event.accept(new ItemStack(ItemRegistry.")
                    .append(constant(item))
                    .append(".get()), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);\n");
        }
        String imports = "import net.minecraft.world.item.CreativeModeTab;\n"
                + "import net.minecraft.world.item.CreativeModeTabs;\n"
                + "import net.minecraft.world.item.ItemStack;\n";
        return "package " + pkg + ";\n"
                + "\n"
                + "import net.neoforged.bus.api.IEventBus;\n"
                + "import net.neoforged.fml.common.Mod;\n"
                + "import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;\n"
                + imports
                + "\n"
                + "/** Generated by Mod Forge Studio. */\n"
                + "@Mod(" + mainClass + ".MODID)\n"
                + "public final class " + mainClass + " {\n"
                + "    public static final String MODID = \"" + ns + "\";\n"
                + "\n"
                + "    public " + mainClass + "(IEventBus modEventBus) {\n"
                + "        ItemRegistry.register(modEventBus);\n"
                + "        // BuildCreativeModeTabContentsEvent is a mod-bus event, not a game-bus event.\n"
                + "        modEventBus.addListener(" + mainClass + "::addCreative);\n"
                + "    }\n"
                + "\n"
                + "    private static void addCreative(BuildCreativeModeTabContentsEvent event) {\n"
                + "        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {\n"
                + creative
                + "        }\n"
                + "    }\n"
                + "}\n";
    }

    private static String itemRegistry(Project project, String ns, String pkg, List<String> warnings) {
        StringBuilder fields = new StringBuilder();
        for (ItemDef item : project.getItems()) {
            String prop = "new Item.Properties().stacksTo(" + item.getMaxStack()
                    + ").rarity(Rarity." + item.getRarity() + ")";
            fields.append("    public static final DeferredItem<Item> ")
                    .append(constant(item)).append(" =\n");
            if (item.getTooltip().isBlank()) {
                fields.append("            ITEMS.registerSimpleItem(\"").append(item.getId())
                        .append("\", ").append(prop).append(");\n");
            } else {
                fields.append("            ITEMS.registerItem(\"").append(item.getId())
                        .append("\", properties -> new StudioItem(properties")
                        .append(tooltipArgs(item)).append("), ").append(prop).append(");\n");
            }
        }
        return "package " + pkg + ";\n"
                + "\n"
                + "import net.minecraft.world.item.Item;\n"
                + "import net.minecraft.world.item.Rarity;\n"
                + "import net.neoforged.bus.api.IEventBus;\n"
                + "import net.neoforged.neoforge.registries.DeferredItem;\n"
                + "import net.neoforged.neoforge.registries.DeferredRegister;\n"
                + "\n"
                + "/** Generated by Mod Forge Studio: every authored item as a real registered item. */\n"
                + "public final class ItemRegistry {\n"
                + "    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(\""
                + ns + "\");\n"
                + "\n"
                + fields
                + "\n"
                + "    private ItemRegistry() {\n"
                + "    }\n"
                + "\n"
                + "    public static void register(IEventBus bus) {\n"
                + "        ITEMS.register(bus);\n"
                + "    }\n"
                + "}\n";
    }

    private static String tooltipArgs(ItemDef item) {
        StringBuilder sb = new StringBuilder();
        for (String line : item.getTooltip().split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            sb.append(", \"").append(escape(line)).append('"');
        }
        return sb.toString();
    }

    private static String studioItem(String pkg) {
        return "package " + pkg + ";\n"
                + "\n"
                + "import net.minecraft.ChatFormatting;\n"
                + "import net.minecraft.network.chat.Component;\n"
                + "import net.minecraft.world.item.Item;\n"
                + "import net.minecraft.world.item.ItemStack;\n"
                + "import net.minecraft.world.item.TooltipFlag;\n"
                + "\n"
                + "import java.util.List;\n"
                + "\n"
                + "/** Item with fixed tooltip lines, generated by Mod Forge Studio. */\n"
                + "public class StudioItem extends Item {\n"
                + "    private final List<String> tooltip;\n"
                + "\n"
                + "    public StudioItem(Properties properties, String... tooltip) {\n"
                + "        super(properties);\n"
                + "        this.tooltip = List.of(tooltip);\n"
                + "    }\n"
                + "\n"
                + "    @Override\n"
                + "    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,\n"
                + "            TooltipFlag flag) {\n"
                + "        for (String line : tooltip) {\n"
                + "            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));\n"
                + "        }\n"
                + "    }\n"
                + "}\n";
    }

    private static String modsToml(Project project, String ns) {
        return "modLoader = \"javafml\"\n"
                + "loaderVersion = \"[4,)\"\n"
                + "license = \"MIT\"\n"
                + "\n"
                + "[[mods]]\n"
                + "modId = \"" + ns + "\"\n"
                + "version = \"${file.jarVersion}\"\n"
                + "displayName = \"" + escape(project.getName()) + "\"\n"
                + "authors = \"" + escape(project.getAuthor()) + "\"\n"
                + "description = '''" + escape(project.getDescription()) + "'''\n"
                + "\n"
                + "[[dependencies." + ns + "]]\n"
                + "modId = \"neoforge\"\n"
                + "type = \"required\"\n"
                + "versionRange = \"[21.2.0-beta,)\"\n"
                + "ordering = \"NONE\"\n"
                + "side = \"BOTH\"\n"
                + "\n"
                + "[[dependencies." + ns + "]]\n"
                + "modId = \"minecraft\"\n"
                + "type = \"required\"\n"
                + "versionRange = \"[1.21.2,1.22)\"\n"
                + "ordering = \"NONE\"\n"
                + "side = \"BOTH\"\n";
    }

    private static String exportedReadme(Project project, String ns, String mainClass) {
        return "# " + project.getName() + "\n"
                + "\n"
                + "Standalone NeoForge mod generated by **Mod Forge Studio**.\n"
                + "\n"
                + "- Minecraft 1.21.2\n"
                + "- NeoForge 21.2.1-beta\n"
                + "- Java 21\n"
                + "\n"
                + "## Build\n"
                + "\n"
                + "```bash\n"
                + "./gradlew build          # Linux / macOS\n"
                + "gradlew.bat build        # Windows\n"
                + "```\n"
                + "\n"
                + "The finished mod jar appears in `build/libs/" + ns + "-"
                + project.getVersion() + ".jar`.\n"
                + "\n"
                + "## Install\n"
                + "\n"
                + "1. Install NeoForge 21.2.1-beta for Minecraft 1.21.2.\n"
                + "2. Copy the jar from `build/libs/` into your `mods/` folder.\n"
                + "3. Launch the game. The items are in the Tools & Utilities creative tab.\n"
                + "\n"
                + "## What is inside\n"
                + "\n"
                + "- " + project.getItems().size()
                + " item(s), each with a texture under `src/main/resources/assets/" + ns
                + "/textures/item/`.\n"
                + "- Main class: `" + mainClass + "`\n"
                + "- Item registration: `ItemRegistry`\n"
                + "\n"
                + "Item definitions stay yours to edit; this is a normal mod project, not a locked export.\n"
                + "\n"
                + "## Note on scripts\n"
                + "\n"
                + "Mod Forge Studio item scripts are written for the studio runtime. They are copied into\n"
                + "`src/main/resources/data/" + ns + "/modforge/scripts/` for reference only and are **not**\n"
                + "executed by this generated mod. Re-implement any scripted behaviour in Java here if\n"
                + "you want it in the standalone jar.\n";
    }

    private static void write(Path path, String content, List<String> files) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, content, StandardCharsets.UTF_8);
        files.add(path.getFileName().toString());
    }

    private static String rel(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    private static String constant(ItemDef item) {
        String id = item.getId().toUpperCase(Locale.ROOT);
        return id.isEmpty() || !Character.isLetter(id.charAt(0)) ? "ITEM_" + id : id;
    }

    private static String pascal(String name) {
        StringBuilder sb = new StringBuilder();
        for (String part : name.split("[^A-Za-z0-9]+")) {
            if (part.isEmpty()) {
                continue;
            }
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        String out = sb.toString();
        if (out.isEmpty() || !Character.isJavaIdentifierStart(out.charAt(0))) {
            out = "Studio" + out;
        }
        return out;
    }

    private static String oneLine(String value) {
        return value == null ? "" : value.replace("\n", " ").replace("\r", " ").trim();
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** What an export wrote, for the Build screen and the command report. */
    public record Result(Path directory, List<String> files, List<String> warnings) {
    }
}
