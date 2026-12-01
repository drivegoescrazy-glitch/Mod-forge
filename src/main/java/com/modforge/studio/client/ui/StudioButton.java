package com.modforge.studio.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Flat dark button; selected buttons use the accent colour. */
public class StudioButton extends Button {
    private boolean selected;
    private int accent = Theme.ACCENT;

    public StudioButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    public StudioButton accent(int color) {
        this.accent = color;
        return this;
    }

    public StudioButton selected(boolean value) {
        this.selected = value;
        return this;
    }

    public boolean isSelected() {
        return selected;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hot = isHovered() && active;
        int background = selected ? Theme.ACCENT_DIM : (hot ? Theme.PANEL_HI : Theme.PANEL);
        int border = selected ? accent : (hot ? Theme.ACCENT : Theme.BORDER);
        graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), background);
        Theme.border(graphics, getX(), getY(), getWidth(), getHeight(), border);
        if (selected) {
            graphics.fill(getX(), getY(), getX() + 2, getY() + getHeight(), accent);
        }
        int color = !active ? Theme.MUTED : (selected || hot ? Theme.TEXT : 0xFFC8CFDC);
        graphics.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font, getMessage(),
                getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, color);
    }
}
