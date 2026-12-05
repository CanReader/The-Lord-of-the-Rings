package lotr;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import lotr.LOTRAnimals2Entities.Bird;
import lotr.LOTRAnimals2Entities.Butterfly;
import lotr.LOTRAnimals2Entities.Crocodile;
import lotr.LOTRAnimals2Entities.DesertScorpion;
import lotr.LOTRAnimals2Entities.Fish;
import lotr.LOTRAnimals2Entities.Flamingo;
import lotr.LOTRAnimals2Entities.Midges;
import lotr.LOTRAnimals2Entities.Scorpion;
import lotr.LOTRAnimals2Entities.Swan;
import lotr.LOTRAnimals2Entities.Termite;
import lotr.LOTRAnimals2Models.BirdModel;
import lotr.LOTRAnimals2Models.BirdState;
import lotr.LOTRAnimals2Models.ButterflyModel;
import lotr.LOTRAnimals2Models.ButterflyState;
import lotr.LOTRAnimals2Models.CrocodileModel;
import lotr.LOTRAnimals2Models.CrocodileState;
import lotr.LOTRAnimals2Models.FishModel;
import lotr.LOTRAnimals2Models.FishState;
import lotr.LOTRAnimals2Models.FlamingoModel;
import lotr.LOTRAnimals2Models.FlamingoState;
import lotr.LOTRAnimals2Models.MidgesModel;
import lotr.LOTRAnimals2Models.MidgesState;
import lotr.LOTRAnimals2Models.ScorpionModel;
import lotr.LOTRAnimals2Models.ScorpionState;
import lotr.LOTRAnimals2Models.SwanModel;
import lotr.LOTRAnimals2Models.SwanState;
import lotr.LOTRAnimals2Models.TermiteModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renderers of the 1.7.10 small animals (LOTRRender*): textures, per-UUID random skins, pre-render scales, shadows. */
@EventBusSubscriber(modid = LOTR.MODID, value = Dist.CLIENT)
public class LOTRAnimals2Client {
    static final ModelLayerLocation BIRD = layer("bird");
    static final ModelLayerLocation BUTTERFLY = layer("butterfly");
    static final ModelLayerLocation FISH = layer("fish");
    static final ModelLayerLocation MIDGES = layer("midges");
    static final ModelLayerLocation CROCODILE = layer("crocodile");
    static final ModelLayerLocation FLAMINGO = layer("flamingo");
    static final ModelLayerLocation SCORPION = layer("scorpion");
    static final ModelLayerLocation SWAN = layer("swan");
    static final ModelLayerLocation TERMITE = layer("termite");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(LOTRAnimals2.id(name), "main");
    }

    static Identifier texture(String path) {
        return LOTRAnimals2.id("textures/entity/" + path + ".png");
    }

    /** farHarad -> far_harad: the copied texture folders are snake_case. */
    static String snake(String oldDir) {
        return oldDir.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT);
    }

    @SubscribeEvent
    static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(BIRD, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::birdParts, 64, 32));
        e.registerLayerDefinition(BUTTERFLY, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::butterflyParts, 64, 32));
        e.registerLayerDefinition(FISH, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::fishParts, 64, 32));
        e.registerLayerDefinition(MIDGES, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::midgesParts, 64, 32));
        e.registerLayerDefinition(CROCODILE, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::crocodileParts, 128, 128));
        e.registerLayerDefinition(FLAMINGO, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::flamingoParts, 64, 32));
        e.registerLayerDefinition(SCORPION, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::scorpionParts, 64, 32));
        e.registerLayerDefinition(SWAN, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::swanParts, 64, 64));
        e.registerLayerDefinition(TERMITE, () -> LOTRAnimals2Models.layer(LOTRAnimals2Models::termiteParts, 64, 32));
    }

    @SubscribeEvent
    static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(LOTRAnimals2.BIRD.get(), c -> new BirdRenderer(c, 1.0F));
        e.registerEntityRenderer(LOTRAnimals2.CREBAIN.get(), c -> new BirdRenderer(c, 1.8F));
        e.registerEntityRenderer(LOTRAnimals2.GORCROW.get(), c -> new BirdRenderer(c, 1.4F));
        e.registerEntityRenderer(LOTRAnimals2.SEAGULL.get(), c -> new BirdRenderer(c, 1.4F));
        e.registerEntityRenderer(LOTRAnimals2.BUTTERFLY.get(), ButterflyRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.MIDGES.get(), MidgesRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.FISH.get(), FishRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.SWAN.get(), SwanRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.FLAMINGO.get(), FlamingoRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.CROCODILE.get(), CrocodileRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.JUNGLE_SCORPION.get(), ScorpionRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.DESERT_SCORPION.get(), ScorpionRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.TERMITE.get(), TermiteRenderer::new);
        e.registerEntityRenderer(LOTRAnimals2.THROWN_TERMITE.get(), ThrownItemRenderer::new);
    }

    static class BirdRenderer extends MobRenderer<Bird, BirdState, BirdModel> {
        final float modelScale; // LOTRRenderBird.preRenderCallback: crebain 1.8, gorcrow / seagull 1.4

        BirdRenderer(EntityRendererProvider.Context context, float modelScale) {
            super(context, new BirdModel(context.bakeLayer(BIRD)), 0.2F);
            this.modelScale = modelScale;
            addLayer(new StolenItemLayer(this));
        }

        @Override
        public BirdState createRenderState() {
            return new BirdState();
        }

        @Override
        public void extractRenderState(Bird bird, BirdState state, float partialTicks) {
            super.extractRenderState(bird, state, partialTicks);
            state.still = bird.isBirdStill();
            state.flapping = bird.flapTime > 0;
            state.anim = state.still && state.flapping ? bird.flapTime - partialTicks : state.ageInTicks;
            String dir = bird.getBirdTextureDir();
            state.texture = texture("bird/" + snake(dir) + "/" + LOTRAnimals2Entities.randomSkin(bird, "lotr:mob/bird/" + dir, bird.getSkinCount()));
            itemModelResolver.updateForLiving(state.stolenItem, bird.getStolenItem(), ItemDisplayContext.GROUND, bird);
        }

        @Override
        public Identifier getTextureLocation(BirdState state) {
            return state.texture;
        }

        @Override
        protected void scale(BirdState state, PoseStack poseStack) {
            poseStack.scale(modelScale, modelScale, modelScale);
        }
    }

    /** The stolen item in the beak (LOTRRenderBird.renderEquippedItems). */
    static class StolenItemLayer extends RenderLayer<BirdState, BirdModel> {
        StolenItemLayer(RenderLayerParent<BirdState, BirdModel> renderer) {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, BirdState state, float yRot, float xRot) {
            if (state.stolenItem.isEmpty()) {
                return;
            }
            poseStack.pushPose();
            getParentModel().body.translateAndRotate(poseStack);
            getParentModel().head.translateAndRotate(poseStack);
            // shortcut: placed at the beak by eye (old: translate 0.05, 1.4, -0.1 and scale 0.25 in 1.7.10 item space), tune in game
            poseStack.translate(0.0F, 0.0F, -0.2F);
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(0.5F, 0.5F, 0.5F);
            state.stolenItem.submit(poseStack, collector, lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    static class ButterflyRenderer extends MobRenderer<Butterfly, ButterflyState, ButterflyModel> {
        ButterflyRenderer(EntityRendererProvider.Context context) {
            super(context, new ButterflyModel(context.bakeLayer(BUTTERFLY)), 0.2F);
        }

        @Override
        public ButterflyState createRenderState() {
            return new ButterflyState();
        }

        @Override
        public void extractRenderState(Butterfly butterfly, ButterflyState state, float partialTicks) {
            super.extractRenderState(butterfly, state, partialTicks);
            state.still = butterfly.isButterflyStill();
            state.flapping = butterfly.flapTime > 0;
            state.anim = state.still && state.flapping ? butterfly.flapTime - partialTicks : state.ageInTicks;
            Butterfly.ButterflyType type = butterfly.getButterflyType();
            state.lorien = type == Butterfly.ButterflyType.LORIEN;
            state.texture = texture("butterfly/" + type.textureDir + "/"
                    + LOTRAnimals2Entities.randomSkin(butterfly, "lotr:mob/butterfly/" + type.textureDir, type.skins));
        }

        /** Lorien butterflies glow (old: lightmap 240/240). */
        @Override
        protected int getBlockLightLevel(Butterfly butterfly, BlockPos pos) {
            return butterfly.getButterflyType() == Butterfly.ButterflyType.LORIEN ? 15 : super.getBlockLightLevel(butterfly, pos);
        }

        @Override
        public Identifier getTextureLocation(ButterflyState state) {
            return state.texture;
        }

        @Override
        protected void scale(ButterflyState state, PoseStack poseStack) {
            poseStack.scale(0.3F, 0.3F, 0.3F);
        }
    }

    static class MidgesRenderer extends MobRenderer<Midges, MidgesState, MidgesModel> {
        static final Identifier TEXTURE = texture("midge");

        MidgesRenderer(EntityRendererProvider.Context context) {
            super(context, new MidgesModel(context.bakeLayer(MIDGES)), 0.0F);
        }

        @Override
        public MidgesState createRenderState() {
            return new MidgesState();
        }

        @Override
        public void extractRenderState(Midges entity, MidgesState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.count = Math.min(entity.midges.length, MidgesModel.MAX);
            for (int i = 0; i < state.count; i++) {
                Midges.Midge m = entity.midges[i];
                state.x[i] = Mth.lerp(partialTicks, m.prevPosX, m.posX);
                state.y[i] = Mth.lerp(partialTicks, m.prevPosY, m.posY);
                state.z[i] = Mth.lerp(partialTicks, m.prevPosZ, m.posZ);
                state.rot[i] = m.rotation;
            }
        }

        @Override
        public Identifier getTextureLocation(MidgesState state) {
            return TEXTURE;
        }
    }

    static class FishRenderer extends MobRenderer<Fish, FishState, FishModel> {
        FishRenderer(EntityRendererProvider.Context context) {
            super(context, new FishModel(context.bakeLayer(FISH)), 0.0F);
        }

        @Override
        public FishState createRenderState() {
            return new FishState();
        }

        @Override
        public void extractRenderState(Fish fish, FishState state, float partialTicks) {
            super.extractRenderState(fish, state, partialTicks);
            Fish.FishType type = fish.getFishType();
            state.texture = texture("fish/" + type.textureDir + "/" + LOTRAnimals2Entities.randomSkin(fish, "lotr:mob/fish/" + type.textureDir, type.skins));
        }

        @Override
        public Identifier getTextureLocation(FishState state) {
            return state.texture;
        }

        /** Out of water the fish lies on its side. */
        @Override
        protected void scale(FishState state, PoseStack poseStack) {
            if (!state.isInWater) {
                poseStack.translate(0.0F, -0.05F, 0.0F);
                poseStack.rotateDegrees(Axis.ZP, 90.0F);
            }
        }
    }

    static class SwanRenderer extends MobRenderer<Swan, SwanState, SwanModel> {
        static final Identifier TEXTURE = texture("swan");

        SwanRenderer(EntityRendererProvider.Context context) {
            super(context, new SwanModel(context.bakeLayer(SWAN)), 0.5F);
        }

        @Override
        public SwanState createRenderState() {
            return new SwanState();
        }

        @Override
        public void extractRenderState(Swan swan, SwanState state, float partialTicks) {
            super.extractRenderState(swan, state, partialTicks);
            float phase = Mth.lerp(partialTicks, swan.prevFlapPhase, swan.flapPhase);
            float power = Mth.lerp(partialTicks, swan.prevFlapPower, swan.flapPower);
            state.flapping = (Mth.sin(phase) + 1.0F) * power;
            state.peck = swan.getPeckAngle(partialTicks);
        }

        @Override
        public Identifier getTextureLocation(SwanState state) {
            return TEXTURE;
        }
    }

    static class FlamingoRenderer extends MobRenderer<Flamingo, FlamingoState, FlamingoModel> {
        static final Identifier TEXTURE = texture("flamingo/flamingo");
        static final Identifier CHICK = texture("flamingo/chick");

        FlamingoRenderer(EntityRendererProvider.Context context) {
            super(context, new FlamingoModel(context.bakeLayer(FLAMINGO)), 0.5F);
        }

        @Override
        public FlamingoState createRenderState() {
            return new FlamingoState();
        }

        @Override
        public void extractRenderState(Flamingo flamingo, FlamingoState state, float partialTicks) {
            super.extractRenderState(flamingo, state, partialTicks);
            float flap = Mth.lerp(partialTicks, flamingo.oFlap, flamingo.flap);
            float flapSpeed = Mth.lerp(partialTicks, flamingo.oFlapSpeed, flamingo.flapSpeed);
            state.wingAnim = (Mth.sin(flap) + 1.0F) * flapSpeed;
            state.fishingCur = flamingo.getFishingTickCur();
            state.fishing = Mth.lerp(partialTicks, flamingo.getFishingTickPre(), state.fishingCur);
        }

        @Override
        public Identifier getTextureLocation(FlamingoState state) {
            return state.isBaby ? CHICK : TEXTURE;
        }
    }

    static class CrocodileRenderer extends MobRenderer<Crocodile, CrocodileState, CrocodileModel> {
        static final Identifier TEXTURE = texture("crocodile");

        CrocodileRenderer(EntityRendererProvider.Context context) {
            super(context, new CrocodileModel(context.bakeLayer(CROCODILE)), 0.75F);
        }

        @Override
        public CrocodileState createRenderState() {
            return new CrocodileState();
        }

        @Override
        public void extractRenderState(Crocodile crocodile, CrocodileState state, float partialTicks) {
            super.extractRenderState(crocodile, state, partialTicks);
            float snap = crocodile.getSnapTime();
            state.snap = (snap > 0.0F ? snap - partialTicks : snap) / 20.0F;
        }

        @Override
        public Identifier getTextureLocation(CrocodileState state) {
            return TEXTURE;
        }
    }

    static class ScorpionRenderer extends MobRenderer<Scorpion, ScorpionState, ScorpionModel> {
        static final Identifier JUNGLE = texture("scorpion/jungle");
        static final Identifier DESERT = texture("scorpion/desert");

        ScorpionRenderer(EntityRendererProvider.Context context) {
            super(context, new ScorpionModel(context.bakeLayer(SCORPION)), 1.0F);
        }

        @Override
        public ScorpionState createRenderState() {
            return new ScorpionState();
        }

        @Override
        public void extractRenderState(Scorpion scorpion, ScorpionState state, float partialTicks) {
            super.extractRenderState(scorpion, state, partialTicks);
            float strike = scorpion.getStrikeTime();
            state.strike = (strike > 0.0F ? strike - partialTicks : strike) / 20.0F;
            state.scorpionScale = scorpion.getScorpionScaleAmount();
            state.desert = scorpion instanceof DesertScorpion;
        }

        @Override
        public Identifier getTextureLocation(ScorpionState state) {
            return state.desert ? DESERT : JUNGLE;
        }

        @Override
        protected void scale(ScorpionState state, PoseStack poseStack) {
            poseStack.scale(state.scorpionScale, state.scorpionScale, state.scorpionScale);
        }

        @Override
        protected float getFlipDegrees() {
            return 180.0F;
        }
    }

    static class TermiteRenderer extends MobRenderer<Termite, LivingEntityRenderState, TermiteModel> {
        static final Identifier TEXTURE = texture("termite");

        TermiteRenderer(EntityRendererProvider.Context context) {
            super(context, new TermiteModel(context.bakeLayer(TERMITE)), 0.2F);
        }

        @Override
        public LivingEntityRenderState createRenderState() {
            return new LivingEntityRenderState();
        }

        @Override
        public Identifier getTextureLocation(LivingEntityRenderState state) {
            return TEXTURE;
        }

        @Override
        protected void scale(LivingEntityRenderState state, PoseStack poseStack) {
            poseStack.scale(0.25F, 0.25F, 0.25F);
        }
    }
}
