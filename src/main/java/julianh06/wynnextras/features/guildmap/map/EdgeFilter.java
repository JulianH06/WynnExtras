package julianh06.wynnextras.features.guildmap.map;

import net.minecraft.client.texture.NativeImage;

/**
 * Port of SlateEco's EdgeFilter, with the dark silhouette made transparent in proportion to how dark it is
 */
final class EdgeFilter {
    private EdgeFilter() {}

    static void apply(NativeImage image) {
        int width = image.getWidth(), height = image.getHeight();
        int[] argb = new int[width * height];
        float[] gray = new float[argb.length];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int v = image.getColorArgb(x, y);
                int i = y * width + x;
                argb[i] = v;
                gray[i] = ((v >> 16 & 0xFF) * 0.299f + (v >> 8 & 0xFF) * 0.587f + (v & 0xFF) * 0.114f)
                        * ((v >>> 24) / 255f);
            }
        }

        // The imagery is pixel art; edges of every single pixel would drown the silhouettes
        float[] soft = new float[gray.length];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                float sum = 4 * at(gray, width, height, x, y)
                        + 2 * (at(gray, width, height, x - 1, y) + at(gray, width, height, x + 1, y)
                        + at(gray, width, height, x, y - 1) + at(gray, width, height, x, y + 1))
                        + at(gray, width, height, x - 1, y - 1) + at(gray, width, height, x + 1, y - 1)
                        + at(gray, width, height, x - 1, y + 1) + at(gray, width, height, x + 1, y + 1);
                soft[y * width + x] = sum / 16f;
            }
        }

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;

                if ((argb[i] >>> 24) < 16) {
                    image.setColorArgb(x, y, 0);

                    continue;
                }

                float gx = at(soft, width, height, x + 1, y - 1) + 2 * at(soft, width, height, x + 1, y)
                        + at(soft, width, height, x + 1, y + 1) - at(soft, width, height, x - 1, y - 1)
                        - 2 * at(soft, width, height, x - 1, y) - at(soft, width, height, x - 1, y + 1);
                float gy = at(soft, width, height, x - 1, y + 1) + 2 * at(soft, width, height, x, y + 1)
                        + at(soft, width, height, x + 1, y + 1) - at(soft, width, height, x - 1, y - 1)
                        - 2 * at(soft, width, height, x, y - 1) - at(soft, width, height, x + 1, y - 1);
                // Only strong contours light up; the rest stays a dark silhouette
                float edge = (float) Math.pow(Math.clamp(((float) Math.sqrt(gx * gx + gy * gy) - 28f) / 170f, 0f, 1f), 1.25f);
                float base = 7 + soft[i] * 0.045f;
                int r = (int) (base + (160 - base) * edge);
                int g = (int) (base + 1 + (186 - base - 1) * edge);
                int b = (int) (base + 4 + (226 - base - 4) * edge);
                // Darker is more transparent: alpha follows brightness, and the colour is scaled back up so that over
                // black the result looks the same as the opaque version
                int brightest = Math.max(r, Math.max(g, b));
                int alpha = Math.clamp(brightest * 255 / 226, 0, 255);

                if (alpha == 0) {
                    image.setColorArgb(x, y, 0);

                    continue;
                }

                r = Math.min(255, r * 255 / alpha);
                g = Math.min(255, g * 255 / alpha);
                b = Math.min(255, b * 255 / alpha);
                image.setColorArgb(x, y, alpha << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | (b & 0xFF));
            }
        }
    }

    private static float at(float[] source, int width, int height, int x, int y) {
        return source[Math.clamp(y, 0, height - 1) * width + Math.clamp(x, 0, width - 1)];
    }
}
