package lotr;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Client models of the 1.7.10 small animals. The *Parts methods are generated from the old LOTRModel* constructors
 * (boxes, texture offsets, mirror flags, pivots, rest rotations; checked against them by a box-diff script), the
 * setupAnim bodies are the old setRotationAngles / render logic with f = walk position, f1 = walk speed, f2 = age in
 * ticks (or the old renderer's handleRotationFloat value), f3 / f4 = head yaw / pitch.
 */
final class LOTRAnimals2Models {
    private LOTRAnimals2Models() {
    }

    static final float PI = (float) Math.PI;

    static LayerDefinition layer(java.util.function.Consumer<PartDefinition> parts, int texWidth, int texHeight) {
        MeshDefinition mesh = new MeshDefinition();
        parts.accept(mesh.getRoot());
        return LayerDefinition.create(mesh, texWidth, texHeight);
    }

    /** The midge swarm: 8 copies of LOTRModelMidge, each placed, turned and scaled 0.2 per midge like LOTRRenderMidges. */
    static void midgesParts(PartDefinition root) {
        for (int i = 0; i < MidgesModel.MAX; i++) {
            midgeParts(root.addOrReplaceChild("midge" + i, CubeListBuilder.create(), PartPose.ZERO));
        }
    }

    // ---- render states ----

    static class BirdState extends LivingEntityRenderState {
        boolean still, flapping;
        float anim;
        Identifier texture;
        final ItemStackRenderState stolenItem = new ItemStackRenderState();
    }

    static class ButterflyState extends LivingEntityRenderState {
        boolean still, flapping, lorien;
        float anim;
        Identifier texture;
    }

    static class FishState extends LivingEntityRenderState {
        Identifier texture;
    }

    static class MidgesState extends LivingEntityRenderState {
        int count;
        final float[] x = new float[MidgesModel.MAX], y = new float[MidgesModel.MAX], z = new float[MidgesModel.MAX], rot = new float[MidgesModel.MAX];
    }

    static class CrocodileState extends LivingEntityRenderState {
        float snap;
    }

    static class FlamingoState extends LivingEntityRenderState {
        float wingAnim, fishing;
        int fishingCur;
    }

    static class ScorpionState extends LivingEntityRenderState {
        float strike, scorpionScale;
        boolean desert;
    }

    static class SwanState extends LivingEntityRenderState {
        float flapping, peck;
    }

    // ---- models ----

    static class BirdModel extends EntityModel<BirdState> {
        final ModelPart body, head, wingRight, wingLeft, legRight, legLeft;

        BirdModel(ModelPart root) {
            super(root);
            body = root.getChild("body");
            head = body.getChild("head");
            wingRight = body.getChild("wingRight");
            wingLeft = body.getChild("wingLeft");
            legRight = body.getChild("legRight");
            legLeft = body.getChild("legLeft");
        }

        @Override
        public void setupAnim(BirdState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed, f2 = s.anim;
            if (s.still) {
                body.xRot = -0.17453292F;
                head.xRot = 0.34906584F;
                wingRight.zRot = s.flapping ? 1.5707964F + Mth.cos(f2 * 1.5F) * 0.5235988F : 0.5235988F;
                wingLeft.zRot = -wingRight.zRot;
                legRight.xRot = legLeft.xRot = -body.xRot;
                legRight.xRot += Mth.cos(f * 0.6662F) * f1;
                legLeft.xRot += Mth.cos(f * 0.6662F + 3.141593F) * f1;
                legRight.y = 1.0F;
                legLeft.y = 1.0F;
            } else {
                body.xRot = 0.0F;
                head.xRot = 0.0F;
                wingRight.zRot = 1.5707964F + Mth.cos(f2 * 1.5F) * 0.5235988F;
                wingLeft.zRot = -wingRight.zRot;
                legLeft.xRot = 0.0F;
                legRight.xRot = 0.0F;
                legRight.y = 0.0F;
                legLeft.y = 0.0F;
            }
        }
    }

    static class ButterflyModel extends EntityModel<ButterflyState> {
        final ModelPart body, rightWing, leftWing;

        ButterflyModel(ModelPart root) {
            super(root);
            body = root.getChild("body");
            rightWing = body.getChild("rightWing");
            leftWing = body.getChild("leftWing");
        }

        @Override
        public void setupAnim(ButterflyState s) {
            super.setupAnim(s);
            float f2 = s.anim;
            if (s.still) {
                body.setPos(0.0F, 24.0F, 0.0F);
                body.xRot = 1.5707964F;
                rightWing.yRot = s.flapping ? Mth.cos(f2 * 1.3F) * PI * 0.25F : 0.31415927F;
            } else {
                body.setPos(0.0F, 8.0F, 0.0F);
                body.xRot = 0.7853982F + Mth.cos(f2 * 0.1F) * 0.15F;
                rightWing.yRot = Mth.cos(f2 * 1.3F) * PI * 0.25F;
            }
            leftWing.yRot = -rightWing.yRot;
        }
    }

    static class FishModel extends EntityModel<FishState> {
        final ModelPart finTop, finRight, finLeft, finBack;

        FishModel(ModelPart root) {
            super(root);
            ModelPart body = root.getChild("body");
            finTop = body.getChild("finTop");
            finRight = body.getChild("finRight");
            finLeft = body.getChild("finLeft");
            finBack = body.getChild("finBack");
        }

        @Override
        public void setupAnim(FishState s) {
            super.setupAnim(s);
            finTop.xRot = 0.47123888F;
            finRight.xRot = -0.2617994F;
            finRight.yRot = -0.5235988F + Mth.cos(s.ageInTicks * 0.5F + PI) * 0.17453292F;
            finLeft.xRot = finRight.xRot;
            finLeft.yRot = -finRight.yRot;
            finBack.xRot = -0.7853982F;
        }
    }

    static class MidgesModel extends EntityModel<MidgesState> {
        static final int MAX = 8; // the old swarm had 3 + nextInt(6) midges
        final ModelPart[] midges = new ModelPart[MAX];

        MidgesModel(ModelPart root) {
            super(root);
            for (int i = 0; i < MAX; i++) {
                midges[i] = root.getChild("midge" + i);
            }
        }

        @Override
        public void setupAnim(MidgesState s) {
            super.setupAnim(s);
            float f2 = s.ageInTicks;
            for (int i = 0; i < MAX; i++) {
                ModelPart midge = midges[i];
                midge.visible = i < s.count;
                midge.setPos(s.x[i] * 16.0F, s.y[i] * 16.0F, s.z[i] * 16.0F);
                midge.yRot = s.rot[i] * Mth.DEG_TO_RAD;
                midge.xScale = midge.yScale = midge.zScale = 0.2F;
                ModelPart body = midge.getChild("body");
                body.setPos(0.0F, 8.0F, 0.0F);
                body.xRot = 0.7853982F + Mth.cos(f2 * 0.1F) * 0.15F;
                ModelPart rightWing = body.getChild("rightWing");
                rightWing.yRot = Mth.cos(f2 * 4.0F) * PI * 0.25F;
                body.getChild("leftWing").yRot = -rightWing.yRot;
            }
        }
    }

    static class CrocodileModel extends EntityModel<CrocodileState> {
        final ModelPart head, legBackRight, legBackLeft, legFrontRight, legFrontLeft, tail1, tail2, tail3;

        CrocodileModel(ModelPart root) {
            super(root);
            head = root.getChild("head");
            legBackRight = root.getChild("legBackRight");
            legBackLeft = root.getChild("legBackLeft");
            legFrontRight = root.getChild("legFrontRight");
            legFrontLeft = root.getChild("legFrontLeft");
            tail1 = root.getChild("tail1");
            tail2 = root.getChild("tail2");
            tail3 = root.getChild("tail3");
        }

        @Override
        public void setupAnim(CrocodileState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            head.xRot = s.snap * PI * -0.3F;
            float leg = Mth.cos(f * 0.6662F) * f1;
            legBackRight.yRot = leg;
            legBackLeft.yRot = leg;
            legFrontRight.yRot = leg;
            legFrontLeft.yRot = leg;
            tail1.yRot = leg * 0.5F;
            tail2.yRot = leg * 0.5625F;
            tail3.yRot = leg * 0.59375F;
        }
    }

    static class FlamingoModel extends EntityModel<FlamingoState> {
        final ModelPart head, body, tail, wingLeft, wingRight, legLeft, legRight;
        final ModelPart headChild, bodyChild, tailChild, wingLeftChild, wingRightChild, legLeftChild, legRightChild;

        FlamingoModel(ModelPart root) {
            super(root);
            head = root.getChild("head");
            body = root.getChild("body");
            tail = root.getChild("tail");
            wingLeft = root.getChild("wingLeft");
            wingRight = root.getChild("wingRight");
            legLeft = root.getChild("legLeft");
            legRight = root.getChild("legRight");
            headChild = root.getChild("head_child");
            bodyChild = root.getChild("body_child");
            tailChild = root.getChild("tail_child");
            wingLeftChild = root.getChild("wingLeft_child");
            wingRightChild = root.getChild("wingRight_child");
            legLeftChild = root.getChild("legLeft_child");
            legRightChild = root.getChild("legRight_child");
        }

        @Override
        public void setupAnim(FlamingoState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed, f2 = s.wingAnim;
            for (ModelPart p : new ModelPart[] {head, body, tail, wingLeft, wingRight, legLeft, legRight}) {
                p.visible = !s.isBaby;
            }
            for (ModelPart p : new ModelPart[] {headChild, bodyChild, tailChild, wingLeftChild, wingRightChild, legLeftChild, legRightChild}) {
                p.visible = s.isBaby;
            }
            ModelPart h = s.isBaby ? headChild : head;
            h.xRot = s.xRot * Mth.DEG_TO_RAD;
            h.yRot = s.yRot * Mth.DEG_TO_RAD;
            (s.isBaby ? legLeftChild : legLeft).xRot = Mth.cos(f * 0.6662F) * 0.9F * f1;
            (s.isBaby ? legRightChild : legRight).xRot = Mth.cos(f * 0.6662F + PI) * 0.9F * f1;
            (s.isBaby ? wingLeftChild : wingLeft).zRot = f2 * 0.4F;
            (s.isBaby ? wingRightChild : wingRight).zRot = -f2 * 0.4F;
            (s.isBaby ? tailChild : tail).xRot = -0.25F;
            if (!s.isBaby) {
                // head down in the water while fishing: 20 ticks down, 160 fishing, 20 ticks up
                if (s.fishingCur > 180) {
                    head.xRot = PI * (200.0F - s.fishing) / 20.0F;
                } else if (s.fishingCur > 20) {
                    head.xRot = PI;
                } else if (s.fishingCur > 0) {
                    head.xRot = PI * s.fishing / 20.0F;
                }
            }
        }
    }

    static class ScorpionModel extends EntityModel<ScorpionState> {
        final ModelPart head, abdomen, armRight, armLeft, tail;
        final ModelPart[] legs = new ModelPart[8];

        ScorpionModel(ModelPart root) {
            super(root);
            head = root.getChild("head");
            abdomen = root.getChild("abdomen");
            armRight = root.getChild("armRight");
            armLeft = root.getChild("armLeft");
            tail = root.getChild("tail");
            for (int i = 0; i < 8; i++) {
                legs[i] = root.getChild("leg" + (i + 1));
            }
        }

        @Override
        public void setupAnim(ScorpionState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed, f2 = s.strike;
            // LOTRModelSpider.setRotationAngles
            head.yRot = s.yRot / 57.295776F;
            head.xRot = s.xRot / 57.295776F;
            abdomen.yRot = Mth.cos(f * 0.6662F) * 0.5F * f1;
            float f6 = -0.51460177F;
            float[] zRot = {-f6, f6, -f6 * 0.74F, f6 * 0.74F, -f6 * 0.74F, f6 * 0.74F, -f6, f6};
            float f8 = 0.3926991F;
            float[] yRot = {f8 * 2.0F, -f8 * 2.0F, f8, -f8, -f8, f8, -f8 * 2.0F, f8 * 2.0F};
            float[] phase = {0.0F, PI, 1.5707964F, 4.712389F};
            for (int pair = 0; pair < 4; pair++) {
                float swing = -(Mth.cos(f * 0.6662F * 2.0F + phase[pair]) * 0.4F) * f1;
                float lift = Math.abs(Mth.sin(f * 0.6662F + phase[pair]) * 0.4F) * f1;
                ModelPart l = legs[pair * 2], r = legs[pair * 2 + 1];
                l.yRot = yRot[pair * 2] + swing;
                r.yRot = yRot[pair * 2 + 1] - swing;
                l.zRot = zRot[pair * 2] + lift;
                r.zRot = zRot[pair * 2 + 1] - lift;
            }
            // LOTRModelScorpion.setRotationAngles
            armRight.yRot = -0.87266463F + Mth.cos(f * 0.4F) * f1 * 0.4F + f2 * -0.6981317F;
            armLeft.yRot = -armRight.yRot;
            tail.xRot = 0.5235988F + Mth.cos(f * 0.4F) * f1 * 0.15F + f2 * 1.5707964F;
        }
    }

    static class SwanModel extends EntityModel<SwanState> {
        final ModelPart neck, head, tail, wingRight, wingLeft, legRight, legLeft;

        SwanModel(ModelPart root) {
            super(root);
            ModelPart body = root.getChild("body");
            neck = body.getChild("neck");
            head = neck.getChild("head");
            tail = body.getChild("tail");
            wingRight = root.getChild("wingRight");
            wingLeft = root.getChild("wingLeft");
            legRight = root.getChild("legRight");
            legLeft = root.getChild("legLeft");
        }

        @Override
        public void setupAnim(SwanState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed, f2 = s.ageInTicks;
            neck.xRot = -0.20943952F + s.xRot / 57.295776F * 0.4F + s.peck;
            neck.yRot = s.yRot / 57.295776F;
            head.xRot = -neck.xRot;
            tail.xRot = 0.34906584F + Mth.cos(f * 0.4F) * f1 * 0.5F + Mth.cos(f2 * 0.1F) * 0.1F;
            float wingX = 0.17453292F;
            float wingY = (1.0F + Mth.cos(f * 0.4F + PI)) * f1 * 0.5F + (1.0F + Mth.cos(f2 * 0.15F)) * 0.1F + s.flapping * 0.2F;
            float wingZ = Mth.cos(f * 0.4F + PI) * f1 * 0.2F + s.flapping * 0.5F;
            wingRight.xRot = wingX;
            wingLeft.xRot = wingX;
            wingRight.yRot = -wingY;
            wingLeft.yRot = wingY;
            wingRight.zRot = wingZ;
            wingLeft.zRot = -wingZ;
            legRight.xRot = Mth.cos(f * 0.7F + PI) * f1;
            legLeft.xRot = Mth.cos(f * 0.7F) * f1;
        }
    }

    static class TermiteModel extends EntityModel<LivingEntityRenderState> {
        final ModelPart[] legs = new ModelPart[6];

        TermiteModel(ModelPart root) {
            super(root);
            for (int i = 0; i < 6; i++) {
                legs[i] = root.getChild("leg" + (i + 1));
            }
        }

        @Override
        public void setupAnim(LivingEntityRenderState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            float f6 = -0.51460177F;
            float[] zRot = {f6, -f6, f6 * 0.74F, -f6 * 0.74F, f6 * 0.74F, -f6 * 0.74F};
            float f8 = 0.3926991F;
            float[] yRot = {f8 * 2.0F, -f8 * 2.0F, f8, -f8, -f8, f8};
            float[] phase = {0.0F, PI, 1.5707964F};
            for (int pair = 0; pair < 3; pair++) {
                float swing = -(Mth.cos(f * 0.6662F * 2.0F + phase[pair]) * 0.4F) * f1;
                float lift = Math.abs(Mth.sin(f * 0.6662F + phase[pair]) * 0.4F) * f1;
                ModelPart l = legs[pair * 2], r = legs[pair * 2 + 1];
                l.yRot = yRot[pair * 2] + swing;
                r.yRot = yRot[pair * 2 + 1] - swing;
                l.zRot = zRot[pair * 2] + lift;
                r.zRot = zRot[pair * 2 + 1] - lift;
            }
        }
    }

    // ---- generated from the old LOTRModel* constructors by modelgen.py ----

    /** Boxes and pivots of LOTRModelBird (generated, checked by modelcheck.py). Texture 64x32. */
    static void birdParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 7).addBox(-1.5F, -2.0F, -2.0F, 3.0F, 3.0F, 5.0F).texOffs(8, 0).addBox(-1.0F, -1.5F, 3.0F, 2.0F, 1.0F, 3.0F).texOffs(8, 4).addBox(-1.0F, -0.5F, 3.0F, 2.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 21.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -1.5F, -1.5F, 2.0F, 2.0F, 2.0F).texOffs(0, 4).addBox(-0.5F, -0.5F, -2.5F, 1.0F, 1.0F, 1.0F).texOffs(15, 0).addBox(-0.5F, -0.5F, -3.5F, 1.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -2.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingRight = body.addOrReplaceChild("wingRight", CubeListBuilder.create().texOffs(16, 7).addBox(0.0F, 0.0F, -2.0F, 0.0F, 5.0F, 4.0F), PartPose.offsetAndRotation(-1.5F, -1.5F, 0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingLeft = body.addOrReplaceChild("wingLeft", CubeListBuilder.create().texOffs(16, 7).mirror().addBox(0.0F, 0.0F, -2.0F, 0.0F, 5.0F, 4.0F), PartPose.offsetAndRotation(1.5F, -1.5F, 0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition legRight = body.addOrReplaceChild("legRight", CubeListBuilder.create().texOffs(0, 16).addBox(-1.0F, 0.0F, -1.5F, 1.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(-0.3F, 1.0F, 0.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition legLeft = body.addOrReplaceChild("legLeft", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(0.0F, 0.0F, -1.5F, 1.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(0.3F, 1.0F, 0.5F, 0.0F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelButterfly (generated, checked by modelcheck.py). Texture 64x32. */
    static void butterflyParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -6.0F, -1.0F, 2.0F, 12.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition rightWing = body.addOrReplaceChild("rightWing", CubeListBuilder.create().texOffs(10, 0).addBox(-12.0F, -10.5F, 0.0F, 12.0F, 21.0F, 0.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leftWing = body.addOrReplaceChild("leftWing", CubeListBuilder.create().texOffs(10, 0).mirror().addBox(0.0F, -10.5F, 0.0F, 12.0F, 21.0F, 0.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelCrocodile (generated, checked by modelcheck.py). Texture 128x128. */
    static void crocodileParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(18, 83).addBox(-8.0F, -5.0F, 0.0F, 16.0F, 9.0F, 36.0F), PartPose.offsetAndRotation(0.0F, 17.0F, -16.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail1 = root.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 28).addBox(-7.0F, 0.0F, 0.0F, 14.0F, 7.0F, 19.0F), PartPose.offsetAndRotation(0.0F, 13.0F, 18.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail2 = root.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(0, 55).addBox(-6.0F, 1.5F, 17.0F, 12.0F, 5.0F, 16.0F), PartPose.offsetAndRotation(0.0F, 13.0F, 18.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail3 = root.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(0, 77).addBox(-5.0F, 3.0F, 31.0F, 10.0F, 3.0F, 14.0F), PartPose.offsetAndRotation(0.0F, 13.0F, 18.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition jaw = root.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(58, 18).addBox(-6.5F, 0.3F, -19.0F, 13.0F, 4.0F, 19.0F), PartPose.offsetAndRotation(0.0F, 17.0F, -16.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-7.5F, -6.0F, -21.0F, 15.0F, 6.0F, 21.0F), PartPose.offsetAndRotation(0.0F, 18.5F, -16.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legFrontLeft = root.addOrReplaceChild("legFrontLeft", CubeListBuilder.create().texOffs(2, 104).addBox(0.0F, 0.0F, -3.0F, 16.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(6.0F, 15.0F, -11.0F, 0.0F, 0.0F, 0.43633232F));
        PartDefinition legBackLeft = root.addOrReplaceChild("legBackLeft", CubeListBuilder.create().texOffs(2, 104).addBox(0.0F, 0.0F, -3.0F, 16.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(6.0F, 15.0F, 15.0F, 0.0F, 0.0F, 0.43633232F));
        PartDefinition legFrontRight = root.addOrReplaceChild("legFrontRight", CubeListBuilder.create().texOffs(2, 104).mirror().addBox(-16.0F, 0.0F, -3.0F, 16.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(-6.0F, 15.0F, -11.0F, 0.0F, 0.0F, -0.43633232F));
        PartDefinition legBackRight = root.addOrReplaceChild("legBackRight", CubeListBuilder.create().texOffs(2, 104).mirror().addBox(-16.0F, 0.0F, -3.0F, 16.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(-6.0F, 15.0F, 15.0F, 0.0F, 0.0F, -0.43633232F));
        PartDefinition spines = root.addOrReplaceChild("spines", CubeListBuilder.create().texOffs(46, 45).addBox(-5.0F, 0.0F, 0.0F, 10.0F, 4.0F, 32.0F), PartPose.offsetAndRotation(0.0F, 9.5F, -14.0F, -0.034906585F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelFish (generated, checked by modelcheck.py). Texture 64x32. */
    static void fishParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -2.0F, -3.0F, 1.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(0.0F, 22.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition finTop = body.addOrReplaceChild("finTop", CubeListBuilder.create().texOffs(14, 0).addBox(0.0F, -2.0F, 0.0F, 0.0F, 2.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, -1.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition finRight = body.addOrReplaceChild("finRight", CubeListBuilder.create().texOffs(22, 0).addBox(-0.5F, -1.0F, 0.0F, 0.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition finLeft = body.addOrReplaceChild("finLeft", CubeListBuilder.create().texOffs(22, 0).addBox(0.5F, -1.0F, 0.0F, 0.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition finBack = body.addOrReplaceChild("finBack", CubeListBuilder.create().texOffs(0, 9).addBox(0.0F, -5.0F, 0.0F, 0.0F, 5.0F, 5.0F), PartPose.offsetAndRotation(0.0F, -0.5F, 1.5F, 0.0F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelFlamingo (generated, checked by modelcheck.py). Texture 64x32. */
    static void flamingoParts(PartDefinition root) {
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(8, 24).addBox(-2.0F, -17.0F, -2.0F, 4.0F, 4.0F, 4.0F).texOffs(24, 27).addBox(-1.5F, -16.0F, -5.0F, 3.0F, 2.0F, 3.0F).texOffs(36, 30).addBox(-1.0F, -14.0F, -5.0F, 2.0F, 1.0F, 1.0F).texOffs(0, 16).addBox(-1.0F, -15.0F, -1.0F, 2.0F, 14.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 5.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, 0.0F, -4.0F, 6.0F, 7.0F, 8.0F), PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(42, 23).addBox(-2.5F, 0.0F, 0.0F, 5.0F, 3.0F, 6.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 3.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingLeft = root.addOrReplaceChild("wingLeft", CubeListBuilder.create().texOffs(36, 0).addBox(-1.0F, 0.0F, -3.0F, 1.0F, 8.0F, 6.0F), PartPose.offsetAndRotation(-3.0F, 3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingRight = root.addOrReplaceChild("wingRight", CubeListBuilder.create().texOffs(50, 0).addBox(0.0F, 0.0F, -3.0F, 1.0F, 8.0F, 6.0F), PartPose.offsetAndRotation(3.0F, 3.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legLeft = root.addOrReplaceChild("legLeft", CubeListBuilder.create().texOffs(30, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 16.0F, 1.0F).texOffs(30, 17).addBox(-1.5F, 14.9F, -3.5F, 3.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(-2.0F, 8.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legRight = root.addOrReplaceChild("legRight", CubeListBuilder.create().texOffs(30, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 16.0F, 1.0F).texOffs(30, 17).addBox(-1.5F, 14.9F, -3.5F, 3.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(2.0F, 8.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition head_child = root.addOrReplaceChild("head_child", CubeListBuilder.create().texOffs(0, 24).addBox(-2.0F, -4.0F, -4.0F, 4.0F, 4.0F, 4.0F).texOffs(16, 28).addBox(-1.0F, -2.0F, -6.0F, 2.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 15.0F, -3.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition body_child = root.addOrReplaceChild("body_child", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, 0.0F, -4.0F, 6.0F, 5.0F, 7.0F), PartPose.offsetAndRotation(0.0F, 14.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail_child = root.addOrReplaceChild("tail_child", CubeListBuilder.create().texOffs(0, 14).addBox(-2.0F, 0.0F, 0.0F, 4.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 14.5F, 3.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingLeft_child = root.addOrReplaceChild("wingLeft_child", CubeListBuilder.create().texOffs(40, 0).addBox(-1.0F, 0.0F, -3.0F, 1.0F, 4.0F, 5.0F), PartPose.offsetAndRotation(-3.0F, 14.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingRight_child = root.addOrReplaceChild("wingRight_child", CubeListBuilder.create().texOffs(52, 0).addBox(0.0F, 0.0F, -3.0F, 1.0F, 4.0F, 5.0F), PartPose.offsetAndRotation(3.0F, 14.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legLeft_child = root.addOrReplaceChild("legLeft_child", CubeListBuilder.create().texOffs(27, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F).texOffs(27, 7).addBox(-1.5F, 3.9F, -3.5F, 3.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(-2.0F, 19.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legRight_child = root.addOrReplaceChild("legRight_child", CubeListBuilder.create().texOffs(27, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F).texOffs(27, 7).addBox(-1.5F, 3.9F, -3.5F, 3.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(2.0F, 19.0F, 0.0F, 0.0F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelMidge (generated, checked by modelcheck.py). Texture 64x32. */
    static void midgeParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -1.5F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition rightWing = body.addOrReplaceChild("rightWing", CubeListBuilder.create().texOffs(0, 6).addBox(-5.0F, -2.5F, 0.0F, 5.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leftWing = body.addOrReplaceChild("leftWing", CubeListBuilder.create().texOffs(0, 6).mirror().addBox(0.0F, -2.5F, 0.0F, 5.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelScorpion (generated, checked by modelcheck.py). Texture 64x32. */
    static void scorpionParts(PartDefinition root) {
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -4.0F, -8.0F, 8.0F, 8.0F, 8.0F), PartPose.offsetAndRotation(0.0F, 17.0F, -3.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition thorax = root.addOrReplaceChild("thorax", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offsetAndRotation(0.0F, 17.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition abdomen = root.addOrReplaceChild("abdomen", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 17.0F, 3.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg1 = root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(36, 16).addBox(-11.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(-10.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(-4.0F, 17.0F, 2.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg2 = root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(-1.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(9.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(4.0F, 17.0F, 2.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg3 = root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(36, 16).addBox(-11.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(-10.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(-4.0F, 17.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg4 = root.addOrReplaceChild("leg4", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(-1.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(9.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(4.0F, 17.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg5 = root.addOrReplaceChild("leg5", CubeListBuilder.create().texOffs(36, 16).addBox(-11.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(-10.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(-4.0F, 17.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg6 = root.addOrReplaceChild("leg6", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(-1.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(9.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(4.0F, 17.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg7 = root.addOrReplaceChild("leg7", CubeListBuilder.create().texOffs(36, 16).addBox(-11.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(-10.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(-4.0F, 17.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg8 = root.addOrReplaceChild("leg8", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(-1.0F, -1.0F, -1.0F, 12.0F, 2.0F, 2.0F).texOffs(60, 20).addBox(9.5F, 0.0F, -0.5F, 1.0F, 10.0F, 1.0F), PartPose.offsetAndRotation(4.0F, 17.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition armRight = root.addOrReplaceChild("armRight", CubeListBuilder.create().texOffs(36, 16).addBox(-16.0F, -1.0F, 0.0F, 16.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(-3.0F, 18.5F, -4.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition clawRight = armRight.addOrReplaceChild("clawRight", CubeListBuilder.create().texOffs(0, 12).addBox(-13.0F, -2.0F, -16.0F, 4.0F, 3.0F, 5.0F).addBox(-13.0F, -1.0F, -20.0F, 1.0F, 1.0F, 4.0F).addBox(-10.0F, -1.0F, -20.0F, 1.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.8726646259971648F, 0.0F));
        PartDefinition armLeft = root.addOrReplaceChild("armLeft", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(0.0F, -1.0F, 0.0F, 16.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(3.0F, 18.5F, -4.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition clawLeft = armLeft.addOrReplaceChild("clawLeft", CubeListBuilder.create().texOffs(0, 12).mirror().addBox(9.0F, -2.0F, -16.0F, 4.0F, 3.0F, 5.0F).addBox(12.0F, -1.0F, -20.0F, 1.0F, 1.0F, 4.0F).addBox(9.0F, -1.0F, -20.0F, 1.0F, 1.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.8726646259971648F, 0.0F));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 12).addBox(-2.5F, -3.0F, 0.0F, 5.0F, 5.0F, 11.0F), PartPose.offsetAndRotation(0.0F, 19.5F, 3.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail1 = tail.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 12).addBox(-2.0F, -2.0F, 0.0F, 4.0F, 4.0F, 10.0F), PartPose.offsetAndRotation(0.0F, -0.5F, 11.0F, 0.6981317007977318F, 0.0F, 0.0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(0, 12).addBox(-1.5F, -2.0F, 0.0F, 3.0F, 4.0F, 10.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 11.0F, 0.6981317007977318F, 0.0F, 0.0F));
        PartDefinition sting = tail2.addOrReplaceChild("sting", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 3.0F, 5.0F).addBox(-0.5F, 0.0F, 5.0F, 1.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 9.0F, 1.5707963267948966F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelSwan (generated, checked by modelcheck.py). Texture 64x64. */
    static void swanParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -3.0F, -7.0F, 8.0F, 6.0F, 14.0F), PartPose.offsetAndRotation(0.0F, 18.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(24, 20).addBox(-3.0F, -1.5F, -1.0F, 6.0F, 4.0F, 4.0F).texOffs(24, 28).addBox(-2.0F, -1.0F, 3.0F, 4.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, -2.0F, 7.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(44, 11).addBox(-1.0F, -11.0F, -3.0F, 2.0F, 13.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 0.0F, -5.5F, 0.0F, 0.0F, 0.0F));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(44, 0).addBox(-1.5F, -2.0F, -4.0F, 3.0F, 3.0F, 4.0F).texOffs(44, 7).addBox(-1.0F, -0.5F, -7.0F, 2.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(0.0F, -10.0F, -2.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingRight = root.addOrReplaceChild("wingRight", CubeListBuilder.create().texOffs(0, 20).addBox(-1.0F, -3.5F, -1.0F, 1.0F, 7.0F, 8.0F).texOffs(0, 35).addBox(-1.0F, -4.5F, 7.0F, 1.0F, 6.0F, 3.0F).texOffs(8, 35).addBox(-1.0F, -5.5F, 10.0F, 1.0F, 5.0F, 3.0F), PartPose.offsetAndRotation(-4.0F, 18.0F, -5.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition wingLeft = root.addOrReplaceChild("wingLeft", CubeListBuilder.create().texOffs(0, 20).mirror().addBox(0.0F, -3.5F, -1.0F, 1.0F, 7.0F, 8.0F).texOffs(0, 35).addBox(0.0F, -4.5F, 7.0F, 1.0F, 6.0F, 3.0F).texOffs(8, 35).addBox(0.0F, -5.5F, 10.0F, 1.0F, 5.0F, 3.0F), PartPose.offsetAndRotation(4.0F, 18.0F, -5.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legRight = root.addOrReplaceChild("legRight", CubeListBuilder.create().texOffs(24, 33).addBox(-1.5F, 0.0F, -3.0F, 3.0F, 3.0F, 3.0F), PartPose.offsetAndRotation(-2.0F, 21.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition legLeft = root.addOrReplaceChild("legLeft", CubeListBuilder.create().texOffs(24, 33).mirror().addBox(-1.5F, 0.0F, -3.0F, 3.0F, 3.0F, 3.0F), PartPose.offsetAndRotation(2.0F, 21.0F, 1.0F, 0.0F, 0.0F, 0.0F));
    }

    /** Boxes and pivots of LOTRModelTermite (generated, checked by modelcheck.py). Texture 64x32. */
    static void termiteParts(PartDefinition root) {
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(10, 5).addBox(0.0F, 0.0F, 0.0F, 6.0F, 6.0F, 21.0F), PartPose.offsetAndRotation(-3.0F, 17.0F, -5.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(0.0F, 0.0F, 0.0F, 8.0F, 8.0F, 7.0F), PartPose.offsetAndRotation(-4.0F, 14.0F, -10.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg1 = root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(34, 0).addBox(-12.0F, -1.0F, -1.0F, 13.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(-2.0F, 19.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg2 = root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(34, 0).addBox(-1.0F, -1.0F, -1.0F, 13.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(2.0F, 19.0F, 1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg3 = root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(34, 0).addBox(-12.0F, -1.0F, -1.0F, 13.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(-2.0F, 19.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg4 = root.addOrReplaceChild("leg4", CubeListBuilder.create().texOffs(34, 0).addBox(-1.0F, -1.0F, -1.0F, 13.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(2.0F, 19.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg5 = root.addOrReplaceChild("leg5", CubeListBuilder.create().texOffs(34, 0).addBox(-12.0F, -1.0F, -1.0F, 13.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(-2.0F, 19.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leg6 = root.addOrReplaceChild("leg6", CubeListBuilder.create().texOffs(34, 0).addBox(-1.0F, -1.0F, -1.0F, 13.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(2.0F, 19.0F, -1.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition rightfeeler = root.addOrReplaceChild("rightfeeler", CubeListBuilder.create().texOffs(50, 18).addBox(0.0F, 0.0F, -8.0F, 1.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(-3.0F, 15.0F, -8.0F, 0.0F, -0.1F, 0.0F));
        PartDefinition leftfeeler = root.addOrReplaceChild("leftfeeler", CubeListBuilder.create().texOffs(50, 18).addBox(0.0F, 0.0F, -8.0F, 1.0F, 1.0F, 6.0F), PartPose.offsetAndRotation(2.0F, 15.0F, -8.0F, 0.0F, -0.1F, 0.0F));
    }
}
