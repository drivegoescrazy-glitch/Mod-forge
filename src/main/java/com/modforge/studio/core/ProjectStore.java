package com.modforge.studio.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * On-disk project storage. Every save is atomic, keeps the previous file as a {@code .bak}, and a
 * corrupt document is quarantined instead of being overwritten so no work is silently lost.
 */
public final class ProjectStore {
    private final Path root;

    public ProjectStore(Path root) {
        this.root = root;
    }

    public Path getRoot() {
        return root;
    }

    public Path projectDir(String name) {
        return root.resolve(slug(name));
    }

    public Path projectFile(String name) {
        return projectDir(name).resolve("project.json");
    }

    /** Names of all stored projects, alphabetically. */
    public List<String> list() throws IOException {
        List<String> names = new ArrayList<>();
        if (!Files.isDirectory(root)) {
            return names;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
            for (Path dir : stream) {
                if (Files.isRegularFile(dir.resolve("project.json"))) {
                    names.add(dir.getFileName().toString());
                }
            }
        }
        names.sort(Comparator.naturalOrder());
        return names;
    }

    public Project create(String name) throws IOException {
        Project project = Project.starter();
        project.setName(name);
        project.setNamespace(Project.sanitizeNamespace(name));
        save(project);
        return project;
    }

    public void save(Project project) throws IOException {
        Path file = projectFile(project.getName());
        Files.createDirectories(file.getParent());
        if (Files.isRegularFile(file)) {
            Files.copy(file, file.resolveSibling("project.json.bak"), StandardCopyOption.REPLACE_EXISTING);
        }
        Json.writeFile(file, project);
    }

    /**
     * Loads a project. A corrupt main file is quarantined as {@code project.json.corrupt-<epoch>}
     * and the previous good save is restored from {@code project.json.bak} when possible.
     */
    public Project load(String name) throws IOException {
        Path file = projectFile(name);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            Project project = Json.readFile(file, Project.class);
            project.migrate();
            return project;
        } catch (Exception primary) {
            Path quarantine = file.resolveSibling("project.json.corrupt-" + Instant.now().getEpochSecond());
            Files.copy(file, quarantine, StandardCopyOption.REPLACE_EXISTING);

            Path backup = file.resolveSibling("project.json.bak");
            if (Files.isRegularFile(backup)) {
                try {
                    Project project = Json.readFile(backup, Project.class);
                    project.migrate();
                    Files.copy(backup, file, StandardCopyOption.REPLACE_EXISTING);
                    return project;
                } catch (Exception secondary) {
                    // fall through: report the original failure
                }
            }
            throw new IOException("Project '" + name + "' is corrupt; the damaged file was kept at "
                    + quarantine.getFileName() + " and no valid backup was found.", primary);
        }
    }

    public boolean delete(String name) throws IOException {
        Path dir = projectDir(name);
        if (!Files.isDirectory(dir)) {
            return false;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path child : stream) {
                Files.deleteIfExists(child);
            }
        }
        Files.deleteIfExists(dir);
        return true;
    }

    public void writeLastOpened(String name) {
        try {
            Files.createDirectories(root);
            Files.writeString(root.resolve("last-opened.txt"), name, StandardCharsets.UTF_8);
        } catch (IOException e) {
            // A missing convenience marker is not an error worth surfacing.
        }
    }

    public String readLastOpened() {
        try {
            Path marker = root.resolve("last-opened.txt");
            if (Files.isRegularFile(marker)) {
                return Files.readString(marker, StandardCharsets.UTF_8).trim();
            }
        } catch (IOException e) {
            // ignore
        }
        return null;
    }

    public static String slug(String name) {
        String s = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT).trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(c);
            } else if (c == ' ') {
                sb.append('_');
            }
        }
        String out = sb.toString();
        return out.isEmpty() ? "project" : out;
    }
}
