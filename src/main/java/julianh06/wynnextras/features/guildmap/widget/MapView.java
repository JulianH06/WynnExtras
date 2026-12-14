package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.TextShadow;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** A port of SlateUI's NavigableViewport and MapView */
public class MapView extends Widget {

    public sealed interface Feature permits Tile, Area, Line, Label, Marker {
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

    /** A polyline through {@code points} (x0, z0, x1, z1, ...) */
    public record Line(String id, double[] points, int color, float width, float dash) implements Feature {}

    /** Text centred on a world position, at a fixed screen size, hidden below {@code minZoom} */
    public record Label(String id, double x, double z, String text, int color, float scale, boolean shadow,
                        double minZoom) implements Feature {}

    /**
     * An icon centred on a world position at a fixed screen size: a texture, or an item when texture is null
     */
    public record Marker(String id, double x, double z, Identifier texture, ItemStack item, int width, int height) implements Feature {
        public Marker(String id, double x, double z, Identifier texture, ItemStack item, int size) {
            this(id, x, z, texture, item, size, size);
        }
    }

    private record Layer(List<Feature> features, boolean visible) {}

    private static final long DOUBLE_CLICK_MS = 300;
    private static final double DRAG_THRESHOLD = 3;

    private final Map<String, Layer> layers = new LinkedHashMap<>();
    private double centerX, centerZ;
    private double zoom = 0.3, minZoom = 0.03, maxZoom = 6;
    private int background = 0x00000000;

    private boolean pressed, panning;
    private double pressX, pressY, lastX, lastY;
    private String lastClickId;
    private long lastClickAt;
    private String hoveredId;
    private double mouseWorldX, mouseWorldZ;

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
        minZoom = min;
        maxZoom = max;
        setZoom(zoom);

        return this;
    }

    public MapView background(int argb) {
        background = argb;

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

    /** Replaces a layer's features */
    public void setLayer(String name, List<? extends Feature> features) {
        Layer old = layers.get(name);
        layers.put(name, new Layer(List.copyOf(features), old == null || old.visible));
    }

    public void setLayerVisible(String name, boolean visible) {
        Layer old = layers.get(name);

        if (old != null) {
            layers.put(name, new Layer(old.features, visible));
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
        return centerX;
    }

    public double centerZ() {
        return centerZ;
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

    public void setView(double centerX, double centerZ, double zoom) {
        this.centerX = centerX;
        this.centerZ = centerZ;
        setZoom(zoom);
    }

    public void setZoom(double zoom) {
        this.zoom = Math.clamp(zoom, minZoom, maxZoom);
        viewChanged();
    }

    /** Centres and zooms so the world rectangle fills the viewport, with {@code padding} screen pixels spare */
    public void fit(double x1, double z1, double x2, double z2, int padding) {
        double w = Math.max(1, Math.abs(x2 - x1)), h = Math.max(1, Math.abs(z2 - z1));
        double zx = Math.max(1, width - padding * 2) / w, zz = Math.max(1, height - padding * 2) / h;
        setView((x1 + x2) / 2, (z1 + z2) / 2, Math.min(zx, zz));
    }

    /** Zooms by {@code factor} */
    public void zoomAt(double screenX, double screenY, double factor) {
        double wx = toWorldX(screenX), wz = toWorldZ(screenY);
        zoom = Math.clamp(zoom * factor, minZoom, maxZoom);
        centerX = wx - (screenX - x - width / 2.0) / zoom;
        centerZ = wz - (screenY - y - height / 2.0) / zoom;
        viewChanged();
    }

    public float toScreenX(double worldX) {
        return (float) (x + width / 2.0 + (worldX - centerX) * zoom);
    }

    public float toScreenY(double worldZ) {
        return (float) (y + height / 2.0 + (worldZ - centerZ) * zoom);
    }

    public double toWorldX(double screenX) {
        return centerX + (screenX - x - width / 2.0) / zoom;
    }

    public double toWorldZ(double screenY) {
        return centerZ + (screenY - y - height / 2.0) / zoom;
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
                if (layer.features.get(i) instanceof Area a &&
                    a.hitTarget && wx >= Math.min(a.x1, a.x2) &&
                    wx <= Math.max(a.x1, a.x2) && wz >= Math.min(a.z1, a.z2) &&
                     wz <= Math.max(a.z1, a.z2)) {

                    return a.id;
                }
            }
        }

        return null;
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
            pressed = true;
            panning = false;
            pressX = lastX = mx;
            pressY = lastY = my;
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
        if (!pressed || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(mx, my, button, dx, dy);
        }
        
        if (!panning && Math.hypot(mx - pressX, my - pressY) >= DRAG_THRESHOLD) {
            panning = true;
        }
        
        if (panning) {
            centerX -= (mx - lastX) / zoom;
            centerZ -= (my - lastY) / zoom;
            viewChanged();
        }

        lastX = mx;
        lastY = my;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (!pressed || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(mx, my, button);
        }

        pressed = false;
        
        if (panning) {
            panning = false;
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
            
            if (onSelect != null) {
                onSelect.accept(id);
            }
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

        zoomAt(mx, my, Math.pow(1.15, delta));

        return true;
    }

    public boolean isPanning() {
        return panning;
    }

    // Drawing
    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        if (width <= 0 || height <= 0) {
            return;
        }
        
        String hover = inside(mouseX, mouseY) && !panning ? hitTest(mouseX, mouseY) : null;
        mouseWorldX = toWorldX(mouseX);
        mouseWorldZ = toWorldZ(mouseY);
        
        if (!java.util.Objects.equals(hover, hoveredId)) {
            hoveredId = hover;
            
            if (onHover != null) {
                onHover.accept(hover);
            }
        }

        ui.enableScissor(x, y, x + width, y + height);
        try {
            if ((background >>> 24) != 0) {
                ui.fill(x, y, x + width, y + height, background);
            }

            for (Layer layer : layers.values()) {
                if (!layer.visible) continue;
                for (Feature feature : layer.features) draw(feature);
            }
        } finally {
            ui.disableScissor();
        }
    }

    private void draw(Feature feature) {
        switch (feature) {
            case Tile t -> {
                float sx = toScreenX(t.x), sy = toScreenY(t.z);
                float sw = (float) (t.width * zoom), sh = (float) (t.height * zoom);
                
                if (sw < 1 || sh < 1 || offscreen(sx, sy, sx + sw, sy + sh)) {
                    return;
                }

                ui.drawImage(t.texture, sx, sy, sw, sh, t.alpha);
            }

            case Area a -> drawArea(a);

            case Line l -> {
                for (int i = 0; i + 3 < l.points.length; i += 2) {
                    float x1 = toScreenX(l.points[i]), y1 = toScreenY(l.points[i + 1]);
                    float x2 = toScreenX(l.points[i + 2]), y2 = toScreenY(l.points[i + 3]);
                    
                    if (offscreen(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2))) {
                        continue;
                    }

                    segment(x1, y1, x2, y2, l.width, l.dash, color(l.color));
                }
            }

            case Label lb -> {
                if (zoom < lb.minZoom || lb.text.isEmpty()) {
                    return;
                }
                
                float sx = toScreenX(lb.x), sy = toScreenY(lb.z);
                if (offscreen(sx - 100, sy - 10, sx + 100, sy + 10)) {
                    return;
                }
                ui.drawText(lb.text, sx, sy, color(lb.color), HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE,
                        lb.shadow ? TextShadow.NORMAL : TextShadow.NONE, lb.scale * ui.getScaleFactorF());
            }

            case Marker m -> {
                float sx = toScreenX(m.x) - m.width / 2f, sy = toScreenY(m.z) - m.height / 2f;
                
                if (offscreen(sx, sy, sx + m.width, sy + m.height)) {
                    return;
                }

                if (m.texture != null) {
                    ui.drawImage(m.texture, sx, sy, m.width, m.height);
                } else if (m.item != null) {
                    ui.drawItem(m.item, Math.round(sx + (m.width - 16) / 2f), Math.round(sy + (m.height - 16) / 2f));
                }
            }
        }
    }

    private void drawArea(Area a) {
        float left = toScreenX(Math.min(a.x1, a.x2)), top = toScreenY(Math.min(a.z1, a.z2));
        float right = toScreenX(Math.max(a.x1, a.x2)), bottom = toScreenY(Math.max(a.z1, a.z2));
        
        if (offscreen(left, top, right, bottom)) {
            return;
        }

        float w = right - left, h = bottom - top;

        if (a.fills != null && a.fills.length > 0) {
            float band = w / a.fills.length;

            for (int i = 0; i < a.fills.length; i++) {
                if ((a.fills[i] >>> 24) == 0) continue;
                ui.drawRect(left + band * i, top, band, h, color(a.fills[i]));
            }
        }
        
        if ((a.outline >>> 24) != 0 && a.outlineWidth > 0) {
            CustomColor c = color(a.outline);
            float t = a.outlineWidth;

            if (a.dash <= 0) {
                ui.drawRect(left, top, w, t, c);
                ui.drawRect(left, bottom - t, w, t, c);
                ui.drawRect(left, top + t, t, h - 2 * t, c);
                ui.drawRect(right - t, top + t, t, h - 2 * t, c);
            } else {
                float half = t / 2;
                segment(left, top + half, right, top + half, t, a.dash, c);
                segment(left, bottom - half, right, bottom - half, t, a.dash, c);
                segment(left + half, top, left + half, bottom, t, a.dash, c);
                segment(right - half, top, right - half, bottom, t, a.dash, c);
            }
        }
    }

    /** A straight line, or a dashed one with equal dash and gap lengths */
    private void segment(float x1, float y1, float x2, float y2, float width, float dash, CustomColor color) {
        if (dash <= 0) {
            ui.drawLine(x1, y1, x2, y2, width, color);
            return;
        }
        
        double length = Math.hypot(x2 - x1, y2 - y1);
        
        if (length <= 0) {
            return;
        }

        double ux = (x2 - x1) / length, uy = (y2 - y1) / length;

        for (double d = 0; d < length; d += dash * 2) {
            double end = Math.min(length, d + dash);
            ui.drawLine((float) (x1 + ux * d), (float) (y1 + uy * d), (float) (x1 + ux * end), (float) (y1 + uy * end), width, color);
        }
    }

    private boolean offscreen(float left, float top, float right, float bottom) {
        return right < x || bottom < y || left > x + width || top > y + height;
    }

    private static CustomColor color(int argb) {
        return new CustomColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
    }

    /** Parses "#rrggbb" or "#aarrggbb" into ARGB, applying {@code alpha} (0-1) to the result. */
    public static int argb(String hex, double alpha) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        long value = Long.parseLong(h, 16);
        int a = h.length() == 8 ? (int) (value >>> 24 & 0xFF) : 0xFF;
        a = (int) Math.round(a * Math.clamp(alpha, 0, 1));

        return a << 24 | (int) (value & 0xFFFFFF);
    }

    public static final class LayerBuilder {
        private final List<Feature> features = new ArrayList<>();

        public LayerBuilder add(Feature feature) {
            features.add(feature);

            return this;
        }

        public List<Feature> build() {
            return features;
        }
    }
}
