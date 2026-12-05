package lotr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** LOTRGuiAlloyForge / LOTRGuiHobbitOven / LOTRGuiUnsmeltery: the old textures, flame and progress arrow. */
@Mod(value = LOTR.MODID, dist = Dist.CLIENT)
public class LOTRForgesClient {
    public LOTRForgesClient(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> LOTRForges.MENUS.values().forEach(m -> e.register(m.get(), MachineScreen::new)));
    }

    static class MachineScreen extends AbstractContainerScreen<LOTRForges.Menu> {
        private final Identifier texture;

        MachineScreen(LOTRForges.Menu menu, Inventory inventory, Component title) {
            super(menu, inventory, title, 176, menu.kind.height);
            texture = Identifier.fromNamespaceAndPath(LOTR.MODID, "textures/gui/" + menu.kind.texture + ".png");
            inventoryLabelY = menu.kind.invY - 12;
        }

        @Override
        protected void init() {
            super.init();
            titleLabelX = (imageWidth - font.width(title)) / 2;
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
            super.extractBackground(graphics, mouseX, mouseY, a);
            blit(graphics, 0, 0, 0, 0, imageWidth, imageHeight);
            int progress = menu.data.get(0), burn = menu.data.get(1), fuel = menu.data.get(2) == 0 ? menu.kind.duration : menu.data.get(2);
            int arrow = progress * 24 / menu.kind.duration;
            switch (menu.kind) {
                case FORGE, OVEN -> {
                    int y = menu.kind == LOTRForges.Kind.FORGE ? 112 : 94;
                    if (burn > 0) {
                        int k = burn * 12 / fuel;
                        blit(graphics, 80, y + 12 - k, 176, 12 - k, 14, k + 2);
                    }
                    blit(graphics, 80, y - 54, 176, 14, 16, arrow + 1);
                }
                case UNSMELTERY -> {
                    if (burn > 0) {
                        int k = burn * 13 / fuel;
                        blit(graphics, 56, 36 + 12 - k, 176, 12 - k, 14, k + 1);
                    }
                    blit(graphics, 79, 34, 176, 14, arrow + 1, 16);
                }
            }
        }

        private void blit(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int w, int h) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + x, topPos + y, u, v, w, h, 256, 256);
        }
    }
}
