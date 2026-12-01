package com.modforge.studio;

import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Json;
import com.modforge.studio.core.Project;
import com.modforge.studio.items.ItemFactory;
import com.modforge.studio.items.ModComponents;
import com.modforge.studio.items.ModItems;
import com.modforge.studio.net.ApplyProjectPayload;
import com.modforge.studio.server.ServerProjects;
import com.modforge.studio.server.StudioCommands;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * Mod Forge Studio: an in-game mod development environment.
 *
 * <p>The item registry is fixed at startup (a pool of generic slots), because Minecraft does not
 * allow new items after the registry freeze. Authored projects map onto those slots, are applied
 * server-side through {@link ApplyProjectPayload}, and can be exported as a standalone NeoForge
 * project at any time.</p>
 */
@Mod(ModForgeStudio.MODID)
public final class ModForgeStudio {
    public static final String MODID = "modforgestudio";
    public static final Logger LOG = LogUtils.getLogger();

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** One tab holding every applied, creative-visible item. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> STUDIO_TAB = TABS.register("studio",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MODID + ".studio"))
                    .icon(() -> new ItemStack(ModItems.itemForSlot(0)))
                    .displayItems((parameters, output) -> {
                        Project active = ServerProjects.activeProject();
                        if (active == null) {
                            // Pool slots are still browsable so the tool is visible before any project exists.
                            for (int i = 0; i < 3; i++) {
                                output.accept(new ItemStack(ModItems.itemForSlot(i)));
                            }
                            return;
                        }
                        for (int i = 0; i < active.getItems().size() && i < ModItems.POOL_SIZE; i++) {
                            ItemDef def = active.getItems().get(i);
                            if (def.isInCreativeTab()) {
                                output.accept(ItemFactory.create(def, i));
                            }
                        }
                    })
                    .build());

    public ModForgeStudio(IEventBus modBus) {
        ModComponents.COMPONENTS.register(modBus);
        ModItems.register(modBus);
        TABS.register(modBus);

        modBus.addListener(this::registerPayloads);
        NeoForge.EVENT_BUS.addListener(StudioCommands::register);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);

        if (FMLEnvironment.dist.isClient()) {
            com.modforge.studio.client.ClientSetup.initialize(modBus);
        }

        LOG.info("Mod Forge Studio loaded: {} pooled item slots, {} game-side commands",
                ModItems.POOL_SIZE, 1);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(ApplyProjectPayload.TYPE, ApplyProjectPayload.CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    try {
                        Project project = Json.read(payload.json(), Project.class);
                        project.migrate();
                        ServerProjects.apply(project);
                        if (context.player() != null) {
                            context.player().displayClientMessage(Component.literal(
                                            "[Mod Forge] Applied '" + project.getName() + "' — "
                                                    + project.getItems().size() + " item(s) are now live.")
                                    .withStyle(ChatFormatting.GREEN), false);
                        }
                    } catch (Exception e) {
                        LOG.error("Failed to apply project from client", e);
                        if (context.player() != null) {
                            context.player().displayClientMessage(Component.literal(
                                    "[Mod Forge] Apply failed: " + e.getMessage()).withStyle(ChatFormatting.RED),
                                    false);
                        }
                    }
                }));
    }

    private void onServerStarted(ServerStartedEvent event) {
        ServerProjects.loadAll();
        Project active = ServerProjects.activeProject();
        LOG.info("Mod Forge Studio server ready; active project: {}",
                active == null ? "(none)" : active.getName());
    }
}
