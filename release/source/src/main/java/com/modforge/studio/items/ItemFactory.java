package com.modforge.studio.items;

import com.modforge.studio.ModForgeStudio;
import com.modforge.studio.core.ItemDef;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/** Builds live item stacks out of authored definitions. */
public final class ItemFactory {
    private ItemFactory() {
    }

    /**
     * Creates a stack for {@code def} on pool slot {@code slot}. The slot picks the model/texture,
     * while name, rarity, stack size and lore travel with the stack itself, so every authored item
     * keeps its identity without touching the item registry.
     */
    public static ItemStack create(ItemDef def, int slot) {
        int safeSlot = Math.max(0, Math.min(ModItems.POOL_SIZE - 1, slot));
        ItemStack stack = new ItemStack(ModItems.itemForSlot(safeSlot));
        stack.set(ModComponents.ITEM_ID.get(), def.getId());

        Rarity rarity = rarityOf(def.getRarity());
        stack.set(DataComponents.RARITY, rarity);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(def.getName())
                .withStyle(style -> style.withColor(rarity.color()).withItalic(false)));
        stack.set(DataComponents.MAX_STACK_SIZE, def.getMaxStack());
        stack.set(DataComponents.ITEM_MODEL,
                ResourceLocation.fromNamespaceAndPath(ModForgeStudio.MODID, "dynamic_" + safeSlot));

        if (!def.getTooltip().isBlank()) {
            List<Component> lines = new ArrayList<>();
            for (String line : def.getTooltip().split("\n")) {
                if (!line.isBlank()) {
                    lines.add(Component.literal(line));
                }
            }
            if (!lines.isEmpty()) {
                stack.set(DataComponents.LORE, new ItemLore(lines));
            }
        }
        return stack;
    }

    public static Rarity rarityOf(String name) {
        return switch (name == null ? "COMMON" : name.toUpperCase(java.util.Locale.ROOT)) {
            case "UNCOMMON" -> Rarity.UNCOMMON;
            case "RARE" -> Rarity.RARE;
            case "EPIC" -> Rarity.EPIC;
            default -> Rarity.COMMON;
        };
    }

    /** Human-readable slot summary used by diagnostics and the build report. */
    public static String describe(ItemDef def, int slot) {
        return ChatFormatting.GRAY + def.getId() + " -> dynamic_" + slot;
    }
}
