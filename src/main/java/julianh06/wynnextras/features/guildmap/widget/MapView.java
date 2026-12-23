package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.SubpixImageRenderer;
import julianh06.wynnextras.utils.render.SubpixShapeRenderer;
import julianh06.wynnextras.utils.render.TextShadow;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** A port of SlateUI's NavigableViewport and MapView */
public class MapView extends Widget {

    public sealed interface Feature permits Tile, Area, Line, Label, Text, Marker, Dot, Warning, ItemText {
        String id();
    }

    /** A textured rectangle */
    public record Tile(String id, Identifier texture, double x, double z, double width, double height, float alpha)
            implements Feature {}

    /**
     * An axis-aligned rectangle such as a territory. Several fill colours split the fill into vertical bands.
     * {@code dash > 0} draws a dashed outline with that dash length in screen pixels
     */
    public record Area(String id, double x1, double z1, double x2, double z2, int[] fills, int outline,
                       float outlineWidth, float dash, boolean hitTarget) implements Feature {}

    /** A polyline through {@code points} (x0, z0, x1, z1, ...), width in screen pixels */
    public record Line(String id, double[] points, int color, float width, float dash) implements Feature {}

    /** Text centred on a world position, at a fixed screen size, hidden below {@code minZoom} */
    public record Label(String id, double x, double z, String text, int color, float scale, boolean shadow,
                        double minZoom) implements Feature {}

    /** Text whose topleft corner sits on a world position, at a fixed screen size */
    public record Text(String id, double x, double z, String text, int color, boolean shadow) implements Feature {}

    /**
     * An icon centred on a world position at a fixed screen size: a texture, or an item when texture is null
     */
    public record Marker(String id, double x, double z, Identifier texture, ItemStack item, int width, int height) implements Feature {
        public Marker(String id, double x, double z, Identifier texture, ItemStack item, int size) {
            this(id, x, z, texture, item, size, size);
        }
    }

    /** A filled circle on a world position, radius in screen pixels */
    public record Dot(String id, double x, double z, float radius, int color) implements Feature {}

    public record Warning(String id, double x, double z, float size, int color, Identifier icon, int iconTextureHeight,
                          double fitWidth, double fitHeight) implements Feature {}

    /**
     * A small item followed by text, the pair centred on a world position and moved down {@code offsetY} screen pixels;
     * {@code itemScale} shrinks the 16 px item
     */
    public record ItemText(String id, double x, double z, float offsetY, ItemStack item, float itemScale, String text, int color,
                           double fitWidth, double fitHeight)
            implements Feature {}

    private static final float PRESENCE_SECONDS = 0.24f;
    private static final float COLOR_SECONDS = 0.35f;
    private static final float REVEAL_SECONDS = 0.18f;

    /** Fades one detail in and out as zooming makes room for it or not */
    private static final class Reveal {
        private float level;
        private long frame = -1;
    }

    /** A feature as it is on screen, which outlives the feature itself while it fades out */
    private static final class Node {
        private final String key;
        private final Reveal whole = new Reveal(), outline = new Reveal(), bands = new Reveal();
        private Feature feature;
        private boolean leaving;
        private float presence;
        // The colours an area is moving away from, until blend reaches 1
        private int[] fromFills;
        private int fromOutline;
        private float blend = 1;

        Node(String key, Feature feature, float presence) {
            this.key = key;
            this.feature = feature;
            this.presence = presence;
        }

        void retarget(Feature next, boolean animated) {
            if (!animated) {
                presence = 1;
                blend = 1;
            } else if (feature instanceof Area a && next instanceof Area b
                    && (a.outline != b.outline || !Arrays.equals(a.fills, b.fills))) {
                int[] fills = fills(a);
                int outline = outline(a);
                fromFills = fills;
                fromOutline = outline;
                blend = 0;
            }

            feature = next;
        }

        int[] fills(Area a) {
            if (blend >= 1) {
                return a.fills;
            }

            return mixBands(fromFills, a.fills, Motion.easeOut(blend));
        }

        int outline(Area a) {
            if (blend >= 1) {
                return a.outline;
            }

            return UiTheme.lerpColor(fromOutline, a.outline, Motion.easeOut(blend));
        }

        boolean settled() {
            return !leaving && presence >= 1 && blend >= 1;
        }
    }

    private static final class Layer {
        private List<Feature> features = List.of();
        private boolean visible = true;
        // What is drawn: the features leaving, then the current ones in order
        private List<Node> nodes = List.of();
        private Map<String, Node> byKey = new LinkedHashMap<>();
        private final Reveal zoomReveal = new Reveal();
        private boolean moving;

        void update(List<Feature> next, boolean animated) {
            Map<String, Node> old = byKey, current = LinkedHashMap.newLinkedHashMap(next.size());
            List<Node> entering = new ArrayList<>(next.size());
            float start = 1;

            if (animated) {
                start = 0;
            }

            for (Feature feature : next) {
                String key = feature.id();

                while (current.containsKey(key)) {
                    key += "'";
                }

                Node node = old.remove(key);

                if (node == null) {
                    node = new Node(key, feature, start);
                } else {
                    node.retarget(feature, animated);
                    node.leaving = false;
                }

                current.put(key, node);
                entering.add(node);
            }

            List<Node> all = new ArrayList<>(entering.size() + old.size());

            if (animated) {
                for (Node node : old.values()) {
                    if (current.putIfAbsent(node.key, node) == null) {
                        node.leaving = true;
                        all.add(node);
                    }
                }
            }

            all.addAll(entering);
            features = next;
            nodes = all;
            byKey = current;
            moving = animated;
        }

        /** Moves every fade on by a frame and drops the features that are done leaving */
        void step(float dt, boolean animated) {
            if (!moving) {
                return;
            }

            if (!animated) {
                dt = Float.POSITIVE_INFINITY;
            }

            boolean settled = true;

            for (Node node : nodes) {
                node.presence = Motion.advance(node.presence, !node.leaving, dt / PRESENCE_SECONDS);
                node.blend = Motion.advance(node.blend, true, dt / COLOR_SECONDS);
                settled &= node.settled();
            }

            if (!settled) {
                nodes.removeIf(node -> {
                    boolean gone = node.leaving && node.presence <= 0;

                    if (gone) {
                        byKey.remove(node.key);
                    }

                    return gone;
                });
            }

            moving = !settled;
        }
    }

    /**
     * Blends two sets of fill bands. Sets of different sizes are cut into as many bands as both divide into, so two
     * colours melt into three without a jump
     */
    private static int[] mixBands(int[] from, int[] to, float t) {
        if (from == null || to == null || from.length == 0 || to.length == 0) {
            return to;
        }

        int count = Math.max(from.length, to.length);

        while (count % from.length != 0 || count % to.length != 0) {
            count++;
        }

        int[] mixed = new int[count];

        for (int i = 0; i < count; i++) {
            mixed[i] = UiTheme.lerpColor(from[i * from.length / count], to[i * to.length / count], t);
        }

        return mixed;
    }

    private static final long DOUBLE_CLICK_MS = 600;
    private static final double CLICK_SLOP_SQUARED = 16;
    private static final float SPRING = 14;
    private static final float POINTER_FOLLOW = 14;

    private final Map<String, Layer> layers = new LinkedHashMap<>();

    // SlateUI's view model: pan is the screen offset of world origin from the viewport centre
    private float panX, panY, zoom = 0.3f, minZoom = 0.03f, maxZoom = 6;
    private final Map<String, Float> layerMinZoom = new java.util.HashMap<>();
    private float targetPanX, targetPanY, targetZoom = 0.3f, panVelocityX, panVelocityY, zoomVelocity;
    private long lastFrame;
    private boolean animate = true;
    private float frameSeconds;
    private long frame;
    private float opacity = 1;
    // The fade of the feature being drawn, on top of the whole map's
    private float featureOpacity = 1;
    private Set<String> instantLayers = Set.of();
    private int background = 0x00000000;

    private boolean panning, clickCandidate;
    private double pressX, pressY, lastX, lastY;
    private String lastClickId;
    private long lastClickAt;
    private String hoveredId;
    private double mouseWorldX, mouseWorldZ;

    private float pointerX, pointerZ, pointerYaw, shownX, shownZ, shownYaw;
    private boolean pointerVisible, pointerSeeded;

    private DrawContext ctx;
    private Consumer<String> onHover, onSelect, onDoubleClick;
    private RightClick onRightClick;
    private Runnable onViewChanged;

    @FunctionalInterface
    public interface RightClick {
        /** {@code id} is null when the click hit no target */
        void accept(String id, double worldX, double worldZ, double screenX, double screenY);
    }

    public MapView() {
        super(0, 0, 0, 0);
    }

    // Configs
    public MapView zoomRange(double min, double max) {
        minZoom = (float) Math.max(0.01, Math.min(min, max));
        maxZoom = (float) Math.max(minZoom, max);
        zoom = targetZoom = clamp(zoom, minZoom, maxZoom);

        return this;
    }

    public MapView background(int argb) {
        background = argb;

        return this;
    }

    /** With animation off every move lands at once, like SlateUI's reduce motion */
    public MapView animate(boolean animate) {
        this.animate = animate;

        return this;
    }

    /** Layers whose features appear, change and disappear at once */
    public MapView instantLayers(String... names) {
        instantLayers = Set.of(names);

        return this;
    }

    /** Multiplies every colour's alpha, used for the open and close fade */
    public MapView opacity(float opacity) {
        this.opacity = Math.clamp(opacity, 0f, 1f);

        return this;
    }

    public MapView onHover(Consumer<String> listener) {
        onHover = listener;

        return this;
    }

    public MapView onSelect(Consumer<String> listener) {
        onSelect = listener;

        return this;
    }

    public MapView onDoubleClick(Consumer<String> listener) {
        onDoubleClick = listener;

        return this;
    }

    public MapView onRightClick(RightClick listener) {
        onRightClick = listener;

        return this;
    }

    public MapView onViewChanged(Runnable listener) {
        onViewChanged = listener;

        return this;
    }

    public void pointer(double x, double z, float yawDegrees, boolean visible) {
        pointerX = (float) x;
        pointerZ = (float) z;
        pointerYaw = yawDegrees;
        pointerVisible = visible;

        if (visible && !pointerSeeded) {
            shownX = pointerX;
            shownZ = pointerZ;
            shownYaw = pointerYaw;
            pointerSeeded = true;
        }

        if (!visible) {
            pointerSeeded = false;
        }
    }

    /**
     * Replaces a layer's features. Ones new to the layer fade in, ones gone from it fade out, and areas whose colours
     * changed ease over to them; features are told apart by id
     */
    public void setLayer(String name, List<? extends Feature> features) {
        Layer layer = layers.get(name);
        // A layer's first features come in with the map's own opening fade
        boolean animated = animate && layer != null && !instantLayers.contains(name);

        if (layer == null) {
            layer = new Layer();
            layers.put(name, layer);
        }

        layer.update(List.copyOf(features), animated);
    }

    /** The layer is skipped while zoomed out further than this */
    public void setLayerMinZoom(String name, double minZoom) {
        layerMinZoom.put(name, (float) minZoom);
    }

    public void setLayerVisible(String name, boolean visible) {
        Layer old = layers.get(name);

        if (old != null) {
            old.visible = visible;
        }
    }

    public void removeLayer(String name) {
        layers.remove(name);
    }

    public void clearLayers() {
        layers.clear();
    }

    // Viewport
    public double centerX() {
        return -panX / zoom;
    }

    public double centerZ() {
        return -panY / zoom;
    }

    public double zoom() {
        return zoom;
    }

    public String hoveredId() {
        return hoveredId;
    }

    public double mouseWorldX() {
        return mouseWorldX;
    }

    public double mouseWorldZ() {
        return mouseWorldZ;
    }

    public boolean isPanning() {
        return panning;
    }

    /** True once a held press has moved past the click slop, so a plain click is not a drag */
    public boolean isDragging() {
        return panning && !clickCandidate;
    }

    /** Jumps to a view at once */
    public void setView(double centerX, double centerZ, double zoom) {
        this.zoom = targetZoom = clamp((float) zoom, minZoom, maxZoom);
        panX = targetPanX = (float) (-centerX * this.zoom);
        panY = targetPanY = (float) (-centerZ * this.zoom);
        panVelocityX = panVelocityY = zoomVelocity = 0;
        viewChanged();
    }

    /** Eases to a view */
    public void animateTo(double centerX, double centerZ, double zoom) {
        targetZoom = clamp((float) zoom, minZoom, maxZoom);
        targetPanX = (float) (-centerX * targetZoom);
        targetPanY = (float) (-centerZ * targetZoom);

        if (!animate) {
            setView(centerX, centerZ, zoom);
        }
    }

    public void setZoom(double zoom) {
        setView(centerX(), centerZ(), zoom);
    }

    /** Centres and zooms so the world rectangle fills the viewport, with {@code padding} screen pixels spare */
    public void fit(double x1, double z1, double x2, double z2, int padding) {
        double w = Math.max(1, Math.abs(x2 - x1)), h = Math.max(1, Math.abs(z2 - z1));
        double zx = Math.max(1, width - padding * 2) / w, zz = Math.max(1, height - padding * 2) / h;
        animateTo((x1 + x2) / 2, (z1 + z2) / 2, Math.min(zx, zz));
    }

    /** Zooms towards the cursor by {@code factor}, keeping the world point under it in place */
    public void zoomAt(double screenX, double screenY, double factor) {
        double worldX = toWorldX(screenX), worldZ = toWorldZ(screenY);
        targetZoom = clamp((float) (targetZoom * factor), minZoom, maxZoom);
        targetPanX = (float) (screenX - x - width / 2.0 - worldX * targetZoom);
        targetPanY = (float) (screenY - y - height / 2.0 - worldZ * targetZoom);

        if (!animate) {
            snap();
        }
    }

    public float toScreenX(double worldX) {
        return (float) (x + width / 2.0 + panX + worldX * zoom);
    }

    public float toScreenY(double worldZ) {
        return (float) (y + height / 2.0 + panY + worldZ * zoom);
    }

    public double toWorldX(double screenX) {
        return (screenX - x - width / 2.0 - panX) / zoom;
    }

    public double toWorldZ(double screenY) {
        return (screenY - y - height / 2.0 - panY) / zoom;
    }

    private void snap() {
        boolean changed = zoom != targetZoom || panX != targetPanX || panY != targetPanY;
        zoom = targetZoom;
        panX = targetPanX;
        panY = targetPanY;
        panVelocityX = panVelocityY = zoomVelocity = 0;

        if (changed) {
            viewChanged();
        }
    }

    private void viewChanged() {
        if (onViewChanged != null) {
            onViewChanged.run();
        }
    }

    /** Topmost hit target area */
    public String hitTest(double screenX, double screenY) {
        double wx = toWorldX(screenX), wz = toWorldZ(screenY);
        List<Layer> ordered = new ArrayList<>(layers.values());

        for (int l = ordered.size() - 1; l >= 0; l--) {
            Layer layer = ordered.get(l);

            if (!layer.visible) {
                continue;
            }

            for (int i = layer.features.size() - 1; i >= 0; i--) {
                if (layer.features.get(i) instanceof Area a && a.hitTarget
                        && wx >= Math.min(a.x1, a.x2) && wx <= Math.max(a.x1, a.x2)
                        && wz >= Math.min(a.z1, a.z2) && wz <= Math.max(a.z1, a.z2)) {
                    return a.id;
                }
            }
        }

        return null;
    }

    // Animation, run once per frame
    private void step() {
        long now = System.nanoTime();
        float dt;

        if (lastFrame == 0) {
            dt = 1f / 60f;
        } else {
            dt = Math.clamp((now - lastFrame) / 1_000_000_000f, 0f, 0.05f);
        }

        lastFrame = now;
        frameSeconds = dt;
        frame++;

        if (!animate) {
            snap();
        } else if (!panning) {
            float[] z = spring(zoom, zoomVelocity, targetZoom, dt);
            float[] px = spring(panX, panVelocityX, targetPanX, dt);
            float[] py = spring(panY, panVelocityY, targetPanY, dt);
            zoom = z[0];
            zoomVelocity = z[1];
            panX = px[0];
            panVelocityX = px[1];
            panY = py[0];
            panVelocityY = py[1];
            boolean moving = Math.abs(zoom - targetZoom) > .0001f || Math.abs(panX - targetPanX) > .001f
                    || Math.abs(panY - targetPanY) > .001f;

            if (moving) {
                viewChanged();
            } else {
                snap();
            }
        }

        if (pointerVisible) {
            float follow = 1;

            if (animate) {
                follow = 1 - (float) Math.exp(-POINTER_FOLLOW * dt);
            }

            shownX += (pointerX - shownX) * follow;
            shownZ += (pointerZ - shownZ) * follow;
            float turn = ((pointerYaw - shownYaw + 540) % 360) - 180;
            shownYaw += turn * follow;
        }
    }

    /** Critically damped spring step, ported from SlateUI */
    private static float[] spring(float value, float velocity, float target, float dt) {
        float offset = value - target, decay = (float) Math.exp(-SPRING * dt);
        float nextOffset = (offset + (velocity + SPRING * offset) * dt) * decay;
        float nextVelocity = (velocity - SPRING * (velocity + SPRING * offset) * dt) * decay;

        return new float[]{target + nextOffset, nextVelocity};
    }

    // Input
    private boolean inside(double mx, double my) {
        return visible && mx >= x && my >= y && mx < x + width && my < y + height;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !enabled) {
            return false;
        }

        if (super.mouseClicked(mx, my, button)) {
            return true;
        }

        if (!inside(mx, my)) {
            return false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            panning = true;
            clickCandidate = true;
            pressX = lastX = mx;
            pressY = lastY = my;
            targetPanX = panX;
            targetPanY = panY;
            targetZoom = zoom;
            panVelocityX = panVelocityY = zoomVelocity = 0;

            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && onRightClick != null) {
            onRightClick.accept(hitTest(mx, my), toWorldX(mx), toWorldZ(my), mx, my);

            return true;
        }

        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!panning || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(mx, my, button, dx, dy);
        }

        double ox = mx - pressX, oy = my - pressY;

        if (ox * ox + oy * oy > CLICK_SLOP_SQUARED) {
            clickCandidate = false;
        }

        panX += (float) (mx - lastX);
        panY += (float) (my - lastY);
        targetPanX = panX;
        targetPanY = panY;
        lastX = mx;
        lastY = my;
        viewChanged();

        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (!panning || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(mx, my, button);
        }

        boolean click = clickCandidate && inside(mx, my);
        panning = false;
        clickCandidate = false;

        if (!click) {
            return true;
        }

        String id = hitTest(mx, my);
        long now = System.currentTimeMillis();
        boolean doubleClick = id != null && id.equals(lastClickId) && now - lastClickAt <= DOUBLE_CLICK_MS;

        if (doubleClick) {
            lastClickId = null;

            if (onDoubleClick != null) {
                onDoubleClick.accept(id);
            }
        } else {
            lastClickId = id;
            lastClickAt = now;
        }

        if (onSelect != null) {
            onSelect.accept(id);
        }

        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (super.mouseScrolled(mx, my, delta)) {
            return true;
        }

        if (!inside(mx, my) || delta == 0) {
            return false;
        }

        zoomAt(mx, my, Math.exp(delta * 0.12));

        return true;
    }

    // Drawing
    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        if (width <= 0 || height <= 0) {
            return;
        }

        this.ctx = ctx;
        step();

        String hover = null;

        if (inside(mouseX, mouseY) && !panning) {
            hover = hitTest(mouseX, mouseY);
        }

        mouseWorldX = toWorldX(mouseX);
        mouseWorldZ = toWorldZ(mouseY);

        if (!Objects.equals(hover, hoveredId)) {
            hoveredId = hover;

            if (onHover != null) {
                onHover.accept(hover);
            }
        }

        ui.enableScissor(x, y, x + width, y + height);

        try {
            if ((background >>> 24) != 0) {
                ui.fill(x, y, x + width, y + height, fade(background));
            }

            for (Map.Entry<String, Layer> entry : layers.entrySet()) {
                Layer layer = entry.getValue();
                layer.step(frameSeconds, animate);

                if (!layer.visible) {
                    continue;
                }

                Float layerMin = layerMinZoom.get(entry.getKey());
                float layerOpacity = reveal(layer.zoomReveal, layerMin == null || zoom >= layerMin);

                if (layerOpacity <= 0) {
                    continue;
                }

                for (Node node : layer.nodes) {
                    featureOpacity = layerOpacity * Motion.easeInOut(node.presence);

                    if (featureOpacity > 0) {
                        draw(node);
                    }
                }

                featureOpacity = 1;

                if (entry.getKey().equals("tiles")) {
                    ctx.createNewRootLayer();
                }
            }

            drawPointer();
        } finally {
            ui.disableScissor();
        }

        ctx.createNewRootLayer();
    }

    /** How far a detail is faded in, moving a frame towards {@code shown}; it starts there when it was not drawn last frame */
    private float reveal(Reveal reveal, boolean shown) {
        float amount = frameSeconds / REVEAL_SECONDS;

        if (!animate || reveal.frame != frame - 1) {
            amount = 1;
        }

        reveal.level = Motion.advance(reveal.level, shown, amount);
        reveal.frame = frame;

        return Motion.easeInOut(reveal.level);
    }

    /** Applies a feature's own zoom fade; false when nothing of it is left to draw */
    private boolean revealed(Node node, boolean shown) {
        featureOpacity *= reveal(node.whole, shown);

        return featureOpacity > 0;
    }

    private void draw(Node node) {
        switch (node.feature) {
            case Tile t -> {
                float sx = toScreenX(t.x), sy = toScreenY(t.z);
                float sw = (float) (t.width * zoom), sh = (float) (t.height * zoom);

                if (sw < 1 || sh < 1 || offscreen(sx, sy, sx + sw, sy + sh)) {
                    return;
                }

                int alpha = Math.round(255 * t.alpha * alpha());
                int textureWidth = (int) Math.round(t.width), textureHeight = (int) Math.round(t.height);
                // Neighbouring tiles share an edge on a fractional pixel; one framebuffer pixel of overlap hides the seam
                float overlap = 1 / pixelScale();
                SubpixImageRenderer.drawTexture(ctx, RenderPipelines.GUI_TEXTURED, t.texture, sx, sy, 0, 0,
                        sw + overlap, sh + overlap,
                        textureWidth, textureHeight, textureWidth, textureHeight, alpha << 24 | 0xFFFFFF);
            }

            case Area a -> {
                drawArea(a, node);
            }

            case Line l -> {
                double[] p = l.points;
                float width = Math.max(.6f, l.width);

                if (l.dash <= 0) {
                    float[] points = new float[p.length];
                    float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
                    float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;

                    for (int i = 0; i + 1 < p.length; i += 2) {
                        points[i] = toScreenX(p[i]);
                        points[i + 1] = toScreenY(p[i + 1]);
                        minX = Math.min(minX, points[i]);
                        maxX = Math.max(maxX, points[i]);
                        minY = Math.min(minY, points[i + 1]);
                        maxY = Math.max(maxY, points[i + 1]);
                    }

                    float pad = width + 3;

                    if (offscreen(minX - pad, minY - pad, maxX + pad, maxY + pad)
                            || !revealed(node, Math.max(maxX - minX, maxY - minY) >= LINE_MIN_PIXELS)) {
                        return;
                    }

                    SubpixShapeRenderer.path(ctx, points, width, false, color(l.color).asInt());

                    return;
                }

                for (int i = 0; i + 3 < p.length; i += 2) {
                    float x1 = toScreenX(p[i]), y1 = toScreenY(p[i + 1]);
                    float x2 = toScreenX(p[i + 2]), y2 = toScreenY(p[i + 3]);

                    if (Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)) < LINE_MIN_PIXELS) {
                        continue;
                    }

                    float pad = l.width + 3;

                    if (offscreen(Math.min(x1, x2) - pad, Math.min(y1, y2) - pad, Math.max(x1, x2) + pad, Math.max(y1, y2) + pad)) {
                        continue;
                    }

                    segment(x1, y1, x2, y2, width, l.dash, color(l.color));
                }
            }

            case Label lb -> {
                if (lb.text.isEmpty()) {
                    return;
                }

                float sx = toScreenX(lb.x), sy = toScreenY(lb.z);

                if (offscreen(sx - 100, sy - 10, sx + 100, sy + 10) || !revealed(node, zoom >= lb.minZoom)) {
                    return;
                }

                ui.drawText(lb.text, sx, sy, color(lb.color), HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE,
                        shadow(lb.shadow), lb.scale * ui.getScaleFactorF());
            }

            case Text t -> {
                if (t.text.isEmpty()) {
                    return;
                }

                float sx = toScreenX(t.x), sy = toScreenY(t.z);

                if (offscreen(sx - 200, sy - 10, sx + 200, sy + 10)) {
                    return;
                }

                ui.drawText(t.text, sx, sy, color(t.color), HorizontalAlignment.LEFT, VerticalAlignment.TOP,
                        shadow(t.shadow), ui.getScaleFactorF());
            }

            case Marker m -> {
                float sx = toScreenX(m.x) - m.width / 2f, sy = toScreenY(m.z) - m.height / 2f;

                if (offscreen(sx, sy, sx + m.width, sy + m.height)) {
                    return;
                }

                if (m.texture != null) {
                    ui.drawImage(m.texture, sx, sy, m.width, m.height, alpha());
                } else if (m.item != null) {
                    drawItem(m.item, sx + m.width / 2f, sy + m.height / 2f, 1);
                }
            }

            case Dot d -> {
                float sx = toScreenX(d.x), sy = toScreenY(d.z);

                if (offscreen(sx - d.radius, sy - d.radius, sx + d.radius, sy + d.radius)) {
                    return;
                }

                fillCircle(sx, sy, d.radius, fade(d.color));
            }

            case ItemText it -> {
                drawItemText(it, node);
            }

            case Warning w -> {
                float right = toScreenX(w.x) - 2, top = toScreenY(w.z) + 2, left = right - w.size, bottom = top + w.size * 0.9f;

                if (offscreen(left, top, right, bottom)
                        || !revealed(node, w.fitWidth * zoom >= w.size * 2 && w.fitHeight * zoom >= w.size * 2)) {
                    return;
                }

                if (w.icon != null) {
                    int alpha = Math.round(255 * alpha());
                    SubpixImageRenderer.drawTexture(ctx, RenderPipelines.GUI_TEXTURED, w.icon, left, top, 0, 0,
                            w.size, w.size, 16, 16, 16, w.iconTextureHeight, alpha << 24 | 0xFFFFFF);

                    return;
                }

                float mid = (left + right) / 2;
                fillTriangle(new float[]{mid, top - 1.2f, right + 1.4f, bottom + 0.8f, left - 1.4f, bottom + 0.8f}, fade(0xFF1A1A1A));
                fillTriangle(new float[]{mid, top, right, bottom, left, bottom}, fade(w.color));
                ui.drawText("!", mid, top + w.size * 0.55f, color(0xFFFFFFFF), HorizontalAlignment.CENTER,
                        VerticalAlignment.MIDDLE, TextShadow.NONE, ui.getScaleFactorF());
            }
        }
    }

    /** Items cannot be drawn see-through, so they grow and shrink with their fade instead */
    private void drawItem(ItemStack item, float centreX, float centreY, float scale) {
        float shown = scale * featureOpacity;

        if (shown < 0.02f) {
            return;
        }

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(centreX - 8 * shown, centreY - 8 * shown);
        ctx.getMatrices().scale(shown, shown);
        ctx.drawItem(item, 0, 0);
        ctx.getMatrices().popMatrix();
    }

    private void drawItemText(ItemText it, Node node) {
        // Without an item only the text is drawn, centred the same way
        float itemSize = 0;
        float gap = 0;

        if (it.item != null) {
            itemSize = 16 * it.itemScale;
            gap = 2;
        }

        float centreX = toScreenX(it.x), centreY = toScreenY(it.z) + it.offsetY;
        float reach = (float) (it.fitWidth * zoom * ITEM_TEXT_OVERFLOW) / 2 + 24;

        // Off screen, before anything is measured
        if (offscreen(centreX - reach, centreY - 16, centreX + reach, centreY + 16)) {
            return;
        }

        int colon = it.id.indexOf(':');
        boolean hoveredTerritory = hoveredId != null && colon >= 0 && it.id.length() - colon - 1 == hoveredId.length()
                && it.id.startsWith(hoveredId, colon + 1);
        float lineHeight = Math.max(itemSize, 9);

        // Culled once the territory is well smaller than the line, so the text may spill over its edges a little;
        // the hovered territory always shows its text. Too tall needs no text width, so most zoomed out texts end here
        boolean fits = hoveredTerritory
                || it.fitHeight * zoom * ITEM_TEXT_OVERFLOW >= (Math.abs(it.offsetY) + lineHeight) * 2
                && it.fitWidth * zoom * ITEM_TEXT_OVERFLOW >= itemSize + gap + textWidth(it.text);

        if (!revealed(node, fits)) {
            return;
        }

        float total = itemSize + gap + textWidth(it.text);
        float left = centreX - total / 2, mid = centreY;

        if (offscreen(left, mid - lineHeight / 2, left + total, mid + lineHeight / 2)) {
            return;
        }

        if (it.item != null) {
            drawItem(it.item, left + itemSize / 2, mid, it.itemScale);
        }

        ui.drawText(it.text, left + itemSize + gap, mid, color(it.color), HorizontalAlignment.LEFT, VerticalAlignment.MIDDLE,
                TextShadow.NORMAL, ui.getScaleFactorF());
    }

    private final Map<String, Integer> textWidths = new java.util.HashMap<>();

    private int textWidth(String text) {
        Integer cached = textWidths.get(text);

        if (cached != null) {
            return cached;
        }

        if (textWidths.size() > 4096) {
            textWidths.clear();
        }

        int width = MinecraftClient.getInstance().textRenderer.getWidth(text);
        textWidths.put(text, width);

        return width;
    }

    private static TextShadow shadow(boolean shadow) {
        if (shadow) {
            return TextShadow.NORMAL;
        }

        return TextShadow.NONE;
    }

    private static final float OUTLINE_MIN_PIXELS = 8;
    // Dashes on a small outline cost a line each and read as solid anyway
    private static final float DASH_MIN_PIXELS = 28;
    // Fill bands narrower than this merge into the first colour
    private static final float BAND_MIN_PIXELS = 3;
    private static final float LINE_MIN_PIXELS = 4;
    // How far past the territory's own size centred texts may reach before they hide
    private static final float ITEM_TEXT_OVERFLOW = 1.6f;

    private void drawArea(Area a, Node node) {
        float left = toScreenX(Math.min(a.x1, a.x2)), top = toScreenY(Math.min(a.z1, a.z2));
        float right = toScreenX(Math.max(a.x1, a.x2)), bottom = toScreenY(Math.max(a.z1, a.z2));
        float pad = a.outlineWidth + 3;

        if (offscreen(left - pad, top - pad, right + pad, bottom + pad)) {
            return;
        }

        float w = right - left, h = bottom - top;

        if (!revealed(node, Math.max(w, h) >= 1.2f)) {
            return;
        }

        if (a.fills != null && a.fills.length > 0) {
            int[] fills = node.fills(a);
            // Bands too narrow to tell apart melt into the first colour
            float split = reveal(node.bands, w / a.fills.length >= BAND_MIN_PIXELS);
            int bands = fills.length;

            if (split <= 0) {
                bands = 1;
            }

            float band = w / bands;

            for (int i = 0; i < bands; i++) {
                int fill = fills[i];

                if (split < 1) {
                    fill = UiTheme.lerpColor(fills[0], fill, split);
                }

                if ((fill >>> 24) == 0) {
                    continue;
                }

                ui.fill(left + band * i, top, left + band * (i + 1), bottom, fade(fill));
            }
        }

        int outline = node.outline(a);

        if ((outline >>> 24) == 0 || a.outlineWidth <= 0) {
            return;
        }

        // Outlines of territories a few pixels across only darken the fill, at four rectangles each
        featureOpacity *= reveal(node.outline, Math.min(w, h) >= OUTLINE_MIN_PIXELS);

        if (featureOpacity > 0) {
            CustomColor c = color(outline);
            float t = Math.max(1, a.outlineWidth);

            if (a.dash <= 0 || Math.min(w, h) < DASH_MIN_PIXELS) {
                int argb = fade(outline);
                ui.fill(left, top, right, top + t, argb);
                ui.fill(left, bottom - t, right, bottom, argb);
                ui.fill(left, top + t, left + t, bottom - t, argb);
                ui.fill(right - t, top + t, right, bottom - t, argb);
            } else {
                float half = t / 2;
                segment(left, top + half, right, top + half, t, a.dash, c);
                segment(left, bottom - half, right, bottom - half, t, a.dash, c);
                segment(left + half, top, left + half, bottom, t, a.dash, c);
                segment(right - half, top, right - half, bottom, t, a.dash, c);
            }
        }
    }

    /** White dot with a black outline, a sonar aura, and an arrowhead facing the look direction */
    private void drawPointer() {
        if (!pointerVisible) {
            return;
        }

        float x = toScreenX(shownX), y = toScreenY(shownZ);

        if (offscreen(x - 40, y - 40, x + 40, y + 40)) {
            return;
        }

        double time = System.nanoTime() / 1e9;

        for (int i = 0; i < 2; i++) {
            float phase;

            if (animate) {
                phase = (float) ((time / 2.6 + i * .5) % 1);
            } else {
                phase = .35f + i * .35f;
            }

            float radius = 8 + 26 * phase, alpha = .34f * (1 - phase) * (1 - phase);
            fillCircle(x, y, radius, fade((int) (alpha * 255) << 24 | 0xFFFFFF));
        }

        double yaw = Math.toRadians(shownYaw);
        float dx = (float) -Math.sin(yaw), dz = (float) Math.cos(yaw), px = -dz, pz = dx;
        fillTriangle(arrow(x, y, dx, dz, px, pz, 15.5f, 6.8f, 5.6f), fade(0xFF000000));
        fillTriangle(arrow(x, y, dx, dz, px, pz, 14.2f, 7.4f, 4.3f), fade(0xFFFFFFFF));
        fillCircle(x, y, 6.6f, fade(0xFF000000));
        fillCircle(x, y, 5.1f, fade(0xFFFFFFFF));
    }

    private static float[] arrow(float x, float z, float dx, float dz, float px, float pz, float tip, float base, float half) {
        float tx = x + dx * tip, tz = z + dz * tip, bx = x + dx * base, bz = z + dz * base, hx = px * half, hz = pz * half;

        return new float[]{tx, tz, bx + hx, bz + hz, bx - hx, bz - hz};
    }

    /** A straight line, or a dashed one with equal dash and gap lengths */
    private void segment(float x1, float y1, float x2, float y2, float width, float dash, CustomColor color) {
        if (dash <= 0) {
            line(x1, y1, x2, y2, width, color);

            return;
        }

        double length = Math.hypot(x2 - x1, y2 - y1);

        if (length <= 0) {
            return;
        }

        double ux = (x2 - x1) / length, uy = (y2 - y1) / length;
        int steps = 0;

        for (double d = 0; d < length && steps < 400; d += dash * 2, steps++) {
            double end = Math.min(length, d + dash);
            line((float) (x1 + ux * d), (float) (y1 + uy * d), (float) (x1 + ux * end), (float) (y1 + uy * end), width, color);
        }
    }

    private void line(float x1, float y1, float x2, float y2, float width, CustomColor color) {
        SubpixShapeRenderer.line(ctx, x1, y1, x2, y2, width, color.asInt());
    }

    private float pixelScale() {
        return (float) MinecraftClient.getInstance().getWindow().getScaleFactor() * ctx.getMatrices().m00();
    }

    private void fillCircle(float cx, float cy, float r, int argb) {
        SubpixShapeRenderer.circle(ctx, cx, cy, r, argb);
    }

    private void fillTriangle(float[] p, int argb) {
        SubpixShapeRenderer.polygon(ctx, p, argb);
    }

    private boolean offscreen(float left, float top, float right, float bottom) {
        return right < x || bottom < y || left > x + width || top > y + height;
    }

    private float alpha() {
        return opacity * featureOpacity;
    }

    private int fade(int argb) {
        int a = Math.round((argb >>> 24) * alpha());

        return a << 24 | (argb & 0xFFFFFF);
    }

    private CustomColor color(int argb) {
        int a = Math.round((argb >>> 24) * alpha());

        return new CustomColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, a);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Parses "#rrggbb" or "#aarrggbb" into ARGB, applying {@code alpha} (0-1) to the result */
    public static int argb(String hex, double alpha) {
        String h;

        if (hex == null) {
            h = "808080";
        } else if (hex.startsWith("#")) {
            h = hex.substring(1);
        } else {
            h = hex;
        }

        if (h.length() != 6 && h.length() != 8) {
            h = "808080";
        }

        long value;

        try {
            value = Long.parseLong(h, 16);
        } catch (NumberFormatException e) {
            value = 0x808080;
            h = "808080";
        }

        int a = 0xFF;

        if (h.length() == 8) {
            a = (int) (value >>> 24 & 0xFF);
        }

        a = (int) Math.round(a * Math.clamp(alpha, 0, 1));

        return a << 24 | (int) (value & 0xFFFFFF);
    }
}
