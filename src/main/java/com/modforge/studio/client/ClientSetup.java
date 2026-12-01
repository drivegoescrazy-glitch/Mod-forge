package com.modforge.studio.client;

import com.modforge.studio.client.screen.StudioScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Client-only wiring: the studio hotkey and periodic autosave. */
public final class ClientSetup {
    private static final long AUTOSAVE_INTERVAL_MS = 60_000L;

    public static final KeyMapping OPEN_STUDIO = new KeyMapping(
            "key.modforgestudio.open",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            "key.categories.modforgestudio");

    private static long lastAutosave = System.currentTimeMillis();

    private ClientSetup() {
    }

    public static void initialize(IEventBus modBus) {
        modBus.addListener(ClientSetup::registerKeys);
        NeoForge.EVENT_BUS.addListener(ClientSetup::clientTick);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_STUDIO);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN_STUDIO.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new StudioScreen(StudioScreen.Section.ITEMS));
            }
        }
        if (ClientStudio.isDirty() && System.currentTimeMillis() - lastAutosave >= AUTOSAVE_INTERVAL_MS) {
            lastAutosave = System.currentTimeMillis();
            ClientStudio.save();
        }
    }
}
