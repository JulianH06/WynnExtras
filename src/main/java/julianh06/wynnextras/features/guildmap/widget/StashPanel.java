package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.PlannerScrollbar;
import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.EconomyPreview;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.TextInputWidget;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class StashPanel extends MovableModal {
    public static final int WIDTH = 200;
    private static final int ROW = 12;
    public static final int MAX_ROWS = 10;
    public static final int BAR = 4;
    public static final int STATUS_HEIGHT = 10;
    public static final int FIELD = 16;
    private static final int EDITING_COLOR = 0xFF7BD88F;
    public static final int LIGHT_RED = 0xFFFF9090;
    public static final int TOOLTIP_LINES = 12;

    private final TextLabel status = new TextLabel("");
    private final Rows rows = new Rows();
    private final Footer footer = new Footer();
    private String shownEditing;

    public StashPanel(int x, int y) {
        super("Stash", x, y, WIDTH, 60, LayoutBox.column().gap(3).align(LayoutBox.Align.STRETCH));
        status.secondary();
        body().add(status, STATUS_HEIGHT, 0);
        body().add(rows, 0, 1);
        body().add(footer, FIELD, 0);
        resizable(false);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public List<Text> hoveredTooltip() {
        if (!visible) {
            return null;
        }

        return rows.hoverLines;
    }

    public boolean typing() {
        return visible && footer.name.isFocused();
    }

    public void stopTyping() {
        footer.name.setFocused(false);
    }

    public void update() {
        List<EconomyPreview.SavedInfo> saved = EconomyPreview.saved();
        String editing = EconomyPreview.editing();
        String text = "Left click loads, right click edits";

        if (editing != null) {
            text = "Editing \"" + editing + "\": Save writes it back";
        } else if (saved.isEmpty()) {
            text = "Nothing stashed yet";
        }

        status.text(text);

        // Editing an entry puts its name in the field, so saving writes it back or renames it
        if (editing != null && !editing.equals(shownEditing) && !footer.name.isFocused()) {
            footer.name.setInput(editing);
        }

        shownEditing = editing;
        int shown = Math.max(1, Math.min(MAX_ROWS, saved.size()));
        setSize(WIDTH, 18 + 6 + STATUS_HEIGHT + 3 + shown * ROW + 3 + FIELD + 6);
    }

    private static String plural(int n) {
        if (n == 1) {
            return "";
        }

        return "s";
    }

    private final class Footer extends Widget {
        private final NameField name = new NameField();
        private final ThemedButton save;

        Footer() {
            super(0, 0, WIDTH, FIELD);
            name.setPlaceholder("Name");
            name.setMaxLength(32);
            save = new ThemedButton(0, 0, 50, FIELD, Text.literal("Save"), this::onSave);
            addChild(name);
            addChild(save);
        }

        private void onSave() {
            if (name.getInput().isBlank() || EconomyPreview.empty()) {
                return;
            }

            EconomyPreview.save(name.getInput());
            name.setFocused(false);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            name.setBounds(x, y, width - 54, FIELD);
            save.setBounds(x + width - 50, y, 50, FIELD);
            boolean can = !name.getInput().isBlank() && !EconomyPreview.empty();
            save.setEnabled(can);
            String editing = EconomyPreview.editing();

            if (EconomyPreview.empty()) {
                save.setHoverText(Text.literal("The preview has no changes to stash"));
            } else if (editing != null && !editing.equalsIgnoreCase(name.getInput().trim())) {
                save.setHoverText(Text.literal("Rename \"" + editing + "\" and save the preview into it"));
            } else if (editing != null) {
                save.setHoverText(Text.literal("Write the preview back into \"" + editing + "\""));
            } else {
                save.setHoverText(Text.literal("Stash the preview under this name"));
            }
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) { ; }
    }

    private final class Rows extends Widget {
        private final SmoothScroll scroll = new SmoothScroll();
        private final PlannerScrollbar scrollbar = new PlannerScrollbar(scroll, 8);
        private List<Text> hoverLines;
        private String hoveredName;
        private boolean overCross;
        private String confirmDelete;
        private long confirmUntil;

        Rows() {
            super(0, 0, WIDTH, ROW);
            addChild(scrollbar);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        private int maxScroll() {
            return Math.max(0, EconomyPreview.saved().size() * ROW - height);
        }

        private int tw(TextRenderer r, String text) {
            return Math.round(r.getWidth(text) * ui.getScaleFactorF());
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            scroll.move((float) (-delta * ROW), 0, maxScroll());

            return true;
        }

        @Override
        protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            scroll.clamp(0, maxScroll());
            scroll.update(tickDelta);
            scrollbar.configure(x + width - BAR, y, BAR, height, maxScroll());
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer r = MinecraftClient.getInstance().textRenderer;
            List<EconomyPreview.SavedInfo> saved = EconomyPreview.saved();
            String editing = EconomyPreview.editing();
            hoverLines = null;
            hoveredName = null;
            overCross = false;
            int right = x + width;

            if (maxScroll() > 0) {
                right = x + width - BAR - 2;
            }

            int offset = Math.round(scroll.position());
            long now = System.currentTimeMillis();
            ui.enableScissor(x, y, right, y + height);

            for (int i = 0; i < saved.size(); i++) {
                EconomyPreview.SavedInfo s = saved.get(i);
                int top = y + i * ROW - offset;

                if (top + ROW <= y || top >= y + height) {
                    continue;
                }

                boolean hover = hovered && mouseX < right && mouseY >= Math.max(top, y) && mouseY < Math.min(top + ROW, y + height);
                boolean isEditing = s.name().equalsIgnoreCase(String.valueOf(editing));
                int color = UiTheme.TEXT;

                if (isEditing) {
                    color = EDITING_COLOR;
                    ui.fill(x, top, right, top + ROW, UiTheme.withAlpha(EDITING_COLOR, 0x30));
                }

                int crossX = right - tw(r, "x") - 3;
                boolean confirming = s.name().equals(confirmDelete) && now < confirmUntil;

                if (hover) {
                    hoveredName = s.name();
                    overCross = mouseX >= crossX - 3;
                    hoverLines = tooltip(s, overCross, confirming);
                    ui.fill(x, top, right, top + ROW, UiTheme.withAlpha(0xFFFFFF, 0x18));
                }

                String info = s.changes() + " change" + plural(s.changes());

                if (s.claimChanges() > 0) {
                    info = info + ", " + s.claimChanges() + " claim";
                }

                int infoX = crossX - 6 - tw(r, info);
                int nameRoom = Math.round((infoX - x - 8) / ui.getScaleFactorF());
                ui.drawTextWithShadow(r, r.trimToWidth(s.name(), Math.max(10, nameRoom)), x + 2, top + 2, color);
                ui.drawTextWithShadow(r, info, infoX, top + 2, UiTheme.MUTED);
                int crossColor = UiTheme.MUTED;

                if (confirming) {
                    crossColor = 0xFFFF5555;
                } else if (hover && overCross) {
                    crossColor = LIGHT_RED;
                }

                ui.drawTextWithShadow(r, "x", crossX, top + 2, crossColor);
            }

            ui.disableScissor();
        }

        private List<Text> tooltip(EconomyPreview.SavedInfo s, boolean cross, boolean confirming) {
            List<Text> lines = new ArrayList<>();

            if (cross && confirming) {
                lines.add(Text.literal("Click again to delete \"" + s.name() + "\"").withColor(0xFF5555));

                return lines;
            }

            if (cross) {
                lines.add(Text.literal("Delete \"" + s.name() + "\""));

                return lines;
            }

            lines.add(Text.literal(s.name()).withColor(0xFF77FF));
            List<String> changes = EconomyPreview.describe(s.name());

            for (int i = 0; i < Math.min(TOOLTIP_LINES, changes.size()); i++) {
                lines.add(Text.literal("  " + changes.get(i)));
            }

            if (changes.size() > TOOLTIP_LINES) {
                lines.add(Text.literal("  and " + (changes.size() - TOOLTIP_LINES) + " more").withColor(UiTheme.MUTED & 0xFFFFFF));
            }

            if (s.claimChanges() > 0) {
                lines.add(Text.literal("Changes the claim, so it can only be previewed").withColor(LIGHT_RED & 0xFFFFFF));
            }

            lines.add(Text.literal("Left click: load    Right click: edit").withColor(UiTheme.MUTED & 0xFFFFFF));

            return lines;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!visible || !contains((int) mx, (int) my)) {
                return false;
            }

            if (super.mouseClicked(mx, my, button)) {
                return true;
            }

            if (hoveredName == null) {
                return true;
            }

            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());

            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && overCross) {
                long now = System.currentTimeMillis();

                if (!hoveredName.equals(confirmDelete) || now > confirmUntil) {
                    confirmDelete = hoveredName;
                    confirmUntil = now + 3000;
                } else {
                    confirmDelete = null;
                    EconomyPreview.delete(hoveredName);
                }
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                EconomyPreview.load(hoveredName);
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                EconomyPreview.edit(hoveredName);
            }

            return true;
        }
    }

    private static final class NameField extends TextInputWidget {
        NameField() {
            super(0, 0, 100, FIELD, 4, 4, 1f);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }
    }
}
