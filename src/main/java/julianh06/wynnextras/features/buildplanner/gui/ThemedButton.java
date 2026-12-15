package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.UIUtils;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class ThemedButton extends Widget {
    private static List<Text> pendingTooltip;
    private final Runnable onPress;
    private Text message;
    private List<Text> hoverText;
    private boolean selected;
    private Integer selectedColor;
    private boolean selectedBorderHighlight;
    private boolean selectedHoverHighlight;
    private Integer textColor;
    private float textScale = 1.0F;
    private float textOffsetX;
    private float textOffsetY;
    private Identifier iconTexture;
    private ItemStack iconItem;
    private Runnable onRightPress;
    private int iconU;
    private int iconV;
    private int iconTextureWidth;
    private int iconTextureHeight;
    private long lastFrameNanos = System.nanoTime();
    private float hoverProgress;
    private float pressProgress;

    public ThemedButton(int x, int y, int width, int height, Text message, Runnable onPress) {
        super(x, y, width, height);
        setSkipRender(true);
        this.message = message;
        this.onPress = onPress;
    }

    public Text getMessage() {
        return message;
    }

    public void setMessage(Text message) {
        this.message = message;
    }

    public void setX(int x) {
        setPosition(x, y);
    }

    public void setY(int y) {
        setPosition(x, y);
    }

    public ThemedButton setHoverText(Text hoverText) {
        return setHoverLines(hoverText == null ? null : List.of(hoverText));
    }

    public ThemedButton setHoverLines(List<Text> hoverText) {
        this.hoverText = hoverText == null ? null : List.copyOf(hoverText);
        if (this.isHovered() && this.hoverText != null) pendingTooltip = this.hoverText;
        return this;
    }

    public boolean isSelected() {
        return selected;
    }

    public ThemedButton setSelected(boolean selected) {
        this.selected = selected;
        return this;
    }

    public ThemedButton setSelectedColor(int color) {
        selectedColor = color;
        return this;
    }

    public ThemedButton setSelectedBorderHighlight() {
        selectedBorderHighlight = true;
        return this;
    }

    public ThemedButton setSelectedHoverHighlight(boolean selected) {
        this.selected = selected;
        selectedHoverHighlight = true;
        return this;
    }

    public ThemedButton setTextColor(int color) {
        textColor = color;
        return this;
    }

    public ThemedButton setTextScale(float textScale) {
        this.textScale = textScale;
        return this;
    }

    public ThemedButton setTextOffset(float x, float y) {
        textOffsetX = x;
        textOffsetY = y;
        return this;
    }

    public ThemedButton setIcon(Identifier texture, int u, int v, int textureWidth, int textureHeight) {
        iconTexture = texture;
        iconU = u;
        iconV = v;
        iconTextureWidth = textureWidth;
        iconTextureHeight = textureHeight;
        return this;
    }

    /** Draws an item as the icon instead of a texture (used where WE has no matching icon texture). */
    public ThemedButton setItemIcon(ItemStack item) {
        iconItem = item;
        return this;
    }

    /** Called on right click; without one, right clicks are ignored. */
    public ThemedButton setOnRightPress(Runnable onRightPress) {
        this.onRightPress = onRightPress;
        return this;
    }

    public static List<Text> takePendingTooltip() {
        List<Text> tooltip = pendingTooltip;
        pendingTooltip = null;
        return tooltip;
    }

    protected boolean onClick(int button) {
        Runnable action = button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? onPress
                : button == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? onRightPress : null;
        if (action == null || !isEnabled()) return false;
        pressProgress = 1.0F;
        playClickSound();
        action.run();
        return true;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        int localX = mouseX - getX();
        int localY = mouseY - getY();
        if (localX < 0 || localY < 0 || localX >= getWidth() || localY >= getHeight()) return false;
        if (getWidth() < 6 || getHeight() < 6) return true;
        if (localY == 0 || localY == getHeight() - 1) {
            return localX >= 2 && localX < getWidth() - 2;
        }
        if (localY == 1 || localY == getHeight() - 2) {
            return localX >= 1 && localX < getWidth() - 1;
        }
        return true;
    }

    protected final void playClickSound() {
        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
    }

    @Override
    protected void drawContent(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float elapsed = (now - lastFrameNanos) / 1_000_000_000.0F;
        lastFrameNanos = now;

        float hoverTarget = isHovered() && isEnabled() ? 1.0F : 0.0F;
        hoverProgress = UiTheme.approach(hoverProgress, hoverTarget, 13.0F, elapsed);
        pressProgress = UiTheme.approach(pressProgress, 0.0F, 18.0F, elapsed);

        boolean hoverSelection = selected && selectedHoverHighlight;
        boolean borderOnlySelection = selected && selectedBorderHighlight && !hoverSelection;
        boolean highlightedSelection = selected && !selectedBorderHighlight && !hoverSelection;
        int selection = selectedColor == null ? 0xFF44BB66 : selectedColor;
        int baseBackground = hoverSelection ? UiTheme.hoverBackground() : highlightedSelection
                ? UiTheme.lerpColor(UiTheme.SURFACE, selection, 0.28F) : UiTheme.SURFACE;
        int hoverBackground = highlightedSelection ? UiTheme.lerpColor(UiTheme.SURFACE, selection, 0.42F)
                : UiTheme.hoverBackground();
        int background = isEnabled()
                ? UiTheme.lerpColor(baseBackground, hoverBackground, hoverProgress)
                : UiTheme.PANEL;
        background = UiTheme.lerpColor(background, UiTheme.BACKGROUND, pressProgress * 0.35F);
        int baseBorder = hoverSelection ? UiTheme.TEXT : borderOnlySelection
                ? UiTheme.TEXT : highlightedSelection ? selection : UiTheme.BORDER;
        int hoverBorder = borderOnlySelection
                ? UiTheme.lerpColor(UiTheme.TEXT, 0xFFFFFFFF, 0.25F)
                : highlightedSelection ? UiTheme.lerpColor(selection, 0xFFFFFFFF, 0.25F) : UiTheme.TEXT;
        int border = isEnabled() ? UiTheme.lerpColor(baseBorder, hoverBorder, hoverProgress)
                : UiTheme.lerpColor(UiTheme.PANEL, UiTheme.BORDER, 0.5F);
        int baseText = highlightedSelection
                ? UiTheme.lerpColor(selection, 0xFFFFFFFF, 0.58F) : UiTheme.TEXT;
        if (textColor != null) baseText = textColor;
        int text = isEnabled()
                ? textColor == null ? UiTheme.lerpColor(baseText, 0xFFFFFFFF, hoverProgress) : baseText
                : textColor == null ? UiTheme.DISABLED : textColor;

        UiTheme.drawRoundedBox(context, ui, getX(), getY(), getWidth(), getHeight(), background, border);
        if (iconItem != null) {
            boolean iconOnly = getMessage().getString().isEmpty();
            int iconX = iconOnly ? getX() + (getWidth() - 16) / 2 : getX() + 4;
            int iconY = getY() + (getHeight() - 16) / 2;
            ui.drawItem(iconItem, iconX, iconY);
            if (!iconOnly) {
                drawScaledText(ui, iconX + 16 + 4 + textOffsetX, getY() + getHeight() / 2.0F + textOffsetY, text, false);
            }
        } else if (iconTexture != null) {
            int iconSize = Math.min(18, getHeight() - 4);
            int iconX = getX() + 5;
            int iconY = getY() + (getHeight() - iconSize) / 2;
            ui.drawTexture(RenderPipelines.GUI_TEXTURED, iconTexture,
                    iconX, iconY, iconU, iconV, iconSize, iconSize,
                    16, 16, iconTextureWidth, iconTextureHeight);
            drawScaledText(ui, iconX + iconSize + 5 + textOffsetX,
                    getY() + getHeight() / 2.0F + textOffsetY, text, false);
        } else if (getMessage().getString().equalsIgnoreCase("x")) {
            var messageColor = getMessage().getStyle().getColor();
            drawRemoveIcon(ui, isEnabled() && messageColor != null ? 0xFF000000 | messageColor.getRgb() : text);
        } else {
            drawScaledText(ui, getX() + getWidth() / 2.0F + textOffsetX,
                    getY() + getHeight() / 2.0F + textOffsetY, text, true);
        }
        if (isHovered() && hoverText != null) pendingTooltip = hoverText;
    }

    private void drawScaledText(UIUtils ui, float x, float centerY, int color, boolean centered) {
        ui.pushMatrix();
        ui.translate(x, centerY);
        ui.scale(textScale, textScale);
        var renderer = MinecraftClient.getInstance().textRenderer;
        if (centered) {
            ui.drawCenteredTextWithShadow(
                    renderer, getMessage(), 0, -4, color);
        } else {
            ui.drawTextWithShadow(renderer, getMessage(), 0, -4, color);
        }
        ui.popMatrix();
    }

    private void drawRemoveIcon(UIUtils ui, int color) {
        ui.drawCenteredText("x", getX() + 0.5F + getWidth() / 2.0F, getY() + getHeight() / 2.0F,
                CustomColor.fromInt(color), 1.5F);
    }
}
