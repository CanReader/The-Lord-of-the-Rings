package lotr;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lotr.LOTRFactions.AlignmentData;
import lotr.LOTRFactions.Faction;
import lotr.LOTRFactions.Rank;
import lotr.LOTRFactions.Region;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Alignment HUD bar of the viewed faction (LOTRTickHandlerClient.renderAlignment/renderAlignmentBar, LOTRAlignmentTicker)
 * and the four alignment cycle keys of LOTRKeyHandler that change the viewed faction.
 */
@Mod(value = LOTR.MODID, dist = Dist.CLIENT)
public class LOTRFactionsClient {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(LOTR.MODID, "textures/gui/alignment.png");
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(LOTR.MODID, "lotr"));
    // the old arrow-key defaults
    private static final KeyMapping CYCLE_LEFT = new KeyMapping("key.lotr.alignment_cycle_left", InputConstants.KEY_LEFT, CATEGORY);
    private static final KeyMapping CYCLE_RIGHT = new KeyMapping("key.lotr.alignment_cycle_right", InputConstants.KEY_RIGHT, CATEGORY);
    private static final KeyMapping GROUP_PREV = new KeyMapping("key.lotr.alignment_group_prev", InputConstants.KEY_UP, CATEGORY);
    private static final KeyMapping GROUP_NEXT = new KeyMapping("key.lotr.alignment_group_next", InputConstants.KEY_DOWN, CATEGORY);
    private static final int TEXT_COLOR = 0xFFEE0C;

    private static final Map<Faction, Ticker> TICKERS = new EnumMap<>(Faction.class);
    private static boolean firstRender = true;
    private static boolean bossBarShown;
    private static int barY;

    public LOTRFactionsClient(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.registerCategory(CATEGORY);
            List.of(CYCLE_LEFT, CYCLE_RIGHT, GROUP_PREV, GROUP_NEXT).forEach(e::register);
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.BOSS_OVERLAY,
                Identifier.fromNamespaceAndPath(LOTR.MODID, "alignment"), LOTRFactionsClient::renderAlignment));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        // the boss overlay layer runs just before ours each frame
        NeoForge.EVENT_BUS.addListener(CustomizeGuiOverlayEvent.BossEventProgress.class, e -> bossBarShown = true);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            firstRender = true;
            return;
        }
        if (!mc.isPaused()) {
            updateTickers(mc.player, false);
        }
        cycleViewedFaction(mc);
    }

    /** LOTRKeyHandler: left/right cycle the factions of the region, up/down the regions (each remembers its last faction). */
    private static void cycleViewedFaction(Minecraft mc) {
        AlignmentData data = LOTRFactions.data(mc.player);
        Faction faction = data.viewing();
        Region region = faction.region;
        if (region == null) {
            return;
        }
        Map<Region, Faction> lastViewed = new EnumMap<>(Region.class);
        boolean used = false;
        while (CYCLE_LEFT.consumeClick()) {
            faction = cycle(region.factions(), faction, -1);
            used = true;
        }
        while (CYCLE_RIGHT.consumeClick()) {
            faction = cycle(region.factions(), faction, 1);
            used = true;
        }
        for (int dir : new int[] {-1, 1}) {
            while ((dir < 0 ? GROUP_PREV : GROUP_NEXT).consumeClick()) {
                lastViewed.put(region, faction);
                // shortcut: always the Middle-earth regions; use the player's dimension once Utumno is ported
                region = cycle(Region.MIDDLE_EARTH, region, dir);
                faction = lastViewed.containsKey(region) ? lastViewed.get(region) : data.lastViewed(region);
                used = true;
            }
        }
        if (used && mc.gui.screen() == null) {
            ClientPacketDistributor.sendToServer(new LOTRFactions.ViewFaction(faction, lastViewed));
        }
    }

    private static <T> T cycle(List<T> list, T current, int dir) {
        return list.get(Math.floorMod(list.indexOf(current) + dir, list.size()));
    }

    private static void updateTickers(Player player, boolean instant) {
        AlignmentData data = LOTRFactions.data(player);
        for (Faction faction : Faction.values()) {
            if (faction.region != null) {
                ticker(faction).update(data.alignment(faction), instant);
            }
        }
    }

    private static Ticker ticker(Faction faction) {
        return TICKERS.computeIfAbsent(faction, f -> new Ticker());
    }

    /** LOTRTickHandlerClient.renderAlignment: slides in at the top centre, away while a screen, the tab list or F3 is up. */
    private static void renderAlignment(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        int baseY = bossBarShown ? 24 : 4;
        bossBarShown = false;
        // shortcut: Middle-earth only, without the old "Always show alignment" client option; add it with the client config
        if (mc.player == null || mc.level.dimension() != LOTRMiddleEarth.DIMENSION || mc.gui.hud.isHidden()) {
            return;
        }
        if (firstRender) {
            updateTickers(mc.player, true);
            barY = -20;
            firstRender = false;
        }
        boolean onscreen = mc.gui.screen() == null && !mc.options.keyPlayerList.isDown() && !mc.getDebugOverlay().showDebugScreen();
        int move = (baseY + 20) / 10;
        barY = onscreen ? Math.min(barY + move, baseY) : Math.max(barY - move, -20);
        Faction faction = LOTRFactions.data(mc.player).viewing();
        Ticker ticker = ticker(faction);
        renderAlignmentBar(g, mc.font, ticker.interpolated(delta.getGameTimeDeltaPartialTick(false)), faction, ticker, g.guiWidth() / 2, barY, barY == baseY);
    }

    /** LOTRTickHandlerClient.renderAlignmentBar with the HUD arguments (name, value and rank limits only when settled). */
    private static void renderAlignmentBar(GuiGraphicsExtractor g, Font font, float alignment, Faction faction, Ticker ticker, int x, int y, boolean text) {
        Rank rank = faction.getRank(alignment);
        float alignMin;
        float alignMax;
        Rank rankMin;
        Rank rankMax;
        if (rank.isDummy()) {
            Rank firstRank = faction.firstRank();
            float firstRankAlign = firstRank.isDummy() ? 10f : firstRank.alignment();
            if (Math.abs(alignment) < firstRankAlign) {
                alignMin = -firstRankAlign;
                alignMax = firstRankAlign;
                rankMin = Rank.ENEMY;
                rankMax = firstRank;
            } else if (alignment < 0) {
                alignMax = -firstRankAlign;
                alignMin = alignMax * 10f;
                rankMin = rankMax = Rank.ENEMY;
                while (alignment <= alignMin) {
                    alignMax *= 10f;
                    alignMin = alignMax * 10f;
                }
            } else {
                alignMin = firstRankAlign;
                alignMax = alignMin * 10f;
                rankMin = rankMax = Rank.NEUTRAL;
                while (alignment >= alignMax) {
                    alignMin = alignMax;
                    alignMax = alignMin * 10f;
                }
            }
        } else {
            alignMin = rank.alignment();
            rankMin = rank;
            Rank nextRank = faction.rankAbove(rank);
            if (!nextRank.isDummy() && nextRank != rank) {
                alignMax = nextRank.alignment();
                rankMax = nextRank;
            } else {
                alignMax = rank.alignment() * 10f;
                rankMax = rank;
                while (alignment >= alignMax) {
                    alignMin = alignMax;
                    alignMax = alignMin * 10f;
                }
            }
        }
        float ringProgress = (alignment - alignMin) / (alignMax - alignMin);
        int barWidth = 232;
        int barHeight = 14;
        int activeBarWidth = 220;
        int left = x - barWidth / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, y, 0, 14, barWidth, barHeight, 256, 256, ARGB.opaque(faction.color));
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, y, 0, 0, barWidth, barHeight, 256, 256);
        int ringSize = 16;
        int ringX = Math.round(x - ringSize / 2f + (ringProgress - 0.5f) * 2f * activeBarWidth / 2f);
        // shortcut: always the unpledged ring (v 36); the pledged one is v 212 once pledging is ported
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, ringX, y + barHeight / 2 - ringSize / 2, 16 * Math.round(ticker.flashTick / 3f), 36, ringSize, ringSize, 256, 256);
        // No area-of-influence arrows beside the bar: control zones only exist in the Middle-earth dimension (not ported)
        if (!text) {
            return;
        }
        int textY = y + barHeight + 4;
        int limitsX = barWidth / 2 - 6;
        Component min = rankMin.displayName();
        Component max = rankMax.displayName();
        g.pose().pushMatrix();
        g.pose().scale(0.5f, 0.5f);
        borderedText(g, font, min, (x - limitsX) * 2 - font.width(min) / 2, textY * 2, 1f);
        borderedText(g, font, max, (x + limitsX) * 2 - font.width(max) / 2, textY * 2, 1f);
        g.pose().popMatrix();
        Component name = faction.displayName();
        borderedText(g, font, name, x - font.width(name) / 2, textY, 1f);
        Component value = rank.displayName();
        float alpha = 1f;
        if (ticker.numericalTick > 0) {
            value = Component.literal(LOTRFactions.formatAlign(alignment));
            // LOTRFunctions.triangleWave(numericalTick, 0.7, 1, 30); the old code also hid it for the last 15 ticks
            alpha = ticker.numericalTick < 15 ? 0f : 0.7f + 0.3f * Math.abs(ticker.numericalTick % 30f / 30f - 0.5f) * 2f;
        }
        borderedText(g, font, value, x - font.width(value) / 2, textY + font.lineHeight + 3, alpha);
    }

    /** LOTRTickHandlerClient.drawAlignmentText: gold text with a black outline. */
    private static void borderedText(GuiGraphicsExtractor g, Font font, Component s, int x, int y, float alphaF) {
        int alpha = Mth.clamp((int) (alphaF * 255f), 4, 255) << 24;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    g.text(font, s, x + dx, y + dy, alpha, false);
                }
            }
        }
        g.text(font, s, x, y, TEXT_COLOR | alpha, false);
    }

    /** LOTRAlignmentTicker: eases the bar to a new value, flashes the ring and shows the number for 10 s after a change. */
    private static final class Ticker {
        float oldAlign;
        float newAlign;
        int moveTick;
        int prevMoveTick;
        int flashTick;
        int numericalTick;

        void update(float current, boolean instant) {
            if (instant) {
                oldAlign = newAlign = current;
                moveTick = prevMoveTick = flashTick = numericalTick = 0;
                return;
            }
            if (newAlign != current) {
                oldAlign = newAlign;
                newAlign = current;
                moveTick = 20;
                flashTick = 30;
                numericalTick = 200;
            }
            prevMoveTick = moveTick;
            if (moveTick > 0 && --moveTick <= 0) {
                oldAlign = newAlign;
            }
            flashTick = Math.max(flashTick - 1, 0);
            numericalTick = Math.max(numericalTick - 1, 0);
        }

        float interpolated(float partialTick) {
            if (moveTick == 0) {
                return oldAlign;
            }
            float t = 1f - (prevMoveTick + (moveTick - prevMoveTick) * partialTick) / 20f;
            return oldAlign + (newAlign - oldAlign) * t;
        }
    }
}
