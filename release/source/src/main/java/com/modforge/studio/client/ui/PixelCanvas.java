package com.modforge.studio.client.ui;

import com.modforge.studio.core.TextureOps;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/** Editable 16x16 texture canvas with the usual pixel tools. */
public class PixelCanvas extends AbstractWidget {
    public enum Tool {
        PENCIL, ERASER, FILL, LINE, RECT, PICK
    }

    /** Binds the canvas to whatever layer is currently selected. */
    public interface Source {
        int[] pixels();

        void changed();
    }

    private final Source source;
    private final int scale;
    private Tool tool = Tool.PENCIL;
    private int color = 0xFFFF3B4E;
    private IntConsumer onPick = value -> {
    };

    private boolean dragging;
    private int startX;
    private int startY;
    private int lastX;
    private int lastY;
    private int[] snapshot;
    private int hoverX = -1;
    private int hoverY = -1;

    public PixelCanvas(int x, int y, int scale, Source source) {
        super(x, y, TextureOps.SIZE * scale, TextureOps.SIZE * scale, Component.empty());
        this.scale = scale;
        this.source = source;
    }

    public void setTool(Tool tool) {
        this.tool = tool;
    }

    public Tool tool() {
        return tool;
    }

    public void setColor(int argb) {
        this.color = argb;
    }

    public int color() {
        return color;
    }

    public void setOnPick(IntConsumer onPick) {
        this.onPick = onPick;
    }

    private int cellX(double mouseX) {
        return (int) ((mouseX - getX()) / scale);
    }

    private int cellY(double mouseY) {
        return (int) ((mouseY - getY()) / scale);
    }

    private boolean inside(int cx, int cy) {
        return TextureOps.inBounds(cx, cy);
    }

    private int currentColor() {
        // Keep full opacity so painted pixels are visible; alpha is edited through the layer opacity.
        return (color & 0x00FFFFFF) | 0xFF000000;
    }

    private void apply(int cx, int cy) {
        int[] px = source.pixels();
        switch (tool) {
            case PENCIL -> TextureOps.set(px, cx, cy, currentColor());
            case ERASER -> TextureOps.set(px, cx, cy, 0);
            case FILL -> TextureOps.flood(px, cx, cy, currentColor());
            case PICK -> {
                int picked = TextureOps.get(px, cx, cy);
                if ((picked >>> 24) != 0) {
                    color = picked;
                    onPick.accept(picked);
                }
                return;
            }
            case LINE -> {
                if (snapshot != null) {
                    System.arraycopy(snapshot, 0, px, 0, px.length);
                }
                TextureOps.line(px, startX, startY, cx, cy, currentColor());
            }
            case RECT -> {
                if (snapshot != null) {
                    System.arraycopy(snapshot, 0, px, 0, px.length);
                }
                TextureOps.rect(px, startX, startY, cx, cy, currentColor(), false);
            }
        }
        source.changed();
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        int cx = cellX(mouseX);
        int cy = cellY(mouseY);
        if (!inside(cx, cy)) {
            return;
        }
        startX = cx;
        startY = cy;
        lastX = cx;
        lastY = cy;
        snapshot = source.pixels().clone();
        dragging = true;
        apply(cx, cy);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!dragging) {
            return false;
        }
        int cx = Math.max(0, Math.min(TextureOps.SIZE - 1, cellX(mouseX)));
        int cy = Math.max(0, Math.min(TextureOps.SIZE - 1, cellY(mouseY)));
        if (cx == lastX && cy == lastY) {
            return true;
        }
        if (tool == Tool.PENCIL || tool == Tool.ERASER) {
            int[] px = source.pixels();
            TextureOps.line(px, lastX, lastY, cx, cy, tool == Tool.ERASER ? 0 : currentColor());
            source.changed();
        } else if (tool == Tool.LINE || tool == Tool.RECT) {
            apply(cx, cy);
        }
        lastX = cx;
        lastY = cy;
        return true;
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        dragging = false;
        snapshot = null;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.literal("Texture canvas, pixel "
                + Math.max(0, hoverX) + " " + Math.max(0, hoverY)));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int[] px = source.pixels();
        for (int y = 0; y < TextureOps.SIZE; y++) {
            for (int x = 0; x < TextureOps.SIZE; x++) {
                int screenX = getX() + x * scale;
                int screenY = getY() + y * scale;
                boolean even = ((x + y) & 1) == 0;
                graphics.fill(screenX, screenY, screenX + scale, screenY + scale,
                        even ? 0xFF3A3F4B : 0xFF2E323C);
                int pixel = px[y * TextureOps.SIZE + x];
                if ((pixel >>> 24) != 0) {
                    graphics.fill(screenX, screenY, screenX + scale, screenY + scale, pixel);
                }
            }
        }
        for (int i = 0; i <= TextureOps.SIZE; i++) {
            int line = getX() + i * scale;
            graphics.fill(line, getY(), line + 1, getY() + getHeight(), 0x22000000);
            graphics.fill(getX(), getY() + i * scale, getX() + getWidth(), getY() + i * scale + 1, 0x22000000);
        }
        hoverX = cellX(mouseX);
        hoverY = cellY(mouseY);
        if (inside(hoverX, hoverY) && isHovered()) {
            int screenX = getX() + hoverX * scale;
            int screenY = getY() + hoverY * scale;
            Theme.border(graphics, screenX, screenY, scale, scale, 0xFFFFFFFF);
        }
        Theme.border(graphics, getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, Theme.BORDER);
    }

    public int hoverX() {
        return hoverX;
    }

    public int hoverY() {
        return hoverY;
    }
}
