package com.modforge.studio.server;

import com.modforge.studio.ModForgeStudio;
import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Json;
import com.modforge.studio.core.Project;
import com.modforge.studio.core.ProjectStore;
import com.modforge.studio.core.StudioPaths;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server-side copy of the projects that have been applied to this world. The client sends its
 * project over when the player presses Apply, this class persists it, and item behaviour, the
 * creative tab and {@code /modforge} commands all read from here. Nothing is registered after
 * startup: applied items always map onto the fixed {@code dynamic_<slot>} pool.
 */
public final class ServerProjects {
    private static final Map<String, Project> PROJECTS = new LinkedHashMap<>();
    private static String active;

    private ServerProjects() {
    }

    public static synchronized void loadAll() {
        PROJECTS.clear();
        Path dir = StudioPaths.serverProjects();
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path file : stream) {
                try {
                    Project project = Json.readFile(file, Project.class);
                    project.migrate();
                    PROJECTS.put(file.getFileName().toString().replace(".json", ""), project);
                } catch (Exception e) {
                    ModForgeStudio.LOG.warn("Skipping unreadable server project {}", file, e);
                }
            }
        } catch (IOException e) {
            ModForgeStudio.LOG.warn("Could not list server projects", e);
        }
        Path marker = StudioPaths.serverProjects().resolve("active.txt");
        try {
            active = Files.isRegularFile(marker) ? Files.readString(marker).trim() : null;
        } catch (IOException e) {
            active = null;
        }
        if (active != null && !PROJECTS.containsKey(active)) {
            active = PROJECTS.isEmpty() ? null : PROJECTS.keySet().iterator().next();
        }
    }

    /** Stores an applied project and makes it the active one. */
    public static synchronized void apply(Project project) throws IOException {
        String key = ProjectStore.slug(project.getName());
        Path dir = StudioPaths.serverProjects();
        Files.createDirectories(dir);
        Json.writeFile(dir.resolve(key + ".json"), project);
        Files.writeString(dir.resolve("active.txt"), key);
        PROJECTS.put(key, project);
        active = key;
    }

    public static synchronized Project activeProject() {
        return active == null ? null : PROJECTS.get(active);
    }

    public static synchronized Map<String, Project> all() {
        return new LinkedHashMap<>(PROJECTS);
    }

    /** Looks an authored item up across every applied project, active project first. */
    public static synchronized ItemDef findItem(String itemId) {
        if (itemId == null) {
            return null;
        }
        Project current = activeProject();
        if (current != null) {
            ItemDef found = current.byId(itemId);
            if (found != null) {
                return found;
            }
        }
        for (Project project : PROJECTS.values()) {
            ItemDef found = project.byId(itemId);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** The project that owns an item, for slot lookups. */
    public static synchronized Project projectOf(ItemDef def) {
        for (Project project : PROJECTS.values()) {
            if (project.getItems().contains(def)) {
                return project;
            }
        }
        return null;
    }
}
