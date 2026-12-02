package com.modforge.studio.client;

import com.modforge.studio.ModForgeStudio;
import com.modforge.studio.build.GradleBuilder;
import com.modforge.studio.build.ModGenerator;
import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Json;
import com.modforge.studio.core.Project;
import com.modforge.studio.core.ProjectStore;
import com.modforge.studio.core.StudioPaths;
import com.modforge.studio.core.TextureOps;
import com.modforge.studio.items.ModItems;
import com.modforge.studio.net.ApplyProjectPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything the in-game studio remembers between screens: the open project, the selection,
 * autosave, live application and the export/build jobs.
 */
public final class ClientStudio {
    private static Project project;
    private static ItemDef selected;
    private static boolean dirty;
    private static boolean beginnerMode = true;
    private static String status = "Ready";
    private static ModGenerator.Result lastExport;
    private static Path lastExportDirectory;

    private ClientStudio() {
    }

    // ------------------------------------------------------------------ state

    public static Project project() {
        if (project == null) {
            loadInitial();
        }
        return project;
    }

    public static void setProject(Project next) {
        project = next;
        selected = project.getItems().isEmpty() ? null : project.getItems().get(0);
        dirty = true;
    }

    public static ItemDef selected() {
        Project p = project();
        if (selected == null && !p.getItems().isEmpty()) {
            selected = p.getItems().get(0);
        } else if (selected != null && !p.getItems().contains(selected)) {
            selected = p.getItems().isEmpty() ? null : p.getItems().get(0);
        }
        return selected;
    }

    public static void select(ItemDef item) {
        selected = item;
    }

    public static int selectedSlot() {
        Project p = project();
        ItemDef def = selected();
        return def == null ? 0 : Math.max(0, p.slotOf(def));
    }

    public static boolean isDirty() {
        return dirty;
    }

    public static void markDirty() {
        dirty = true;
    }

    public static boolean beginnerMode() {
        return beginnerMode;
    }

    public static void setBeginnerMode(boolean value) {
        beginnerMode = value;
    }

    public static String status() {
        return status;
    }

    public static void setStatus(String message) {
        status = message;
    }

    public static ModGenerator.Result lastExport() {
        return lastExport;
    }

    public static Path lastExportDirectory() {
        return lastExportDirectory;
    }

    public static ProjectStore store() {
        return StudioPaths.store();
    }

    // ------------------------------------------------------------------ persistence

    private static void loadInitial() {
        ProjectStore store = store();
        String last = store.readLastOpened();
        Project loaded = null;
        if (last != null) {
            try {
                loaded = store.load(last);
            } catch (Exception e) {
                status = "Could not open '" + last + "': " + e.getMessage();
                ModForgeStudio.LOG.warn("Failed to open last project", e);
            }
        }
        if (loaded == null) {
            try {
                List<String> names = store.list();
                if (!names.isEmpty()) {
                    loaded = store.load(names.get(0));
                }
            } catch (Exception e) {
                ModForgeStudio.LOG.warn("Failed to scan stored projects", e);
            }
        }
        if (loaded == null) {
            loaded = Project.starter();
            try {
                store.save(loaded);
                store.writeLastOpened(loaded.getName());
            } catch (IOException e) {
                status = "Could not create starter project: " + e.getMessage();
            }
        }
        project = loaded;
        selected = loaded.getItems().isEmpty() ? null : loaded.getItems().get(0);
        dirty = false;
    }

    public static void open(String name) {
        try {
            Project loaded = store().load(name);
            if (loaded == null) {
                status = "No project named '" + name + "'";
                return;
            }
            setProject(loaded);
            dirty = false;
            store().writeLastOpened(loaded.getName());
            status = "Opened '" + loaded.getName() + "'";
        } catch (Exception e) {
            status = "Open failed: " + e.getMessage();
        }
    }

    public static void newProject(String name) {
        try {
            Project created = store().create(name);
            setProject(created);
            dirty = false;
            store().writeLastOpened(created.getName());
            status = "Created '" + created.getName() + "'";
        } catch (Exception e) {
            status = "Create failed: " + e.getMessage();
        }
    }

    public static void deleteProject(String name) {
        try {
            store().delete(name);
            if (project != null && project.getName().equalsIgnoreCase(name)) {
                project = null;
                selected = null;
            }
            status = "Deleted '" + name + "'";
        } catch (Exception e) {
            status = "Delete failed: " + e.getMessage();
        }
    }

    /** Autosave entry point, called once a minute while a project is open and dirty. */
    public static void save() {
        if (project == null) {
            return;
        }
        try {
            store().save(project);
            store().writeLastOpened(project.getName());
            dirty = false;
            status = "Saved '" + project.getName() + "'";
        } catch (Exception e) {
            status = "Save failed: " + e.getMessage();
            ModForgeStudio.LOG.error("Save failed", e);
        }
    }

    // ------------------------------------------------------------------ live apply

    /**
     * Writes the project's textures into a generated resource pack, enables it, reloads resources and
     * tells the server which project is live. This is the whole live-apply path.
     */
    public static String applyToWorld() {
        Minecraft mc = Minecraft.getInstance();
        Project p = project();
        try {
            store().save(p);
            dirty = false;
        } catch (Exception e) {
            return "Apply failed while saving: " + e.getMessage();
        }

        try {
            writeResourcePack(p);
        } catch (Exception e) {
            return "Apply failed while writing textures: " + e.getMessage();
        }

        String packId = enableResourcePack(mc);
        if (packId == null) {
            return "Wrote textures to " + StudioPaths.resourcePack()
                    + " but the game did not list that pack; restart the game and press Apply again";
        }

        if (mc.getConnection() != null) {
            PacketDistributor.sendToServer(new ApplyProjectPayload(Json.write(p)));
        }
        int applied = Math.min(p.getItems().size(), ModItems.POOL_SIZE);
        status = "Applied " + applied + " item(s); pack " + packId + " active";
        return status;
    }

    /**
     * Makes the generated pack active. The pack folder is written while the game runs, so the pack
     * repository has to be reloaded before it knows the folder exists; without that the pack is
     * never listed, never selected, and item textures keep showing whatever the jar shipped.
     *
     * @return the pack id that is now selected, or {@code null} if the repository cannot see it
     */
    private static String enableResourcePack(Minecraft mc) {
        PackRepository repository = mc.getResourcePackRepository();
        repository.reload();

        String packId = findPackId(repository);
        if (packId == null) {
            ModForgeStudio.LOG.warn("Generated resource pack at {} is not in the pack repository; available: {}",
                    StudioPaths.resourcePack(), repository.getAvailableIds());
            return null;
        }

        List<String> selected = new ArrayList<>(repository.getSelectedIds());
        if (!selected.contains(packId)) {
            selected.add(packId);
            repository.setSelected(selected);
        }
        // Persists the selection to options.txt and reloads resources when the selection changed.
        mc.options.updateResourcePacks(repository);
        mc.reloadResourcePacks();
        return packId;
    }

    private static String findPackId(PackRepository repository) {
        String expected = "file/" + StudioPaths.resourcePack().getFileName();
        String suffix = "/" + StudioPaths.resourcePack().getFileName();
        String fallback = null;
        for (String id : repository.getAvailableIds()) {
            if (id.equals(expected)) {
                return id;
            }
            if (fallback == null && id.endsWith(suffix)) {
                fallback = id;
            }
        }
        return fallback;
    }

    /** Writes pack.mcmeta and one texture per item; unused slot textures are removed. */
    public static void writeResourcePack(Project p) throws IOException {
        Path root = StudioPaths.resourcePack();
        Files.createDirectories(root);
        String meta = "{\n  \"pack\": {\n    \"pack_format\": 42,\n    \"description\": \""
                + Project.sanitizeNamespace(p.getNamespace()) + " textures generated by Mod Forge Studio\"\n  }\n}\n";
        Files.writeString(root.resolve("pack.mcmeta"), meta);

        Path textures = StudioPaths.textures();
        Files.createDirectories(textures);

        int count = Math.min(p.getItems().size(), ModItems.POOL_SIZE);
        for (int i = 0; i < count; i++) {
            ItemDef def = p.getItems().get(i);
            Files.write(textures.resolve("dynamic_" + i + ".png"), def.texturePng());
        }
        try (var stream = Files.list(textures)) {
            for (Path file : stream.toList()) {
                String name = file.getFileName().toString();
                if (name.startsWith("dynamic_") && name.endsWith(".png")) {
                    int index = Integer.parseInt(name.substring("dynamic_".length(), name.length() - 4));
                    if (index >= count) {
                        Files.deleteIfExists(file);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ textures on disk

    public static String importPng(ItemDef def, String path) {
        try {
            byte[] bytes = Files.readAllBytes(Path.of(path));
            int[] pixels = TextureOps.fromPng(bytes);
            var layer = new com.modforge.studio.core.TextureLayer("Imported");
            layer.pixels(pixels);
            def.getLayers().add(layer);
            markDirty();
            return "Imported " + path + " as a new layer";
        } catch (Exception e) {
            return "Import failed: " + e.getMessage();
        }
    }

    public static String exportPng(ItemDef def, String path) {
        try {
            Path target = Path.of(path);
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            BufferedImage image = new BufferedImage(TextureOps.SIZE, TextureOps.SIZE,
                    BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, TextureOps.SIZE, TextureOps.SIZE, def.composite(), 0, TextureOps.SIZE);
            ImageIO.write(image, "png", target.toFile());
            return "Wrote " + target.toAbsolutePath();
        } catch (Exception e) {
            return "Export failed: " + e.getMessage();
        }
    }

    // ------------------------------------------------------------------ export + build

    public static String exportProject() {
        try {
            ModGenerator.Result result = ModGenerator.generate(project(), StudioPaths.exports());
            lastExport = result;
            lastExportDirectory = result.directory();
            status = "Generated " + result.files().size() + " file(s) in " + result.directory().getFileName();
            return status;
        } catch (Exception e) {
            ModForgeStudio.LOG.error("Export failed", e);
            status = "Export failed: " + e.getMessage();
            return status;
        }
    }

    public static String startBuild() {
        try {
            if (lastExportDirectory == null || !Files.isDirectory(lastExportDirectory)) {
                exportProject();
            }
            GradleBuilder.BuildJob job = GradleBuilder.start(lastExportDirectory, project().getName());
            status = "Build started (" + job.state() + ")";
            return status;
        } catch (Exception e) {
            status = "Build failed to start: " + e.getMessage();
            return status;
        }
    }
}
