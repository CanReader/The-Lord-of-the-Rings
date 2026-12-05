package lotr;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.util.Mth;

/**
 * Client models of the land animals: the parts of {@link LOTRAnimals1Layers} animated with the old LOTRModel*
 * setRotationAngles code (f = walkAnimationPos, f1 = walkAnimationSpeed, f2 = ageInTicks, f3 = yRot, f4 = xRot)
 * plus the parts the old render() hid. Model.setupAnim resets every part to its layer pose first.
 */
final class LOTRAnimals1Models {
    private static final float PI = Mth.PI;

    private LOTRAnimals1Models() {}

    /** What the old models and renderers read from the entity. */
    static class AnimalState extends EquineRenderState {
        int skin; // random-skin index, or the bear type
        boolean flag; // aurochs enraged / deer male / rabbit eating / lion is the "ticket lion"
        boolean riddenByPlayer;
        boolean chested;
        int carpetColor = -1;
    }

    /** Quadrupeds: a root "head" and legs leg1 (back right), leg2, leg3, leg4 (front left) as in ModelQuadruped. */
    abstract static class Quadruped extends EntityModel<AnimalState> {
        final ModelPart head, leg1, leg2, leg3, leg4;

        Quadruped(ModelPart root) {
            super(root);
            head = root.getChild("head");
            leg1 = root.getChild("leg1");
            leg2 = root.getChild("leg2");
            leg3 = root.getChild("leg3");
            leg4 = root.getChild("leg4");
        }

        /** leg1/leg4 = cos(f * speed) * amount * f1, leg2/leg3 half a cycle later. */
        void walk(AnimalState s, float speed, float amount) {
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            leg1.xRot = Mth.cos(f * speed) * amount * f1;
            leg2.xRot = Mth.cos(f * speed + PI) * amount * f1;
            leg3.xRot = Mth.cos(f * speed + PI) * amount * f1;
            leg4.xRot = Mth.cos(f * speed) * amount * f1;
        }

        static float rad(float degrees) {
            return degrees * Mth.DEG_TO_RAD;
        }
    }

    /** LOTRModelElk: rears like a horse; antlers only on adults. */
    static class Elk extends Quadruped {
        private final ModelPart body, nose;
        private final ModelPart[] antlers = new ModelPart[8];

        Elk(ModelPart root) {
            super(root);
            body = root.getChild("body");
            nose = root.getChild("nose");
            for (int i = 0; i < 4; i++) {
                antlers[i] = head.getChild("antlers_right_" + (i + 1));
                antlers[i + 4] = head.getChild("antlers_left_" + (i + 1));
            }
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            float rear = s.standAnimation, anti = 1.0F - rear;
            head.y = rear * -6.0F + anti * 4.0F;
            head.z = rear * -1.0F + anti * -10.0F;
            head.xRot = anti * (0.34906584F + rad(s.xRot));
            head.yRot = anti * rad(s.yRot);
            if (f1 > 0.2F) {
                head.xRot += Mth.cos(f * 0.3F) * 0.1F * f1;
            }
            nose.x = head.x;
            nose.y = head.y;
            nose.z = head.z;
            nose.xRot = head.xRot;
            nose.yRot = head.yRot;
            nose.zRot = head.zRot;
            body.xRot = rear * -0.7853982F;
            float legRotation = Mth.cos(f * 0.4F + PI) * f1;
            float f17 = -1.0471976F, f18 = 0.2617994F * rear, f19 = Mth.cos(s.ageInTicks * 0.4F + PI);
            leg4.y = -2.0F * rear + 4.0F * anti;
            leg4.z = -2.0F * rear + -6.0F * anti;
            leg3.y = leg4.y;
            leg3.z = leg4.z;
            leg1.xRot = f18 + legRotation * anti;
            leg2.xRot = f18 + -legRotation * anti;
            leg3.xRot = (f17 - f19) * rear + -legRotation * 0.8F * anti;
            leg4.xRot = (f17 + f19) * rear + legRotation * 0.8F * anti;
            // old: antlers shown when the (gradually growing) horse size > 0.75; here only adult/baby is known
            for (ModelPart antler : antlers) {
                antler.visible = !s.isBaby;
            }
        }
    }

    /** LOTRModelBoar = 1.7.10 ModelPig + tusks (adults only). */
    static class Boar extends Quadruped {
        private final ModelPart body, tusks;

        Boar(ModelPart root) {
            super(root);
            body = root.getChild("body");
            tusks = head.getChild("tusks");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = rad(s.xRot);
            head.yRot = rad(s.yRot);
            body.xRot = PI / 2.0F;
            walk(s, 0.6662F, 1.4F);
            tusks.visible = !s.isBaby;
        }
    }

    /** LOTRModelRhino: calves have no horns and no neck. */
    static class Rhino extends Quadruped {
        private final ModelPart neck, tail, horn1, horn2;

        Rhino(ModelPart root) {
            super(root);
            neck = root.getChild("neck");
            tail = root.getChild("tail");
            horn1 = head.getChild("horn1");
            horn2 = head.getChild("horn2");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            head.xRot = 0.20943951F + Mth.cos(f * 0.2F) * 0.3F * f1 + rad(s.xRot);
            head.yRot = rad(s.yRot);
            neck.xRot = head.xRot;
            neck.yRot = head.yRot;
            neck.zRot = head.zRot;
            tail.xRot = 0.6981317F + Mth.cos(f * 0.3F) * 0.5F * f1;
            walk(s, 0.4F, 1.0F);
            horn1.visible = horn2.visible = neck.visible = !s.isBaby;
        }
    }

    /** LOTRModelCamel: calves have no humps; the chest shows on chested adults. */
    static class Camel extends Quadruped {
        private final ModelPart humps, tail, chest;

        Camel(ModelPart root) {
            super(root);
            humps = root.getChild("humps");
            tail = root.getChild("tail");
            chest = root.getChild("chest");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            head.xRot = s.xRot / 57.29578F + Mth.cos(f * 0.3331F) * 0.1F * f1;
            head.yRot = s.yRot / 57.29578F;
            walk(s, 0.6662F, 0.8F);
            tail.zRot = 0.1F * Mth.cos(f * 0.3331F + PI) * f1;
            humps.visible = !s.isBaby;
            chest.visible = !s.isBaby && s.chested;
        }
    }

    /** LOTRModelGiraffe: a player rider gets the neck laid forward so it does not block the view. */
    static class Giraffe extends Quadruped {
        private final ModelPart neck, tail;

        Giraffe(ModelPart root) {
            super(root);
            neck = root.getChild("neck");
            tail = root.getChild("tail");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            walk(s, 0.6662F, 0.5F * 1.4F);
            tail.zRot = 0.2F * Mth.cos(s.walkAnimationPos * 0.6662F + PI) * 1.4F * s.walkAnimationSpeed;
            if (s.riddenByPlayer) {
                head.x = 0.0F;
                head.y = 25.0F;
                head.z = -48.0F;
                neck.xRot = PI / 2.0F;
                neck.yRot = 0.0F;
                head.xRot = 0.0F;
                head.yRot = 0.0F;
            } else {
                head.x = 0.0F;
                head.y = -14.0F;
                head.z = -7.0F;
                neck.xRot = head.xRot = 0.17453294F + s.xRot / 57.29578F;
                neck.yRot = head.yRot = s.yRot / 57.29578F;
            }
        }
    }

    /** LOTRModelAurochs (also the kine of Araw): lowers its head when enraged; calves have no horns. */
    static class Aurochs extends Quadruped {
        private final ModelPart horns, hornLeft1, hornLeft2, hornRight1, hornRight2;

        Aurochs(ModelPart root) {
            super(root);
            horns = head.getChild("horns");
            hornLeft1 = horns.getChild("horn_left1");
            hornLeft2 = hornLeft1.getChild("horn_left2");
            hornRight1 = horns.getChild("horn_right1");
            hornRight2 = hornRight1.getChild("horn_right2");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            head.xRot = rad(s.xRot) + (s.flag ? 0.2617994F : 0.0F) + Mth.cos(f * 0.2F) * f1 * 0.4F;
            head.yRot = rad(s.yRot);
            hornLeft1.zRot = 0.43633232F;
            hornLeft2.zRot = 0.2617994F;
            hornRight1.zRot = -hornLeft1.zRot;
            hornRight2.zRot = -hornLeft2.zRot;
            hornLeft1.yRot = -0.43633232F;
            hornRight1.yRot = -hornLeft1.yRot;
            hornRight1.xRot = hornLeft1.xRot = 0.61086524F;
            walk(s, 0.4F, 0.8F);
            horns.visible = !s.isBaby;
        }
    }

    /** LOTRModelBear. */
    static class Bear extends Quadruped {
        private final ModelPart nose;

        Bear(ModelPart root) {
            super(root);
            nose = head.getChild("nose");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = 0.17453292F + rad(s.xRot);
            head.yRot = rad(s.yRot);
            walk(s, 0.6662F, 1.0F);
            nose.z = s.isBaby ? 3.0F : 0.0F;
        }
    }

    /** LOTRModelLion (lion and lioness); cubs have no mane. */
    static class Lion extends Quadruped {
        private final ModelPart mane, tail;

        Lion(ModelPart root) {
            super(root);
            mane = root.getChild("mane");
            tail = root.getChild("tail");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = rad(s.xRot);
            head.yRot = rad(s.yRot);
            mane.xRot = head.xRot;
            mane.yRot = head.yRot;
            walk(s, 0.6662F, 1.0F);
            tail.xRot = -1.0471976F + Mth.cos(s.walkAnimationPos * 0.3F) * 0.5F * s.walkAnimationSpeed;
            mane.visible = !s.isBaby;
        }
    }

    /** LOTRModelLionOld: the original lion, kept for a lion named "ticket lion". */
    static class LionOld extends Quadruped {
        private final ModelPart headwear, mane, body;

        LionOld(ModelPart root) {
            super(root);
            headwear = root.getChild("headwear");
            mane = root.getChild("mane");
            body = root.getChild("body");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = rad(s.xRot);
            head.yRot = rad(s.yRot);
            headwear.xRot = mane.xRot = head.xRot;
            headwear.yRot = mane.yRot = head.yRot;
            body.xRot = 1.5707964F;
            walk(s, 0.6662F, 1.4F);
            mane.visible = !s.isBaby;
        }
    }

    /** LOTRModelDeer: stags have antlers; the lower legs bend against the upper legs. */
    static class Deer extends Quadruped {
        private final ModelPart tail, antlers;
        private final ModelPart[] feet = new ModelPart[4];

        Deer(ModelPart root) {
            super(root);
            tail = root.getChild("tail");
            antlers = head.getChild("antlers");
            ModelPart[] legs = {leg1, leg2, leg3, leg4};
            for (int i = 0; i < 4; i++) {
                feet[i] = legs[i].getChild("leg" + (i + 1) + "_foot");
            }
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = 0.5235988F + rad(s.xRot);
            head.yRot = rad(s.yRot);
            walk(s, 0.8F, 1.4F);
            ModelPart[] legs = {leg1, leg2, leg3, leg4};
            for (int i = 0; i < 4; i++) {
                feet[i].xRot = legs[i].xRot * -0.6F;
            }
            tail.xRot = -0.87266463F;
            antlers.visible = s.flag && !s.isBaby;
        }
    }

    /** LOTRModelDikDik. */
    static class DikDik extends Quadruped {
        DikDik(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = s.xRot / 57.29578F;
            head.yRot = s.yRot / 57.29578F;
            walk(s, 0.6662F, 1.4F);
        }
    }

    /** LOTRModelGemsbok (also the white oryx); calves have no horns. */
    static class Gemsbok extends Quadruped {
        private final ModelPart neck, tail, leftHorn, rightHorn, earLeft, earRight;

        Gemsbok(ModelPart root) {
            super(root);
            neck = root.getChild("neck");
            tail = root.getChild("tail");
            leftHorn = root.getChild("left_horn");
            rightHorn = root.getChild("right_horn");
            earLeft = root.getChild("ear_left");
            earRight = root.getChild("ear_right");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            head.xRot = rad(s.xRot) + 0.4014257F;
            head.yRot = rad(s.yRot);
            neck.xRot = -1.0646508F;
            neck.yRot = head.yRot * 0.7F;
            for (ModelPart p : new ModelPart[] {rightHorn, leftHorn, earLeft, earRight}) {
                p.xRot = head.xRot;
                p.yRot = head.yRot;
            }
            walk(s, 0.6662F, 1.4F);
            tail.xRot = 0.29670597F;
            leftHorn.visible = rightHorn.visible = !s.isBaby;
        }
    }

    /** LOTRModelRabbit: hops; tilts its head down while eating a crop. */
    static class Rabbit extends EntityModel<AnimalState> {
        private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg;

        Rabbit(ModelPart root) {
            super(root);
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        @Override
        public void setupAnim(AnimalState s) {
            super.setupAnim(s);
            float f = s.walkAnimationPos, f1 = s.walkAnimationSpeed;
            body.xRot = 0.7853982F;
            head.xRot = -0.7853982F;
            rightArm.xRot = -0.9599311F;
            leftArm.xRot = -0.9599311F;
            float f6 = 0.7853982F * f1; // the April-fools variant (f6 * ageInTicks) is dropped
            body.xRot += f6;
            head.xRot -= f6;
            rightArm.xRot -= f6;
            leftArm.xRot -= f6;
            if (s.flag) {
                float f7 = 0.5235988F;
                body.xRot += f7;
                rightArm.xRot += f7;
                leftArm.xRot += f7;
                head.xRot += f7 * 2.0F;
            } else {
                head.xRot += s.xRot / 57.295776F;
                head.yRot = Mth.cos(head.xRot) * s.yRot / 57.295776F;
                head.zRot = Mth.sin(head.xRot) * s.yRot / 57.295776F;
            }
            rightArm.xRot += Mth.cos(f * 0.6662F + PI) * f1;
            leftArm.xRot += Mth.cos(f * 0.6662F) * f1;
            body.zRot = Mth.cos(f * 0.6662F) * f1 * 0.3F;
            rightLeg.xRot = 0.2617994F + Mth.cos(f * 0.6662F) * 1.4F * f1;
            leftLeg.xRot = 0.2617994F + Mth.cos(f * 0.6662F + PI) * 1.4F * f1;
        }
    }
}
