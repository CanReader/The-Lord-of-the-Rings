package lotr;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import lotr.LOTRPortals.PortalBlock;
import lotr.LOTRPortals.PortalBlockEntity;
import lotr.LOTRPortals.RingPortal;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

/** LOTRRenderPortal + LOTRModelPortal, LOTRRenderElvenPortal, LOTRRenderMorgulPortal and the portal overlays of LOTRTickHandlerClient. */
@Mod(value = LOTR.MODID, dist = Dist.CLIENT)
public class LOTRPortalsClient {
    private static final Identifier RING = texture("portal"), WRITING = texture("portal_writing"), GULDURIL_GLOW = texture("gulduril_glow");
    private static final Identifier RING_OVERLAY = texture("portal_overlay"), ELVEN_OVERLAY = texture("elven_portal_overlay"),
            MORGUL_OVERLAY = texture("morgul_portal_overlay");
    private static final int RING_TIME = 100, BLOCK_TIME = 80; // the old client counters: 100 ticks, EntityPlayer.getMaxInPortalTime()
    private static int ringTime, elvenTime, morgulTime;

    public LOTRPortalsClient(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(LOTRPortals.RING_PORTAL.get(), RingPortalRenderer::new);
            e.registerBlockEntityRenderer(LOTRPortals.PORTAL_BE.get(), c -> new PortalRenderer());
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                Identifier.fromNamespaceAndPath(LOTR.MODID, "portal_overlay"), LOTRPortalsClient::renderOverlays));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, "textures/misc/" + name + ".png");
    }

    /** LOTRTickHandlerClient: count while in the portal, play portal.trigger when the transfer is due. */
    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }
        Level level = player.level();
        boolean portalWorld = LOTRPortals.isPortalDimension(level);
        boolean inRing = portalWorld && level.getEntitiesOfClass(RingPortal.class, player.getBoundingBox()).stream()
                .anyMatch(p -> p.getScale() >= RingPortal.MAX_SCALE);
        ringTime = count(mc, ringTime, inRing, RING_TIME);
        BlockPos feet = BlockPos.containing(player.getX(), player.getBoundingBox().minY, player.getZ());
        PortalBlock portal = portalWorld && level.getBlockState(feet).getBlock() instanceof PortalBlock p && p.canEnter(player) ? p : null;
        int max = player.getAbilities().invulnerable ? 0 : BLOCK_TIME;
        elvenTime = count(mc, elvenTime, portal != null && !portal.morgul, max);
        morgulTime = count(mc, morgulTime, portal != null && portal.morgul, max);
    }

    private static int count(Minecraft mc, int time, boolean inside, int max) {
        if (!inside) {
            return 0;
        }
        if (++time >= max) {
            mc.getSoundManager().play(SimpleSoundInstance.forLocalAmbience(SoundEvents.PORTAL_TRIGGER, mc.player.getRandom().nextFloat() * 0.4F + 0.8F, 0.25F));
            return 0;
        }
        return time;
    }

    private static void renderOverlays(GuiGraphicsExtractor g, DeltaTracker delta) {
        overlay(g, RING_OVERLAY, ringTime, RING_TIME);
        overlay(g, ELVEN_OVERLAY, elvenTime, BLOCK_TIME);
        overlay(g, MORGUL_OVERLAY, morgulTime, BLOCK_TIME);
    }

    /** LOTRTickHandlerClient.renderOverlay: full screen, alpha 0.1 + 0.6 * progress. */
    private static void overlay(GuiGraphicsExtractor g, Identifier texture, int time, int max) {
        if (time > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, g.guiWidth(), g.guiHeight(), g.guiWidth(), g.guiHeight(),
                    ARGB.white(0.1F + (float) time / max * 0.6F));
        }
    }

    /** The ENTITY vertex format needs every element. */
    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    static class RingState extends EntityRenderState {
        float scale, rotation;
    }

    static class RingPortalRenderer extends EntityRenderer<RingPortal, RingState> {
        private final ModelPart ring;

        RingPortalRenderer(EntityRendererProvider.Context context) {
            super(context);
            // LOTRModelPortal(false): 60 segments of 4x7x3 at radius 38, texture 64x32
            MeshDefinition mesh = new MeshDefinition();
            for (int i = 0; i < 60; i++) {
                mesh.getRoot().addOrReplaceChild("part" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -3.5F, -38.0F, 4, 7, 3),
                        PartPose.rotation(0.0F, i / 60.0F * Mth.TWO_PI, 0.0F));
            }
            ring = LayerDefinition.create(mesh, 64, 32).bakeRoot();
        }

        @Override
        public RingState createRenderState() {
            return new RingState();
        }

        @Override
        public void extractRenderState(RingPortal portal, RingState state, float partialTicks) {
            super.extractRenderState(portal, state, partialTicks);
            state.scale = portal.getScale() < RingPortal.MAX_SCALE ? (portal.getScale() + partialTicks) / RingPortal.MAX_SCALE : 1.0F;
            state.rotation = Mth.lerp(partialTicks, portal.prevRotation, portal.rotation);
        }

        @Override
        public void submit(RingState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.75F, 0.0F);
            poseStack.scale(1.0F, -1.0F, 1.0F);
            poseStack.scale(state.scale, state.scale, state.scale);
            poseStack.rotateDegrees(Axis.YP, state.rotation);
            poseStack.rotateDegrees(Axis.XP, 10.0F);
            collector.submitModelPart(ring, poseStack, RenderTypes.entityCutout(RING), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
            writing(poseStack, collector, 0.0625F * 1.05F);
            writing(poseStack, collector, 0.0625F * 0.85F);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }

        /** LOTRModelPortal(true): 60 full-bright script quads around the ring, mirrored, seen from both sides (culling was off). */
        private static void writing(PoseStack poseStack, SubmitNodeCollector collector, float scale) {
            poseStack.pushPose();
            poseStack.scale(-scale, scale, scale);
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(WRITING), (pose, buffer) -> {
                for (int i = 0; i < 60; i++) {
                    float angle = -i / 60.0F * Mth.TWO_PI, cos = Mth.cos(angle), sin = Mth.sin(angle);
                    float u0 = i / 60.0F, u1 = (i + 1) / 60.0F;
                    float[][] corners = {{2.0F, -2.5F, u1, 0.0F}, {-2.0F, -2.5F, u0, 0.0F}, {-2.0F, 2.5F, u0, 1.0F}, {2.0F, 2.5F, u1, 1.0F}};
                    for (int k = 0; k < 8; k++) {
                        float[] c = corners[k < 4 ? k : 7 - k];
                        // Vec3.rotateAroundY(angle) of (x, y, -38)
                        vertex(buffer, pose, c[0] * cos - 38.0F * sin, c[1], -38.0F * cos - c[0] * sin, -1, c[2], c[3]);
                    }
                }
            });
            poseStack.popPose();
        }
    }

    static class PortalState extends BlockEntityRenderState {
        boolean morgul;
        float y, scroll;
    }

    static class PortalRenderer implements BlockEntityRenderer<PortalBlockEntity, PortalState> {
        // the old Elven portal was the 1.7.10 end portal TESR (16 layers, same seed) with its own two textures
        private final RenderType elven = RenderType.create("lotr_elven_portal", RenderSetup.builder(RenderPipelines.END_GATEWAY)
                .withTexture("Sampler0", texture("elven_portal_0")).withTexture("Sampler1", texture("elven_portal_1")).createRenderSetup());

        @Override
        public PortalState createRenderState() {
            return new PortalState();
        }

        @Override
        public void extractRenderState(PortalBlockEntity portal, PortalState state, float partialTicks, Vec3 cameraPosition,
                ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
            BlockEntityRenderer.super.extractRenderState(portal, state, partialTicks, cameraPosition, breakProgress);
            state.morgul = portal.getBlockState().getBlock() instanceof PortalBlock p && p.morgul;
            double time = (portal.getLevel() == null ? 0L : portal.getLevel().getGameTime()) + partialTicks; // double: no float jitter late in a world
            state.y = 0.5F + 0.25F * (float) Math.sin(time / 40.0);
            state.scroll = (float) (time * 0.01 % 1.0);
        }

        @Override
        public void submit(PortalState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (!state.morgul) {
                collector.submitCustomGeometry(poseStack, elven, (pose, buffer) -> {
                    buffer.addVertex(pose, 0.0F, 0.75F, 0.0F);
                    buffer.addVertex(pose, 0.0F, 0.75F, 1.0F);
                    buffer.addVertex(pose, 1.0F, 0.75F, 1.0F);
                    buffer.addVertex(pose, 1.0F, 0.75F, 0.0F);
                });
                return;
            }
            // one bobbing quad sampling a single, scrolling texel of the gulduril glow (all UVs 0, texture matrix moved by t * 0.01)
            float y = state.y;
            collector.submitCustomGeometry(poseStack, RenderTypes.energySwirl(GULDURIL_GLOW, state.scroll, 0.0F), (pose, buffer) -> {
                vertex(buffer, pose, 1.0F, y, 1.0F, 0xFFE5E5E5, 0.0F, 0.0F);
                vertex(buffer, pose, 1.0F, y, 0.0F, 0xFFE5E5E5, 0.0F, 0.0F);
                vertex(buffer, pose, 0.0F, y, 0.0F, 0xFFE5E5E5, 0.0F, 0.0F);
                vertex(buffer, pose, 0.0F, y, 1.0F, 0xFFE5E5E5, 0.0F, 0.0F);
            });
        }
    }
}
