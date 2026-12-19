package julianh06.wynnextras.features.misc;

import julianh06.wynnextras.utils.InputUtils;
import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.mixin.Accessor.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ItemComponentsDebugOverlay {
    private static final int MIN_WIDTH = 220;
    private static final int MIN_HEIGHT = 120;
    private static final int TITLE_HEIGHT = 18;
    private static final int PADDING = 6;
    private static final int LINE_HEIGHT = 10;
    private static final int SCROLLBAR_WIDTH = 5;
    private static final int RESIZE_GRIP = 12;
    private static final int COPY_BUTTON_WIDTH = 32;
    private static final int MAX_RAW_LINE_CHARS = 220;
    private static final int MAX_LINES = 15_000;
    private static final int MAX_DETAIL_LINES = 4_000;
    private static final int MAX_DETAIL_CHARS = 320_000;
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService DETAIL_SERIALIZER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "WynnExtras item component serializer");
        thread.setDaemon(true);
        return thread;
    });
    private static final ConcurrentLinkedQueue<ComponentResult> COMPLETED_RESULTS = new ConcurrentLinkedQueue<>();

    private static boolean visible = false;
    private static String title = "Item Components";
    private static List<String> itemLines = new ArrayList<>();
    private static List<ComponentEntry> components = new ArrayList<>();
    private static List<RenderedLine> wrappedLines = new ArrayList<>();
    private static int wrapWidth = -1;
    private static int x;
    private static int y;
    private static int width;
    private static int height;
    private static int scroll;
    private static boolean configLoaded = false;
    private static boolean dragging = false;
    private static boolean resizing = false;
    private static boolean selecting = false;
    private static int dragOffsetX;
    private static int dragOffsetY;
    private static int lastMouseX;
    private static int lastMouseY;
    private static long sessionId;
    private static long nextRequestId;
    private static SelectionPosition selectionStart;
    private static SelectionPosition selectionEnd;

    public static void registerInventoryScreenHooks() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof InventoryScreen inventoryScreen)) return;
            ScreenEvents.afterExtract(screen).register((s, context) ->
                    render(context, context.mouseX(), context.mouseY()));
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, input) -> {
                if (handleKeyPressed(input.key(), input.modifiers())) return false;
                int debugKey = WynnExtrasConfig.INSTANCE.debugItemComponentsKey;
                if (debugKey == -1 || input.key() != debugKey) return true;
                return !openHoveredStack(inventoryScreen);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) ->
                    !mouseClicked(click.x(), click.y(), InputUtils.button(click.button())));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, click) ->
                    !mouseReleased(click.x(), click.y(), InputUtils.button(click.button())));
            ScreenMouseEvents.allowMouseDrag(screen).register((s, click, horizontalAmount, verticalAmount) ->
                    !mouseDragged(click.x(), click.y()));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, mouseX, mouseY, horizontalAmount, verticalAmount) ->
                    !mouseScrolled(mouseX, mouseY, verticalAmount));
            ScreenEvents.remove(screen).register(s -> reset());
        });
    }

    public static void open(ItemStack newStack) {
        if (newStack == null || newStack.isEmpty()) return;
        loadConfig();
        sessionId++;
        scroll = 0;
        clearSelection();
        title = "Item Components: " + newStack.getHoverName().getString();
        rebuildComponents(newStack.copy());
        wrapWidth = -1;
        visible = true;
        clampToScreen();
    }

    public static void close() {
        if (!visible) return;
        visible = false;
        dragging = false;
        resizing = false;
        clearSelection();
        sessionId++;
        saveConfig();
    }

    public static void reset() {
        visible = false;
        dragging = false;
        resizing = false;
        clearSelection();
        sessionId++;
        title = "Item Components";
        itemLines = new ArrayList<>();
        components = new ArrayList<>();
        wrappedLines = new ArrayList<>();
        wrapWidth = -1;
    }

    public static boolean isVisible() {
        return visible;
    }

    public static boolean isDragging() {
        return dragging || resizing;
    }

    public static boolean openHoveredStack(AbstractContainerScreen<?> screen) {
        Slot slot = julianh06.wynnextras.utils.HandledScreenAccess.focusedSlot(screen);
        if (slot == null) slot = findSlotAtLastMouse(screen);
        if (slot == null || !slot.hasItem()) return false;

        open(slot.getItem());
        return true;
    }

    public static void render(GuiGraphicsExtractor context, int mouseX, int mouseY) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        if (!visible) return;
        applyCompletedResults();
        loadConfig();
        clampToScreen();

        Minecraft mc = Minecraft.getInstance();
        Font tr = mc.font;
        rebuildWrappedLinesIfNeeded(tr);

        int right = x + width;
        int bottom = y + height;
        boolean hovered = isInBounds(mouseX, mouseY, x, y, width, height);

        context.fill(x, y, right, bottom, 0xE0101010);
        context.fill(x, y, right, y + TITLE_HEIGHT, hovered ? 0xFF303846 : 0xFF252B35);
        context.fill(x, y + TITLE_HEIGHT, right, y + TITLE_HEIGHT + 1, 0xFF5B6D83);
        context.fill(x, bottom - 1, right, bottom, 0xFF5B6D83);
        context.fill(x, y, x + 1, bottom, 0xFF5B6D83);
        context.fill(right - 1, y, right, bottom, 0xFF5B6D83);

        String clippedTitle = tr.plainSubstrByWidth(title, width - 42);
        SubpixTextRenderer.drawTextWithShadow(context, tr, clippedTitle, x + PADDING, y + 5, 0xFFFFFFFF);

        int closeX = right - 16;
        int closeY = y + 3;
        boolean closeHovered = isInBounds(mouseX, mouseY, closeX, closeY, 11, 11);
        context.fill(closeX, closeY, closeX + 11, closeY + 11, closeHovered ? 0xFF883333 : 0xFF4A2A2A);
        SubpixTextRenderer.drawTextWithShadow(context, tr, "x", closeX + 3, closeY + 1, 0xFFFFFFFF);

        int contentX = x + PADDING;
        int contentY = y + TITLE_HEIGHT + PADDING;
        int contentW = width - PADDING * 2 - SCROLLBAR_WIDTH;
        int contentH = height - TITLE_HEIGHT - PADDING * 2;
        int maxScroll = getMaxScroll(contentH);
        scroll = Math.clamp(scroll, 0, maxScroll);

        context.enableScissor(contentX, contentY, contentX + contentW, contentY + contentH);
        int lineY = contentY - scroll;
        for (int lineIndex = 0; lineIndex < wrappedLines.size(); lineIndex++) {
            RenderedLine line = wrappedLines.get(lineIndex);
            if (lineY > contentY + contentH) break;
            if (lineY + LINE_HEIGHT >= contentY) {
                drawSelection(context, tr, line, lineIndex, lineY, contentX);
                if (line.copyButton) {
                    int copyX = contentX + contentW - COPY_BUTTON_WIDTH;
                    boolean copyHovered = isInBounds(mouseX, mouseY, copyX, lineY, COPY_BUTTON_WIDTH, LINE_HEIGHT);
                    context.fill(copyX, lineY, copyX + COPY_BUTTON_WIDTH, lineY + LINE_HEIGHT, copyHovered ? 0xFF526B85 : 0xFF344354);
                    SubpixTextRenderer.drawTextWithShadow(context, tr, "Copy", copyX + 4, lineY + 1, 0xFFFFFFFF);
                }
                int color = line.componentHeader ? 0xFF8FC5FF : line.text.startsWith("  ") ? 0xFFB8C7D9 : 0xFFE7EDF5;
                SubpixTextRenderer.drawTextWithShadow(context, tr, line.text, contentX, lineY, color);
            }
            lineY += LINE_HEIGHT;
        }
        context.disableScissor();

        drawScrollbar(context, contentY, contentH, maxScroll);
        drawResizeGrip(context, right, bottom);
    }

    public static boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || button != 0) return false;
        if (!isInBounds(mouseX, mouseY, x, y, width, height)) return false;

        if (isInBounds(mouseX, mouseY, x + width - 16, y + 3, 11, 11)) {
            close();
            return true;
        }

        if (isInBounds(mouseX, mouseY, x + width - RESIZE_GRIP, y + height - RESIZE_GRIP, RESIZE_GRIP, RESIZE_GRIP)) {
            resizing = true;
            dragOffsetX = (int) mouseX - width;
            dragOffsetY = (int) mouseY - height;
            return true;
        }

        if (isInBounds(mouseX, mouseY, x, y, width, TITLE_HEIGHT)) {
            dragging = true;
            dragOffsetX = (int) mouseX - x;
            dragOffsetY = (int) mouseY - y;
            return true;
        }

        int contentY = y + TITLE_HEIGHT + PADDING;
        int contentH = height - TITLE_HEIGHT - PADDING * 2;
        int contentW = width - PADDING * 2 - SCROLLBAR_WIDTH;
        if (isInBounds(mouseX, mouseY, x + PADDING, contentY, contentW, contentH)) {
            int lineIndex = ((int) mouseY - contentY + scroll) / LINE_HEIGHT;
            if (lineIndex >= 0 && lineIndex < wrappedLines.size()) {
                ComponentEntry entry = wrappedLines.get(lineIndex).entry;
                if (entry != null) {
                    clearSelection();
                    if (wrappedLines.get(lineIndex).copyButton && mouseX >= x + PADDING + contentW - COPY_BUTTON_WIDTH) {
                        copyComponent(entry);
                    } else {
                        toggleComponent(entry);
                    }
                } else {
                    selectionStart = selectionPosition(mouseX, mouseY);
                    selectionEnd = selectionStart;
                    selecting = selectionStart != null;
                }
            }
        }
        return true;
    }

    public static boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && selecting) {
            selecting = false;
            return true;
        }
        if (button != 0 || (!dragging && !resizing)) return false;
        dragging = false;
        resizing = false;
        saveConfig();
        return true;
    }

    public static boolean mouseDragged(double mouseX, double mouseY) {
        if (!visible) return false;

        if (dragging) {
            x = (int) mouseX - dragOffsetX;
            y = (int) mouseY - dragOffsetY;
            clampToScreen();
            return true;
        }

        if (resizing) {
            width = Math.max(MIN_WIDTH, (int) mouseX - dragOffsetX);
            height = Math.max(MIN_HEIGHT, (int) mouseY - dragOffsetY);
            clampToScreen();
            wrapWidth = -1;
            clearSelection();
            return true;
        }

        if (selecting) {
            SelectionPosition position = selectionPosition(mouseX, mouseY);
            if (position != null) selectionEnd = position;
            return true;
        }

        return false;
    }

    public static boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
        if (!visible) return false;
        int contentY = y + TITLE_HEIGHT + PADDING;
        int contentH = height - TITLE_HEIGHT - PADDING * 2;
        if (!isInBounds(mouseX, mouseY, x, contentY, width, contentH)) return false;
        scroll = Math.clamp(scroll - (int) (verticalAmount * 24), 0, getMaxScroll(contentH));
        return true;
    }

    public static boolean handleKeyPressed(int keyCode, int modifiers) {
        if (visible && keyCode == InputConstants.KEY_ESCAPE) {
            close();
            return true;
        }
        if (!visible || keyCode != InputConstants.KEY_C || (modifiers & InputConstants.MOD_CONTROL) == 0 || !hasSelection()) return false;
        Minecraft.getInstance().keyboardHandler.setClipboard(getSelectedText());
        return true;
    }

    private static SelectionPosition selectionPosition(double mouseX, double mouseY) {
        if (wrappedLines.isEmpty()) return null;
        Minecraft mc = Minecraft.getInstance();
        Font tr = mc.font;
        rebuildWrappedLinesIfNeeded(tr);

        int contentX = x + PADDING;
        int contentY = y + TITLE_HEIGHT + PADDING;
        int lineIndex = Math.clamp(((int) mouseY - contentY + scroll) / LINE_HEIGHT, 0, wrappedLines.size() - 1);
        String text = wrappedLines.get(lineIndex).text;
        int availableWidth = Math.max(0, (int) mouseX - contentX);
        int charIndex = 0;
        while (charIndex < text.length() && tr.width(text.substring(0, charIndex + 1)) <= availableWidth) {
            charIndex++;
        }
        return new SelectionPosition(lineIndex, charIndex);
    }

    private static void drawSelection(GuiGraphicsExtractor context, Font tr, RenderedLine line, int lineIndex, int lineY, int contentX) {
        if (!hasSelection()) return;

        SelectionPosition start = earlierSelectionPosition(selectionStart, selectionEnd);
        SelectionPosition end = laterSelectionPosition(selectionStart, selectionEnd);
        if (lineIndex < start.lineIndex || lineIndex > end.lineIndex) return;

        int startIndex = lineIndex == start.lineIndex ? start.charIndex : 0;
        int endIndex = lineIndex == end.lineIndex ? end.charIndex : line.text.length();
        if (startIndex >= endIndex) return;

        int selectionStartX = contentX + tr.width(line.text.substring(0, startIndex));
        int selectionEndX = contentX + tr.width(line.text.substring(0, endIndex));
        context.fill(selectionStartX, lineY, selectionEndX, lineY + LINE_HEIGHT, 0xA06086C5);
    }

    private static boolean hasSelection() {
        return selectionStart != null && selectionEnd != null && compareSelectionPositions(selectionStart, selectionEnd) != 0;
    }

    private static String getSelectedText() {
        SelectionPosition start = earlierSelectionPosition(selectionStart, selectionEnd);
        SelectionPosition end = laterSelectionPosition(selectionStart, selectionEnd);
        StringBuilder copiedText = new StringBuilder();
        for (int lineIndex = start.lineIndex; lineIndex <= end.lineIndex; lineIndex++) {
            String line = wrappedLines.get(lineIndex).text;
            int startIndex = lineIndex == start.lineIndex ? start.charIndex : 0;
            int endIndex = lineIndex == end.lineIndex ? end.charIndex : line.length();
            copiedText.append(line, startIndex, endIndex);
            if (lineIndex < end.lineIndex) copiedText.append('\n');
        }
        return copiedText.toString();
    }

    private static SelectionPosition earlierSelectionPosition(SelectionPosition first, SelectionPosition second) {
        return compareSelectionPositions(first, second) <= 0 ? first : second;
    }

    private static SelectionPosition laterSelectionPosition(SelectionPosition first, SelectionPosition second) {
        return compareSelectionPositions(first, second) >= 0 ? first : second;
    }

    private static int compareSelectionPositions(SelectionPosition first, SelectionPosition second) {
        int lineComparison = Integer.compare(first.lineIndex, second.lineIndex);
        return lineComparison != 0 ? lineComparison : Integer.compare(first.charIndex, second.charIndex);
    }

    private static void clearSelection() {
        selecting = false;
        selectionStart = null;
        selectionEnd = null;
    }

    private static void rebuildComponents(ItemStack stack) {
        itemLines = new ArrayList<>();
        itemLines.add("Item: " + BuiltInRegistries.ITEM.getKey(stack.getItem()));
        itemLines.add("Name: " + stack.getHoverName().getString());
        itemLines.add("Count: " + stack.getCount());

        List<DataComponentType<?>> types = new ArrayList<>(stack.getComponents().keySet());
        types.sort(Comparator.comparing(ItemComponentsDebugOverlay::componentTypeName));
        itemLines.add("Components (" + types.size() + "): click a component to inspect it");
        components = new ArrayList<>();
        for (DataComponentType<?> type : types) {
            Object value = getComponent(stack, type);
            components.add(new ComponentEntry(type, componentTypeName(type), value == null ? "<null>" : value.getClass().getSimpleName(), value));
        }
    }

    private static void toggleComponent(ComponentEntry entry) {
        entry.expanded = !entry.expanded;
        if (entry.expanded) loadComponent(entry);
        wrapWidth = -1;
        clearSelection();
    }

    private static void copyComponent(ComponentEntry entry) {
        if (entry.serialized != null) {
            Minecraft.getInstance().keyboardHandler.setClipboard(entry.serialized);
        } else if (entry.detailLines == null) {
            entry.copyWhenReady = true;
            loadComponent(entry);
        }
    }

    private static void loadComponent(ComponentEntry entry) {
        if (entry.loading || entry.detailLines != null) return;
        entry.loading = true;
        long requestId = ++nextRequestId;
        entry.requestId = requestId;
        long requestSession = sessionId;
        CompletableFuture.supplyAsync(() -> serializeComponent(entry.type, entry.value), DETAIL_SERIALIZER)
                .handle((result, throwable) -> {
                    if (throwable != null) {
                        result = new SerializedComponent(null, List.of("  <failed to serialize: " + throwable.getClass().getSimpleName() + ">"));
                    }
                    COMPLETED_RESULTS.add(new ComponentResult(requestSession, entry, requestId, result));
                    return null;
                });
        wrapWidth = -1;
    }

    private static void applyCompletedResults() {
        boolean changed = false;
        ComponentResult result;
        while ((result = COMPLETED_RESULTS.poll()) != null) {
            if (result.sessionId != sessionId || !components.contains(result.entry) || result.entry.requestId != result.requestId) continue;
            result.entry.loading = false;
            result.entry.detailLines = result.serialized.lines;
            result.entry.serialized = result.serialized.json;
            if (result.entry.copyWhenReady && result.serialized.json != null) {
                Minecraft.getInstance().keyboardHandler.setClipboard(result.serialized.json);
            }
            result.entry.copyWhenReady = false;
            changed = true;
        }
        if (changed) {
            wrapWidth = -1;
            clearSelection();
        }
    }

    private static SerializedComponent serializeComponent(DataComponentType<?> type, Object value) {
        try {
            JsonElement json;
            if (value == null) {
                json = com.google.gson.JsonNull.INSTANCE;
            } else if (value instanceof Identifier identifier) {
                json = new JsonPrimitive(identifier.toString());
            } else {
                DataResult<JsonElement> result = encodeComponent(type, value);
                json = result.result().orElse(null);
                if (json == null) return new SerializedComponent(null, List.of("  <serialization failed: " + result.error().map(Object::toString).orElse("unknown codec error") + ">"));
            }
            String formatted = PRETTY_GSON.toJson(json);
            return new SerializedComponent(formatted, formatJson(formatted));
        } catch (Exception exception) {
            return new SerializedComponent(null, List.of("  <failed to serialize: " + exception.getClass().getSimpleName() + ": " + exception.getMessage() + ">"));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static DataResult<JsonElement> encodeComponent(DataComponentType<?> type, Object value) {
        return ((DataComponentType) type).codec().encodeStart(JsonOps.INSTANCE, value);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object getComponent(ItemStack stack, DataComponentType<?> type) {
        return stack.get((DataComponentType) type);
    }

    private static List<String> formatJson(String formatted) {
        boolean truncated = formatted.length() > MAX_DETAIL_CHARS;
        if (truncated) formatted = formatted.substring(0, MAX_DETAIL_CHARS);

        String[] jsonLines = formatted.split("\\R", -1);
        List<String> result = new ArrayList<>();
        for (int index = 0; index < jsonLines.length && result.size() < MAX_DETAIL_LINES; index++) {
            addDisplayLine(result, "  " + jsonLines[index]);
        }
        if (truncated || jsonLines.length > MAX_DETAIL_LINES) {
            result.add("  ... truncated to keep the debug window responsive");
        }
        return result;
    }

    private static void addDisplayLine(List<String> lines, String line) {
        if (line.length() <= MAX_RAW_LINE_CHARS) {
            lines.add(line);
            return;
        }

        String indent = line.startsWith("  ") ? "  " : "";
        int start = 0;
        while (start < line.length() && lines.size() < MAX_DETAIL_LINES) {
            int end = Math.min(line.length(), start + MAX_RAW_LINE_CHARS);
            int split = end;
            if (end < line.length()) {
                int space = line.lastIndexOf(' ', end);
                if (space > start + 40) split = space + 1;
            }
            lines.add((start == 0 ? "" : indent) + line.substring(start, split).stripLeading());
            start = split;
        }
    }

    private static void rebuildWrappedLinesIfNeeded(Font tr) {
        int contentWidth = width - PADDING * 2 - SCROLLBAR_WIDTH;
        if (contentWidth == wrapWidth) return;
        wrapWidth = contentWidth;
        wrappedLines = new ArrayList<>();
        int maxTextWidth = Math.max(20, contentWidth - 2);
        for (String itemLine : itemLines) addWrappedLines(itemLine, null, false, tr, maxTextWidth);
        for (ComponentEntry entry : components) {
            String marker = entry.expanded ? "▼ " : "▶ ";
            String suffix = entry.loading ? " (loading...)" : "";
            addWrappedLines(marker + entry.typeName + ": " + entry.valueType + suffix, entry, true, tr, maxTextWidth - COPY_BUTTON_WIDTH - 2);
            if (entry.expanded && entry.detailLines != null) {
                for (String detailLine : entry.detailLines) addWrappedLines(detailLine, null, false, tr, maxTextWidth);
            }
            if (wrappedLines.size() >= MAX_LINES) {
                wrappedLines.add(new RenderedLine("... additional expanded data is not shown", null, false, false));
                return;
            }
        }
    }

    private static void addWrappedLines(String line, ComponentEntry entry, boolean componentHeader, Font tr, int maxWidth) {
        boolean first = true;
        for (String part : wrapLine(tr, line, maxWidth)) {
            if (wrappedLines.size() >= MAX_LINES) return;
            wrappedLines.add(new RenderedLine(part, entry, componentHeader, componentHeader && first));
            first = false;
        }
    }

    private static List<String> wrapLine(Font tr, String line, int maxWidth) {
        List<String> result = new ArrayList<>();
        if (line.isEmpty()) {
            result.add("");
            return result;
        }

        String remaining = line;
        String indent = line.startsWith("  ") ? "  " : "";
        while (tr.width(remaining) > maxWidth) {
            int split = findSplitIndex(tr, remaining, maxWidth);
            result.add(remaining.substring(0, split));
            String tail = remaining.substring(split).stripLeading();
            String next = indent + tail;
            if (next.length() >= remaining.length()) {
                int forcedSplit = Math.min(remaining.length(), Math.max(split, indent.length() + 1));
                result.set(result.size() - 1, remaining.substring(0, forcedSplit));
                tail = remaining.substring(forcedSplit).stripLeading();
                next = indent + tail;
            }
            remaining = next;
        }
        result.add(remaining);
        return result;
    }

    private static int findSplitIndex(Font tr, String text, int maxWidth) {
        int low = 1;
        int high = text.length();
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (tr.width(text.substring(0, mid)) <= maxWidth) low = mid;
            else high = mid - 1;
        }

        int space = text.lastIndexOf(' ', low);
        if (space > 0) return space + 1;
        return Math.max(1, low);
    }

    private static int getMaxScroll(int contentH) {
        return Math.max(0, wrappedLines.size() * LINE_HEIGHT - contentH);
    }

    private static Slot findSlotAtLastMouse(AbstractContainerScreen<?> screen) {
        HandledScreenAccessor accessor = (HandledScreenAccessor) screen;
        int left = accessor.getX();
        int top = accessor.getY();

        for (Slot slot : screen.getMenu().slots) {
            int slotX = left + slot.x;
            int slotY = top + slot.y;
            if (lastMouseX >= slotX && lastMouseX < slotX + 16 && lastMouseY >= slotY && lastMouseY < slotY + 16) {
                return slot;
            }
        }

        return null;
    }

    private static void loadConfig() {
        if (configLoaded) return;
        WynnExtrasConfig config = WynnExtrasConfig.INSTANCE;
        x = config.debugItemComponentsWindowX;
        y = config.debugItemComponentsWindowY;
        width = Math.max(MIN_WIDTH, config.debugItemComponentsWindowW);
        height = Math.max(MIN_HEIGHT, config.debugItemComponentsWindowH);
        configLoaded = true;
    }

    private static void saveConfig() {
        if (!configLoaded) return;
        WynnExtrasConfig config = WynnExtrasConfig.INSTANCE;
        config.debugItemComponentsWindowX = x;
        config.debugItemComponentsWindowY = y;
        config.debugItemComponentsWindowW = width;
        config.debugItemComponentsWindowH = height;
        WynnExtrasConfig.save();
    }

    private static String componentTypeName(DataComponentType<?> type) {
        return String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type));
    }

    private static void drawScrollbar(GuiGraphicsExtractor context, int contentY, int contentH, int maxScroll) {
        int sbX = x + width - PADDING - SCROLLBAR_WIDTH;
        context.fill(sbX, contentY, sbX + SCROLLBAR_WIDTH, contentY + contentH, 0xFF1B2028);
        if (maxScroll <= 0) return;

        int thumbH = Math.max(18, contentH * contentH / (contentH + maxScroll));
        int travel = contentH - thumbH;
        int thumbY = contentY + (travel <= 0 ? 0 : (int) (travel * (scroll / (double) maxScroll)));
        context.fill(sbX + 1, thumbY, sbX + SCROLLBAR_WIDTH - 1, thumbY + thumbH, 0xFF6D829A);
    }

    private static void drawResizeGrip(GuiGraphicsExtractor context, int right, int bottom) {
        context.fill(right - 10, bottom - 3, right - 2, bottom - 2, 0xFF9AAFC7);
        context.fill(right - 7, bottom - 6, right - 2, bottom - 5, 0xFF9AAFC7);
        context.fill(right - 4, bottom - 9, right - 2, bottom - 8, 0xFF9AAFC7);
    }

    private static void clampToScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        width = Math.min(Math.max(width, MIN_WIDTH), Math.max(MIN_WIDTH, screenW));
        height = Math.min(Math.max(height, MIN_HEIGHT), Math.max(MIN_HEIGHT, screenH));
        x = Math.clamp(x, 0, Math.max(0, screenW - width));
        y = Math.clamp(y, 0, Math.max(0, screenH - height));
    }

    private static boolean isInBounds(double mouseX, double mouseY, int bx, int by, int bw, int bh) {
        return mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
    }

    private static class ComponentEntry {
        private final DataComponentType<?> type;
        private final String typeName;
        private final String valueType;
        private final Object value;
        private boolean expanded;
        private boolean loading;
        private long requestId;
        private List<String> detailLines;
        private String serialized;
        private boolean copyWhenReady;

        private ComponentEntry(DataComponentType<?> type, String typeName, String valueType, Object value) {
            this.type = type;
            this.typeName = typeName;
            this.valueType = valueType;
            this.value = value;
        }
    }

    private static class SelectionPosition {
        private final int lineIndex;
        private final int charIndex;

        private SelectionPosition(int lineIndex, int charIndex) {
            this.lineIndex = lineIndex;
            this.charIndex = charIndex;
        }
    }

    private static class RenderedLine {
        private final String text;
        private final ComponentEntry entry;
        private final boolean componentHeader;
        private final boolean copyButton;

        private RenderedLine(String text, ComponentEntry entry, boolean componentHeader, boolean copyButton) {
            this.text = text;
            this.entry = entry;
            this.componentHeader = componentHeader;
            this.copyButton = copyButton;
        }
    }

    private record SerializedComponent(String json, List<String> lines) {}

    private static class ComponentResult {
        private final long sessionId;
        private final ComponentEntry entry;
        private final long requestId;
        private final SerializedComponent serialized;

        private ComponentResult(long sessionId, ComponentEntry entry, long requestId, SerializedComponent serialized) {
            this.sessionId = sessionId;
            this.entry = entry;
            this.requestId = requestId;
            this.serialized = serialized;
        }
    }
}
