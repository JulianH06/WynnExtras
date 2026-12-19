package julianh06.wynnextras.features.waypoints;

import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.event.KeyInputEvent;
import julianh06.wynnextras.event.RenderWorldEvent;
import julianh06.wynnextras.event.TickEvent;
import julianh06.wynnextras.features.waypoints.data.Waypoint;
import julianh06.wynnextras.features.waypoints.data.WaypointCategory;
import julianh06.wynnextras.features.waypoints.data.WaypointData;
import julianh06.wynnextras.features.waypoints.data.WaypointPackage;
import julianh06.wynnextras.utils.WEVec;
import julianh06.wynnextras.utils.render.WorldRenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@WEModule
public class WaypointEditMode {
    enum Mode { EDIT, FREE_MOVE }
    enum Dropdown { NONE, PACKAGE, CATEGORY, WAYPOINT }

    static final int PANEL_W = 570;
    static final int PANEL_H = 320;
    static final int CATEGORY_PANEL_H = 320;
    static final int PANEL_GAP = 12;
    static final int ROW_H = 40;
    static final int DROPDOWN_MAX_H = 210;
    static final int WAYPOINT_ROW_H = 58;
    static final int WAYPOINT_DROPDOWN_MAX_H = 360;
    static final int FIELD_H = 50;
    static final int ACTION_H = 50;
    static final int TEXT = 0xFFE8DCC8;
    static final int TEXT_DIM = 0xFFB9A98B;
    static final int PANEL_BG = 0xDD1A1410;
    static final int FIELD_BG = 0xEE2E251C;
    static final int FIELD_HOVER = 0xFF4D3C2D;
    static final int FIELD_FOCUS = 0xFF876141;
    static final int GOLD = 0xFFECC600;
    static final int RED = 0xFFE05A5A;
    static final int GREEN = 0xFF5FB75F;
    static final int ORANGE = 0xFFE59B42;

    static boolean enabled = false;
    static Mode mode = Mode.EDIT;
    static boolean closingForFreeMove = false;

    static WaypointPackage activePackage = null;
    static WaypointCategory activeCategory = null;
    static BlockPos previewPos = BlockPos.ZERO;
    static Waypoint selectedWaypoint = null;
    static WaypointPackage selectedWaypointPackage = null;
    static WaypointSnapshot selectedSnapshot = null;
    static Waypoint hoveredWaypoint = null;

    static Dropdown activeDropdown = Dropdown.NONE;
    static String packageSearch = "";
    static String categorySearch = "";
    static boolean searchFocused = false;
    static int focusedCoordinate = -1;
    static String xInput = "0";
    static String yInput = "0";
    static String zInput = "0";
    static String sizeInput = "1";
    private static Waypoint newWaypointGeometry = new Waypoint();
    static float packageScroll = 0;
    static float categoryScroll = 0;
    static float waypointScroll = 0;
    static boolean wasReturnKeyDown = false;
    static String editWarning = "";
    static long editWarningUntil = 0;
    static float renderTickDelta = 1f;
    static String previewName = "Waypoint";
    static String waypointSearch = "";
    static BlockPos waypointSelectionPos = BlockPos.ZERO;

    public WaypointEditMode() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("wynnextras", "waypoint_edit_mode"), graphics -> WaypointEditMode.renderHud(graphics, graphics.deltaTracker()));
    }

    public static boolean isEditing(Waypoint waypoint) {
        return enabled && selectedWaypoint == waypoint;
    }

    public static void toggleFromCommand() {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled) {
            enterEditMode();
            return;
        }

        if (mode == Mode.FREE_MOVE) {
            enterEditMode();
            return;
        }

        exit();
        if (mc.player != null) {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
        }
    }

    public static void toggleFreeMoveFromCommand() {
        if (!enabled) {
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("Free move mode is already disabled.")));
            return;
        }
        if (mode == Mode.FREE_MOVE) {
            enterEditMode();
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("Free move mode disabled.")));
            return;
        }
        MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("Free move mode is already disabled.")));
    }

    public static void enterEditMode() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        reloadPackagesPreservingSelection();
        ensureSelectionDefaults();
        if (!enabled) {
            previewPos = initialPreviewPos(mc.player);
            newWaypointGeometry = new Waypoint();
            selectedWaypoint = null;
            selectedWaypointPackage = null;
            selectedSnapshot = null;
        }

        enabled = true;
        mode = Mode.EDIT;
        activeDropdown = Dropdown.NONE;
        focusedCoordinate = -1;
        syncCoordinateInputs();
        closingForFreeMove = false;
        mc.schedule(() -> mc.gui.setScreen(new WaypointEditModeUI()));
    }

    public static void editWaypoint(WaypointPackage pkg, Waypoint waypoint) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || pkg == null || waypoint == null) return;

        String packageId = pkg.id;
        String packageName = pkg.name;
        String waypointId = waypoint.id;
        WaypointData.reloadFromDisk();
        pkg = WaypointData.findPackage(packageId, packageName);
        waypoint = WaypointData.findWaypoint(pkg, waypointId);
        if (pkg == null || waypoint == null) return;
        ensureSelectionDefaults();
        enabled = true;
        mode = Mode.EDIT;
        activeDropdown = Dropdown.NONE;
        focusedCoordinate = -1;
        closingForFreeMove = false;
        selectWaypoint(pkg, waypoint);
        syncCoordinateInputs();
        mc.schedule(() -> mc.gui.setScreen(new WaypointEditModeUI()));
    }

    private static void reloadPackagesPreservingSelection() {
        String activePackageId = activePackage == null ? null : activePackage.id;
        String activePackageName = activePackage == null ? null : activePackage.name;
        String activeCategoryId = activeCategory == null ? null : activeCategory.id;
        String selectedPackageId = selectedWaypointPackage == null ? null : selectedWaypointPackage.id;
        String selectedPackageName = selectedWaypointPackage == null ? null : selectedWaypointPackage.name;
        String selectedWaypointId = selectedWaypoint == null ? null : selectedWaypoint.id;

        WaypointData.reloadFromDisk();

        activePackage = WaypointData.findPackage(activePackageId, activePackageName);
        if (activePackage == null) activePackage = WaypointData.INSTANCE.activePackage;

        activeCategory = findCategory(activePackage, activeCategoryId);

        selectedWaypointPackage = WaypointData.findPackage(selectedPackageId, selectedPackageName);
        selectedWaypoint = WaypointData.findWaypoint(selectedWaypointPackage, selectedWaypointId);
        if (selectedWaypoint != null) {
            if (selectedWaypointPackage == null) selectedWaypointPackage = packageOf(selectedWaypoint);
            selectedSnapshot = new WaypointSnapshot(selectedWaypoint);
        } else {
            selectedWaypointPackage = null;
            selectedSnapshot = null;
        }
    }

    private static WaypointCategory findCategory(WaypointPackage pkg, String id) {
        if (pkg == null || id == null || id.isBlank()) return null;
        WaypointData.resolveWaypointCategories(pkg);
        for (WaypointCategory category : pkg.categories) {
            if (id.equals(category.id)) return category;
        }
        return null;
    }

    public static void enterFreeMoveMode() {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled) return;
        mode = Mode.FREE_MOVE;
        activeDropdown = Dropdown.NONE;
        searchFocused = false;
        focusedCoordinate = -1;
        hoveredWaypoint = null;
        wasReturnKeyDown = isReturnKeyDown();
        closingForFreeMove = true;
        mc.schedule(() -> mc.gui.setScreen(null));
    }

    public static void exit() {
        enabled = false;
        mode = Mode.EDIT;
        activeDropdown = Dropdown.NONE;
        searchFocused = false;
        focusedCoordinate = -1;
        selectedWaypoint = null;
        selectedWaypointPackage = null;
        selectedSnapshot = null;
        hoveredWaypoint = null;
        closingForFreeMove = false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof WaypointEditModeUI) {
            mc.schedule(() -> mc.gui.setScreen(null));
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent event) {
        if (!enabled || mode != Mode.FREE_MOVE) {
            wasReturnKeyDown = false;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;
        int key = WynnExtrasConfig.INSTANCE.waypointEditFreeMoveToggleKey;
        if (key == -1) return;

        boolean down = InputConstants.isKeyDown(key);
        if (down && !wasReturnKeyDown) enterEditMode();
        wasReturnKeyDown = down;
    }

    @SubscribeEvent
    public void onKeyInput(KeyInputEvent event) {
        if (!enabled || mode != Mode.FREE_MOVE) return;
        int key = WynnExtrasConfig.INSTANCE.waypointEditFreeMoveToggleKey;
        if (key == -1 || event.getKey() != key) return;
        if (event.getAction() == InputConstants.RELEASE) {
            wasReturnKeyDown = false;
            return;
        }
        if (event.getAction() == InputConstants.PRESS && !wasReturnKeyDown) {
            wasReturnKeyDown = true;
            enterEditMode();
        }
    }

    static boolean isReturnKeyDown() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return false;
        int key = WynnExtrasConfig.INSTANCE.waypointEditFreeMoveToggleKey;
        return key != -1 && InputConstants.isKeyDown(key);
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldEvent event) {
        if (!enabled) return;
        renderTickDelta = event.partialTicks;
        if (!isPreviewOnBarrier()) {
            Color color = categoryColor(activeCategory);
            float blink = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 600.0);
            AABB previewBox = previewBox();
            if (previewShouldShowBlock()) {
                WorldRenderUtils.drawFilledBoundingBox(event, previewBox, color, previewAlpha() * blink);
            }
            WorldRenderUtils.drawEdges(event, previewBox, solidColor(color), 3, true);
            renderPreviewText(event);
        }

        if (hoveredWaypoint != null && hoveredWaypoint != selectedWaypoint) {
            ClientLevel world = Minecraft.getInstance().level;
            BlockPos pos = new BlockPos(hoveredWaypoint.x, hoveredWaypoint.y, hoveredWaypoint.z);
            if (world == null || !world.getBlockState(pos).is(Blocks.BARRIER)) {
                WorldRenderUtils.drawEdges(event, hoveredWaypoint.getRenderBox(), solidColor(categoryColor(hoveredWaypoint.getCategory())), 3, true);
            }
        }
    }

    static void renderHud(GuiGraphicsExtractor ctx, DeltaTracker tickCounter) {
        if (!enabled || mode != Mode.FREE_MOVE) return;

        Minecraft mc = Minecraft.getInstance();
        Font tr = mc.font;

        String returnKey = keyName(WynnExtrasConfig.INSTANCE.waypointEditFreeMoveToggleKey);
        String[] lines = {
                "you are in waypoint free move mode",
                "Press " + returnKey + " or use /we waypoints freemovetoggle",
                "to return to waypoint edit mode",
        };
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, tr.width(line));
        }
        ctx.fill(6, 6, 10 + width, 46, 0xAA000000);
        for (int i = 0; i < lines.length; i++) {
            SubpixTextRenderer.drawText(ctx, tr, lines[i], 10, 10 + i * 12, i == 0 ? TEXT : TEXT_DIM, true);
        }

        if (isPreviewOnBarrier()) {
            String warning = "Wynncraft rules do not allow waypoints on barriers, this waypoint preview will not be rendered.";
            int x = (mc.getWindow().getGuiScaledWidth() - tr.width(warning)) / 2;
            int y = mc.getWindow().getGuiScaledHeight() - 36;
            ctx.fill(x - 6, y - 4, x + tr.width(warning) + 6, y + 12, 0xCC220000);
            SubpixTextRenderer.drawText(ctx, tr, warning, x, y, 0xFFFF7777, true);
        }
    }

    private static String keyName(int key) {
        if (key == -1) return "Unbound";
        String name = InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
        if (name != null) return name.toUpperCase();
        return switch (key) {
            case InputConstants.KEY_SPACE -> "SPACE";
            case InputConstants.KEY_LSHIFT -> "LSHIFT";
            case InputConstants.KEY_RSHIFT -> "RSHIFT";
            case InputConstants.KEY_LALT -> "LALT";
            case InputConstants.KEY_RALT -> "RALT";
            case InputConstants.KEY_LCONTROL -> "LCTRL";
            case InputConstants.KEY_RCONTROL -> "RCTRL";
            default -> "K_" + key;
        };
    }

    static void ensureSelectionDefaults() {
        if (WaypointData.INSTANCE.packages.isEmpty()) {
            WaypointPackage pkg = new WaypointPackage("Default");
            WaypointData.ensureUncategorizedCategory(pkg);
            WaypointData.INSTANCE.packages.add(pkg);
            activePackage = pkg;
            WaypointData.save();
        }

        if (activePackage == null || !WaypointData.INSTANCE.packages.contains(activePackage)) {
            activePackage = WaypointData.INSTANCE.activePackage != null
                    ? WaypointData.INSTANCE.activePackage
                    : WaypointData.INSTANCE.packages.getFirst();
        }

        WaypointData.resolveWaypointCategories(activePackage);
        if (activeCategory != null && !activePackage.categories.contains(activeCategory)) {
            activeCategory = WaypointData.ensureUncategorizedCategory(activePackage);
        }
        if (activeCategory == null) {
            activeCategory = WaypointData.ensureUncategorizedCategory(activePackage);
        }
    }

    static BlockPos initialPreviewPos(LocalPlayer player) {
        Direction facing = player.getDirection();
        BlockPos base = player.blockPosition().below();
        return base.relative(facing, 3);
    }

    static boolean isPreviewOnBarrier() {
        ClientLevel world = Minecraft.getInstance().level;
        return world != null && world.getBlockState(previewPos).is(Blocks.BARRIER);
    }

    static Color categoryColor(WaypointCategory category) {
        if (category == null || category.color == null) return Color.CYAN;
        float[] hsb = category.color.asHSB();
        return Color.getHSBColor(hsb[0], hsb[1], hsb[2]);
    }

    static Color solidColor(Color color) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), 255);
    }

    static int categoryColorInt(WaypointCategory category) {
        return category == null || category.color == null ? 0xFFFFFFFF : category.color.asInt();
    }

    static void movePreview(Direction direction) {
        previewPos = previewPos.relative(direction);
        syncCoordinateInputs();
    }

    static void movePreviewVertical(int delta) {
        previewPos = previewPos.offset(0, delta, 0);
        syncCoordinateInputs();
    }

    static void setPreviewPos(BlockPos pos) {
        previewPos = pos;
        syncCoordinateInputs();
    }

    static void syncCoordinateInputs() {
        Waypoint geometry = previewGeometry();
        if (focusedCoordinate != 0) xInput = Waypoint.formatCoord(previewPos.getX() + geometry.offsetX);
        if (focusedCoordinate != 1) yInput = Waypoint.formatCoord(previewPos.getY() + geometry.offsetY);
        if (focusedCoordinate != 2) zInput = Waypoint.formatCoord(previewPos.getZ() + geometry.offsetZ);
        if (focusedCoordinate != 3) sizeInput = Waypoint.formatCoord(geometry.getSize());
    }

    static void applyCoordinateInputs() {
        try {
            double x = Double.parseDouble(xInput.trim());
            double y = Double.parseDouble(yInput.trim());
            double z = Double.parseDouble(zInput.trim());
            if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
                Waypoint geometry = previewGeometry();
                geometry.setDisplayX(x);
                geometry.setDisplayY(y);
                geometry.setDisplayZ(z);
                previewPos = new BlockPos(geometry.x, geometry.y, geometry.z);
            }
        } catch (NumberFormatException ignored) {
        }
        try {
            float size = Float.parseFloat(sizeInput.trim());
            if (Float.isFinite(size)) previewGeometry().setSize(size);
        } catch (NumberFormatException ignored) {}
    }

    private static Waypoint previewGeometry() {
        return selectedWaypoint == null ? newWaypointGeometry : selectedWaypoint;
    }

    static void movePreviewHorizontal(int key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Direction forward = mc.player.getDirection();
        Direction dir = switch (key) {
            case InputConstants.KEY_W -> forward;
            case InputConstants.KEY_S -> forward.getOpposite();
            case InputConstants.KEY_A -> forward.getCounterClockWise();
            case InputConstants.KEY_D -> forward.getClockWise();
            default -> null;
        };
        if (dir != null) movePreview(dir);
    }

    static void addWaypoint() {
        ensureSelectionDefaults();
        Waypoint waypoint = new Waypoint(previewPos.getX(), previewPos.getY(), previewPos.getZ());
        waypoint.offsetX = newWaypointGeometry.offsetX;
        waypoint.offsetY = newWaypointGeometry.offsetY;
        waypoint.offsetZ = newWaypointGeometry.offsetZ;
        waypoint.size = newWaypointGeometry.getSize();
        waypoint.id = UUID.randomUUID().toString();
        waypoint.name = previewName == null || previewName.isBlank() ? "Waypoint" : previewName.trim();
        waypoint.setCategory(activeCategory);
        activePackage.waypoints.add(waypoint);
        selectedWaypoint = null;
        selectedWaypointPackage = null;
        selectedSnapshot = null;
        WaypointData.save();
        playEditSound(SoundEvents.GLASS.placeSound().orElseThrow().value(), 0.8f, 1.15f);
    }

    static void removeWaypointsAtPreview() {
        ensureSelectionDefaults();
        if (activePackage == null) {
            showEditWarning("No active waypoint package selected.");
            return;
        }

        List<Waypoint> activePackageMatches = activePackage.waypoints.stream()
                .filter(WaypointEditMode::isAtPreviewPos)
                .toList();
        if (!activePackageMatches.isEmpty()) {
            activePackage.waypoints.removeAll(activePackageMatches);
            if (activePackageMatches.contains(selectedWaypoint)) {
                selectedWaypoint = null;
                selectedWaypointPackage = null;
                selectedSnapshot = null;
            }
            WaypointData.save();
            playEditSound(SoundEvents.AMETHYST_BLOCK.breakSound().orElseThrow().value(), 0.8f, 0.85f);
            showEditWarning("Removed " + activePackageMatches.size() + " waypoint" + (activePackageMatches.size() == 1 ? "" : "s") + " from " + activePackage.name + ".");
            return;
        }

        List<String> otherPackages = WaypointData.INSTANCE.packages.stream()
                .filter(pkg -> pkg != activePackage)
                .filter(pkg -> pkg.waypoints.stream().anyMatch(WaypointEditMode::isAtPreviewPos))
                .map(pkg -> pkg.name)
                .distinct()
                .toList();
        if (!otherPackages.isEmpty()) {
            showEditWarning("Waypoint exists in other package" + (otherPackages.size() == 1 ? "" : "s") + ": " + String.join(", ", otherPackages) + ".");
            return;
        }

        showEditWarning("No waypoint at this position.");
    }

    static void removeSelectedWaypoint() {
        if (selectedWaypoint == null) {
            removeWaypointsAtPreview();
            return;
        }

        WaypointPackage pkg = selectedWaypointPackage != null ? selectedWaypointPackage : packageOf(selectedWaypoint);
        if (pkg == null) {
            showEditWarning("Selected waypoint package not found.");
            return;
        }

        String name = selectedWaypoint.name == null || selectedWaypoint.name.isBlank() ? "Waypoint" : selectedWaypoint.name;
        pkg.waypoints.remove(selectedWaypoint);
        selectedWaypoint = null;
        selectedWaypointPackage = null;
        selectedSnapshot = null;
        WaypointData.save();
        playEditSound(SoundEvents.AMETHYST_BLOCK.breakSound().orElseThrow().value(), 0.8f, 0.85f);
        showEditWarning("Removed " + name + " from " + pkg.name + ".");
    }

    private static void playEditSound(SoundEvent sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(sound, volume, pitch);
        }
    }

    static boolean isAtPreviewPos(Waypoint waypoint) {
        return waypoint.x == previewPos.getX()
                && waypoint.y == previewPos.getY()
                && waypoint.z == previewPos.getZ();
    }

    static void showEditWarning(String warning) {
        editWarning = warning;
        editWarningUntil = System.currentTimeMillis() + 3000;
    }

    static void saveChanges() {
        if (selectedWaypoint == null) {
            addWaypoint();
            return;
        }
        Waypoint waypoint = selectedWaypoint;
        selectedWaypoint.x = previewPos.getX();
        selectedWaypoint.y = previewPos.getY();
        selectedWaypoint.z = previewPos.getZ();
        selectedWaypoint.setCategory(activeCategory);
        if (selectedWaypointPackage != activePackage) {
            if (selectedWaypointPackage != null) selectedWaypointPackage.waypoints.remove(selectedWaypoint);
            activePackage.waypoints.add(selectedWaypoint);
            selectedWaypointPackage = activePackage;
        }
        selectedWaypoint = null;
        selectedWaypointPackage = null;
        selectedSnapshot = null;
        activeCategory = waypoint.getCategory();
        WaypointData.save();
        playEditSound(SoundEvents.GLASS.placeSound().orElseThrow().value(), 0.8f, 1.15f);
    }

    static void discardChanges() {
        if (selectedWaypoint != null && selectedSnapshot != null) {
            selectedSnapshot.applyTo(selectedWaypoint);
        }
        selectedWaypoint = null;
        selectedWaypointPackage = null;
        selectedSnapshot = null;
        ensureSelectionDefaults();
    }

    static void selectWaypoint(WaypointPackage pkg, Waypoint waypoint) {
        if (selectedWaypoint != null && selectedWaypoint != waypoint && selectedSnapshot != null) {
            selectedSnapshot.applyTo(selectedWaypoint);
        }
        selectedWaypoint = waypoint;
        selectedWaypointPackage = pkg;
        selectedSnapshot = new WaypointSnapshot(waypoint);
        activePackage = pkg;
        activeCategory = waypoint.getCategory();
        previewName = waypoint.name == null || waypoint.name.isBlank() ? "Waypoint" : waypoint.name;
        setPreviewPos(new BlockPos(waypoint.x, waypoint.y, waypoint.z));
    }

    static boolean selectWaypointAtPreview() {
        ensureSelectionDefaults();
        List<WaypointChoice> choices = waypointChoicesAt(previewPos);
        if (choices.size() == 1) {
            WaypointChoice choice = choices.getFirst();
            selectWaypoint(choice.pkg, choice.waypoint);
            return true;
        }
        if (!choices.isEmpty()) return false;
        showEditWarning("No waypoint at this position.");
        return false;
    }

    static boolean selectWaypointAt(int mouseX, int mouseY) {
        WaypointHit hit = findWaypointAt(mouseX, mouseY);
        if (hit == null) return false;
        selectWaypoint(hit.pkg, hit.waypoint);
        return true;
    }

    static List<WaypointChoice> waypointChoicesAt(BlockPos pos) {
        ensureSelectionDefaults();
        List<WaypointChoice> choices = new ArrayList<>();
        if (activePackage != null && WaypointData.INSTANCE.packages.contains(activePackage)) {
            addWaypointChoicesAt(choices, activePackage, pos);
        }
        for (WaypointPackage pkg : WaypointData.INSTANCE.packages) {
            if (pkg == activePackage) continue;
            addWaypointChoicesAt(choices, pkg, pos);
        }
        return choices;
    }

    private static void addWaypointChoicesAt(List<WaypointChoice> choices, WaypointPackage pkg, BlockPos pos) {
        for (Waypoint waypoint : pkg.waypoints) {
            if (waypoint.x == pos.getX() && waypoint.y == pos.getY() && waypoint.z == pos.getZ()) {
                choices.add(new WaypointChoice(pkg, waypoint));
            }
        }
    }

    static WaypointHit findWaypointAt(int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;

        Vec3 origin = mc.gameRenderer.mainCamera().position();
        Vec3 direction = rayDirectionFromMouse(mouseX, mouseY);
        WaypointHit closest = null;
        for (WaypointPackage pkg : WaypointData.INSTANCE.packages) {
            if (!pkg.enabled) continue;
            for (Waypoint waypoint : pkg.waypoints) {
                if (waypoint == selectedWaypoint) continue;
                if (mc.level.getBlockState(new BlockPos(waypoint.x, waypoint.y, waypoint.z)).is(Blocks.BARRIER)) continue;

                AABB box = waypoint.getRenderBox();
                double distance = rayIntersectionDistance(origin, direction, box);
                if (Double.isNaN(distance)) continue;
                if (closest == null || distance < closest.distance) closest = new WaypointHit(pkg, waypoint, distance);
            }
        }

        return closest;
    }

    static WaypointPackage packageOf(Waypoint waypoint) {
        for (WaypointPackage pkg : WaypointData.INSTANCE.packages) {
            if (pkg.waypoints.contains(waypoint)) return pkg;
        }
        return null;
    }

    static WaypointPositionStats statsAt(BlockPos pos) {
        int waypoints = 0;
        Set<String> categories = new LinkedHashSet<>();
        Set<String> packages = new LinkedHashSet<>();

        for (WaypointPackage pkg : WaypointData.INSTANCE.packages) {
            boolean packageHasWaypoint = false;
            for (Waypoint waypoint : pkg.waypoints) {
                if (waypoint.x != pos.getX() || waypoint.y != pos.getY() || waypoint.z != pos.getZ()) continue;
                waypoints++;
                packageHasWaypoint = true;
                WaypointCategory category = waypoint.getCategory();
                categories.add(category == null ? WaypointData.UNCATEGORIZED_CATEGORY_NAME : category.name);
            }
            if (packageHasWaypoint) packages.add(pkg.name);
        }

        return new WaypointPositionStats(waypoints, new ArrayList<>(categories), new ArrayList<>(packages));
    }

    static void setPreviewName(String name) {
        previewName = name == null || name.isBlank() ? "Waypoint" : name;
    }

    static boolean previewShouldShowBlock() {
        return previewVisibility(selectedWaypoint == null ? null : selectedWaypoint.showOverride, selectedWaypoint == null || selectedWaypoint.show, activeCategory == null || activeCategory.showBlockByDefault);
    }

    static boolean previewShouldShowName() {
        return previewVisibility(selectedWaypoint == null ? null : selectedWaypoint.showNameOverride, selectedWaypoint == null || selectedWaypoint.showName, activeCategory == null || activeCategory.showNameByDefault);
    }

    static boolean previewShouldShowDistance() {
        return previewVisibility(selectedWaypoint == null ? null : selectedWaypoint.showDistanceOverride, selectedWaypoint == null || selectedWaypoint.showDistance, activeCategory == null || activeCategory.showDistanceByDefault);
    }

    static boolean previewVisibility(Boolean override, boolean waypointValue, boolean categoryValue) {
        if (override != null) return override;
        return activeCategory != null ? categoryValue : waypointValue;
    }

    static float previewAlpha() {
        return activeCategory == null ? 0.5f : activeCategory.alpha;
    }

    static boolean previewSeeThrough() {
        return previewVisibility(selectedWaypoint == null ? null : selectedWaypoint.seeThroughOverride, selectedWaypoint != null && selectedWaypoint.seeThrough, activeCategory != null && activeCategory.showSeeThroughByDefault);
    }

    static AABB previewBox() {
        Waypoint waypoint = previewGeometry();
        return Waypoint.boxAt(previewPos.getX(), previewPos.getY(), previewPos.getZ(),
                waypoint.offsetX, waypoint.offsetY, waypoint.offsetZ, waypoint.getSize());
    }

    static void renderPreviewText(RenderWorldEvent event) {
        Minecraft mc = Minecraft.getInstance();
        AABB box = previewBox();
        double centerX = (box.minX + box.maxX) / 2;
        double centerZ = (box.minZ + box.maxZ) / 2;
        if (mc.player != null && previewShouldShowDistance()) {
            WEVec pos = new WEVec(centerX, box.maxY + 0.5, centerZ);
            WEVec playerPos = new WEVec(Vec3.atBottomCenterOf(mc.player.blockPosition()));
            WorldRenderUtils.drawText(event, pos, Component.nullToEmpty((int) pos.distanceTo(playerPos) + "m"), 0.75f, !previewSeeThrough());
        }
        if (previewShouldShowName()) {
            WEVec namePos = new WEVec(centerX, box.maxY + 1.0, centerZ);
            WorldRenderUtils.drawText(event, namePos, Component.nullToEmpty(previewName), 0.75f, !previewSeeThrough());
        }
    }

    static Vec3 rayDirectionFromMouse(int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        int scaledWidth = Math.max(1, mc.getWindow().getGuiScaledWidth());
        int scaledHeight = Math.max(1, mc.getWindow().getGuiScaledHeight());
        int framebufferWidth = Math.max(1, mc.getWindow().getWidth());
        int framebufferHeight = Math.max(1, mc.getWindow().getHeight());
        float framebufferX = mouseX * framebufferWidth / (float) scaledWidth;
        float framebufferY = framebufferHeight - mouseY * framebufferHeight / (float) scaledHeight;

        Camera camera = mc.gameRenderer.mainCamera();
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(camera.getFov()),
                framebufferWidth / (float) framebufferHeight, Camera.PROJECTION_Z_NEAR, 1024f);
        Vector3f origin = new Vector3f();
        Vector3f direction = new Vector3f();
        projection.unprojectRay(framebufferX, framebufferY, new int[] {0, 0, framebufferWidth, framebufferHeight}, origin, direction);
        direction.normalize();
        camera.rotation().transform(direction);
        return new Vec3(direction.x, direction.y, direction.z).normalize();
    }

    static double rayIntersectionDistance(Vec3 origin, Vec3 direction, AABB box) {
        double tMin = 0;
        double tMax = Double.MAX_VALUE;

        RayRange x = clipRayAxis(origin.x, direction.x, box.minX, box.maxX, tMin, tMax);
        if (x == null) return Double.NaN;
        tMin = x.min;
        tMax = x.max;

        RayRange y = clipRayAxis(origin.y, direction.y, box.minY, box.maxY, tMin, tMax);
        if (y == null) return Double.NaN;
        tMin = y.min;
        tMax = y.max;

        RayRange z = clipRayAxis(origin.z, direction.z, box.minZ, box.maxZ, tMin, tMax);
        if (z == null) return Double.NaN;
        tMin = z.min;
        tMax = z.max;

        return tMax >= tMin ? tMin : Double.NaN;
    }

    static RayRange clipRayAxis(double origin, double direction, double min, double max, double tMin, double tMax) {
        if (Math.abs(direction) < 1.0E-7) return origin >= min && origin <= max ? new RayRange(tMin, tMax) : null;

        double a = (min - origin) / direction;
        double b = (max - origin) / direction;
        double near = Math.min(a, b);
        double far = Math.max(a, b);
        double clippedMin = Math.max(tMin, near);
        double clippedMax = Math.min(tMax, far);
        return clippedMax >= clippedMin && clippedMax >= 0 ? new RayRange(clippedMin, clippedMax) : null;
    }

    record RayRange(double min, double max) {}
    record WaypointHit(WaypointPackage pkg, Waypoint waypoint, double distance) {}
    record WaypointChoice(WaypointPackage pkg, Waypoint waypoint) {}
    record WaypointPositionStats(int waypointCount, List<String> categories, List<String> packages) {}

    static class WaypointSnapshot {
        private final String name;
        private final int x;
        private final int y;
        private final int z;
        private final float offsetX;
        private final float offsetY;
        private final float offsetZ;
        private final float size;
        private final boolean show;
        private final boolean showName;
        private final boolean showDistance;
        private final boolean seeThrough;
        private final Boolean seeThroughOverride;
        private final Boolean showOverride;
        private final Boolean showNameOverride;
        private final Boolean showDistanceOverride;
        private final WaypointCategory category;

        private WaypointSnapshot(Waypoint waypoint) {
            this.name = waypoint.name;
            this.x = waypoint.x;
            this.y = waypoint.y;
            this.z = waypoint.z;
            this.offsetX = waypoint.offsetX;
            this.offsetY = waypoint.offsetY;
            this.offsetZ = waypoint.offsetZ;
            this.size = waypoint.size;
            this.show = waypoint.show;
            this.showName = waypoint.showName;
            this.showDistance = waypoint.showDistance;
            this.seeThrough = waypoint.seeThrough;
            this.seeThroughOverride = waypoint.seeThroughOverride;
            this.showOverride = waypoint.showOverride;
            this.showNameOverride = waypoint.showNameOverride;
            this.showDistanceOverride = waypoint.showDistanceOverride;
            this.category = waypoint.getCategory();
        }

        private void applyTo(Waypoint waypoint) {
            waypoint.name = name;
            waypoint.x = x;
            waypoint.y = y;
            waypoint.z = z;
            waypoint.offsetX = offsetX;
            waypoint.offsetY = offsetY;
            waypoint.offsetZ = offsetZ;
            waypoint.size = size;
            waypoint.show = show;
            waypoint.showName = showName;
            waypoint.showDistance = showDistance;
            waypoint.seeThrough = seeThrough;
            waypoint.seeThroughOverride = seeThroughOverride;
            waypoint.showOverride = showOverride;
            waypoint.showNameOverride = showNameOverride;
            waypoint.showDistanceOverride = showDistanceOverride;
            waypoint.setCategory(category);
        }
    }
}
