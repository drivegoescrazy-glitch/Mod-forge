package com.modforge.studio.items;

import com.modforge.studio.ModForgeStudio;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/**
 * The item pool. Every slot is registered at startup, which is the only time Minecraft allows new
 * items into its registry. A studio project therefore maps its items onto slots 0..POOL_SIZE-1
 * instead of trying to register items after the game has started.
 */
public final class ModItems {
    /** How many authored items one project can apply to the live world. */
    public static final int POOL_SIZE = 80;

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ModForgeStudio.MODID);
    public static final List<DeferredItem<DynamicItem>> POOL = new ArrayList<>();

    static {
        for (int i = 0; i < POOL_SIZE; i++) {
            final int slot = i;
            // registerItem sets the item id on the freshly created properties, which 1.21 item
            // construction requires; one properties instance per registered item.
            POOL.add(ITEMS.registerItem("dynamic_" + i,
                    properties -> new DynamicItem(properties, slot),
                    new Item.Properties().stacksTo(64)));
        }
    }

    private ModItems() {
    }

    public static Item itemForSlot(int slot) {
        if (slot < 0 || slot >= POOL.size()) {
            return POOL.get(0).get();
        }
        return POOL.get(slot).get();
    }

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        ITEMS.register(bus);
    }
}
