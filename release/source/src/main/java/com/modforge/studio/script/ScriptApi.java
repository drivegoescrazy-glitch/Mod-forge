package com.modforge.studio.script;

import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Project;
import com.modforge.studio.items.ItemFactory;
import com.modforge.studio.server.ServerProjects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The whole surface a script can reach. Scripts never get a ClassShutter hole; they call these
 * methods on an object the mod hands them, and every capability is explicit.
 */
public final class ScriptApi {
    private final Player player;
    private final ItemDef source;
    private final List<String> messages = new ArrayList<>();

    public ScriptApi(Player player, ItemDef source) {
        this.player = player;
        this.source = source;
    }

    /** Chat feedback, also collected so the script result can be displayed in Code Studio. */
    public void message(String text) {
        if (text != null && !text.isBlank()) {
            messages.add(text);
        }
    }

    /** Gives the player {@code count} of an authored item from any applied project. */
    public boolean give(String itemId, int count) {
        ItemDef def = ServerProjects.findItem(itemId);
        if (def == null) {
            messages.add("Unknown item: " + itemId);
            return false;
        }
        Project owner = ServerProjects.projectOf(def);
        int slot = owner == null ? 0 : Math.max(0, owner.slotOf(def));
        ItemStack stack = ItemFactory.create(def, slot);
        stack.setCount(Math.max(1, Math.min(64, count)));
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        return true;
    }

    public String playerName() {
        return player.getName().getString();
    }

    public String itemId() {
        return source == null ? "" : source.getId();
    }

    public String itemName() {
        return source == null ? "" : source.getName();
    }

    /** Health manipulation, useful for the classic "on use" demo scripts. */
    public void heal(float amount) {
        player.heal(amount);
    }

    public float health() {
        return player.getHealth();
    }

    public List<String> messages() {
        return messages;
    }
}
