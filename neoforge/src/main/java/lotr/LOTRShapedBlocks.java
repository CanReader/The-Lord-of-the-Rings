package lotr;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Stairs, slabs and walls for the LOTRBuildingBlocks families. */
@Mod(LOTR.MODID)
public class LOTRShapedBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        String[] rocks = {"mordor_rock", "gondor_rock", "rohan_rock", "blue_rock", "red_rock", "chalk"};
        String[] bricks = {"mordor_brick", "gondor_brick", "gondor_brick_mossy", "gondor_brick_cracked", "rohan_brick",
                "gondor_brick_carved", "dwarven_brick", "mordor_brick_cracked"};
        String[] planks = {"shire_pine", "mallorn", "mirk_oak", "charred", "apple", "pear", "cherry", "mango",
                "lebethron", "beech", "holly", "banana", "maple", "larch", "date_palm", "mangrove"};
        for (String n : rocks) {
            slab(n + "_slab", true);
            wall(n + "_wall");
        }
        for (String n : bricks) {
            stairs(n + "_stairs", true);
            slab(n + "_slab", true);
            wall(n + "_wall");
        }
        for (String n : planks) {
            stairs(n + "_stairs", false);
            slab(n + "_slab", false);
        }
    }

    public LOTRShapedBlocks(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    // Mineable tags are in data/minecraft/tags/block/mineable/{pickaxe,axe}.json
    private static BlockBehaviour.Properties props(boolean stone) {
        return stone ? BlockBehaviour.Properties.of().strength(1.5f, 10f).sound(SoundType.STONE).requiresCorrectToolForDrops()
                : BlockBehaviour.Properties.of().strength(2f, 5f).sound(SoundType.WOOD);
    }

    // shortcut: stairs use vanilla stone/oak as base state (only affects base-block delegation); avoids registry-order dependency on LOTRBuildingBlocks
    private static void stairs(String name, boolean stone) {
        var base = (stone ? Blocks.STONE : Blocks.OAK_PLANKS).defaultBlockState();
        ITEMS.registerSimpleBlockItem(BLOCKS.registerBlock(name, p -> new StairBlock(base, p), () -> props(stone)));
    }

    private static void slab(String name, boolean stone) {
        ITEMS.registerSimpleBlockItem(BLOCKS.registerBlock(name, SlabBlock::new, () -> props(stone)));
    }

    private static void wall(String name) {
        ITEMS.registerSimpleBlockItem(BLOCKS.registerBlock(name, WallBlock::new, () -> props(true)));
    }
}
