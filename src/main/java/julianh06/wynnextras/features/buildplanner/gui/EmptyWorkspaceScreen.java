package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.features.buildplanner.config.ToolWorkspaceManager;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class EmptyWorkspaceScreen extends PlannerScreen {
    private final Screen parent;
    private final ToolWorkspaceManager.Type type;
    private final List<ThemedButton> controls = new ArrayList<>();

    EmptyWorkspaceScreen(Screen parent, ToolWorkspaceManager.Type type) {
        super(Component.literal(WorkspaceTabs.toolName(type)));
        this.parent = parent;
        this.type = type;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        rootWidgets.clear();
        controls.clear();
        WorkspaceTabs.addEmpty(parent, type, 8, 2, width - 16, this::control);
        addRootWidget(new EmptyMessage(type, width, height));
        control(new ThemedButton(
                (width - 130) / 2, height / 2 + 30, 130, 20,
                Component.literal("Create " + singular(type)), () -> WorkspaceNavigation.add(parent, type)));
        if (type != ToolWorkspaceManager.Type.ATLAS) {
            control(new ThemedButton((width - 130) / 2, height / 2 + 56, 130, 20,
                    Component.literal("Saved"), () -> minecraft.gui.setScreen(new SavedBuildsScreen(
                            this, parent, type == ToolWorkspaceManager.Type.CRAFTER))));
        }
    }

    private void control(ThemedButton button) {
        controls.add(addButton(button));
    }

    @Override
    protected void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ui.fill(0, 0, width, height, UiTheme.BACKGROUND);
        for (ThemedButton control : controls) control.draw(context, mouseX, mouseY, delta, ui);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(parent);
    }

    private static String singular(ToolWorkspaceManager.Type type) {
        return switch (type) {
            case BUILDER -> "Build";
            case CRAFTER -> "Craft";
            case ATLAS -> "Atlas tab";
        };
    }

    private static final class EmptyMessage extends Widget {
        private final ToolWorkspaceManager.Type type;

        private EmptyMessage(ToolWorkspaceManager.Type type, int width, int height) {
            super(0, 0, width * 2, height * 2);
            this.type = type;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            float centerX = width / 2.0F;
            float centerY = height / 2.0F;
            ui.drawCenteredText("No " + WorkspaceTabs.toolName(type) + " tabs are open.",
                    centerX, centerY - 24, CustomColor.fromInt(UiTheme.TEXT), 3.0F);
            ui.drawCenteredText("Use + or the button below to start a new one.",
                    centerX, centerY + 4, CustomColor.fromInt(UiTheme.MUTED), 2.0F);
        }
    }
}
