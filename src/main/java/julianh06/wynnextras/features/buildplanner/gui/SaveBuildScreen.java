package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.wynncraft.state.CharacterClass;
import julianh06.wynnextras.features.buildplanner.config.SavedBuildManager;
import julianh06.wynnextras.features.buildplanner.config.ToolWorkspaceManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SaveBuildScreen extends PlannerScreen {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 154;

    private final BuilderScreen parent;
    private CharacterClass selectedClass;
    private EditBox nameField;
    private ThemedButton classButton;
    private ThemedButton saveButton;
    private String status = "";

    SaveBuildScreen(BuilderScreen parent, CharacterClass defaultClass) {
        super(Component.literal("Save Build"));
        this.parent = parent;
        this.selectedClass = defaultClass;
    }

    @Override
    protected void init() {
        String name = nameField == null ? ToolWorkspaceManager.getInstance().find(parent.toolTabId()).name()
                : nameField.getValue();
        super.init();
        clearWidgets();
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        nameField = new EditBox(
                font, left + 18, top + 42, PANEL_WIDTH - 36, 20, Component.literal("Build name"));
        nameField.setHint(Component.literal("Build name"));
        nameField.setMaxLength(64);
        nameField.setValue(name);
        addRenderableWidget(nameField);

        classButton = new ThemedButton(
                left + 18, top + 72, PANEL_WIDTH - 36, 20,
                classLabel(), this::nextClass);
        addButton(classButton);

        addButton(new ThemedButton(
                left + 18, top + PANEL_HEIGHT - 30, 92, 20,
                Component.literal("Cancel"), this::onClose));
        saveButton = new ThemedButton(
                left + PANEL_WIDTH - 110, top + PANEL_HEIGHT - 30, 92, 20,
                Component.literal("Save"), this::save);
        saveButton.setEnabled(!name.isBlank());
        addButton(saveButton);
        nameField.setResponder(value -> saveButton.setEnabled(!value.trim().isEmpty()));
        setInitialFocus(nameField);
    }

    private Component classLabel() {
        return Component.literal("Class: " + selectedClass.displayName());
    }

    private void nextClass() {
        CharacterClass[] classes = CharacterClass.playableValues();
        selectedClass = classes[(java.util.Arrays.asList(classes).indexOf(selectedClass) + 1) % classes.length];
        classButton.setMessage(classLabel());
    }

    private void save() {
        String name = nameField.getValue().trim();
        if (name.isEmpty()) {
            status = "Enter a build name.";
            return;
        }
        if (SavedBuildManager.getInstance().contains(name, selectedClass.apiName())) {
            minecraft.gui.setScreen(new ThemedConfirmScreen(confirmed -> {
                minecraft.gui.setScreen(this);
                if (confirmed) write(name);
            }, Component.literal("Overwrite saved build?"),
                    Component.literal("Overwrite \"" + name + "\" [" + selectedClass.displayName() + "]?")));
        } else write(name);
    }

    private void write(String name) {
        if (parent.saveBuild(name, selectedClass)) {
            onClose();
        } else {
            status = "Could not write the saved build file.";
        }
    }

    @Override
    protected void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        UiTheme.drawPanel(context, ui, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ui.drawCenteredTextWithShadow(
                font, "Save Build", width / 2, top + 14, UiTheme.TEXT & 0xFFFFFF);
        if (!status.isEmpty()) {
            ui.drawCenteredTextWithShadow(
                    font, status, width / 2, top + 98, 0xFFFF5555);
        }
        renderVanillaChildren(context, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parent);
        }
    }
}
