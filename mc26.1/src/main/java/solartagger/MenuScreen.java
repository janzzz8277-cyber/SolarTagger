package solartagger;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    public MenuScreen() { super(Component.literal("SolarTagger")); }

    @Override
    protected void init() {
        add(0, "Mod: " + onOff(SolarTagger.enabled), () -> SolarTagger.enabled = !SolarTagger.enabled);
        add(1, "Mode: " + SolarTagger.mode, () -> SolarTagger.mode = SolarTagger.MODES.get(
            (SolarTagger.MODES.indexOf(SolarTagger.mode) + 1) % SolarTagger.MODES.size()));
        add(2, "Tier text: " + onOff(SolarTagger.showTier), () -> SolarTagger.showTier = !SolarTagger.showTier);
        add(3, "Above head: " + onOff(SolarTagger.aboveHead), () -> SolarTagger.aboveHead = !SolarTagger.aboveHead);
        add(4, "Tab list: " + onOff(SolarTagger.inTab), () -> SolarTagger.inTab = !SolarTagger.inTab);
        add(5, "Done", this::onClose);
    }

    private void add(int row, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            action.run();
            SolarTagger.save();
            if (!label.equals("Done")) rebuildWidgets();
        }).bounds(width / 2 - 100, 50 + row * 24, 200, 20).build());
    }

    private static String onOff(boolean v) { return v ? "ON" : "OFF"; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        centered(g, title, 20, 0xFFFFAA00);
        centered(g, Component.literal("Players loaded: " + SolarTagger.loaded()), 34, 0xFFAAAAAA);
        if (minecraft.player != null) {
            String name = minecraft.player.getGameProfile().name();
            centered(g, SolarTagger.tag(name, Component.literal(name)), 200, 0xFFFFFFFF);
        }
    }

    private void centered(GuiGraphicsExtractor g, Component text, int y, int color) {
        g.text(font, text, width / 2 - font.width(text) / 2, y, color, true);
    }
}
