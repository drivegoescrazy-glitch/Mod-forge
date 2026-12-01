package com.modforge.studio.core;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;

/**
 * Pixel operations for Texture Forge. All images are RGBA int arrays (0xAARRGGBB) with a side of
 * {@link #SIZE} pixels. Pure AWT/JDK: no Minecraft classes and no external image service.
 */
public final class TextureOps {
    /** Minecraft's standard item texture resolution. */
    public static final int SIZE = 16;

    private TextureOps() {
    }

    public static int[] blank() {
        return new int[SIZE * SIZE];
    }

    public static boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE;
    }

    public static int get(int[] px, int x, int y) {
        return inBounds(x, y) ? px[y * SIZE + x] : 0;
    }

    public static void set(int[] px, int x, int y, int argb) {
        if (inBounds(x, y)) {
            px[y * SIZE + x] = argb;
        }
    }

    public static void fill(int[] px, int argb) {
        java.util.Arrays.fill(px, argb);
    }

    /** Bresenham line, so dragging in the editor never leaves gaps. */
    public static void line(int[] px, int x0, int y0, int x1, int y1, int argb) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            set(px, x0, y0, argb);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    public static void rect(int[] px, int x0, int y0, int x1, int y1, int argb, boolean filled) {
        int minX = Math.min(x0, x1);
        int maxX = Math.max(x0, x1);
        int minY = Math.min(y0, y1);
        int maxY = Math.max(y0, y1);
        if (filled) {
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    set(px, x, y, argb);
                }
            }
        } else {
            for (int x = minX; x <= maxX; x++) {
                set(px, x, minY, argb);
                set(px, x, maxY, argb);
            }
            for (int y = minY; y <= maxY; y++) {
                set(px, minX, y, argb);
                set(px, maxX, y, argb);
            }
        }
    }

    /** Scanline flood fill with a 4-neighbour spread, bounded to the canvas. */
    public static void flood(int[] px, int x, int y, int argb) {
        if (!inBounds(x, y)) {
            return;
        }
        int target = px[y * SIZE + x];
        if (target == argb) {
            return;
        }
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        queue.add(new int[]{x, y});
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int cx = p[0];
            int cy = p[1];
            if (!inBounds(cx, cy) || px[cy * SIZE + cx] != target) {
                continue;
            }
            px[cy * SIZE + cx] = argb;
            queue.add(new int[]{cx + 1, cy});
            queue.add(new int[]{cx - 1, cy});
            queue.add(new int[]{cx, cy + 1});
            queue.add(new int[]{cx, cy - 1});
        }
    }

    /** Standard source-over alpha blend of one pixel onto another. */
    public static int blend(int dst, int src, float opacity) {
        int sa = (int) (((src >>> 24) & 0xFF) * clamp01(opacity));
        if (sa <= 0) {
            return dst;
        }
        if (sa >= 255) {
            return src;
        }
        int sr = (src >> 16) & 0xFF;
        int sg = (src >> 8) & 0xFF;
        int sb = src & 0xFF;
        int da = (dst >>> 24) & 0xFF;
        int dr = (dst >> 16) & 0xFF;
        int dg = (dst >> 8) & 0xFF;
        int db = dst & 0xFF;

        float as = sa / 255.0f;
        float ad = (da / 255.0f) * (1.0f - as);
        float ao = as + ad;
        if (ao <= 0.0f) {
            return 0;
        }
        int r = Math.round((sr * as + dr * ad) / ao);
        int g = Math.round((sg * as + dg * ad) / ao);
        int b = Math.round((sb * as + db * ad) / ao);
        int a = Math.round(ao * 255.0f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Flattens the visible layers, bottom first, into a single image. */
    public static int[] composite(List<TextureLayer> layers) {
        int[] out = blank();
        for (TextureLayer layer : layers) {
            if (layer == null || !layer.isVisible()) {
                continue;
            }
            int[] src = layer.pixels();
            float opacity = layer.getOpacity();
            for (int i = 0; i < out.length; i++) {
                out[i] = blend(out[i], src[i], opacity);
            }
        }
        return out;
    }

    public static byte[] toPng(int[] pixels) {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, SIZE, SIZE, pixels, 0, SIZE);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("PNG encoding failed", e);
        }
    }

    /** Decodes any square PNG and nearest-neighbour samples it to 16x16. */
    public static int[] fromPng(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) {
            throw new IOException("Not a readable PNG image");
        }
        int[] out = blank();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int sx = Math.min(image.getWidth() - 1, x * image.getWidth() / SIZE);
                int sy = Math.min(image.getHeight() - 1, y * image.getHeight() / SIZE);
                out[y * SIZE + x] = image.getRGB(sx, sy);
            }
        }
        return out;
    }

    public static int[] fromPngBase64(String base64) {
        if (base64 == null || base64.isEmpty()) {
            return blank();
        }
        try {
            return fromPng(Base64.getDecoder().decode(base64));
        } catch (Exception e) {
            return blank();
        }
    }

    public static String toPngBase64(int[] pixels) {
        return Base64.getEncoder().encodeToString(toPng(pixels));
    }

    private static float clamp01(float v) {
        return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
    }
}
