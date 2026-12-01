package com.modforge.studio.core;

import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;

/** All Mod Forge Studio locations on disk, derived from the game instance. */
public final class StudioPaths {
    private StudioPaths() {
    }

    public static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve("modforgestudio");
    }

    public static Path projects() {
        return root().resolve("projects");
    }

    public static Path exports() {
        return root().resolve("exports");
    }

    /** Server-side mirror of applied projects, so {@code /modforge give} works after a restart. */
    public static Path serverProjects() {
        return root().resolve("server");
    }

    public static Path builds() {
        return root().resolve("builds");
    }

    /**
     * Generated resource pack. The game reads it like any other pack, which is what makes a texture
     * edit show up in-world after a pack reload.
     */
    public static Path resourcePack() {
        return FMLPaths.GAMEDIR.get().resolve("resourcepacks").resolve("modforge_studio");
    }

    public static Path textures() {
        return resourcePack().resolve("assets/modforgestudio/textures/item");
    }

    public static ProjectStore store() {
        return new ProjectStore(projects());
    }
}
