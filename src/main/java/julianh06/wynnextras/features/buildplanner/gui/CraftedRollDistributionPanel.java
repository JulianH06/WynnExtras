package julianh06.wynnextras.features.buildplanner.gui;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.features.buildplanner.data.CraftedItemCodec.RollDistribution;
import julianh06.wynnextras.features.buildplanner.data.IdentificationUnits;
import julianh06.wynnextras.features.buildplanner.data.ItemInspection;
import julianh06.wynnextras.features.buildplanner.data.WynnItem;
import julianh06.wynnextras.utils.UI.TextInputWidget;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.wynncraft.state.CharacterClass;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

final class CraftedRollDistributionPanel extends Widget {
    private static final float TEXT_SCALE = 1.15F;
    private static final float HEADING_SCALE = 1.3F;
    private static final int HEADER_HEIGHT = 42;
    private static final int ROW_HEIGHT = 104;
    private final List<RollRow> rows = new ArrayList<>();
    private final CharacterClass spellClass;
    private int viewportTop = Integer.MIN_VALUE;
    private int viewportBottom = Integer.MAX_VALUE;

    CraftedRollDistributionPanel(WynnItem item, List<RollDistribution> distributions) {
        spellClass = "weapon".equals(item.type())
                ? CharacterClass.fromWeaponSubtype(item.subType()) : CharacterClass.UNKNOWN;
        distributions.forEach(distribution -> rows.add(new RollRow(distribution)));
        rows.forEach(row -> {
            addChild(row.slider);
            addChild(row.input);
        });
        setSize(0, preferredHeight());
    }

    int preferredHeight() {
        return rows.isEmpty() ? 0 : HEADER_HEIGHT + rows.size() * ROW_HEIGHT + 8;
    }

    boolean isEmpty() {
        return rows.isEmpty();
    }

    void setViewport(int top, int bottom) {
        viewportTop = top;
        viewportBottom = bottom;
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        if (rows.isEmpty()) return;
        UiTheme.drawPanel(context, ui, x, y, width, height - 5);
        scaledCenteredText("Roll Distributions", x + width / 2, y + 12, HEADING_SCALE, UiTheme.TEXT);
        for (int i = 0; i < rows.size(); i++) {
            drawRow(context, rows.get(i), x + 10, y + HEADER_HEIGHT + i * ROW_HEIGHT, width - 20);
        }
    }

    private void drawRow(GuiGraphicsExtractor context, RollRow row, int rowX, int rowY, int rowWidth) {
        int cardHeight = ROW_HEIGHT - 8;
        UiTheme.drawRoundedBox(context, ui, rowX, rowY, rowWidth, cardHeight, UiTheme.SURFACE, UiTheme.BORDER);
        scaledText(ItemInspection.identificationLabel(row.distribution.key(), spellClass),
                rowX + 10, rowY + 8, TEXT_SCALE, UiTheme.TEXT);
        richText(Component.literal("Mean: ").withStyle(ChatFormatting.WHITE)
                .append(colored(mean(row.distribution), row.distribution.mean(), row.distribution.reversed())),
                rowX + 10, rowY + 27);
        int selected = row.selectedValue();
        richText(Component.literal("Roll == ").withStyle(ChatFormatting.WHITE)
                .append(colored(IdentificationUnits.format(row.distribution.key(), selected),
                        selected, row.distribution.reversed()))
                .append(Component.literal(": ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(percent(row.distribution.exact(selected))).withStyle(ChatFormatting.AQUA)),
                rowX + 10, rowY + 53);
        richText(Component.literal("Roll ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal(row.distribution.reversed() ? "<= " : ">= ").withStyle(ChatFormatting.WHITE))
                .append(colored(IdentificationUnits.format(row.distribution.key(), selected),
                        selected, row.distribution.reversed()))
                .append(Component.literal(": ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(percent(row.distribution.orBetter(selected))).withStyle(ChatFormatting.AQUA)),
                rowX + 10, rowY + 72);
        int controlX = rowX + Math.max(280, rowWidth / 2);
        int controlWidth = Math.max(100, rowX + rowWidth - controlX - 12);
        row.slider.setBounds(controlX, rowY + 16, controlWidth, 18);
        row.input.setBounds(controlX + (controlWidth - 100) / 2, rowY + 47, 100, 26);
        boolean controlsVisible = rowY + cardHeight > viewportTop && rowY < viewportBottom;
        row.slider.setVisible(controlsVisible);
        row.input.setVisible(controlsVisible);
    }

    private void richText(Component text, int x, int y) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(TEXT_SCALE, TEXT_SCALE);
        ui.drawTextWithShadow(Minecraft.getInstance().font, text, 0, 0, UiTheme.TEXT);
        ui.popMatrix();
    }

    private void scaledText(String text, int x, int y, float scale, int color) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(scale, scale);
        ui.drawTextWithShadow(Minecraft.getInstance().font, text, 0, 0, color);
        ui.popMatrix();
    }

    private void scaledCenteredText(String text, int x, int y, float scale, int color) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(scale, scale);
        ui.drawCenteredTextWithShadow(Minecraft.getInstance().font, text, 0, 0, color);
        ui.popMatrix();
    }

    private static MutableComponent colored(String text, double value, boolean reversed) {
        ChatFormatting color = value == 0.0D ? ChatFormatting.WHITE
                : (value > 0.0D) != reversed ? ChatFormatting.GREEN : ChatFormatting.RED;
        return Component.literal(text).withStyle(color);
    }

    private static String mean(RollDistribution distribution) {
        String number = String.format(Locale.US, "%+.2f", distribution.mean());
        return number + switch (IdentificationUnits.unit(distribution.key())) {
            case PERCENT -> "%";
            case PER_FIVE_SECONDS -> "/5s";
            case PER_FOUR_SECONDS -> "/4s";
            case PER_THREE_SECONDS -> "/3s";
            case BLOCKS -> " blocks";
            case RAW -> "";
        };
    }

    private static String percent(double chance) {
        return String.format(Locale.US, "%.3f%%", chance * 100.0D);
    }

    private final class RollRow {
        private final RollDistribution distribution;
        private final PlannerSlider slider;
        private final RollInput input;
        private int selectedIndex;

        private RollRow(RollDistribution distribution) {
            this.distribution = distribution;
            selectedIndex = distribution.maximum() - distribution.minimum();
            slider = new PlannerSlider(0, 0, 0, 0,
                    () -> selectedIndex,
                    () -> distribution.maximum() - distribution.minimum(), this::select);
            input = new RollInput(this);
            input.setInputAndMoveCursorToEnd(String.valueOf(selectedValue()));
        }

        private int selectedValue() {
            return distribution.reversed()
                    ? distribution.maximum() - selectedIndex : distribution.minimum() + selectedIndex;
        }

        private void select(int index) {
            selectedIndex = Math.clamp(index, 0, distribution.maximum() - distribution.minimum());
            input.setInputAndMoveCursorToEnd(String.valueOf(selectedValue()));
        }

        private void commitInput() {
            try {
                int value = Math.clamp(Integer.parseInt(input.getInput()),
                        distribution.minimum(), distribution.maximum());
                select(distribution.reversed()
                        ? distribution.maximum() - value : value - distribution.minimum());
            } catch (NumberFormatException ignored) {
                input.setInputAndMoveCursorToEnd(String.valueOf(selectedValue()));
            }
        }
    }

    private static final class RollInput extends TextInputWidget {
        private final RollRow row;

        private RollInput(RollRow row) {
            super(0, 0, 90, 26, 6, 8, TEXT_SCALE);
            this.row = row;
            setMaxLength(12);
            setCharacterFilter(character -> Character.isDigit(character) || character == '-');
            setBackgroundColor(CustomColor.fromInt(UiTheme.PANEL));
            setFocusedColor(CustomColor.fromInt(UiTheme.hoverBackground()));
            setTextColor(CustomColor.fromInt(UiTheme.TEXT));
            setCursorColor(CustomColor.fromInt(UiTheme.TEXT));
            setCentered(true);
        }

        @Override
        protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
            if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
                row.commitInput();
                return true;
            }
            return super.onKeyPressed(keyCode, scanCode, modifiers);
        }

        @Override
        public void setFocused(boolean focused) {
            boolean wasFocused = isFocused();
            super.setFocused(focused);
            if (wasFocused && !focused) row.commitInput();
        }
    }
}