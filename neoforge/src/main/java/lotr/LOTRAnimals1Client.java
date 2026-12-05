package lotr;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import lotr.LOTRAnimals1Models.AnimalState;
import net.minecraft.client.model.BabyModelTransform;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.equine.EquineSaddleModel;
import net.minecraft.client.model.animal.equine.HorseModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractHorseRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SimpleEquipmentLayer;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Renderers of the land animals (old LOTRRender* classes): textures, random skins, render scale, shadow, saddle,
 * camel carpet and mount armor passes. Horse and shire pony use the vanilla horse renderer (variants, markings, armor).
 */
@Mod(value = LOTR.MODID, dist = Dist.CLIENT)
public class LOTRAnimals1Client {
    private static final Identifier ZEBRA = tex("zebra/zebra");
    /** Models whose old child render moved the head on its own (they get a "baby" layer). */
    private static final Set<String> BABY_LAYERS = Set.of("boar", "rhino", "aurochs", "bear", "lion", "lion_old");

    public LOTRAnimals1Client(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, LOTRAnimals1Client::layers);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, LOTRAnimals1Client::renderers);
    }

    private static Identifier tex(String path) {
        return LOTRAnimals1.id("textures/entity/" + path + ".png");
    }

    private static ModelLayerLocation loc(String model, String layer) {
        return new ModelLayerLocation(LOTRAnimals1.id(model), layer);
    }

    // ------------------------------------------------------------------ layers

    private static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        // old child render(): head moved by (0, y, z) at full size, everything else at half size (= BabyModelTransform)
        mount(e, "elk", LOTRAnimals1Layers::elk, null);
        mount(e, "boar", LOTRAnimals1Layers::boar, babyHead(4, 4, "head"));
        mount(e, "rhino", LOTRAnimals1Layers::rhino, babyHead(8, 12, "head"));
        mount(e, "camel", LOTRAnimals1Layers::camel, null);
        e.registerLayerDefinition(loc("camel", "carpet"), () -> LOTRAnimals1Layers.camel(new CubeDeformation(0.55F)));
        mount(e, "giraffe", LOTRAnimals1Layers::giraffe, null);
        animal(e, "aurochs", LOTRAnimals1Layers.aurochs(CubeDeformation.NONE), babyHead(8, 6, "head"));
        animal(e, "bear", LOTRAnimals1Layers.bear(CubeDeformation.NONE), babyHead(8, 4, "head"));
        animal(e, "lion", LOTRAnimals1Layers.lion(CubeDeformation.NONE), babyHead(8, 4, "head"));
        animal(e, "lion_old", LOTRAnimals1Layers.lionOld(CubeDeformation.NONE), babyHead(8, 4, "head", "headwear"));
        animal(e, "deer", LOTRAnimals1Layers.deer(CubeDeformation.NONE), null);
        animal(e, "dik_dik", LOTRAnimals1Layers.dikDik(CubeDeformation.NONE), null);
        animal(e, "gemsbok", LOTRAnimals1Layers.gemsbok(CubeDeformation.NONE), null);
        animal(e, "rabbit", LOTRAnimals1Layers.rabbit(CubeDeformation.NONE), null);
    }

    private static BabyModelTransform babyHead(float y, float z, String... headParts) {
        return new BabyModelTransform(false, y, z, Set.of(headParts));
    }

    private static void animal(EntityRenderersEvent.RegisterLayerDefinitions e, String name, LayerDefinition main, @Nullable BabyModelTransform baby) {
        e.registerLayerDefinition(loc(name, "main"), () -> main);
        if (baby != null) {
            e.registerLayerDefinition(loc(name, "baby"), () -> main.apply(baby));
        }
    }

    /** Mounts also get the old 0.5-inflated saddle pass model. */
    private static void mount(EntityRenderersEvent.RegisterLayerDefinitions e, String name, Function<CubeDeformation, LayerDefinition> layer,
            @Nullable BabyModelTransform baby) {
        animal(e, name, layer.apply(CubeDeformation.NONE), baby);
        e.registerLayerDefinition(loc(name, "saddle"), () -> layer.apply(new CubeDeformation(0.5F)));
    }

    // ------------------------------------------------------------------ renderers

    private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(LOTRAnimals1.HORSE.get(), HorseRenderer::new);
        e.registerEntityRenderer(LOTRAnimals1.SHIRE_PONY.get(), HorseRenderer::new); // smaller through its scale attribute
        e.registerEntityRenderer(LOTRAnimals1.ZEBRA.get(), ZebraRenderer::new);
        e.registerEntityRenderer(LOTRAnimals1.ELK.get(), c -> mount(c, "elk", LOTRAnimals1Models.Elk::new, 0.5F, 1.0F,
                s -> tex("elk/" + s.skin), (elk, s) -> s.skin = randomSkin(elk, "lotr:mob/elk/elk", 3), true));
        e.registerEntityRenderer(LOTRAnimals1.BOAR.get(), c -> mount(c, "boar", LOTRAnimals1Models.Boar::new, 0.7F, 1.0F,
                s -> tex("boar/boar"), (b, s) -> {}, true));
        e.registerEntityRenderer(LOTRAnimals1.RHINO.get(), c -> mount(c, "rhino", LOTRAnimals1Models.Rhino::new, 0.5F, 1.0F,
                s -> tex("rhino/rhino"), (r, s) -> {}, true));
        e.registerEntityRenderer(LOTRAnimals1.GIRAFFE.get(), c -> mount(c, "giraffe", LOTRAnimals1Models.Giraffe::new, 0.5F, 1.0F,
                s -> tex("giraffe/giraffe"), (g, s) -> {}, false));
        e.registerEntityRenderer(LOTRAnimals1.CAMEL.get(), c -> {
            AnimalRenderer<LOTRAnimals1.Camel> r = mount(c, "camel", LOTRAnimals1Models.Camel::new, 0.5F, 1.25F, s -> tex("camel/camel"),
                    (camel, s) -> {
                        s.chested = camel.hasChest();
                        s.carpetColor = camel.getCarpetColor();
                    }, false);
            r.addLayer(new CarpetLayer(r, new LOTRAnimals1Models.Camel(c.bakeLayer(loc("camel", "carpet")))));
            return r;
        });
        e.registerEntityRenderer(LOTRAnimals1.AUROCHS.get(), c -> new AnimalRenderer<LOTRAnimals1.Aurochs>(c, "aurochs",
                LOTRAnimals1Models.Aurochs::new, 0.5F, 1.0F, s -> tex("aurochs/" + s.skin),
                (a, s) -> {
                    s.skin = randomSkin(a, "lotr:mob/aurochs", 4);
                    s.flag = a.isEnraged();
                }));
        e.registerEntityRenderer(LOTRAnimals1.KINE_ARAW.get(), c -> new AnimalRenderer<LOTRAnimals1.Aurochs>(c, "aurochs",
                LOTRAnimals1Models.Aurochs::new, 0.5F, 1.15F, s -> tex("kine_araw/" + s.skin),
                (a, s) -> {
                    s.skin = randomSkin(a, "lotr:mob/kineAraw", 2);
                    s.flag = a.isEnraged();
                }));
        e.registerEntityRenderer(LOTRAnimals1.BEAR.get(), c -> new AnimalRenderer<LOTRAnimals1.Bear>(c, "bear",
                LOTRAnimals1Models.Bear::new, 0.5F, 1.2F, s -> tex("bear/" + LOTRAnimals1.Bear.TYPES[s.skin]), (b, s) -> s.skin = b.getBearType()));
        e.registerEntityRenderer(LOTRAnimals1.LION.get(), c -> new LionRenderer(c, tex("lion/lion")));
        e.registerEntityRenderer(LOTRAnimals1.LIONESS.get(), c -> new LionRenderer(c, tex("lion/lioness")));
        e.registerEntityRenderer(LOTRAnimals1.DEER.get(), c -> new AnimalRenderer<LOTRAnimals1.Deer>(c, "deer",
                LOTRAnimals1Models.Deer::new, 0.5F, 1.0F, s -> tex("deer/" + s.skin),
                (d, s) -> {
                    s.skin = randomSkin(d, "lotr:mob/deer", 2);
                    s.flag = d.isMale();
                }));
        e.registerEntityRenderer(LOTRAnimals1.GEMSBOK.get(), c -> new AnimalRenderer<LOTRAnimals1.Gemsbok>(c, "gemsbok",
                LOTRAnimals1Models.Gemsbok::new, 0.5F, 1.0F, s -> tex("gemsbok/gemsbok"), (g, s) -> {}));
        e.registerEntityRenderer(LOTRAnimals1.WHITE_ORYX.get(), c -> new AnimalRenderer<LOTRAnimals1.Gemsbok>(c, "gemsbok",
                LOTRAnimals1Models.Gemsbok::new, 0.5F, 0.9F, s -> tex("white_oryx/" + s.skin),
                (o, s) -> s.skin = randomSkin(o, "lotr:mob/whiteOryx", 3)));
        e.registerEntityRenderer(LOTRAnimals1.DIK_DIK.get(), c -> new AnimalRenderer<LOTRAnimals1.DikDik>(c, "dik_dik",
                LOTRAnimals1Models.DikDik::new, 0.8F, 1.0F, s -> tex("dik_dik/" + s.skin),
                (d, s) -> s.skin = randomSkin(d, "lotr:mob/dikdik", 3)));
        e.registerEntityRenderer(LOTRAnimals1.RABBIT.get(), c -> new AnimalRenderer<LOTRAnimals1.Rabbit>(c, "rabbit",
                LOTRAnimals1Models.Rabbit::new, 0.3F, 0.75F, s -> tex("rabbit/" + s.skin),
                (r, s) -> {
                    s.skin = randomSkin(r, "lotr:mob/rabbit", 5);
                    s.flag = r.isEating();
                }));
    }

    /** LOTRRandomSkins.getRandomSkin: a skin index fixed by the entity UUID and the old skin folder name. */
    static int randomSkin(Entity entity, String oldSkinPath, int count) {
        long hash = oldSkinPath.hashCode();
        long l = entity.getUUID().getLeastSignificantBits();
        l = l * 39603773L ^ l * 6583690632L ^ hash;
        l = l * hash * 2906920L + l * 65936063L;
        return new Random(l).nextInt(count);
    }

    private static <T extends AbstractHorse> AnimalRenderer<T> mount(EntityRendererProvider.Context c, String name,
            Function<ModelPart, EntityModel<AnimalState>> model, float shadow, float scale, Function<AnimalState, Identifier> texture,
            BiConsumer<T, AnimalState> extract, boolean armor) {
        AnimalRenderer<T> r = new AnimalRenderer<>(c, name, model, shadow, scale, texture, extract);
        if (armor) { // LOTRItemMountArmor, drawn over the skin like the old layered texture
            r.addLayer(new SimpleEquipmentLayer<>(r, c.getEquipmentRenderer(), EquipmentClientInfo.LayerType.HORSE_BODY, s -> s.bodyArmorItem,
                    model.apply(c.bakeLayer(loc(name, "main"))), null, 1));
        }
        r.addLayer(new TextureLayer(r, model.apply(c.bakeLayer(loc(name, "saddle"))), tex(name + "/saddle"), s -> !s.saddle.isEmpty()));
        return r;
    }

    /**
     * One old RenderLiving: adult model, a "baby" layer model if the old model moved the head separately (otherwise the
     * whole adult model is drawn at half size), preRenderCallback scale and shadow size.
     */
    static class AnimalRenderer<T extends Mob> extends MobRenderer<T, AnimalState, EntityModel<AnimalState>> {
        private final EntityModel<AnimalState> adult;
        private final @Nullable EntityModel<AnimalState> baby;
        private final float scale;
        private final Function<AnimalState, Identifier> texture;
        private final BiConsumer<T, AnimalState> extract;

        AnimalRenderer(EntityRendererProvider.Context c, String name, Function<ModelPart, EntityModel<AnimalState>> model, float shadow,
                float scale, Function<AnimalState, Identifier> texture, BiConsumer<T, AnimalState> extract) {
            super(c, model.apply(c.bakeLayer(loc(name, "main"))), shadow);
            this.adult = this.model;
            this.baby = BABY_LAYERS.contains(name) ? model.apply(c.bakeLayer(loc(name, "baby"))) : null;
            this.scale = scale;
            this.texture = texture;
            this.extract = extract;
        }

        EntityModel<AnimalState> pick(AnimalState s) {
            return s.isBaby && baby != null ? baby : adult;
        }

        @Override
        public void submit(AnimalState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            model = pick(s);
            super.submit(s, poseStack, collector, camera);
        }

        @Override
        protected void scale(AnimalState s, PoseStack poseStack) {
            float f = s.isBaby && baby == null ? scale * 0.5F : scale;
            poseStack.scale(f, f, f);
        }

        @Override
        public Identifier getTextureLocation(AnimalState s) {
            return texture.apply(s);
        }

        @Override
        public AnimalState createRenderState() {
            return new AnimalState();
        }

        @Override
        public void extractRenderState(T entity, AnimalState s, float partialTicks) {
            super.extractRenderState(entity, s, partialTicks);
            if (entity instanceof AbstractHorse h) {
                s.saddle = h.getItemBySlot(EquipmentSlot.SADDLE).copy();
                s.bodyArmorItem = h.getBodyArmorItem().copy();
                s.isRidden = h.isVehicle();
                s.standAnimation = h.getStandAnim(partialTicks);
                s.riddenByPlayer = h.getFirstPassenger() instanceof Player;
            }
            extract.accept(entity, s);
        }
    }

    /** LOTRRenderLion: lion or lioness skin, or the original lion model and skin for one named "ticket lion". */
    static class LionRenderer extends AnimalRenderer<LOTRAnimals1.Lion> {
        private static final Identifier TICKET = tex("lion/ticket_lion");
        private final EntityModel<AnimalState> ticket, ticketBaby;

        LionRenderer(EntityRendererProvider.Context c, Identifier skin) {
            super(c, "lion", LOTRAnimals1Models.Lion::new, 0.5F, 1.0F, s -> s.flag ? TICKET : skin,
                    (lion, s) -> s.flag = lion.getCustomName() != null && "ticket lion".equalsIgnoreCase(lion.getCustomName().getString()));
            ticket = new LOTRAnimals1Models.LionOld(c.bakeLayer(loc("lion_old", "main")));
            ticketBaby = new LOTRAnimals1Models.LionOld(c.bakeLayer(loc("lion_old", "baby")));
        }

        @Override
        EntityModel<AnimalState> pick(AnimalState s) {
            return s.flag ? (s.isBaby ? ticketBaby : ticket) : super.pick(s);
        }
    }

    /** A shouldRenderPass with the inflated pass model and its own texture (saddles). */
    static class TextureLayer extends RenderLayer<AnimalState, EntityModel<AnimalState>> {
        private final EntityModel<AnimalState> model;
        private final Identifier texture;
        private final java.util.function.Predicate<AnimalState> show;

        TextureLayer(RenderLayerParent<AnimalState, EntityModel<AnimalState>> parent, EntityModel<AnimalState> model, Identifier texture,
                java.util.function.Predicate<AnimalState> show) {
            super(parent);
            this.model = model;
            this.texture = texture;
            this.show = show;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AnimalState s, float yRot, float xRot) {
            if (!s.isBaby && show.test(s)) {
                coloredCutoutModelCopyLayerRender(model, texture, poseStack, collector, light, s, -1, 2);
            }
        }
    }

    /** LOTRRenderCamel carpet pass: carpet_base tinted with the carpet's dye colour, carpet_overlay on top untinted. */
    static class CarpetLayer extends RenderLayer<AnimalState, EntityModel<AnimalState>> {
        private static final Identifier BASE = tex("camel/carpet_base"), OVERLAY = tex("camel/carpet_overlay");
        private final EntityModel<AnimalState> model;

        CarpetLayer(RenderLayerParent<AnimalState, EntityModel<AnimalState>> parent, EntityModel<AnimalState> model) {
            super(parent);
            this.model = model;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AnimalState s, float yRot, float xRot) {
            if (!s.isBaby && s.carpetColor != -1) {
                coloredCutoutModelCopyLayerRender(model, BASE, poseStack, collector, light, s, ARGB.opaque(s.carpetColor), 3);
                coloredCutoutModelCopyLayerRender(model, OVERLAY, poseStack, collector, light, s, -1, 4);
            }
        }
    }

    /** LOTRRenderZebra: the vanilla horse model with the zebra skin; foals are the adult model at half size. */
    static class ZebraRenderer extends AbstractHorseRenderer<LOTRAnimals1.Zebra, EquineRenderState, HorseModel> {
        ZebraRenderer(EntityRendererProvider.Context c) {
            super(c, new HorseModel(c.bakeLayer(ModelLayers.HORSE)), new HorseModel(c.bakeLayer(ModelLayers.HORSE)));
            // old zebra armor was never drawn (its renderer skipped the layered armor texture), so only the saddle
            addLayer(new SimpleEquipmentLayer<>(this, c.getEquipmentRenderer(), EquipmentClientInfo.LayerType.HORSE_SADDLE, s -> s.saddle,
                    new EquineSaddleModel(c.bakeLayer(ModelLayers.HORSE_SADDLE)), null, 2));
        }

        @Override
        protected void scale(EquineRenderState s, PoseStack poseStack) {
            if (s.isBaby) {
                poseStack.scale(0.5F, 0.5F, 0.5F);
            }
        }

        @Override
        public Identifier getTextureLocation(EquineRenderState s) {
            return ZEBRA;
        }

        @Override
        public EquineRenderState createRenderState() {
            return new EquineRenderState();
        }
    }
}
