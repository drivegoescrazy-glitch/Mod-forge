package com.modforge.studio.items;

import com.modforge.studio.core.ItemDef;
import com.modforge.studio.script.ScriptApi;
import com.modforge.studio.script.ScriptEngine;
import com.modforge.studio.server.ServerProjects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One pool slot. The instance itself is generic; identity comes from the {@code item_id} component,
 * which also points at the authored definition whose script may handle right-click.
 */
public class DynamicItem extends Item {
    private final int slot;

    public DynamicItem(Properties properties, int slot) {
        super(properties);
        this.slot = slot;
    }

    public int slot() {
        return slot;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        String itemId = stack.get(ModComponents.ITEM_ID.get());
        if (itemId == null) {
            return InteractionResult.PASS;
        }
        ItemDef def = ServerProjects.findItem(itemId);
        if (def == null || def.getScript().isBlank()) {
            return InteractionResult.PASS;
        }

        ScriptApi api = new ScriptApi(player, def);
        Map<String, Object> bindings = new LinkedHashMap<>();
        bindings.put("player", player);
        bindings.put("level", level);
        bindings.put("stack", stack);
        bindings.put("api", api);
        bindings.put("itemName", def.getName());

        ScriptEngine.Result result = ScriptEngine.run(def.getScript(), bindings);
        for (String line : api.messages()) {
            player.displayClientMessage(Component.literal(line).withStyle(ChatFormatting.WHITE), false);
        }
        if (!result.ok()) {
            player.displayClientMessage(Component.literal("[Mod Forge] '" + def.getId() + "' script error: "
                    + result.error()).withStyle(ChatFormatting.RED), false);
        } else if (!result.output().isBlank()) {
            player.displayClientMessage(Component.literal("[Mod Forge] " + result.output())
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return InteractionResult.SUCCESS;
    }
}
