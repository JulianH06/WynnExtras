package julianh06.wynnextras.features.misc;

import net.minecraft.resources.Identifier;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.wynncraft.state.StatusEffectState;
import julianh06.wynnextras.config.WynnExtrasConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;

import java.util.ArrayList;
import java.util.List;

public class RadiantHud {

    public record CachedEntry(String display, int color) {}
    private static final List<CachedEntry> cachedEntries = new ArrayList<>();

    public static List<CachedEntry> getCachedEntries() { return cachedEntries; }
    private static int tickCount = 0;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!WynnExtrasConfig.INSTANCE.radiantHudEnabled) return;
            if (client.player == null) return;
            if (++tickCount % 10 != 0) return;

            cachedEntries.clear();
            for (StatusEffectState.Effect effect : StatusEffectState.effects()) {
                String name = effect.name();
                if (!name.equalsIgnoreCase("Radiance") && !name.equalsIgnoreCase("Radiant")) continue;

                String display = effect.display();
                int duration = effect.duration();

                int color;
                if (duration < 0) color = 0xFFFFFF00;
                else if (duration >= 10) color = 0xFF44FF44;
                else if (duration >= 5) color = 0xFFFFFF00;
                else color = 0xFFFF4444;

                cachedEntries.add(new CachedEntry(display, color));
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("wynnextras", "radiant_hud"), graphics -> RadiantHud.renderHud(graphics, graphics.deltaTracker()));
    }

    private static void renderHud(GuiGraphicsExtractor ctx, DeltaTracker tickCounter) {
        if (!WynnExtrasConfig.INSTANCE.radiantHudEnabled) return;
        if (cachedEntries.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden()) return;

        float scale = WynnExtrasConfig.INSTANCE.radiantHudScale;
        int baseX = WynnExtrasConfig.INSTANCE.radiantHudX;
        int baseY = WynnExtrasConfig.INSTANCE.radiantHudY;
        int lineH = 10;

        ctx.pose().pushMatrix();
        ctx.pose().translate(baseX, baseY);
        ctx.pose().scale(scale, scale);

        for (int i = 0; i < cachedEntries.size(); i++) {
            CachedEntry e = cachedEntries.get(i);
            SubpixTextRenderer.drawText(ctx, mc.font, e.display, 0, i * lineH, e.color, true);
        }

        ctx.pose().popMatrix();
    }
}
