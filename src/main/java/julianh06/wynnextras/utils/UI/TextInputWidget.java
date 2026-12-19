package julianh06.wynnextras.utils.UI;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.MinecraftUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class TextInputWidget extends Widget {
    protected String input = "";
    protected String placeholder = "Search...";
    protected int cursorPos = 0;
    protected int selectionAnchor = 0;
    protected int horizontalTextOffset = 0;
    protected boolean wrapText = false;
    protected boolean centered = false;
    protected int wrappedLineGap = 3;
    protected boolean draggingSelection = false;

    protected boolean blinkToggle = true;
    protected long lastBlink = 0;

    protected CustomColor backgroundColor = null;
    protected CustomColor focusedColor = null;
    protected CustomColor textColor = CustomColor.fromHexString("FFFFFF");
    protected CustomColor placeholderColor = CustomColor.fromHexString("AAAAAA");
    protected CustomColor cursorColor = CustomColor.fromHexString("FFFFFF");
    protected CustomColor selectionColor = CustomColor.fromInt(0xAA3366CC);

    int textXOffset, textYOffset;
    protected float textScale;
    protected int maxLength = -1;
    protected Predicate<Character> characterFilter = character -> true;
    protected Predicate<String> inputPredicate = value -> true;
    protected Consumer<String> onChange = null;
    protected String disabledTooltip = "This field cannot be changed.";

    public TextInputWidget(int x, int y, int width, int height, int textXOffset, int textYOffset) {
        this(x, y, width, height, textXOffset, textYOffset, 3);
    }

    public TextInputWidget(int x, int y, int width, int height, int textXOffset, int textYOffset, float textScale) {
        super(x, y, width, height);
        this.textXOffset = textXOffset;
        this.textYOffset = textYOffset;
        this.textScale = textScale;
    }

    @Override
    protected void drawBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if(backgroundColor == null) return;
        CustomColor bg = hovered && focusedColor != null ? focusedColor : backgroundColor;
        ui.drawRect(x, y, width, height, bg);
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if (width == 0 || height == 0) return;

        Minecraft client = Minecraft.getInstance();
        Font font = client.font;

        int textX = x + textXOffset;
        int textY = y + textYOffset;
        int textWidth = Math.max(0, width - textXOffset * 2);
        int textHeight = (int) Math.ceil(Math.max(height, font.lineHeight * textScale));

        if (input.isEmpty() && !isFocused()) {
            int placeholderX = centered
                    ? textX + Math.max(0, textWidth - textWidth(placeholder)) / 2
                    : textX;
            ui.drawText(placeholder, placeholderX, textY, placeholderColor, textScale);
        } else if (wrapText) {
            clampCursorAndSelection();
            horizontalTextOffset = 0;
            drawWrappedText(ctx, textX, textY, textWidth);
        } else {
            clampCursorAndSelection();
            ensureCursorVisible(textWidth);
            ctx.enableScissor((int) ui.sx(textX), (int) ui.sy(y), (int) ui.sx(textX + textWidth), (int) ui.sy(y + textHeight));
            int alignedTextX = alignedTextX(textX, textWidth);

            int selectionStart = getSelectionStart();
            int selectionEnd = getSelectionEnd();
            if (isFocused() && selectionStart != selectionEnd) {
                int startX = alignedTextX + textWidth(input.substring(0, selectionStart)) - horizontalTextOffset;
                int endX = alignedTextX + textWidth(input.substring(0, selectionEnd)) - horizontalTextOffset;
                ui.drawRect(startX, y + 3, Math.max(1, endX - startX), Math.max(1, height - 6), selectionColor);
            }

            drawInputText(ctx, input, alignedTextX - horizontalTextOffset, textY);

            long now = System.currentTimeMillis();
            if (now - lastBlink > 500) {
                blinkToggle = !blinkToggle;
                lastBlink = now;
            }

            if ((blinkToggle || input.isEmpty()) && isFocused()) {
                int cursorX = alignedTextX + textWidth(input.substring(0, cursorPos)) - horizontalTextOffset;
                cursorX = Math.clamp(cursorX, textX + 1, textX + textWidth - 1);
                ui.drawLine(cursorX, textY - 2 * textScale, cursorX, textY + 10 * textScale, Math.max(1f, 0.75f * textScale), cursorColor);
            }

            ctx.disableScissor();
        }
    }

    @Override
    protected void drawForeground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if (enabled || !hovered || disabledTooltip == null || disabledTooltip.isBlank()) return;
        drawFittingTooltip(ctx, List.of(Component.nullToEmpty(disabledTooltip)), mouseX, mouseY);
    }

    public static void drawFittingTooltip(GuiGraphicsExtractor ctx, List<Component> tooltip, int mouseX, int mouseY) {
        if (tooltip == null || tooltip.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        Font textRenderer = client.font;
        Vector2f tooltipPos = ctx.pose().transformPosition(mouseX, mouseY, new Vector2f());
        List<FormattedCharSequence> orderedTooltip = tooltip.stream().map(Component::getVisualOrderText).toList();
        ctx.setTooltipForNextFrame(textRenderer, orderedTooltip, DefaultTooltipPositioner.INSTANCE, Math.round(tooltipPos.x), Math.round(tooltipPos.y), false);
    }

    @Override
    public boolean onClick(int button) {
        if (button == 1) {
            clearInput();
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            setFocused(true);
            return true;
        }
        if (button != 0) return false;
        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
        setFocused(true);
        cursorPos = input.length();
        selectionAnchor = cursorPos;
        resetBlink();
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !enabled) return false;
        if (!contains((int) mx, (int) my)) {
            draggingSelection = false;
            if (focused) setFocused(false);
            return false;
        }
        if (button == 1) {
            clearInput();
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            setFocused(true);
            return true;
        }
        if (button != 0) return false;
        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
        setFocused(true);
        cursorPos = getCursorIndexAt(mx, my);
        selectionAnchor = isShiftDown() ? selectionAnchor : cursorPos;
        draggingSelection = true;
        resetBlink();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (!visible || !enabled || !draggingSelection || button != 0) return false;
        cursorPos = getCursorIndexAt(mouseX, mouseY);
        resetBlink();
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && draggingSelection) {
            draggingSelection = false;
            return true;
        }
        return false;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        var client = Minecraft.getInstance();
        if (client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) {
            client.textInputManager().onTextInputFocusChange(this, focused);
        }
        if (!focused) {
            selectionAnchor = cursorPos;
            draggingSelection = false;
        }
    }

    @Override
    protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isFocused()) return false;

        boolean ctrl = (modifiers & InputConstants.MOD_CONTROL) != 0;
        boolean shift = (modifiers & InputConstants.MOD_SHIFT) != 0;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();

        if (ctrl && keyCode == InputConstants.KEY_V) {
            String clip = mc.keyboardHandler.getClipboard();
            if (clip != null && !clip.isEmpty()) {
                String clean = clip.replaceAll("[\\r\\n\\t]", " ");
                insertText(clean);
            }
            return true;
        }
        if (ctrl && (keyCode == InputConstants.KEY_C || keyCode == InputConstants.KEY_X)) {
            if (hasSelection()) {
                mc.keyboardHandler.setClipboard(input.substring(getSelectionStart(), getSelectionEnd()));
                if (keyCode == InputConstants.KEY_X) deleteSelection();
            } else if (keyCode == InputConstants.KEY_C) {
                mc.keyboardHandler.setClipboard(input);
            }
            return true;
        }
        if (ctrl && keyCode == InputConstants.KEY_A) {
            cursorPos = input.length();
            selectionAnchor = 0;
            resetBlink();
            return true;
        }

        if (keyCode == InputConstants.KEY_BACKSPACE) {
            if (hasSelection()) deleteSelection();
            else if ((ctrl || shift) && cursorPos > 0) deleteWordBackward();
            else if (cursorPos > 0) {
                input = removeAt(cursorPos, input);
                cursorPos--;
                selectionAnchor = cursorPos;
                ensureCursorVisible(Math.max(0, width - textXOffset * 2));
                notifyChanged();
            }
            resetBlink();
            return true;
        }
        if (keyCode == InputConstants.KEY_DELETE) {
            if (hasSelection()) deleteSelection();
            else if ((ctrl || shift) && cursorPos < input.length()) deleteWordForward();
            else if (cursorPos < input.length()) {
                input = removeAt(cursorPos + 1, input);
                selectionAnchor = cursorPos;
                ensureCursorVisible(Math.max(0, width - textXOffset * 2));
                notifyChanged();
            }
            resetBlink();
            return true;
        }
        if (keyCode == InputConstants.KEY_LEFT) {
            moveCursor(ctrl ? previousWord(cursorPos) : Math.max(0, cursorPos - 1), shift);
            return true;
        }
        if (keyCode == InputConstants.KEY_RIGHT) {
            moveCursor(ctrl ? nextWord(cursorPos) : Math.min(input.length(), cursorPos + 1), shift);
            return true;
        }
        if (keyCode == InputConstants.KEY_HOME) {
            moveCursor(0, shift);
            return true;
        }
        if (keyCode == InputConstants.KEY_END) {
            moveCursor(input.length(), shift);
            return true;
        }

        return false;
    }

    @Override
    protected boolean onCharTyped(char chr, int modifiers) {
        if (!isFocused() || Character.isISOControl(chr)) return false;
        if (!characterFilter.test(chr)) return false;
        insertText(String.valueOf(chr));
        return true;
    }

    protected String insertAt(int i, String value, String src) {
        return src.substring(0, i) + value + src.substring(i);
    }

    protected String removeAt(int i, String src) {
        if (i <= 0 || i > src.length()) return src;
        return src.substring(0, i - 1) + src.substring(i);
    }

    // Optional getter/setter
    public String getInput() { return input; }
    public void setInput(String input) {
        this.input = sanitize(input == null ? "" : input);
        this.cursorPos = Math.min(this.input.length(), cursorPos);
        this.selectionAnchor = cursorPos;
        ensureCursorVisible(Math.max(0, width - textXOffset * 2));
    }

    public void setInputAndMoveCursorToEnd(String input) {
        this.input = sanitize(input == null ? "" : input);
        this.cursorPos = this.input.length();
        this.selectionAnchor = cursorPos;
        ensureCursorVisible(Math.max(0, width - textXOffset * 2));
    }

    public void clearInput() {
        if (input.isEmpty() && cursorPos == 0 && selectionAnchor == 0) return;
        input = "";
        cursorPos = 0;
        selectionAnchor = 0;
        horizontalTextOffset = 0;
        draggingSelection = false;
        resetBlink();
        notifyChanged();
    }

    public void setBlinkToggle(boolean blinkToggle) {
        this.blinkToggle = blinkToggle;
    }


    public CustomColor getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(CustomColor backgroundColor) {
        this.backgroundColor = backgroundColor;
    }

    public CustomColor getFocusedColor() {
        return focusedColor;
    }

    public void setFocusedColor(CustomColor focusedColor) {
        this.focusedColor = focusedColor;
    }

    public CustomColor getTextColor() {
        return textColor;
    }

    public void setTextColor(CustomColor textColor) {
        this.textColor = textColor;
    }

    public void setPlaceholder(String placeholder) { this.placeholder = placeholder; }
    public void setPlaceholderColor(CustomColor placeholderColor) { this.placeholderColor = placeholderColor; }

    public void setCursorColor(CustomColor cursorColor) { this.cursorColor = cursorColor; }
    public void setSelectionColor(CustomColor selectionColor) { this.selectionColor = selectionColor; }
    public void setTextScale(float textScale) { this.textScale = textScale; }
    public void setTextOffset(int textXOffset, int textYOffset) {
        this.textXOffset = textXOffset;
        this.textYOffset = textYOffset;
    }
    public void setWrapText(boolean wrapText) {
        this.wrapText = wrapText;
        horizontalTextOffset = 0;
    }
    public void setCentered(boolean centered) {
        this.centered = centered;
        horizontalTextOffset = 0;
    }
    public void setMaxLength(int maxLength) {
        this.maxLength = maxLength;
        if (maxLength >= 0 && input.length() > maxLength) {
            input = input.substring(0, maxLength);
            cursorPos = Math.min(cursorPos, input.length());
            selectionAnchor = Math.min(selectionAnchor, input.length());
            ensureCursorVisible(Math.max(0, width - textXOffset * 2));
            notifyChanged();
        }
    }
    public void setCharacterFilter(Predicate<Character> characterFilter) {
        this.characterFilter = characterFilter == null ? character -> true : characterFilter;
        String sanitized = sanitize(input);
        if (!sanitized.equals(input)) {
            input = sanitized;
            cursorPos = Math.min(cursorPos, input.length());
            selectionAnchor = Math.min(selectionAnchor, input.length());
            notifyChanged();
        }
    }
    public void setInputPredicate(Predicate<String> inputPredicate) {
        this.inputPredicate = inputPredicate == null ? value -> true : inputPredicate;
    }
    public void setOnChange(Consumer<String> onChange) { this.onChange = onChange; }
    public void setDisabledTooltip(String disabledTooltip) { this.disabledTooltip = disabledTooltip; }

    protected void insertText(String value) {
        if (value == null || value.isEmpty()) return;
        String clean = sanitize(value);
        if (clean.isEmpty()) return;
        int selectionStart = getSelectionStart();
        int selectionEnd = getSelectionEnd();
        int available = maxLength < 0 ? clean.length() : maxLength - (input.length() - (selectionEnd - selectionStart));
        if (available <= 0) return;
        if (clean.length() > available) clean = clean.substring(0, available);
        String changed = input.substring(0, selectionStart) + clean + input.substring(selectionEnd);
        if (!inputPredicate.test(changed)) return;
        input = changed;
        cursorPos = selectionStart + clean.length();
        selectionAnchor = cursorPos;
        ensureCursorVisible(Math.max(0, width - textXOffset * 2));
        resetBlink();
        notifyChanged();
    }

    protected void deleteSelection() {
        if (!hasSelection()) return;
        deleteRange(getSelectionStart(), getSelectionEnd());
    }

    protected void deleteWordBackward() {
        deleteRange(previousWord(cursorPos), cursorPos);
    }

    protected void deleteWordForward() {
        deleteRange(cursorPos, nextWord(cursorPos));
    }

    protected void deleteRange(int start, int end) {
        start = Math.clamp(start, 0, input.length());
        end = Math.clamp(end, 0, input.length());
        if (start == end) return;
        int selectionStart = Math.min(start, end);
        int selectionEnd = Math.max(start, end);
        input = input.substring(0, selectionStart) + input.substring(selectionEnd);
        cursorPos = selectionStart;
        selectionAnchor = cursorPos;
        ensureCursorVisible(Math.max(0, width - textXOffset * 2));
        resetBlink();
        notifyChanged();
    }

    protected boolean hasSelection() {
        return cursorPos != selectionAnchor;
    }

    protected int getSelectionStart() {
        return Math.min(cursorPos, selectionAnchor);
    }

    protected int getSelectionEnd() {
        return Math.max(cursorPos, selectionAnchor);
    }

    protected void moveCursor(int newCursorPos, boolean selecting) {
        cursorPos = Math.clamp(newCursorPos, 0, input.length());
        if (!selecting) selectionAnchor = cursorPos;
        ensureCursorVisible(Math.max(0, width - textXOffset * 2));
        resetBlink();
    }

    protected int previousWord(int from) {
        int index = Math.clamp(from, 0, input.length());
        while (index > 0 && Character.isWhitespace(input.charAt(index - 1))) index--;
        while (index > 0 && !Character.isWhitespace(input.charAt(index - 1))) index--;
        return index;
    }

    protected int nextWord(int from) {
        int index = Math.clamp(from, 0, input.length());
        while (index < input.length() && Character.isWhitespace(input.charAt(index))) index++;
        while (index < input.length() && !Character.isWhitespace(input.charAt(index))) index++;
        return index;
    }

    protected int getCursorIndexAt(double mouseX, double mouseY) {
        if (wrapText) return getWrappedCursorIndexAt(mouseX, mouseY);
        int availableWidth = Math.max(0, width - textXOffset * 2);
        int logicalMouseX = (int) Math.round((mouseX - ui.getXStart()) * ui.getScaleFactor());
        int localTextX = logicalMouseX - alignedTextX(x + textXOffset, availableWidth) + horizontalTextOffset;
        if (localTextX <= 0) return 0;
        for (int i = 1; i <= input.length(); i++) {
            int previousWidth = textWidth(input.substring(0, i - 1));
            int currentWidth = textWidth(input.substring(0, i));
            if (localTextX < previousWidth + (currentWidth - previousWidth) / 2) return i - 1;
        }
        return input.length();
    }

    private int alignedTextX(int textX, int availableWidth) {
        if (!centered || horizontalTextOffset > 0) return textX;
        return textX + Math.max(0, availableWidth - textWidth(input)) / 2;
    }

    protected void ensureCursorVisible(int textWidth) {
        if (textWidth <= 0) {
            horizontalTextOffset = 0;
            return;
        }
        int cursorX = textWidth(input.substring(0, Math.min(cursorPos, input.length())));
        int maxOffset = Math.max(0, textWidth(input) - textWidth + 2);
        if (horizontalTextOffset > maxOffset) horizontalTextOffset = maxOffset;
        if (cursorX - horizontalTextOffset > textWidth - 2) {
            horizontalTextOffset = cursorX - textWidth + 2;
        } else if (cursorX - horizontalTextOffset < 0) {
            horizontalTextOffset = cursorX;
        }
        horizontalTextOffset = Math.clamp(horizontalTextOffset, 0, maxOffset);
    }

    private void drawWrappedText(GuiGraphicsExtractor ctx, int textX, int textY, int textWidth) {
        List<LineRange> lines = wrapInput(textWidth);
        int lineHeight = wrappedLineHeight();

        ctx.enableScissor((int) ui.sx(textX), (int) ui.sy(y), (int) ui.sx(textX + textWidth), (int) ui.sy(y + height));

        int selectionStart = getSelectionStart();
        int selectionEnd = getSelectionEnd();
        for (int i = 0; i < lines.size(); i++) {
            LineRange line = lines.get(i);
            int lineY = textY + i * lineHeight;
            if (lineY > y + height) break;

            if (isFocused() && selectionStart != selectionEnd) {
                int start = Math.max(selectionStart, line.start);
                int end = Math.min(selectionEnd, line.end);
                if (start != end) {
                    int startX = textX + textWidth(input.substring(line.start, start));
                    int endX = textX + textWidth(input.substring(line.start, end));
                    ui.drawRect(startX, lineY - 2, Math.max(1, endX - startX), Math.max(1, lineHeight - 2), selectionColor);
                }
            }

            drawInputText(ctx, input.substring(line.start, line.end), textX, lineY);
        }

        long now = System.currentTimeMillis();
        if (now - lastBlink > 500) {
            blinkToggle = !blinkToggle;
            lastBlink = now;
        }

        if ((blinkToggle || input.isEmpty()) && isFocused()) {
            LineRange cursorLine = lines.get(lines.size() - 1);
            int lineIndex = lines.size() - 1;
            for (int i = 0; i < lines.size(); i++) {
                LineRange line = lines.get(i);
                if (cursorPos >= line.start && cursorPos <= line.end) {
                    cursorLine = line;
                    lineIndex = i;
                    break;
                }
            }
            int cursorX = textX + textWidth(input.substring(cursorLine.start, cursorPos));
            int cursorY = textY + lineIndex * lineHeight;
            ui.drawLine(cursorX, cursorY - 2 * textScale, cursorX, cursorY + 10 * textScale, Math.max(1f, 0.75f * textScale), cursorColor);
        }

        ctx.disableScissor();
    }

    private int getWrappedCursorIndexAt(double mouseX, double mouseY) {
        int textWidth = Math.max(0, width - textXOffset * 2);
        List<LineRange> lines = wrapInput(textWidth);
        int logicalMouseX = (int) Math.round((mouseX - ui.getXStart()) * ui.getScaleFactor());
        int logicalMouseY = (int) Math.round((mouseY - ui.getYStart()) * ui.getScaleFactor());
        int lineIndex = Math.clamp((logicalMouseY - (y + textYOffset)) / wrappedLineHeight(), 0, Math.max(0, lines.size() - 1));
        LineRange line = lines.get(lineIndex);
        int localTextX = logicalMouseX - (x + textXOffset);
        if (localTextX <= 0) return line.start;
        for (int i = line.start + 1; i <= line.end; i++) {
            int previousWidth = textWidth(input.substring(line.start, i - 1));
            int currentWidth = textWidth(input.substring(line.start, i));
            if (localTextX < previousWidth + (currentWidth - previousWidth) / 2) return i - 1;
        }
        return line.end;
    }

    private List<LineRange> wrapInput(int textWidth) {
        List<LineRange> lines = new ArrayList<>();
        if (input.isEmpty() || textWidth <= 0) {
            lines.add(new LineRange(0, 0));
            return lines;
        }

        int lineStart = 0;
        int index = 0;
        int lastBreak = -1;
        while (index < input.length()) {
            int next = index + 1;
            if (Character.isWhitespace(input.charAt(index))) lastBreak = next;
            if (textWidth(input.substring(lineStart, next)) <= textWidth || index == lineStart) {
                index = next;
                continue;
            }
            if (lastBreak > lineStart) {
                lines.add(new LineRange(lineStart, lastBreak));
                lineStart = lastBreak;
            } else {
                lines.add(new LineRange(lineStart, index));
                lineStart = index;
            }
            index = lineStart;
            lastBreak = -1;
        }
        lines.add(new LineRange(lineStart, input.length()));
        return lines;
    }

    private int wrappedLineHeight() {
        return (int) Math.ceil(Minecraft.getInstance().font.lineHeight * textScale) + wrappedLineGap;
    }

    private static class LineRange {
        private final int start;
        private final int end;

        private LineRange(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }

    protected int textWidth(String text) {
        Font textRenderer = Minecraft.getInstance().font;
        int width = 0;
        Style style = baseInputStyle();
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character == '§' && i + 1 < text.length()) {
                ChatFormatting formatting = ChatFormatting.getByCode(Character.toLowerCase(text.charAt(i + 1)));
                if (formatting != null) {
                    style = applyFormatting(style, formatting);
                    width += textRenderer.width(visibleChar(character, style));
                    width += textRenderer.width(visibleChar(text.charAt(i + 1), style));
                    i++;
                    continue;
                }
            }
            width += textRenderer.width(visibleChar(character, style));
        }
        return (int) Math.ceil(width * textScale);
    }

    protected void drawInputText(GuiGraphicsExtractor ctx, String text, int x, int y) {
        if (text.isEmpty()) return;
        Font textRenderer = Minecraft.getInstance().font;
        float renderScale = textScale / ui.getScaleFactorF();
        float localX = 0;
        Style style = baseInputStyle();

        ctx.pose().pushMatrix();
        ctx.pose().translate(ui.sx(x), ui.sy(y));
        ctx.pose().scale(renderScale, renderScale);
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character == '§' && i + 1 < text.length()) {
                char code = text.charAt(i + 1);
                ChatFormatting formatting = ChatFormatting.getByCode(Character.toLowerCase(code));
                if (formatting != null) {
                    style = applyFormatting(style, formatting);
                    localX = drawVisibleChar(ctx, textRenderer, character, localX, style);
                    localX = drawVisibleChar(ctx, textRenderer, code, localX, style);
                    i++;
                    continue;
                }
            }

            localX = drawVisibleChar(ctx, textRenderer, character, localX, style);
        }
        ctx.pose().popMatrix();
    }

    private float drawVisibleChar(GuiGraphicsExtractor ctx, Font textRenderer, char character, float x, Style style) {
        FormattedCharSequence text = visibleChar(character, style);
        SubpixTextRenderer.drawText(ctx, textRenderer, text, Math.round(x), 0, textColor.asInt(), true);
        return x + textRenderer.width(text);
    }

    private FormattedCharSequence visibleChar(char character, Style style) {
        return FormattedCharSequence.forward(String.valueOf(character), style);
    }

    private Style baseInputStyle() {
        return Style.EMPTY.withColor(textColor.asInt());
    }

    private Style applyFormatting(Style style, ChatFormatting formatting) {
        if (formatting == ChatFormatting.RESET) return baseInputStyle();
        if (net.minecraft.network.chat.TextColor.fromLegacyFormat(formatting) != null) return baseInputStyle().applyLegacyFormat(formatting);
        return style.applyFormat(formatting);
    }

    protected void clampCursorAndSelection() {
        cursorPos = Math.clamp(cursorPos, 0, input.length());
        selectionAnchor = Math.clamp(selectionAnchor, 0, input.length());
    }

    protected String sanitize(String value) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (Character.isISOControl(character) || !characterFilter.test(character)) continue;
            if (maxLength >= 0 && builder.length() >= maxLength) break;
            builder.append(character);
        }
        return builder.toString();
    }

    protected void resetBlink() {
        blinkToggle = true;
        lastBlink = System.currentTimeMillis();
    }

    protected void notifyChanged() {
        if (onChange != null) onChange.accept(input);
    }

    private boolean isShiftDown() {
        return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
    }
}
