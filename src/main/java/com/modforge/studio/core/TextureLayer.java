package com.modforge.studio.core;

/**
 * One layer of a Texture Forge item texture. Pixels are persisted as a base64 PNG so project files
 * stay small and readable in a diff, while the editor works on a live int array.
 */
public final class TextureLayer {
    private String name = "Layer";
    private boolean visible = true;
    private float opacity = 1.0f;
    private String png = "";

    private transient int[] cache;

    public TextureLayer() {
    }

    public TextureLayer(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null || name.isBlank() ? "Layer" : name;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public float getOpacity() {
        return opacity;
    }

    public void setOpacity(float opacity) {
        this.opacity = Math.max(0.0f, Math.min(1.0f, opacity));
    }

    /** Live pixels; edits are only persisted when {@link #markDirty()} (or {@link #pixels(int[])}) is called. */
    public int[] pixels() {
        if (cache == null) {
            cache = TextureOps.fromPngBase64(png);
        }
        return cache;
    }

    public void pixels(int[] px) {
        cache = px;
        png = TextureOps.toPngBase64(px);
    }

    /** Re-encodes the live array into the persisted PNG string. */
    public void markDirty() {
        if (cache != null) {
            png = TextureOps.toPngBase64(cache);
        }
    }

    public String getPng() {
        return png;
    }

    public void setPng(String png) {
        this.png = png == null ? "" : png;
        this.cache = null;
    }

    public TextureLayer copy() {
        TextureLayer layer = new TextureLayer(name);
        layer.visible = visible;
        layer.opacity = opacity;
        layer.setPng(png);
        return layer;
    }
}
