package lotr;

import java.util.function.Function;
import lotr.LOTRPlants2Blocks.BerryBush;
import lotr.LOTRPlants2Blocks.Corn;
import lotr.LOTRPlants2Blocks.GrapeSeeds;
import lotr.LOTRPlants2Blocks.Grapevine;
import lotr.LOTRPlants2Blocks.GrapevinePost;
import lotr.LOTRPlants2Blocks.HangingFruit;
import lotr.LOTRPlants2Blocks.JungleGrass;
import lotr.LOTRPlants2Blocks.MarshLights;
import lotr.LOTRPlants2Blocks.MorgulShroom;
import lotr.LOTRPlants2Blocks.Plant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.OffsetType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plants missing from LOTRPlants: more flowers, berry bushes, corn, grapevines, hanging fruit, jungle mud/grass, vines, crops. */
@Mod(LOTR.MODID)
public class LOTRPlants2 {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    // registered by LOTRFood
    private static final DeferredItem<Item> CORN = DeferredItem.createItem(id("corn"));

    static final DeferredBlock<Block> JUNGLE_MUD = simple("jungle_mud", p -> p.strength(0.5f).sound(SoundType.GRAVEL));
    static final DeferredBlock<GrapevinePost> GRAPEVINE_POST = block("grapevine_post", p -> new GrapevinePost(p.strength(2f, 5f).sound(SoundType.WOOD)));
    static final DeferredBlock<HangingFruit> BANANA = BLOCKS.registerBlock("banana",
            p -> new HangingFruit(fruitProps(p), Block.box(6, 3, 0, 10, 15, 4)));
    static final DeferredBlock<HangingFruit> DATE = BLOCKS.registerBlock("date",
            p -> new HangingFruit(fruitProps(p), Block.box(6, 5, 0, 10, 11, 4)));

    static {
        // LOTRBlockFlower singles (flaxPlant / pipeweedPlant are the wild plants; the crops already own flax_plant / pipeweed_plant)
        for (String n : new String[] {"wild_flax", "bluebell", "asphodel", "dwarfwort", "blackroot", "marigold", "lavender"}) {
            plant(n, p -> new FlowerBlock(MobEffects.SATURATION, 4f, p));
        }
        plant("wild_pipeweed", p -> new FlowerBlock(MobEffects.SATURATION, 4f, p) {
            @Override
            public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
                if (r.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, pos.getX() + Mth.randomBetween(r, 0.1f, 0.9f),
                            pos.getY() + Mth.randomBetween(r, 0.5f, 0.75f), pos.getZ() + Mth.randomBetween(r, 0.1f, 0.9f), 0, 0, 0);
                }
            }
        });
        plant("clover", p -> new Plant(p.offsetType(OffsetType.XZ).replaceable(), Block.column(9.6, 0, 6.4), s -> s.is(BlockTags.SUPPORTS_VEGETATION)));
        plant("four_leaf_clover", p -> new Plant(p.offsetType(OffsetType.XZ), Block.column(9.6, 0, 6.4), s -> s.is(BlockTags.SUPPORTS_VEGETATION)));
        plant("arid_grass", p -> new Plant(p.replaceable(), Block.column(12.8, 0, 12.8),
                s -> s.is(BlockTags.SUPPORTS_VEGETATION) || s.is(BlockTags.SAND)));
        plant("corn_stalks", p -> new Corn(p.randomTicks(), CORN));

        var shroom = block("morgul_shroom", p -> new MorgulShroom(plantProps(p).randomTicks()));
        // 1.7.10: Mordor-aligned players got 4 food / 0.4 saturation; everyone else only poison. No alignment system yet.
        ITEMS.registerItem("morgul_shroom", p -> new BlockItem(shroom.get(),
                p.food(food(0, 0f), consume(new MobEffectInstance(MobEffects.POISON, 80), 1f))));
        BLOCKS.registerBlock("marsh_lights", p -> new MarshLights(p.noCollision().instabreak().noLootTable().replaceable()
                .pushReaction(PushReaction.POPPED)));

        ITEMS.registerItem("banana", p -> new BlockItem(BANANA.get(), p.food(food(2, 0.5f))));
        ITEMS.registerItem("date", p -> new BlockItem(DATE.get(), p.food(food(2, 0.3f))));

        for (String berry : new String[] {"blueberry", "blackberry", "raspberry", "cranberry", "elderberry", "wildberry"}) {
            // LOTRItemBerry: 2 food, 0.2 saturation; wildberries poison for 3-6 s (fixed to the 4.5 s average here)
            var item = berry.equals("wildberry")
                    ? ITEMS.registerSimpleItem(berry, p -> p.food(food(2, 0.2f), consume(new MobEffectInstance(MobEffects.POISON, 90), 1f)))
                    : ITEMS.registerSimpleItem(berry, p -> p.food(food(2, 0.2f)));
            ITEMS.registerSimpleBlockItem(block(berry + "_bush", p -> new BerryBush(p.strength(0.4f).sound(SoundType.GRASS).noOcclusion(), item)));
        }

        ITEMS.registerSimpleBlockItem(block("thatch_flooring", p -> new CarpetBlock(p.strength(0.2f).sound(SoundType.GRASS))));
        for (String n : new String[] {"willow_vines", "mirkwood_vines"}) {
            ITEMS.registerSimpleBlockItem(block(n, p -> new VineBlock(p.replaceable().noCollision().randomTicks().strength(0.2f)
                    .sound(SoundType.GRASS).ignitedByLava().pushReaction(PushReaction.POPPED))));
        }

        // Grass / dirt family (shovel tags + hoe tilling data map live in data/)
        ITEMS.registerSimpleBlockItem(simple("elvengrass", p -> p.strength(3f).sound(SoundType.GRASS)));
        ITEMS.registerSimpleBlockItem(JUNGLE_MUD);
        ITEMS.registerSimpleBlockItem(simple("barren_jungle_mud", p -> p.strength(0.5f).sound(SoundType.GRAVEL)));
        ITEMS.registerSimpleBlockItem(block("jungle_grass", p -> new JungleGrass(p.strength(0.6f).sound(SoundType.GRASS).randomTicks())));
        ITEMS.registerSimpleBlockItem(block("jungle_mud_farmland", p -> new FarmlandBlock(JUNGLE_MUD.get(),
                p.strength(0.6f).sound(SoundType.GRAVEL).randomTicks().isSuffocating((s, l, q) -> true))));
        ITEMS.registerSimpleBlockItem(simple("dirt_path", p -> p.strength(0.5f).sound(SoundType.GRAVEL)));
        ITEMS.registerSimpleBlockItem(simple("jungle_mud_path", p -> p.strength(0.5f).sound(SoundType.GRAVEL)));

        // LOTRBlockCoralReef: hurts land mobs walking on it (like cactus, 0.5)
        ITEMS.registerSimpleBlockItem(block("coral_reef", p -> new Block(p.strength(1f, 5f).sound(SoundType.STONE).requiresCorrectToolForDrops()) {
            @Override
            public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
                if (level instanceof ServerLevel server && entity instanceof LivingEntity && !(entity instanceof WaterAnimal)) {
                    entity.hurtServer(server, level.damageSources().cactus(), 0.5f);
                }
                super.stepOn(level, pos, state, entity);
            }
        }));

        crop("leek_plant", "leek", food(2, 0.3f), null);
        crop("yam_plant", "yam", food(1, 0.4f), consume(new MobEffectInstance(MobEffects.HUNGER, 300), 0.4f));

        ITEMS.registerSimpleBlockItem(GRAPEVINE_POST);
        grapevine("red_grapevine", "red_grape_seeds");
        grapevine("green_grapevine", "green_grape_seeds");
    }

    public LOTRPlants2(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, name);
    }

    private static Properties plantProps(Properties p) {
        return p.noCollision().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.POPPED);
    }

    private static Properties fruitProps(Properties p) {
        return p.strength(0f, 1f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.POPPED);
    }

    private static FoodProperties food(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
    }

    private static Consumable consume(MobEffectInstance effect, float chance) {
        return Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(effect, chance)).build();
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<Properties, B> factory) {
        return BLOCKS.registerBlock(name, factory);
    }

    private static DeferredBlock<Block> simple(String name, java.util.function.UnaryOperator<Properties> props) {
        return BLOCKS.registerSimpleBlock(name, props);
    }

    private static void plant(String name, Function<Properties, ? extends Block> factory) {
        ITEMS.registerSimpleBlockItem(name, BLOCKS.registerBlock(name, p -> factory.apply(plantProps(p))));
    }

    /** ItemSeedFood crop: the edible produce is also the seed (same shape as LOTRPlants.crop). */
    private static void crop(String block, String seed, FoodProperties food, Consumable consumable) {
        DeferredItem<Item> seedItem = DeferredItem.createItem(id(seed));
        var crop = block(block, p -> new CropBlock(plantProps(p).randomTicks().sound(SoundType.CROP)) {
            @Override
            protected ItemLike getBaseSeedId() {
                return seedItem.get();
            }
        });
        ITEMS.registerItem(seed, p -> new BlockItem(crop.get(), consumable == null ? p.food(food) : p.food(food, consumable)));
    }

    private static void grapevine(String vine, String seeds) {
        DeferredBlock<Block> vineBlock = DeferredBlock.createBlock(id(vine));
        var seedItem = ITEMS.registerItem(seeds, p -> new GrapeSeeds(p, vineBlock));
        block(vine, p -> new Grapevine(p.instabreak().sound(SoundType.GRASS).randomTicks().noOcclusion()
                .pushReaction(PushReaction.POPPED), seedItem, GRAPEVINE_POST));
    }
}
