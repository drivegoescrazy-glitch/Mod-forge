package com.modforge.studio.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A Mod Forge Studio project: the file that becomes a standalone NeoForge mod on export.
 * The item order also decides which runtime item-pool slot an item uses (slot = index).
 */
public final class Project {
    /** Bumped when the on-disk shape changes so old files can be migrated. */
    public static final int FORMAT_VERSION = 1;

    private int formatVersion = FORMAT_VERSION;
    private String name = "My First Mod";
    private String namespace = "mymod";
    private String packageName = "com.example.mymod";
    private String version = "1.0.0";
    private String author = "Player";
    private String description = "A mod forged in-game with Mod Forge Studio.";
    private List<ItemDef> items = new ArrayList<>();
    private Map<String, String> scripts = new LinkedHashMap<>();

    public int getFormatVersion() {
        return formatVersion;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null || name.isBlank() ? "My First Mod" : name;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = sanitizeNamespace(namespace);
        this.packageName = "com.example." + this.namespace;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName == null || packageName.isBlank() ? "com.example." + namespace : packageName;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version == null || version.isBlank() ? "1.0.0" : version;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author == null ? "Player" : author;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public List<ItemDef> getItems() {
        return items;
    }

    public void setItems(List<ItemDef> items) {
        this.items = items == null ? new ArrayList<>() : items;
    }

    public Map<String, String> getScripts() {
        return scripts;
    }

    public void setScripts(Map<String, String> scripts) {
        this.scripts = scripts == null ? new LinkedHashMap<>() : scripts;
    }

    /** Pool slot for an item, or -1 when it is not in this project. */
    public int slotOf(ItemDef item) {
        return items.indexOf(item);
    }

    public ItemDef byId(String id) {
        for (ItemDef item : items) {
            if (item.getId().equals(id)) {
                return item;
            }
        }
        return null;
    }

    /** First unused registry id based on {@code base}. */
    public String uniqueId(String base) {
        String normalized = ItemDef.normalizeId(base);
        String candidate = normalized;
        int counter = 2;
        while (byId(candidate) != null) {
            candidate = normalized + "_" + counter++;
        }
        return candidate;
    }

    public ItemDef addItem(String baseId) {
        String id = uniqueId(baseId);
        ItemDef item = new ItemDef(id, prettyName(id));
        item.setLayers(ItemDef.defaultLayers());
        items.add(item);
        return item;
    }

    public boolean removeItem(ItemDef item) {
        return items.remove(item);
    }

    public void migrate() {
        if (formatVersion < 1) {
            formatVersion = FORMAT_VERSION;
        }
        if (items == null) {
            items = new ArrayList<>();
        }
        if (scripts == null) {
            scripts = new LinkedHashMap<>();
        }
        for (ItemDef item : items) {
            if (item.getLayers() == null || item.getLayers().isEmpty()) {
                item.setLayers(ItemDef.defaultLayers());
            }
        }
    }

    public static String sanitizeNamespace(String raw) {
        String s = raw == null ? "" : raw.toLowerCase(Locale.ROOT).trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
                sb.append(c);
            }
        }
        String out = sb.toString();
        if (out.isEmpty() || !Character.isLetter(out.charAt(0))) {
            out = "mod" + out;
        }
        return out.length() > 32 ? out.substring(0, 32) : out;
    }

    public static String prettyName(String id) {
        String[] parts = id.split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.length() == 0 ? "New Item" : sb.toString();
    }

    /** A ready-to-use project with one example item, so a first launch is never an empty screen. */
    public static Project starter() {
        Project project = new Project();
        ItemDef gem = project.addItem("ruby");
        gem.setName("Ruby");
        gem.setRarity("RARE");
        gem.setTooltip("A gem forged in Mod Forge Studio");
        return project;
    }
}
