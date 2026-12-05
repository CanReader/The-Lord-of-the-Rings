package lotr;

import java.util.function.UnaryOperator;

import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Remaining simple 1.7.10 ores (LOTRBlockOre / LOTRBlockOreGem, one block per gem meta) and their dropped items. */
@Mod(LOTR.MODID)
public class LOTROres {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // name, light (old lightLevel * 15), xp min/max (-1 = none), needs a tool (old harvest level >= 1)
        for (String g : new String[] {"topaz", "amethyst", "sapphire", "ruby", "amber", "diamond", "opal", "emerald"}) {
            ore("ore_" + g, 0, 0, 2, true);
            ITEMS.registerSimpleItem(g);
        }
        ore("ore_naurite", 7, 0, 2, false);
        ore("ore_quendite", 11, 2, 5, true);
        ore("ore_glowstone", 11, 2, 4, true);
        ore("ore_gulduril", 11, 2, 5, true);
        ore("ore_sulfur", 0, 0, 2, false);
        ore("ore_saltpeter", 0, 0, 2, false);
        ore("ore_morgul_iron", 0, -1, -1, true); // drops itself
        ore("ore_salt", 0, -1, -1, false); // drops itself
        for (String i : new String[] {"naurite", "quendite_crystal", "gulduril_crystal", "sulfur", "saltpeter"}) {
            ITEMS.registerSimpleItem(i);
        }
    }

    public LOTROres(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    // Mineable/needs_*_tool tags are in data/minecraft/tags/block
    private static void ore(String name, int light, int xpMin, int xpMax, boolean tool) {
        var b = BLOCKS.registerBlock(name,
                p -> xpMin < 0 ? new Block(p) : new DropExperienceBlock(UniformInt.of(xpMin, xpMax), p),
                (UnaryOperator<BlockBehaviour.Properties>) p -> {
                    p = p.strength(3f, 5f).sound(SoundType.STONE).lightLevel(s -> light);
                    return tool ? p.requiresCorrectToolForDrops() : p;
                });
        ITEMS.registerSimpleBlockItem(name, b);
    }
}
