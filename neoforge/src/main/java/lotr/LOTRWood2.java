package lotr;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * LOTRBlockWood3-9/FruitWood with their leaves and saplings, rotten log, planks3, rotten planks, all wood beams,
 * fallen leaves and the corrupt mallorn; one block per old metadata variant.
 */
@Mod(LOTR.MODID)
public class LOTRWood2 {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    /** Fallen leaves of vanilla trees: greyscale vanilla textures, tinted in LOTRWood2Client. */
    static final Map<String, DeferredBlock<CarpetBlock>> FALLEN_VANILLA = new HashMap<>();

    static {
        for (String n : new String[] {"maple", "larch", "date_palm", "mangrove", "apple", "pear", "cherry", "mango",
                "chestnut", "baobab", "cedar", "fir", "pine", "lemon", "orange", "lime", "mahogany", "willow", "cypress", "olive",
                "aspen", "green_oak", "lairelosse", "almond", "plum", "redwood", "pomegranate", "palm", "dragonblood", "kanuka"}) {
            wood(n + "_log");
            wood(n + "_wood_beam");
            block(n + "_leaves", p -> new LeavesBlock(AmbientLeavesBlockSoundPlayer.noAmbientSound(), p),
                    p -> p.strength(0.2f).sound(SoundType.GRASS).noOcclusion().isSuffocating((s, l, pos) -> false)
                            .isViewBlocking((s, l, pos, a) -> false).ignitedByLava().pushReaction(PushReaction.POPPED));
            var key = ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath(LOTR.MODID, n + "_tree"));
            // grower names are one global map and vanilla already uses "cherry" and "mangrove"
            var grower = new TreeGrower("lotr_" + n, WeightedList.of(key), WeightedList.of(), WeightedList.of(), key);
            block(n + "_sapling", p -> new SaplingBlock(grower, p) {},
                    p -> p.noCollision().randomTicks().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.POPPED));
            fallen(n);
        }
        wood("rotten_log");
        for (String n : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "shire_pine", "mallorn",
                "mirk_oak", "charred", "lebethron", "beech", "holly", "banana", "rotten", "rohan", "gold_trimmed_rohan"}) {
            wood(n + "_wood_beam");
        }
        // LOTRBlockPlanksBase: hardness 2, resistance 5
        for (String n : new String[] {"plum", "redwood", "pomegranate", "palm", "dragonblood", "kanuka", "rotten"}) {
            block(n + "_planks", Block::new, p -> p.strength(2f, 5f).sound(SoundType.WOOD).ignitedByLava());
        }
        for (String n : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"}) {
            FALLEN_VANILLA.put(n, fallen(n));
        }
        for (String n : new String[] {"shire_pine", "mallorn", "mirk_oak", "mirk_oak_red", "lebethron", "beech", "holly", "banana"}) {
            fallen(n);
        }
        // placeholder: no Mallorn Ent summoning tile entity or morgul portal particles yet
        block("corrupt_mallorn", p -> new BushBlock(p) {}, p -> p.noCollision().instabreak().sound(SoundType.GRASS)
                .pushReaction(PushReaction.POPPED).lightLevel(s -> 9));
    }

    public LOTRWood2(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<Properties, B> f, UnaryOperator<Properties> props) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, f, props);
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }

    /** Logs and beams (LOTRBlockWoodBase / LOTRBlockWoodBeam): hardness 2, wood. */
    private static void wood(String name) {
        block(name, RotatedPillarBlock::new, p -> p.strength(2f).sound(SoundType.WOOD).ignitedByLava());
    }

    /** LOTRBlockFallenLeaves: hardness 0.2, no collision, drops only when sheared (loot table). */
    private static DeferredBlock<CarpetBlock> fallen(String leaves) {
        return block("fallen_" + leaves + "_leaves", CarpetBlock::new, p -> p.strength(0.2f).sound(SoundType.GRASS)
                .noCollision().noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY));
    }
}
