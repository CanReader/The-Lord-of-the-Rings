package lotr;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.TippableArrowRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renderers for LOTRProjectiles: item sprites for axe/spear/dart (old LOTRRenderThrowingAxe/Spear/Dart), arrow model for bolts. */
@EventBusSubscriber(modid = LOTR.MODID, value = Dist.CLIENT)
public class LOTRProjectilesClient {
    private static final Identifier BOLT = LOTRProjectiles.id("textures/entity/projectiles/crossbow_bolt.png");
    private static final Identifier BOLT_POISONED = LOTRProjectiles.id("textures/entity/projectiles/crossbow_bolt_poisoned.png");

    @SubscribeEvent
    static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(LOTRProjectiles.THROWING_AXE.get(), c -> new WeaponRenderer(c, 1.0F, true));
        e.registerEntityRenderer(LOTRProjectiles.SPEAR.get(), c -> new WeaponRenderer(c, 2.0F, false)); // old large-icon spear
        e.registerEntityRenderer(LOTRProjectiles.DART.get(), c -> new WeaponRenderer(c, 0.6F, false));
        e.registerEntityRenderer(LOTRProjectiles.CROSSBOW_BOLT.get(), BoltRenderer::new);
        // shortcut: the plate flies as its item sprite, not the old spinning 3D plate block; fine unless someone misses the spin
        for (var type : List.of(LOTRProjectiles.PEBBLE, LOTRProjectiles.RHUN_FIRE_POT, LOTRProjectiles.MYSTERY_WEB,
                LOTRProjectiles.CHESTNUT, LOTRProjectiles.PLATE)) {
            e.registerEntityRenderer(type.get(), ThrownItemRenderer::new);
        }
    }

    static class WeaponState extends ArrowRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float spin;
    }

    /** The item sprite laid along the flight line, tip forward; a flying throwing axe turns over once every 10 ticks. */
    static class WeaponRenderer extends EntityRenderer<LOTRProjectiles.Thrown, WeaponState> {
        private final ItemModelResolver itemModelResolver;
        private final float scale;
        private final boolean spins;

        WeaponRenderer(EntityRendererProvider.Context context, float scale, boolean spins) {
            super(context);
            this.itemModelResolver = context.getItemModelResolver();
            this.scale = scale;
            this.spins = spins;
        }

        @Override
        public WeaponState createRenderState() {
            return new WeaponState();
        }

        @Override
        public void extractRenderState(LOTRProjectiles.Thrown entity, WeaponState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.xRot = entity.getXRot(partialTicks);
            state.yRot = entity.getYRot(partialTicks);
            state.shake = entity.shakeTime - partialTicks;
            state.spin = spins && !entity.isInGround() ? -(entity.tickCount + partialTicks) * 36.0F : 0.0F;
            itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.NONE, entity);
        }

        @Override
        public void submit(WeaponState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, state.yRot - 90.0F);
            poseStack.rotateDegrees(Axis.ZP, state.xRot + state.spin);
            if (state.shake > 0.0F) {
                poseStack.rotateDegrees(Axis.ZP, -Mth.sin(state.shake * 3.0F) * state.shake);
            }
            poseStack.rotateDegrees(Axis.ZP, -45.0F); // sprite tip (top right) onto +X
            poseStack.scale(scale, scale, scale);
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    /** LOTRRenderCrossbowBolt: the arrow model with the bolt texture, poisoned bolts use the lower half of the old sheet. */
    static class BoltRenderer extends ArrowRenderer<LOTRProjectiles.Thrown, TippableArrowRenderState> {
        BoltRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected Identifier getTextureLocation(TippableArrowRenderState state) {
            return state.isTipped ? BOLT_POISONED : BOLT;
        }

        @Override
        public TippableArrowRenderState createRenderState() {
            return new TippableArrowRenderState();
        }

        @Override
        public void extractRenderState(LOTRProjectiles.Thrown entity, TippableArrowRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.isTipped = entity.getItem().getItem() instanceof LOTRProjectiles.Ammo ammo && ammo.poisoned;
        }
    }
}
