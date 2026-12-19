package julianh06.wynnextras.features.crafting;

import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.wynncraft.menu.MenuType;
import julianh06.wynnextras.wynncraft.menu.WynncraftMenuService;
import julianh06.wynnextras.features.crafting.model.GearAttackSpeed;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.render.FontRenderer;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.crafting.data.CraftableType;
import julianh06.wynnextras.features.crafting.data.WynnDataService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.core.NonNullList;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CraftingResultPreviewer {
    private static final long WARNING_DURATION_MS = 10_000L;
    private static final int[] CRAFT_SLOT_IDS = {0, 2, 3, 9, 11, 12, 20, 21};
    private static int xPos = 20;
    private static int yPos = 20;

    private static int currentWidth = 0;
    private static int currentHeight = 0;

    private static boolean isDragging = false;
    private static int dragOffsetX = 0;
    private static int dragOffsetY = 0;

    private static boolean configLoaded = false;

    private final static Pattern craftingPattern = Pattern.compile(" - ([A-Za-z]+) \\[Lv\\. (\\d+)(?:\\.0)? to (\\d+)(?:\\.0)?]");

    private static NonNullList<ItemStack> stacks = NonNullList.create();
    private static CraftingResult result = null;
    private static GearAttackSpeed importedAttackSpeed = GearAttackSpeed.NORMAL;
    private static WynnDataService.State lastDataState = WynnDataService.State.NOT_LOADED;
    private static long warningStartedAt = 0L;
    private static String warningMessage = "";
    private static String lastWarnedCraft = "";

    public static void setImportedAttackSpeed(int encodedAttackSpeed) {
        importedAttackSpeed = switch (encodedAttackSpeed) {
            case 0 -> GearAttackSpeed.SLOW;
            case 1 -> GearAttackSpeed.NORMAL;
            case 2 -> GearAttackSpeed.FAST;
            default -> GearAttackSpeed.NORMAL;
        };
    }

    private static void loadConfig() {
        if (configLoaded) return;

        WynnExtrasConfig config = WynnExtrasConfig.INSTANCE;
        xPos = config.craftingPreviewOverlayX;
        yPos = config.craftingPreviewOverlayY;

        configLoaded = true;
    }

    private static void saveConfig() {
        WynnExtrasConfig config = WynnExtrasConfig.INSTANCE;
        config.craftingPreviewOverlayX = xPos;
        config.craftingPreviewOverlayY = yPos;
        WynnExtrasConfig.save();
    }

    public static void onRender(GuiGraphicsExtractor context) {
        if (!WynncraftMenuService.isCurrent(MenuType.CRAFTING_STATION)) return;

        if (!WynnExtrasConfig.INSTANCE.craftingPreviewOverlay) return;

        loadConfig();
        WynnDataService dataService = WynnDataService.getInstance();
        WynnDataService.State dataState = dataService.getState();
        boolean stateChanged = dataState != lastDataState;
        lastDataState = dataState;

        if (MinecraftUtils.player() != null) {
            NonNullList<ItemStack> currentStacks = MinecraftUtils.containerMenu().getItems();
            if (stateChanged || !sameStacks(currentStacks, stacks)) {
                stacks = copyStacks(currentStacks);
                if (dataState == WynnDataService.State.READY) {
                    update();
                } else {
                    result = null;
                    if (dataState == WynnDataService.State.UNAVAILABLE && hasCraftReady(stacks)) {
                        showWarning(dataService.getStatusMessage(), craftKey(stacks));
                    } else if (!hasCraftReady(stacks)) {
                        lastWarnedCraft = "";
                    }
                }
            }
        }

        if (dataState == WynnDataService.State.NOT_LOADED || dataState == WynnDataService.State.LOADING) {
            Component status = Component.literal(dataService.getStatusMessage());
            SubpixTextRenderer.drawText(context, Minecraft.getInstance().font, status, xPos, yPos, 0xFFFF5555, true);
            currentWidth = Minecraft.getInstance().font.width(status);
            currentHeight = 11;
            return;
        }
        if (drawWarning(context)) return;
        if (dataState == WynnDataService.State.UNAVAILABLE) {
            currentWidth = 0;
            currentHeight = 0;
            return;
        }
        if (result != null) {
            List<Component> lines = result.getTooltip();

            int width = getOverlayWidth(lines);
            int height = getOverlayHeight(lines);
            int bgColor = 0xCC1A1A1A;

            if (WynnExtrasConfig.INSTANCE.craftingPreviewBackground) {
                drawBackground(
                        context,
                        xPos - 4,
                        yPos - 3,
                        xPos + width + 4,
                        yPos + height + 5,
                        bgColor
                );
            }

            Component pillWithTitle = WynnExtras.addWynnExtrasPrefix(Component.literal("Crafting preview").withStyle(s -> s.withColor(CustomColor.fromHexString("FFAA00").asInt())));
            SubpixTextRenderer.drawText(context, Minecraft.getInstance().font, pillWithTitle, xPos, yPos, 0xFFFFFFFF, true);

            int y = yPos + 11;
            for (Component line : lines) {
                SubpixTextRenderer.drawText(context, Minecraft.getInstance().font, line, xPos, y, 0xFFFFFFFF, true);
                y += 11;
            }

            currentWidth = width;
            currentHeight = height;
        } else {
            currentWidth = 0;
            currentHeight = 0;
        }
    }

    private static boolean drawWarning(GuiGraphicsExtractor context) {
        long elapsed = Util.getMillis() - warningStartedAt;
        if (warningMessage.isEmpty() || elapsed < 0 || elapsed >= WARNING_DURATION_MS) return false;

        Minecraft client = Minecraft.getInstance();
        int maxWidth = Math.max(40, client.getWindow().getGuiScaledWidth() - xPos - 4);
        List<FormattedCharSequence> lines = client.font.split(Component.literal(warningMessage), maxWidth);
        int width = 0;
        for (int index = 0; index < lines.size(); index++) {
            FormattedCharSequence line = lines.get(index);
            width = Math.max(width, client.font.width(line));
            context.text(client.font, line, xPos, yPos + index * 11, 0xFFFF5555, true);
        }
        int progressY = yPos + lines.size() * 11 - 1;
        context.fill(xPos, progressY, xPos + width, progressY + 2, 0x66555555);
        int progressWidth = (int) Math.ceil(width * (WARNING_DURATION_MS - elapsed) / (double) WARNING_DURATION_MS);
        context.fill(xPos, progressY, xPos + progressWidth, progressY + 2, 0xFFFF5555);
        currentWidth = width;
        currentHeight = lines.size() * 11 + 1;
        return true;
    }

    private static void showWarning(String message, String craftKey) {
        if (message == null || message.isBlank() || craftKey.equals(lastWarnedCraft)) return;
        warningMessage = message;
        warningStartedAt = Util.getMillis();
        lastWarnedCraft = craftKey;
    }

    private static boolean hasCraftReady(NonNullList<ItemStack> currentStacks) {
        if (currentStacks.size() <= 13) return false;
        List<Component> tooltip = getTooltip(currentStacks, 13);
        return !tooltip.isEmpty() && tooltip.getFirst().getString().contains("Craft");
    }

    private static String craftKey(NonNullList<ItemStack> currentStacks) {
        StringBuilder key = new StringBuilder();
        for (int slot : CRAFT_SLOT_IDS) {
            if (slot >= currentStacks.size()) continue;
            ItemStack stack = currentStacks.get(slot);
            key.append(slot).append(':').append(stack.getHoverName().getString()).append(':').append(stack.getCount()).append('|');
        }
        return key.toString();
    }

    private static NonNullList<ItemStack> copyStacks(NonNullList<ItemStack> source) {
        NonNullList<ItemStack> copy = NonNullList.withSize(source.size(), ItemStack.EMPTY);
        for (int i = 0; i < source.size(); i++) {
            copy.set(i, source.get(i).copy());
        }
        return copy;
    }

    private static boolean sameStacks(NonNullList<ItemStack> left, NonNullList<ItemStack> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) {
            ItemStack a = left.get(i);
            ItemStack b = right.get(i);
            if (a.getCount() != b.getCount()) return false;
            if (!ItemStack.isSameItemSameComponents(a, b)) return false;
        }
        return true;
    }

    private static void update() {
        List<Component> checkmarkTooltip = getTooltip(stacks, 13);
        if (checkmarkTooltip.isEmpty() || !checkmarkTooltip.getFirst().getString().contains("Craft")) {
            result = null;
            lastWarnedCraft = "";
            return;
        }

        Matcher matcher = findCraftingLine(checkmarkTooltip);
        if (matcher != null) {
            String typeStr = matcher.group(1);
            int minLvl = Integer.parseInt(matcher.group(2));
            int maxLvl = Integer.parseInt(matcher.group(3));

            CraftableType type = CraftableType.fromCraftingName(typeStr);
            if (type == null) {
                result = null;
                return;
            }
            Vector2i lvl = new Vector2i(minLvl, maxLvl);

            int mat1Tier = parseMaterialTier(getTooltip(stacks, 0));
            int mat1Count = stacks.getFirst().getCount();

            int mat2Tier = parseMaterialTier(getTooltip(stacks, 9));
            int mat2Count = stacks.get(9).getCount();

            Recipe.Materials mats = new Recipe.Materials(mat1Tier, mat1Count, mat2Tier, mat2Count);

            String ing1 = getIngName(stacks, 2);
            String ing2 = getIngName(stacks, 3);
            String ing3 = getIngName(stacks, 11);
            String ing4 = getIngName(stacks, 12);
            String ing5 = getIngName(stacks, 20);
            String ing6 = getIngName(stacks, 21);

            String[] ingredients = {ing1, ing2, ing3, ing4, ing5, ing6};

            int[] ingredientSlots = {2, 3, 11, 12, 20, 21};
            WynnDataService dataService = WynnDataService.getInstance();
            List<String> unavailableIngredients = new ArrayList<>();
            for (int i = 0; i < ingredientSlots.length; i++) {
                if (!stacks.get(ingredientSlots[i]).isEmpty() && dataService.getIngredient(ingredients[i]) == null) {
                    unavailableIngredients.add(ingredients[i]);
                }
            }
            if (!unavailableIngredients.isEmpty()) {
                result = null;
                showWarning("Wynn data unavailable for " + String.join(", ", unavailableIngredients), craftKey(stacks));
                return;
            }
            if (dataService.getRecipe(type, lvl) == null) {
                result = null;
                showWarning("Wynn data unavailable for this recipe", craftKey(stacks));
                return;
            }

            Recipe recipe = new Recipe(
                    ingredients,
                    mats,
                    lvl,
                    type
            );
            if (type.isWeapon()) recipe.setAttackSpeed(importedAttackSpeed);
            result = recipe.craft();
            if (result != null) lastWarnedCraft = "";
        }
    }

    private static Matcher findCraftingLine(List<Component> tooltip) {
        for (Component line : tooltip) {
            Matcher matcher = craftingPattern.matcher(stripFormatting(line.getString()));
            if (matcher.find()) {
                return matcher;
            }
        }
        return null;
    }

    private static String stripFormatting(String text) {
        return text.replaceAll("§.", "");
    }

    private static List<Component> getTooltip(NonNullList<ItemStack> stacks, int slot) {
        return stacks.get(slot).getTooltipLines(Item.TooltipContext.EMPTY, Minecraft.getInstance().player, TooltipFlag.NORMAL);
    }

    private static String getIngName(NonNullList<ItemStack> stacks, int slot) {
        String name = getTooltip(stacks, slot).getFirst().getString();
        return name.replace("\uDAFC\uDC00", "").trim();
    }

    private static int parseMaterialTier(List<Component> tooltip) {
        String tierStr = "";
        for (Component line : tooltip) {
            Optional<String> result = line.visitUnbounded((style, string) -> {
                if (style.getFont() instanceof FontDescription.Resource(Identifier id)) {
                    if (Identifier.withDefaultNamespace("banner/symbol").equals(id)) {
                        return Optional.of(string);
                    }
                }
                return Optional.empty();
            }, Style.EMPTY);

            if (result.isPresent()) {
                tierStr = result.get();
                break;
            }
        }
        return switch (tierStr) {
            case "\uE060\uDAFF\uDFFF\uE001\uDAFF\uDFFF\uE062\uDAFF\uDFF7" -> 1;
            case "\uE060\uDAFF\uDFFF\uE001\uDAFF\uDFFF\uE001\uDAFF\uDFFF\uE062\uDAFF\uDFF0" -> 2;
            case "\uE060\uDAFF\uDFFF\uE001\uDAFF\uDFFF\uE001\uDAFF\uDFFF\uE001\uDAFF\uDFFF\uE062\uDAFF\uDFE9" -> 3;
            default -> -1;
        };
    }

    public static void handleClick(double mouseX, double mouseY, int button, int action) {
        if (!WynncraftMenuService.isCurrent(MenuType.CRAFTING_STATION)) return;
        if (currentWidth == 0 || currentHeight == 0) return;

        loadConfig();

        boolean inBounds =
                mouseX >= xPos && mouseX <= xPos + currentWidth &&
                        mouseY >= yPos && mouseY <= yPos + currentHeight;

        // Drag Release
        if (action == 0 && button == 0 && isDragging) {
            isDragging = false;
            saveConfig();
            return;
        }

        if (!inBounds) return;

        // Drag Start (Right Click)
        if (action == 1 && button == 0) {
            isDragging = true;
            dragOffsetX = (int) mouseX - xPos;
            dragOffsetY = (int) mouseY - yPos;
        }

    }

    public static boolean isDragging() {
        return isDragging;
    }

    public static void handleMouseMove(double mouseX, double mouseY) {
        if (!isDragging) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;

        xPos = (int) mouseX - dragOffsetX;
        yPos = (int) mouseY - dragOffsetY;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        xPos = Math.clamp(xPos, 0, screenW - currentWidth);
        yPos = Math.clamp(yPos, 0, screenH - currentHeight);
    }

    private static int getOverlayWidth(List<Component> lines) {
        float max = 0;
        for (Component t : lines) {
            float w = FontRenderer.getInstance()
                    .getFont()
                    .width(t.getString());
            max = Math.max(max, w);
        }

        Component pillWithTitle = WynnExtras.addWynnExtrasPrefix(Component.literal("Crafting preview"));
        max = Math.max(max, FontRenderer.getInstance().getFont().width(pillWithTitle));

        return (int) max + 10;
    }

    private static int getOverlayHeight(List<Component> lines) {
        int lineHeight = 11;
        return lines.size() * lineHeight + 8;
    }

    private static void drawBackground(GuiGraphicsExtractor context, int x1, int y1, int x2, int y2, int color) {
        int r = 3;
        context.fill(x1 + r, y1, x2 - r, y2, color);
        context.fill(x1, y1 + r, x1 + r, y2 - r, color);
        context.fill(x2 - r, y1 + r, x2, y2 - r, color);

        context.fill(x1 + 1, y1 + 1, x1 + r, y1 + r, color);
        context.fill(x2 - r, y1 + 1, x2 - 1, y1 + r, color);
        context.fill(x1 + 1, y2 - r, x1 + r, y2 - 1, color);
        context.fill(x2 - r, y2 - r, x2 - 1, y2 - 1, color);
    }

}
