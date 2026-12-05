package lotr;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** LOTRBlockWood/Wood2, LOTRBlockLeaves/Leaves2, LOTRBlockSapling/Sapling2 metadata variants, one block each. */
@Mod(LOTR.MODID)
public class LOTRWood {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        for (String n : new String[] {"shire_pine", "mallorn", "mirk_oak", "charred", "lebethron", "beech", "holly", "banana"}) {
            var log = BLOCKS.registerBlock(n + "_log", RotatedPillarBlock::new,
                    p -> p.strength(2f).sound(SoundType.WOOD).ignitedByLava());
            ITEMS.registerSimpleBlockItem(n + "_log", log);
        }
        // mirk_oak_red has leaves and sapling only (no log of its own); charred has neither
        for (String n : new String[] {"shire_pine", "mallorn", "mirk_oak", "mirk_oak_red", "lebethron", "beech", "holly", "banana"}) {
            var leaves = BLOCKS.registerBlock(n + "_leaves", p -> new LeavesBlock(AmbientLeavesBlockSoundPlayer.noAmbientSound(), p),
                    p -> p.strength(0.2f).sound(SoundType.GRASS).noOcclusion().isSuffocating((s, l, pos) -> false)
                            .isViewBlocking((s, l, pos, a) -> false).ignitedByLava().pushReaction(PushReaction.POPPED));
            ITEMS.registerSimpleBlockItem(n + "_leaves", leaves);
            var key = ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath(LOTR.MODID, n + "_tree"));
            var grower = new TreeGrower(n, WeightedList.of(key), WeightedList.of(), WeightedList.of(), key);
            var sapling = BLOCKS.registerBlock(n + "_sapling", p -> new SaplingBlock(grower, p) {},
                    p -> p.noCollision().randomTicks().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.POPPED));
            ITEMS.registerSimpleBlockItem(n + "_sapling", sapling);
        }
    }

    public LOTRWood(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }
}
