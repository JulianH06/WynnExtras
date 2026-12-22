package julianh06.wynnextras.features.bankoverlay;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import julianh06.wynnextras.features.inventory.BankOverlay;
import julianh06.wynnextras.features.inventory.data.CharacterBankData;
import julianh06.wynnextras.features.inventory.BankOverlayType;
import julianh06.wynnextras.features.inventory.MountColorBackground;
import julianh06.wynnextras.mixin.Accessor.BankLayerAccessor;
import julianh06.wynnextras.mixin.Accessor.ItemRenderStateAccessor;
import julianh06.wynnextras.mixin.Accessor.SpriteAnimatorAccessor;
import julianh06.wynnextras.utils.ItemHighlightRenderer;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.render.BankStackCountRenderer;
import julianh06.wynnextras.wynncraft.item.MountColorParser;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

import static julianh06.wynnextras.features.bankoverlay.BankOverlay2.BANK_PAGE_SIZE;

public final class BankPageRenderer {
    private static final int MAX_PAGES = 32;
    private static final int MAX_TEXTURE_BYTES = 64 * 1024 * 1024;
    private static final int WIDTH = 9 * 18;
    private static final ScreenRect NORMAL = new ScreenRect(0, 0, 16, 16);
    private static final LinkedHashMap<Widget, BankPageRenderer> pages = new LinkedHashMap<>(MAX_PAGES, .75f, true);
    private static SpriteContents checkedTab;
    private static boolean tabFits;
    private static Screen owner;
    private static BankOverlayType bankType;
    private static String characterId;
    private static boolean hideDurability;
    private static boolean extendedView;
    private static int frame;
    private static int scale;
    private static int maxRows;
    private static int usedRows;
    private static Matrix3x2f pose;

    private final ItemStack[] snapshots = new ItemStack[BANK_PAGE_SIZE];
    private final boolean[] mounts = new boolean[BANK_PAGE_SIZE];
    private final Model[] models = new Model[BANK_PAGE_SIZE];
    private final Layer still;
    private final Layer animated;
    private int lastFrame;

    private BankPageRenderer() {
        var consumers = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
        still = new Layer(consumers);
        animated = new Layer(consumers);
    }

    public static void register() {
        SpecialGuiElementRegistry.register(context -> new Layer(context.vertexConsumers()));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> clear());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?> || screen instanceof BankViewerScreen)) return;
            ScreenEvents.remove(screen).register(removed -> {
                if (owner == removed) {
                    clear();
                    owner = null;
                }
            });
        });
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() { return Identifier.of("wynnextras", "bank_pages"); }
            @Override public void reload(ResourceManager manager) {
                clear();
                if (owner != null) ItemHighlightRenderer.refreshWynntilsHighlightTexture();
            }
        });
    }

    static void beginFrame(DrawContext ctx, boolean hideDurabilityModel) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (owner != client.currentScreen) {
            clear();
            owner = client.currentScreen;
        }
        boolean shiftPressed = client.isShiftPressed();
        if (extendedView != shiftPressed) {
            extendedView = shiftPressed;
            for (BankPageRenderer page : pages.values()) Arrays.fill(page.snapshots, null);
        }
        int currentScale = client.getWindow().getScaleFactor();
        if (scale != currentScale || hideDurability != hideDurabilityModel
                || bankType != BankOverlay.currentOverlayType || !Objects.equals(characterId, BankOverlay.currentCharacterID)) {
            bankType = BankOverlay.currentOverlayType;
            characterId = BankOverlay.currentCharacterID;
            hideDurability = hideDurabilityModel;
            clear();
            scale = currentScale;
            int budget = Math.clamp(6L * 1024 * 1024 * scale * scale, 16 * 1024 * 1024, MAX_TEXTURE_BYTES);
            maxRows = budget / (WIDTH * 8 * scale * scale);
        }
        frame++;
        pose = new Matrix3x2f(ctx.getMatrices());
    }

    static BankPageRenderer page(Widget widget) {
        BankPageRenderer page = pages.get(widget);
        if (page == null) {
            if (pages.size() >= MAX_PAGES && !evict()) return null;
            page = new BankPageRenderer();
            pages.put(widget, page);
        }
        page.lastFrame = frame;
        page.still.startPage();
        page.animated.startPage();
        return page;
    }

    private static boolean evict() {
        if (pages.isEmpty() || frame - pages.firstEntry().getValue().lastFrame <= 1) return false;
        pages.pollFirstEntry().getValue().close();
        return true;
    }

    static void clear() {
        pages.values().forEach(BankPageRenderer::close);
        pages.clear();
        checkedTab = null;
        BankStackCountRenderer.clear();
        CharacterBankData.INSTANCE.clearPouchView();
    }

    private void close() {
        still.close();
        animated.close();
    }

    boolean needsModel(int index, ItemStack snapshot) {
        return snapshots[index] != snapshot;
    }

    void update(int index, ItemStack snapshot, ItemStack rendered) {
        snapshots[index] = snapshot;
        mounts[index] = MountColorParser.parse(snapshot).isPresent();
        models[index] = modelFor(mounts[index] && rendered != null ? rendered.copy() : rendered);
        Model model = models[index];
        if (model == null) return;
        for (Model other : models) {
            if (other != null && other != model && model.rect.equals(other.rect)
                    && model.sprites.equals(other.sprites) && model.state.getModelKey().equals(other.state.getModelKey())) {
                models[index] = other;
                break;
            }
        }
    }

    public interface AnimatedSprite {
        SpriteContents.Animator wynnExtras$getAnimator();
    }

    private static final class Model {
        final KeyedItemRenderState state;
        final ScreenRect rect;
        final ScreenRect visible;
        final List<SpriteContents.Animator> sprites;
        final long[] frames;
        int placedFrame;
        int u = -1;
        int v;

        Model(KeyedItemRenderState state, ScreenRect rect, List<SpriteContents.Animator> sprites) {
            this.state = state;
            this.rect = rect;
            visible = rect.width() == 32 && rect.height() == 32 && fitsSlot((ItemRenderStateAccessor) state) ? NORMAL : rect;
            this.sprites = sprites;
            frames = new long[sprites.size()];
        }

        boolean animationChanged() {
            boolean changed = false;
            for (int i = 0; i < sprites.size(); i++) {
                var animator = sprites.get(i);
                var access = (SpriteAnimatorAccessor) animator;
                long current = (long) access.getFrame() << 32;
                if (animator.isDirty()) current |= access.getElapsedTimeInFrame();
                if (current != frames[i]) changed = true;
                frames[i] = current;
            }
            return changed;
        }
    }

    private static boolean fitsSlot(ItemRenderStateAccessor model) {
        for (int i = 0; i < model.getLayerCount(); i++) {
            var layer = model.getLayers()[i];
            var transform = ((BankLayerAccessor) layer).getBankTransform();
            if (transform.rotation().lengthSquared() != 0 || transform.translation().x() != 0
                    || transform.translation().y() != 0) return false;
            float scale = transform.scale().x();
            if (scale != transform.scale().y() || (scale != 1 && scale != 2)) return false;
            float inset = scale == 1 ? 0 : .25f;
            for (var quad : layer.getQuads()) {
                boolean inside = true;
                for (int j = 0; j < 4; j++) {
                    var v = quad.getPosition(j);
                    if (v.x() < inset || v.x() > 1 - inset || v.y() < inset || v.y() > 1 - inset) inside = false;
                }
                if (inside) continue;
                var sprite = quad.sprite();
                if (scale != 2 || !isPaddedTab(sprite.getContents())) return false;
                if (quad.face().getAxis() != Direction.Axis.Z) return false;
                for (int j = 0; j < 4; j++) {
                    var v = quad.getPosition(j);
                    float u = v.x();
                    if (u < 0 || u > 1 || v.y() < 0 || v.y() > 1
                            || Vector2f.getX(quad.getTexcoords(j)) != sprite.getFrameU(u)
                            || Vector2f.getY(quad.getTexcoords(j)) != sprite.getFrameV(1 - v.y())) return false;
                }
            }
        }
        return true;
    }

    private static boolean isPaddedTab(SpriteContents sprite) {
        if (checkedTab == sprite) return tabFits;
        if (sprite.getWidth() != 32 || sprite.getHeight() != 32 || sprite.isAnimated()
                || !sprite.getId().equals(Identifier.ofVanilla("wynn/gui/layer/tier/tab"))) return false;
        checkedTab = sprite;
        tabFits = false;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                if ((x < 8 || x >= 24 || y < 8 || y >= 24) && !sprite.isPixelTransparent(0, x, y)) return false;
            }
        }
        tabFits = true;
        return true;
    }

    private static Model modelFor(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.hasGlint() || stack.isOf(Items.PLAYER_HEAD)
                || stack.isOf(Items.FISHING_ROD) || stack.isOf(Items.BOW) || stack.isOf(Items.CROSSBOW)
                || stack.isOf(Items.SHIELD) || stack.isOf(Items.SPYGLASS)
                || stack.isOf(Items.COMPASS) || stack.isOf(Items.CLOCK) || stack.isOf(Items.RECOVERY_COMPASS)) return null;

        var client = MinecraftClient.getInstance();
        var model = new KeyedItemRenderState();
        client.getItemModelManager().clearAndUpdate(model, stack, ItemDisplayContext.GUI, client.world, client.player, 0);
        if (model.isEmpty()) return null;
        var layers = (ItemRenderStateAccessor) model;
        List<SpriteContents.Animator> sprites = new ArrayList<>();
        for (int i = 0; i < layers.getLayerCount(); i++) {
            var quads = layers.getLayers()[i].getQuads();
            if (quads.isEmpty()) return null;
            for (var quad : quads) {
                var sprite = quad.sprite().getContents();
                if (!sprite.isAnimated()) continue;
                if (!(sprite instanceof AnimatedSprite animatedSprite)) return null;
                var animator = animatedSprite.wynnExtras$getAnimator();
                if (!(animator instanceof SpriteAnimatorAccessor)) return null;
                if (!sprites.contains(animator)) sprites.add(animator);
            }
        }
        if (model.isAnimated() && sprites.isEmpty()) return null;
        ScreenRect rect = new ItemGuiElementRenderState("bank", new Matrix3x2f(), model, 0, 0, null).oversizedBounds();
        if (rect == null) rect = NORMAL;
        if (rect.width() <= 0 || rect.height() <= 0 || rect.width() > 48 || rect.height() > 48) return null;
        var box = model.getModelBoundingBox();
        if (8 + 16 * box.minX < rect.getLeft() - 1 || 8 + 16 * box.maxX > rect.getRight() + 1
                || 8 - 16 * box.maxY < rect.getTop() - 1 || 8 - 16 * box.minY > rect.getBottom() + 1) return null;
        return new Model(model, rect, sprites);
    }

    void place(int index) {
        Model model = models[index];
        if (model == null || model.placedFrame == frame) return;
        model.placedFrame = frame;
        Layer layer = model.sprites.isEmpty() ? still : animated;
        layer.place(model);
    }

    boolean draw(DrawContext ctx, int index, int x, int y) {
        Model model = models[index];
        if (model == null || model.u < 0) return false;
        if (mounts[index]) MountColorBackground.draw(ctx, snapshots[index], x, y);
        Layer layer = model.sprites.isEmpty() ? still : animated;
        ScreenRect clip = ctx.scissorStack.peekLast();
        ScreenRect bounds = new ScreenRect(x + model.visible.getLeft(), y + model.visible.getTop(),
                model.visible.width(), model.visible.height()).transformEachVertex(pose);
        if (clip != null) bounds = bounds.intersection(clip);
        if (bounds == null) return true;
        if (model.animationChanged()) layer.dirty = true;
        if (layer.dirty && layer.queuedFrame != frame) {
            ctx.state.addSpecialElement(new Bake(layer, bounds));
            layer.queuedFrame = frame;
        }
        ctx.state.addSimpleElement(new Icon(layer, model, x + model.rect.getLeft(), y + model.rect.getTop(), pose, clip, bounds));
        return true;
    }

    private record Bake(Layer layer, ScreenRect bounds) implements SpecialGuiElementRenderState {
        @Override public int x1() { return 0; }
        @Override public int y1() { return 0; }
        @Override public int x2() { return WIDTH; }
        @Override public int y2() { return layer.height; }
        @Override public float scale() { return 1; }
        @Override public ScreenRect scissorArea() { return null; }
    }

    private record Icon(Layer layer, Model model, int x, int y, Matrix3x2f pose, ScreenRect scissorArea,
                        ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA; }
        @Override public TextureSetup textureSetup() { return layer.closed ? TextureSetup.empty() : layer.texture; }

        @Override public void setupVertices(VertexConsumer vertices) {
            if (layer.closed) return;
            int w = model.rect.width(), h = model.rect.height();
            new TexturedQuadGuiElementRenderState(pipeline(), textureSetup(), pose, x, y, x + w, y + h,
                    model.u / (float) WIDTH, (model.u + w) / (float) WIDTH,
                    1 - model.v / (float) layer.textureHeight, 1 - (model.v + h) / (float) layer.textureHeight,
                    -1, scissorArea, bounds).setupVertices(vertices);
        }
    }

    private static final class Layer extends SpecialGuiElementRenderer<Bake> {
        private final List<Model> entries = new ArrayList<>(BANK_PAGE_SIZE);
        private TextureSetup texture;
        private int height;
        private int textureHeight;
        private int nextX, rowY, bottom;
        private boolean dirty;
        private boolean closed;
        private int queuedFrame;

        Layer(VertexConsumerProvider.Immediate consumers) {
            super(consumers);
        }

        void startPage() {
            entries.clear();
            nextX = rowY = bottom = 0;
        }

        void place(Model model) {
            int w = model.rect.width() + 2;
            int h = model.rect.height() + 2;
            if (nextX + w > WIDTH) {
                nextX = 0;
                rowY = bottom;
            }
            int needed = rowY + h;
            if (needed > height) {
                while (usedRows + needed - height > maxRows) {
                    if (!evict()) {
                        model.u = -1;
                        return;
                    }
                }
                usedRows += needed - height;
                height = needed;
                dirty = true;
            }
            if (model.u != nextX + 1 || model.v != rowY + 1) dirty = true;
            model.u = nextX + 1;
            model.v = rowY + 1;
            entries.add(model);
            nextX += w;
            bottom = Math.max(bottom, needed);
        }

        @Override public Class<Bake> getElementClass() { return Bake.class; }
        @Override protected String getName() { return "WynnExtras bank page"; }

        @Override public void close() {
            usedRows -= height;
            height = 0;
            closed = true;
            super.close();
        }

        @Override public void render(Bake bake, GuiRenderState state, int scale) {
            if (!bake.layer().closed) bake.layer().bake(bake, scale);
        }

        private void bake(Bake request, int scale) {
            super.render(request, new GuiRenderState() {
                @Override public void addSimpleElementToCurrentLayer(TexturedQuadGuiElementRenderState quad) {
                    textureHeight = height;
                    texture = quad.textureSetup();
                }
            }, scale);
            dirty = false;
        }

        @Override protected void render(Bake request, MatrixStack matrices) {
            var game = MinecraftClient.getInstance().gameRenderer;
            var dispatcher = game.getEntityRenderDispatcher();
            for (int pass = 0; pass < 2; pass++) {
                boolean sideLit = pass == 1;
                game.getDiffuseLighting().setShaderLights(sideLit ? DiffuseLighting.Type.ITEMS_3D : DiffuseLighting.Type.ITEMS_FLAT);
                for (Model model : entries) {
                    if (model.state.isSideLit() != sideLit) continue;
                    if (!model.sprites.isEmpty()) model.animationChanged();
                    matrices.push();
                    matrices.translate(model.u + 8 - model.rect.getLeft() - WIDTH / 2f, model.v + 8 - model.rect.getTop() - height, 0);
                    matrices.scale(16, -16, -16);
                    model.state.render(matrices, dispatcher.getQueue(), 15728880, OverlayTexture.DEFAULT_UV, 0);
                    matrices.pop();
                }
                dispatcher.render();
                vertexConsumers.draw();
            }
        }
    }
}
