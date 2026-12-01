package com.modforge.studio.server;

import com.modforge.studio.ModForgeStudio;
import com.modforge.studio.build.GradleBuilder;
import com.modforge.studio.build.ModGenerator;
import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Project;
import com.modforge.studio.core.ProjectStore;
import com.modforge.studio.core.StudioPaths;
import com.modforge.studio.core.TextureLayer;
import com.modforge.studio.core.TextureOps;
import com.modforge.studio.items.ItemFactory;
import com.modforge.studio.script.ScriptEngine;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server commands. They power the in-game tooling and double as a headless test surface for
 * environments without a display.
 */
public final class StudioCommands {
    private StudioCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("modforge")
                        .then(Commands.literal("list").executes(StudioCommands::list))
                        .then(Commands.literal("paths").executes(StudioCommands::paths))
                        .then(Commands.literal("demo").executes(StudioCommands::demo))
                        .then(Commands.literal("give")
                                .then(Commands.argument("item", StringArgumentType.word())
                                        .executes(ctx -> give(ctx, 1))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, "count"))))))
                        .then(Commands.literal("apply")
                                .then(Commands.argument("project", StringArgumentType.greedyString())
                                        .executes(StudioCommands::apply)))
                        .then(Commands.literal("script")
                                .then(Commands.argument("source", StringArgumentType.greedyString())
                                        .executes(StudioCommands::script)))
                        .then(Commands.literal("scriptfile")
                                .then(Commands.argument("path", StringArgumentType.greedyString())
                                        .executes(StudioCommands::scriptFile)))
                        .then(Commands.literal("export")
                                .then(Commands.argument("project", StringArgumentType.greedyString())
                                        .executes(ctx -> export(ctx, false))))
                        .then(Commands.literal("build")
                                .then(Commands.argument("project", StringArgumentType.greedyString())
                                        .executes(ctx -> export(ctx, true)))));
    }

    private static void send(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        Map<String, Project> applied = ServerProjects.all();
        if (applied.isEmpty()) {
            send(source, "No project applied on this server yet. Use /modforge demo or press Apply in the studio.");
        } else {
            applied.forEach((key, project) -> send(source, "Project '" + project.getName() + "' (" + key + "), namespace "
                    + project.getNamespace() + ", " + project.getItems().size() + " item(s):"));
            Project active = ServerProjects.activeProject();
            if (active != null) {
                for (int i = 0; i < active.getItems().size(); i++) {
                    ItemDef def = active.getItems().get(i);
                    send(source, "  '" + def.getId() + "' -> dynamic_" + i + " (" + def.getName()
                            + ", " + def.getRarity() + ", stack " + def.getMaxStack() + ")");
                }
            }
        }
        try {
            List<String> stored = StudioPaths.store().list();
            send(source, "Studio projects on disk: " + (stored.isEmpty() ? "(none)" : String.join(", ", stored)));
        } catch (Exception e) {
            send(source, "Could not list stored projects: " + e.getMessage());
        }
        return 1;
    }

    private static int paths(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        send(source, "Projects: " + StudioPaths.projects());
        send(source, "Exports:  " + StudioPaths.exports());
        send(source, "Resource pack: " + StudioPaths.resourcePack());
        return 1;
    }

    /** Builds a small demo project from scratch: proves generation, apply and export without a GUI. */
    private static int demo(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        try {
            ProjectStore store = StudioPaths.store();
            Project project = new Project();
            project.setName("Demo Forge");
            project.setNamespace("demoforge");
            project.setAuthor("Mod Forge Studio");
            project.setDescription("Demo project generated by /modforge demo.");

            ItemDef ruby = project.addItem("ruby");
            ruby.setName("Ruby");
            ruby.setRarity("RARE");
            ruby.setTooltip("A red gem extracted from the demo.");
            ruby.setScript("log('Ruby hums in your hand.');\napi.message('The ruby glows.');");

            ItemDef blade = project.addItem("emerald_blade");
            blade.setName("Emerald Blade");
            blade.setRarity("EPIC");
            blade.setMaxStack(1);
            blade.setTooltip("Cut from a single emerald.\nHolds a keen edge.");
            int[] pixels = TextureOps.blank();
            TextureOps.rect(pixels, 3, 1, 5, 11, 0xFF2ECC71, true);
            TextureOps.rect(pixels, 2, 10, 6, 13, 0xFF7A5230, true);
            TextureLayer layer = new TextureLayer("Blade");
            layer.pixels(pixels);
            blade.getLayers().add(layer);

            ItemDef coin = project.addItem("gold_coin");
            coin.setName("Gold Coin");
            coin.setRarity("UNCOMMON");
            coin.setMaxStack(16);

            store.save(project);
            ServerProjects.apply(project);
            send(source, "Demo project 'Demo Forge' saved to " + store.projectFile(project.getName())
                    + " and applied: " + project.getItems().size() + " item(s) live.");
            return 1;
        } catch (Exception e) {
            ModForgeStudio.LOG.error("Demo project failed", e);
            source.sendFailure(Component.literal("Demo project failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int apply(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "project");
        try {
            Project project = StudioPaths.store().load(name);
            if (project == null) {
                source.sendFailure(Component.literal("No stored project named '" + name + "'."));
                return 0;
            }
            ServerProjects.apply(project);
            send(source, "Applied '" + project.getName() + "': " + project.getItems().size() + " item(s) live.");
            return 1;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Apply failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int give(CommandContext<CommandSourceStack> ctx, int count) {
        CommandSourceStack source = ctx.getSource();
        String id = StringArgumentType.getString(ctx, "item");
        ItemDef def = ServerProjects.findItem(id);
        if (def == null) {
            source.sendFailure(Component.literal("No applied item '" + id + "'. Use /modforge list."));
            return 0;
        }
        Project owner = ServerProjects.projectOf(def);
        int slot = owner == null ? 0 : Math.max(0, owner.slotOf(def));
        ItemStack stack = ItemFactory.create(def, slot);
        stack.setCount(Math.max(1, Math.min(64, count)));
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Run this as a player."));
            return 0;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        send(source, "Gave " + count + "x " + def.getName() + " (" + def.getId() + " on slot " + slot + ").");
        return count;
    }

    private static int script(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String code = StringArgumentType.getString(ctx, "source");
        Map<String, Object> bindings = new LinkedHashMap<>();
        bindings.put("source", "command");
        ScriptEngine.Result result = ScriptEngine.run(code, bindings);
        for (String line : result.output().lines().toList()) {
            send(source, "[out] " + line);
        }
        if (!result.ok()) {
            source.sendFailure(Component.literal("[error] " + result.error()));
            return 0;
        }
        send(source, "Script finished in " + result.millis() + " ms.");
        return 1;
    }

    private static int scriptFile(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String path = StringArgumentType.getString(ctx, "path");
        try {
            Path file = Path.of(path);
            if (!Files.isRegularFile(file)) {
                source.sendFailure(Component.literal("No file at " + path));
                return 0;
            }
            ScriptEngine.Result result = ScriptEngine.run(Files.readString(file), Map.of("source", path));
            send(source, result.ok() ? "Script OK in " + result.millis() + " ms" : "Script error: " + result.error());
            for (String line : result.output().split("\n")) {
                if (!line.isBlank()) {
                    send(source, "[out] " + line);
                }
            }
            return result.ok() ? 1 : 0;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Script failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int export(CommandContext<CommandSourceStack> ctx, boolean build) {
        CommandSourceStack source = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "project");
        try {
            Project project = StudioPaths.store().load(name);
            if (project == null) {
                source.sendFailure(Component.literal("No stored project named '" + name + "'."));
                return 0;
            }
            ModGenerator.Result result = ModGenerator.generate(project, StudioPaths.exports());
            send(source, "Generated " + result.files().size() + " file(s) in " + result.directory());
            for (String warning : result.warnings()) {
                send(source, ChatFormatting.YELLOW + "[warning] " + warning);
            }
            if (!build) {
                send(source, "Run /modforge build " + name + " to compile the jar.");
                return 1;
            }
            GradleBuilder.BuildJob job = GradleBuilder.start(result.directory(), project.getName());
            send(source, "Build started in a separate process for '" + project.getName() + "'.");
            Thread watcher = new Thread(() -> {
                try {
                    GradleBuilder.await(job, 20 * 60 * 1000L);
                    int jars = GradleBuilder.jarCount(result.directory());
                    source.getServer().execute(() -> {
                        if ("SUCCESS".equals(job.state())) {
                            send(source, "Build succeeded. Jars in " + result.directory().resolve("build/libs") + ": " + jars);
                        } else if (job.running()) {
                            send(source, "Build still running after 20 minutes.");
                        } else {
                            List<String> log = job.log();
                            send(source, "Build " + job.state() + " (exit " + job.exitCode() + "). Last lines:");
                            for (int i = Math.max(0, log.size() - 8); i < log.size(); i++) {
                                send(source, "  " + log.get(i));
                            }
                        }
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "ModForge-Build-Watch");
            watcher.setDaemon(true);
            watcher.start();
            return 1;
        } catch (Exception e) {
            ModForgeStudio.LOG.error("Export failed for {}", name, e);
            source.sendFailure(Component.literal("Export failed: " + e.getMessage()));
            return 0;
        }
    }
}
