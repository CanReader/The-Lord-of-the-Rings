package lotr;

import java.util.UUID;
import lotr.LOTRBrewingMachines.BarrelMenu;
import lotr.LOTRBrewingMachines.MillstoneMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** LOTRGuiBarrel, LOTRGuiMillstone and the poisoned-drink tooltip line. */
@Mod(value = LOTR.MODID, dist = Dist.CLIENT)
public class LOTRBrewingClient {
    private static final int LABEL = -12566464;

    public LOTRBrewingClient(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> {
            e.register(LOTRBrewingMachines.BARREL_MENU.get(), BarrelScreen::new);
            e.register(LOTRBrewingMachines.MILLSTONE_MENU.get(), MillstoneScreen::new);
        });
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, e -> {
            UUID poisoner = e.getItemStack().get(LOTRBrewing.POISONER.get());
            Player player = e.getEntity();
            // LOTRPoisonedDrinks.canPlayerSeePoisoned: the poisoner and creative players see it
            if (poisoner != null && player != null && (poisoner.equals(Util.NIL_UUID) || poisoner.equals(player.getUUID()) || player.hasInfiniteMaterials())) {
                e.getToolTip().add(Component.translatable("item.lotr.drink.poison").withStyle(ChatFormatting.DARK_GREEN));
            }
        });
    }

    private static void centered(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, Component text, int centerX, int y) {
        graphics.text(font, text, centerX - font.width(text) / 2, y, LABEL, false);
    }

    static class BarrelScreen extends AbstractContainerScreen<BarrelMenu> {
        private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(LOTR.MODID, "textures/gui/barrel/barrel.png");
        private static final Identifier BREWING = Identifier.fromNamespaceAndPath(LOTR.MODID, "textures/gui/barrel/brewing.png");
        private Button button;
        private int anim, prevAnim;

        BarrelScreen(BarrelMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title, 210, 221);
        }

        @Override
        protected void init() {
            super.init();
            button = addRenderableWidget(Button.builder(Component.translatable("container.lotr.barrel.startBrewing"),
                    b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0)).bounds(leftPos + 25, topPos + 97, 100, 20).build());
        }

        @Override
        protected void containerTick() {
            super.containerTick();
            prevAnim = anim;
            anim = menu.mode() == 1 ? (anim + 1) % 32 : 0;
            if (anim == 0) {
                prevAnim = 0;
            }
            int mode = menu.mode();
            button.active = mode == 0 ? !menu.drink().isEmpty() : mode == 1 && LOTRBrewing.strength(menu.drink()) > 0;
            button.setMessage(Component.translatable(mode == 1 ? "container.lotr.barrel.stopBrewing" : "container.lotr.barrel.startBrewing"));
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
            super.extractBackground(graphics, mouseX, mouseY, a);
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256);
            int mode = menu.mode();
            if (mode != 1 && mode != 2) {
                return;
            }
            ItemStack drink = menu.drink();
            int full = mode == 1 ? menu.brewingTime() * 96 / 12000 : drink.getCount() * 96 / 16;
            int x0 = leftPos + 148, x1 = leftPos + 196, y0 = topPos + 34, y1 = topPos + 130;
            if (!drink.isEmpty()) {
                Identifier id = BuiltInRegistries.ITEM.getKey(drink.getItem());
                Identifier liquid = id.withPath(p -> "textures/item/" + p + "_liquid.png");
                // the old GUI stretched one pixel of the liquid icon over the column
                graphics.blit(RenderPipelines.GUI_TEXTURED, liquid, x0, y1 - full, 7f, 7f, x1 - x0, full, 1, 1, 16, 16);
                graphics.fillGradient(x0, y1 - full, x1, y1, 0, 0xFF211309);
            }
            if (mode == 1) {
                float pc = (prevAnim + (anim - prevAnim) * a) / 32f;
                int h = (int) (pc * 97);
                graphics.blit(RenderPipelines.GUI_TEXTURED, BREWING, x0, y1 - h, 51f, 0f, x1 - x0, h, 256, 256, ((int) (pc * 255) << 24) | 0xFFFFFF);
            }
            graphics.blit(RenderPipelines.GUI_TEXTURED, BREWING, x0, y0, 1f, 0f, x1 - x0, y1 - y0, 256, 256);
        }

        @Override
        protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
            centered(graphics, font, title, imageWidth / 2, 6);
            ItemStack drink = menu.drink();
            int mode = menu.mode();
            Component subtitle = mode == 0 ? Component.translatable("container.lotr.barrel.empty")
                    : drink.isEmpty() ? Component.empty()
                    : mode == 1 ? Component.translatable("container.lotr.barrel.brewing", drink.getHoverName(), strengthName(drink))
                    : Component.translatable("container.lotr.barrel.full", drink.getHoverName(), strengthName(drink), drink.getCount());
            centered(graphics, font, subtitle, imageWidth / 2, 17);
            graphics.text(font, playerInventoryTitle, 25, 127, LABEL, false);
        }

        private static Component strengthName(ItemStack drink) {
            return Component.translatable("item.lotr.drink." + LOTRBrewing.STRENGTH_NAMES[LOTRBrewing.strength(drink)]);
        }
    }

    static class MillstoneScreen extends AbstractContainerScreen<MillstoneMenu> {
        private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(LOTR.MODID, "textures/gui/millstone.png");

        MillstoneScreen(MillstoneMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title, 176, 182);
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
            super.extractBackground(graphics, mouseX, mouseY, a);
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256);
            if (menu.isMilling()) {
                int h = menu.millProgress(14);
                graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + 85, topPos + 47, 176f, 0f, 14, h, 256, 256);
            }
        }

        @Override
        protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
            centered(graphics, font, title, imageWidth / 2, 6);
            graphics.text(font, playerInventoryTitle, 8, 88, LABEL, false);
        }
    }
}
