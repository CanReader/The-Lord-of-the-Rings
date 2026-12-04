package lotr;

import java.util.function.Function;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Vegetation: flowers, grasses, double flowers, simple crops, thatch (1.7.10 metadata variants -> one block each). */
@Mod(LOTR.MODID)
public class LOTRPlants {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        for (String n : new String[] {"simbelmyne", "shire_heather", "athelas", "niphredil", "elanor", "morgul_flower",
                "red_sand_gem", "yellow_sand_gem", "harad_daisy", "southbells",
                "blue_chrysanthemum", "orange_chrysanthemum", "pink_chrysanthemum", "yellow_chrysanthemum", "white_chrysanthemum"}) {
            plant(n, p -> new FlowerBlock(MobEffects.SATURATION, 4f, p));
        }
        for (String n : new String[] {"short_grass", "flowery_grass", "wheatgrass", "thistle", "nettles", "jungle_sprout",
                "tears_of_yavanna", "fangorns_beard", "huorn_leaf", "elfsong", "sunfruit", "moonflower", "riverweed",
                "mordor_scrub", "withered_moss", "stabbing_thorn", "dead_marsh_plant", "reeds", "dried_reeds"}) {
            plant(n, p -> new BushBlock(p) {});
        }
        for (String n : new String[] {"black_iris", "yellow_iris", "hibiscus", "flame_of_harad"}) {
            plant(n, DoublePlantBlock::new);
        }
        for (String n : new String[] {"thatch", "reed_thatch", "mordor_dirt"}) {
            ITEMS.registerSimpleBlockItem(n, BLOCKS.registerSimpleBlock(n, p -> p.strength(0.5f).sound(n.startsWith("mordor") ? SoundType.GRAVEL : SoundType.GRASS)));
        }

        crop("turnip_plant", "turnip", true, null);
        crop("lettuce_plant", "lettuce", true, null);
        crop("flax_plant", "flax_seeds", false, "flax");
        crop("pipeweed_plant", "pipeweed_seeds", false, "pipeweed_leaf");
    }

    public LOTRPlants(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static Properties plantProps(Properties p) {
        return p.noCollision().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.POPPED);
    }

    private static void plant(String name, Function<Properties, ? extends Block> factory) {
        ITEMS.registerSimpleBlockItem(name, BLOCKS.registerBlock(name, p -> factory.apply(plantProps(p))));
    }

    /** selfSeed: the seed item is also the (edible) produce, e.g. turnip; otherwise a separate produce item is registered. */
    private static void crop(String block, String seed, boolean selfSeed, String produce) {
        @SuppressWarnings("unchecked")
        DeferredItem<Item>[] seedItem = new DeferredItem[1];
        DeferredBlock<Block> b = BLOCKS.registerBlock(block, p -> new CropBlock(plantProps(p).randomTicks().sound(SoundType.CROP)) {
            @Override
            protected ItemLike getBaseSeedId() {
                return seedItem[0].get();
            }
        });
        seedItem[0] = ITEMS.registerItem(seed, p -> new BlockItem(b.get(),
                selfSeed ? p.food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3f).build()) : p));
        if (produce != null) {
            ITEMS.registerSimpleItem(produce);
        }
    }
}
