package julianh06.wynnextras.utils.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;

import java.util.Arrays;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class SubpixShapeRenderer {
    private static final float MITER_LIMIT = 4;

    private SubpixShapeRenderer() {}

    public static void line(DrawContext context, float x1, float y1, float x2, float y2, float width, int argb) {
        path(context, new float[]{x1, y1, x2, y2}, width, false, argb);
    }

    public static void path(DrawContext context, float[] points, float width, boolean closed, int argb) {
        int count = points.length / 2;

        if (count < 2 || width <= 0 || (argb >>> 24) == 0) {
            return;
        }

        float feather = feather(context);
        float half = width / 2;
        float core = Math.max(0, half - feather / 2);
        int color = argb;

        if (width < feather) {
            color = scaleAlpha(argb, width / feather);
        }

        float[][] normals = joinNormals(points, closed);
        Builder builder = new Builder(context);
        int segments = count - 1;

        if (closed) {
            segments = count;
        }

        float[] distances = {-(core + feather), -core, core, core + feather};
        int clear = color & 0xFFFFFF;
        int[] colors = {clear, color, color, clear};

        for (int s = 0; s < segments; s++) {
            int a = s;
            int b = (s + 1) % count;

            for (int band = 0; band < 3; band++) {
                if (band == 1 && core <= 0) {
                    continue;
                }

                float d0 = distances[band], d1 = distances[band + 1];
                builder.quad(
                        offsetX(points, normals, a, d0), offsetY(points, normals, a, d0), colors[band],
                        offsetX(points, normals, b, d0), offsetY(points, normals, b, d0), colors[band],
                        offsetX(points, normals, b, d1), offsetY(points, normals, b, d1), colors[band + 1],
                        offsetX(points, normals, a, d1), offsetY(points, normals, a, d1), colors[band + 1]);
            }
        }

        builder.submit();
    }

    public static void arc(DrawContext context, float cx, float cy, float radius, float thickness, float startRadians, float endRadians, int argb) {
        float sweep = endRadians - startRadians;

        if (radius <= 0 || sweep == 0) {
            return;
        }

        boolean full = Math.abs(sweep) >= Math.PI * 2 - 1e-4;
        int steps = Math.max(4, (int) Math.ceil(Math.abs(sweep) * Math.max(radius * pixelScale(context), 1) / 3));
        steps = Math.min(steps, 256);

        int pointCount = steps + 1;

        if (full) {
            pointCount = steps;
        }

        float[] points = new float[pointCount * 2];

        for (int i = 0; i < pointCount; i++) {
            double angle = startRadians + sweep * i / (double) steps;
            points[i * 2] = cx + (float) Math.cos(angle) * radius;
            points[i * 2 + 1] = cy + (float) Math.sin(angle) * radius;
        }

        path(context, points, thickness, full, argb);
    }

    /** A filled circle */
    public static void circle(DrawContext context, float cx, float cy, float radius, int argb) {
        if (radius <= 0 || (argb >>> 24) == 0) {
            return;
        }

        int steps = Math.clamp((int) Math.ceil(radius * pixelScale(context) * 1.5f), 12, 128);
        float[] points = new float[steps * 2];

        for (int i = 0; i < steps; i++) {
            double angle = Math.PI * 2 * i / steps;
            points[i * 2] = cx + (float) Math.cos(angle) * radius;
            points[i * 2 + 1] = cy + (float) Math.sin(angle) * radius;
        }

        polygon(context, points, argb);
    }

    public static void polygon(DrawContext context, float[] points, int argb) {
        int count = points.length / 2;

        if (count < 3 || (argb >>> 24) == 0) {
            return;
        }

        float side = 1;

        if (signedArea(points) > 0) {
            side = -1;
        }

        float feather = feather(context);
        float[][] normals = joinNormals(points, true);
        float inner = -feather / 2 * side, outer = feather / 2 * side;
        float centerX = 0, centerY = 0;

        for (int i = 0; i < count; i++) {
            centerX += points[i * 2];
            centerY += points[i * 2 + 1];
        }

        centerX /= count;
        centerY /= count;

        Builder builder = new Builder(context);
        int clear = argb & 0xFFFFFF;

        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            float ax = offsetX(points, normals, i, inner), ay = offsetY(points, normals, i, inner);
            float bx = offsetX(points, normals, next, inner), by = offsetY(points, normals, next, inner);

            builder.quad(centerX, centerY, argb, ax, ay, argb, bx, by, argb, centerX, centerY, argb);
            builder.quad(
                    ax, ay, argb,
                    bx, by, argb,
                    offsetX(points, normals, next, outer), offsetY(points, normals, next, outer), clear,
                    offsetX(points, normals, i, outer), offsetY(points, normals, i, outer), clear);
        }

        builder.submit();
    }

    // Geometry

    /** Per point offset direction, scaled so offsets keep a constant distance from both neighbouring segments */
    private static float[][] joinNormals(float[] points, boolean closed) {
        int count = points.length / 2;
        float[][] segment = new float[count][];

        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            float dx = points[next * 2] - points[i * 2];
            float dy = points[next * 2 + 1] - points[i * 2 + 1];
            float length = (float) Math.hypot(dx, dy);

            if (length == 0) {
                segment[i] = null;
            } else {
                segment[i] = new float[]{-dy / length, dx / length};
            }
        }

        float[][] normals = new float[count][];

        for (int i = 0; i < count; i++) {
            float[] before = null, after = segment[i];

            if (i > 0) {
                before = segment[i - 1];
            } else if (closed) {
                before = segment[count - 1];
            }

            if (!closed && i == count - 1) {
                after = null;
            }

            normals[i] = join(before, after);
        }

        return normals;
    }

    private static float[] join(float[] before, float[] after) {
        if (before == null && after == null) {
            return new float[]{0, 0};
        }

        if (before == null) {
            return after;
        }

        if (after == null) {
            return before;
        }

        float nx = before[0] + after[0], ny = before[1] + after[1];
        float length = (float) Math.hypot(nx, ny);

        // A full turn back on itself: fall back to the incoming normal
        if (length < 1e-4f) {
            return before;
        }

        nx /= length;
        ny /= length;
        float dot = nx * after[0] + ny * after[1];
        float miter = Math.min(MITER_LIMIT, 1 / Math.max(dot, 1 / MITER_LIMIT));

        return new float[]{nx * miter, ny * miter};
    }

    private static float offsetX(float[] points, float[][] normals, int index, float distance) {
        return points[index * 2] + normals[index][0] * distance;
    }

    private static float offsetY(float[] points, float[][] normals, int index, float distance) {
        return points[index * 2 + 1] + normals[index][1] * distance;
    }

    private static float signedArea(float[] points) {
        int count = points.length / 2;
        float area = 0;

        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            area += points[i * 2] * points[next * 2 + 1] - points[next * 2] * points[i * 2 + 1];
        }

        return area / 2;
    }

    // Screen scale

    /** Screen pixels per local unit */
    private static float pixelScale(DrawContext context) {
        Matrix3x2f pose = new Matrix3x2f(context.getMatrices());
        float scale = (float) Math.sqrt(Math.abs(pose.m00() * pose.m11() - pose.m01() * pose.m10()));

        return scale * (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    /** One screen pixel, in local units */
    private static float feather(DrawContext context) {
        float scale = pixelScale(context);

        if (scale <= 0) {
            return 1;
        }

        return 1 / scale;
    }

    private static int scaleAlpha(int argb, float factor) {
        int alpha = Math.round((argb >>> 24) * Math.clamp(factor, 0f, 1f));

        return alpha << 24 | argb & 0xFFFFFF;
    }

    // Submission

    /** Collects quads, then hands them to the GUI renderer as one element */
    private static final class Builder {
        private final DrawContext context;
        private float[] xy = new float[64];
        private int[] colors = new int[32];
        private int vertices;
        private float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;

        Builder(DrawContext context) {
            this.context = context;
        }

        void quad(float x1, float y1, int c1, float x2, float y2, int c2,
                  float x3, float y3, int c3, float x4, float y4, int c4) {
            // The GUI pipeline culls back faces, so every quad must wind like vanilla's (counter-clockwise on screen)
            float area = (x1 * y2 - x2 * y1) + (x2 * y3 - x3 * y2) + (x3 * y4 - x4 * y3) + (x4 * y1 - x1 * y4);

            if (area > 0) {
                vertex(x4, y4, c4);
                vertex(x3, y3, c3);
                vertex(x2, y2, c2);
                vertex(x1, y1, c1);

                return;
            }

            vertex(x1, y1, c1);
            vertex(x2, y2, c2);
            vertex(x3, y3, c3);
            vertex(x4, y4, c4);
        }

        private void vertex(float x, float y, int color) {
            if (vertices * 2 + 2 > xy.length) {
                xy = Arrays.copyOf(xy, xy.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }

            xy[vertices * 2] = x;
            xy[vertices * 2 + 1] = y;
            colors[vertices] = color;
            vertices++;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }

        void submit() {
            if (vertices == 0) {
                return;
            }

            Matrix3x2f pose = new Matrix3x2f(context.getMatrices());
            ScreenRect scissor = context.scissorStack.peekLast();
            int left = (int) Math.floor(minX), top = (int) Math.floor(minY);
            ScreenRect bounds = new ScreenRect(left, top,
                    Math.max(1, (int) Math.ceil(maxX) - left), Math.max(1, (int) Math.ceil(maxY) - top))
                    .transformEachVertex(pose);

            if (scissor != null) {
                bounds = scissor.intersection(bounds);

                if (bounds == null) {
                    return;
                }
            }

            context.state.addSimpleElement(new ShapeRenderState(pose,
                    Arrays.copyOf(xy, vertices * 2), Arrays.copyOf(colors, vertices),
                    scissor, bounds));
        }
    }

    private record ShapeRenderState(Matrix3x2fc pose, float[] xy, int[] colors, ScreenRect scissorArea,
                                    ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer verts) {
            for (int i = 0; i < colors.length; i++) {
                verts.vertex(pose, xy[i * 2], xy[i * 2 + 1]).color(colors[i]);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }
    }
}
