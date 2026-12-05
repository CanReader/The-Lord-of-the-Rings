package lotr;

import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * LOTRBlockDoor, LOTRBlockTrapdoor, LOTRBlockFenceGate and LOTRBlockFence (fence/fence2/fence3/fenceRotten metadata)
 * for every LOTR planks wood; one block per wood. Vanilla-wood variants (spruce...dark oak) map to vanilla blocks.
 * shortcut: every wood reuses vanilla OAK BlockSetType/WoodType (open/close sounds); register own types if they need distinct ones.
 */
@Mod(LOTR.MODID)
public class LOTRDoorsFences {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // Old hardness: doors/trapdoors 3, fences/gates 2 (resistance 5 -> 3 in modern units); same as vanilla wood
        for (String n : new String[] {"shire_pine", "mallorn", "mirk_oak", "charred", "apple", "pear", "cherry", "mango",
                "lebethron", "beech", "holly", "banana", "maple", "larch", "date_palm", "mangrove",
                "chestnut", "baobab", "cedar", "fir", "pine", "lemon", "orange", "lime", "mahogany", "willow", "cypress",
                "olive", "aspen", "green_oak", "lairelosse", "almond", "rotten",
                "plum", "redwood", "pomegranate", "palm", "dragonblood", "kanuka"}) {
            var door = BLOCKS.registerBlock(n + "_door", p -> new DoorBlock(BlockSetType.OAK, p) {},
                    p -> p.strength(3f).noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED));
            ITEMS.registerItem(n + "_door", p -> new DoubleHighBlockItem(door.get(), p), p -> p.useBlockDescriptionPrefix());
            var trapdoor = BLOCKS.registerBlock(n + "_trapdoor", p -> new TrapDoorBlock(BlockSetType.OAK, p) {},
                    p -> p.strength(3f).noOcclusion().isValidSpawn((s, l, pos, e) -> false).ignitedByLava());
            ITEMS.registerSimpleBlockItem(n + "_trapdoor", trapdoor);
            var fence = BLOCKS.registerBlock(n + "_fence", FenceBlock::new,
                    p -> p.forceSolidOn().strength(2f, 3f).sound(SoundType.WOOD).ignitedByLava());
            ITEMS.registerSimpleBlockItem(n + "_fence", fence);
            var gate = BLOCKS.registerBlock(n + "_fence_gate", p -> new FenceGateBlock(WoodType.OAK, p),
                    p -> p.forceSolidOn().strength(2f, 3f).ignitedByLava());
            ITEMS.registerSimpleBlockItem(n + "_fence_gate", gate);
        }
    }

    public LOTRDoorsFences(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }
}
