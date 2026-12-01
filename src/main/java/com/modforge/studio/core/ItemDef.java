package com.modforge.studio.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One authored item. {@link #id} is the registry path inside the project namespace and is also the
 * key used by the runtime item pool, scripts and the exported mod.
 */
public final class ItemDef {
    private String id = "new_item";
    private String name = "New Item";
    private int maxStack = 64;
    private String rarity = "COMMON";
    private String tooltip = "";
    private boolean inCreativeTab = true;
    private String script = "";
    private List<TextureLayer> layers = new ArrayList<>();

    public ItemDef() {
    }

    public ItemDef(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = normalizeId(id);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null || name.isBlank() ? "Unnamed Item" : name;
    }

    public int getMaxStack() {
        return maxStack;
    }

    public void setMaxStack(int maxStack) {
        this.maxStack = Math.max(1, Math.min(64, maxStack));
    }

    public String getRarity() {
        return rarity;
    }

    public void setRarity(String rarity) {
        String upper = rarity == null ? "COMMON" : rarity.toUpperCase(Locale.ROOT);
        this.rarity = switch (upper) {
            case "UNCOMMON", "RARE", "EPIC" -> upper;
            default -> "COMMON";
        };
    }

    public String getTooltip() {
        return tooltip;
    }

    public void setTooltip(String tooltip) {
        this.tooltip = tooltip == null ? "" : tooltip;
    }

    public boolean isInCreativeTab() {
        return inCreativeTab;
    }

    public void setInCreativeTab(boolean inCreativeTab) {
        this.inCreativeTab = inCreativeTab;
    }

    public String getScript() {
        return script;
    }

    public void setScript(String script) {
        this.script = script == null ? "" : script;
    }

    public List<TextureLayer> getLayers() {
        return layers;
    }

    public void setLayers(List<TextureLayer> layers) {
        this.layers = layers == null ? new ArrayList<>() : layers;
    }

    /** The composited 16x16 texture that is written on live-apply and on export. */
    public int[] composite() {
        return TextureOps.composite(layers);
    }

    public byte[] texturePng() {
        return TextureOps.toPng(composite());
    }

    public ItemDef copy(String newId) {
        ItemDef copy = new ItemDef(newId, name);
        copy.maxStack = maxStack;
        copy.rarity = rarity;
        copy.tooltip = tooltip;
        copy.inCreativeTab = inCreativeTab;
        copy.script = script;
        for (TextureLayer layer : layers) {
            copy.layers.add(layer.copy());
        }
        return copy;
    }

    /** Registry-safe id: lower case, digits, underscore. */
    public static String normalizeId(String raw) {
        if (raw == null) {
            return "new_item";
        }
        String s = raw.toLowerCase(Locale.ROOT).trim().replace(' ', '_').replace('-', '_');
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.') {
                sb.append(c);
            }
        }
        String out = sb.toString();
        if (out.isEmpty() || !Character.isLetter(out.charAt(0))) {
            out = "item_" + out;
        }
        return out.length() > 48 ? out.substring(0, 48) : out;
    }

    /** Default starter texture: a simple bordered plate so a brand new item is visible in-world. */
    public static List<TextureLayer> defaultLayers() {
        int[] base = TextureOps.blank();
        int fill = 0xFFB03A2E;
        int edge = 0xFF5B1F18;
        TextureOps.rect(base, 1, 1, 14, 14, edge, true);
        TextureOps.rect(base, 2, 2, 13, 13, fill, true);
        TextureOps.rect(base, 4, 4, 11, 11, 0xFFE8C547, true);
        TextureLayer layer = new TextureLayer("Base");
        layer.pixels(base);
        List<TextureLayer> layers = new ArrayList<>();
        layers.add(layer);
        return layers;
    }
}
