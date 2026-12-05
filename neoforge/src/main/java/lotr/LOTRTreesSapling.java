package lotr;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.event.EventHooks;

/**
 * LOTRBlockSapling..9 / LOTRBlockFruitSapling.growTree: picks the old tree type from the sapling pattern around it (5x5,
 * 4x4, 3x3 "party", plus-shaped cross, 2x2), else the single tree (1 in 10 the large one where the old sapling had it),
 * clears the pattern's saplings and grows {@code lotr:tree/<type>} at the pattern's offset, putting them back on failure.
 */
class LOTRTreesSapling extends SaplingBlock {
    /** Tree grown where every cell [min, max]^2 (or the plus shape) around an offset in [searchMin, searchMax]^2 holds this sapling. */
    record Pattern(String tree, int min, int max, int searchMin, int searchMax, boolean cross, boolean onElvenGrass) {
    }

    record Growth(List<Pattern> patterns, String tree, String large) {
    }

    private static Pattern square(String tree, int min, int max, int searchMin, int searchMax) {
        return new Pattern(tree, min, max, searchMin, searchMax, false, false);
    }

    /** LOTRBlockSaplingBase.findPartyTree: 3x3. */
    private static Pattern party(String tree) {
        return square(tree, -1, 1, -2, 2);
    }

    /** The old 2x2 checks (isSameSapling on the four cells, offsets 0 / -1). */
    private static Pattern twoByTwo(String tree) {
        return square(tree, 0, 1, -1, 0);
    }

    private static Growth grow(String tree, Pattern... patterns) {
        return new Growth(List.of(patterns), tree, null);
    }

    private static Growth growOrLarge(String tree, String party) {
        return new Growth(List.of(party(party)), tree, tree + "_large");
    }

    static final Map<String, Growth> GROWTH = new LinkedHashMap<>();

    static {
        GROWTH.put("shire_pine", grow("shire_pine"));
        GROWTH.put("mallorn", grow("mallorn", new Pattern("mallorn_extreme_sapling", -2, 2, -4, 4, false, true),
                party("mallorn_party"), new Pattern("mallorn_boughs", -1, 1, -2, 2, true, false)));
        GROWTH.put("mirk_oak", grow("mirk_oak", party("mirk_oak_large")));
        GROWTH.put("mirk_oak_red", grow("red_oak", party("red_oak_large")));
        GROWTH.put("lebethron", growOrLarge("lebethron", "lebethron_party"));
        GROWTH.put("beech", growOrLarge("beech", "beech_party"));
        GROWTH.put("holly", grow("holly", twoByTwo("holly_large")));
        GROWTH.put("banana", grow("banana"));
        GROWTH.put("maple", growOrLarge("maple", "maple_party"));
        GROWTH.put("larch", grow("larch"));
        GROWTH.put("date_palm", grow("date_palm"));
        GROWTH.put("mangrove", grow("mangrove"));
        GROWTH.put("chestnut", growOrLarge("chestnut", "chestnut_party"));
        GROWTH.put("baobab", grow("baobab"));
        GROWTH.put("cedar", grow("cedar"));
        GROWTH.put("fir", grow("fir"));
        GROWTH.put("pine", grow("pine"));
        GROWTH.put("lemon", grow("lemon"));
        GROWTH.put("orange", grow("orange"));
        GROWTH.put("lime", grow("lime"));
        GROWTH.put("mahogany", grow("mahogany"));
        GROWTH.put("willow", grow("willow"));
        GROWTH.put("cypress", grow("cypress", twoByTwo("cypress_large")));
        GROWTH.put("olive", grow("olive", twoByTwo("olive_large")));
        GROWTH.put("aspen", grow("aspen", twoByTwo("aspen_large")));
        GROWTH.put("green_oak", grow("green_oak", party("green_oak_large")));
        GROWTH.put("lairelosse", grow("lairelosse", twoByTwo("lairelosse_large")));
        GROWTH.put("almond", grow("almond"));
        GROWTH.put("plum", grow("plum"));
        GROWTH.put("redwood", grow("redwood", square("redwood_5", -2, 2, -4, 4), square("redwood_4", -1, 2, -2, 1),
                party("redwood_3"), twoByTwo("redwood_2")));
        GROWTH.put("pomegranate", grow("pomegranate"));
        GROWTH.put("palm", grow("palm"));
        GROWTH.put("dragonblood", grow("dragonblood", square("dragonblood_huge", -2, 2, -4, 4), party("dragonblood_large")));
        GROWTH.put("kanuka", grow("kanuka"));
        GROWTH.put("apple", grow("apple"));
        GROWTH.put("pear", grow("pear"));
        GROWTH.put("cherry", grow("cherry"));
        GROWTH.put("mango", grow("mango"));
    }

    static ResourceKey<Feature> key(String tree) {
        return ResourceKey.create(Registries.FEATURE, Identifier.fromNamespaceAndPath(LOTR.MODID, "tree/" + tree));
    }

    private final Growth growth;

    /** @param name the sapling's wood type, e.g. "mallorn" for lotr:mallorn_sapling */
    LOTRTreesSapling(String name, Properties properties) {
        super(new TreeGrower("lotr_" + name, WeightedList.of(key(GROWTH.get(name).tree())), WeightedList.of(), WeightedList.of(),
                key(GROWTH.get(name).tree())), properties);
        growth = GROWTH.get(name);
    }

    /** LOTRBlockSapling.canBlockStay: the mallorn sapling also grows on elvengrass (old quendite grass). */
    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos)
                || growth == GROWTH.get("mallorn") && state.is(LOTRTreesGen.block("lotr:elvengrass").getBlock());
    }

    @Override
    public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (state.getValue(STAGE) == 0) {
            level.setBlock(pos, state.cycle(STAGE), 260);
            return;
        }
        Pattern pattern = null;
        int[] offset = {0, 0};
        for (Pattern p : growth.patterns()) {
            int[] found = find(level, pos, p);
            if (found != null) {
                pattern = p;
                offset = found;
                break;
            }
        }
        String tree = pattern != null ? pattern.tree()
                : growth.large() != null && random.nextInt(10) == 0 ? growth.large() : growth.tree();
        Holder<Feature> feature = level.registryAccess().lookupOrThrow(Registries.FEATURE).get(key(tree)).orElse(null);
        var event = EventHooks.fireBlockGrowFeature(level, random, pos, feature);
        if (event.isCanceled() || event.getFeature() == null) {
            return;
        }
        BlockPos origin = pos.offset(offset[0], 0, offset[1]);
        Map<BlockPos, BlockState> saplings = new LinkedHashMap<>();
        if (pattern == null) {
            saplings.put(pos, state);
        } else {
            for (int i = pattern.min(); i <= pattern.max(); i++) {
                for (int k = pattern.min(); k <= pattern.max(); k++) {
                    if (!pattern.cross() || i == 0 || k == 0) {
                        saplings.put(origin.offset(i, 0, k), level.getBlockState(origin.offset(i, 0, k)));
                    }
                }
            }
        }
        saplings.keySet().forEach(p -> level.setBlock(p, level.getFluidState(p).createLegacyBlock(), 818));
        if (!event.getFeature().value().place(level, level.getChunkSource().getGenerator(), random, origin)) {
            saplings.forEach((p, s) -> level.setBlock(p, s, 260));
        }
    }

    /** LOTRBlockSaplingBase.findSaplingSquare / findCrossShape: the first offset whose whole pattern is this sapling. */
    private int[] find(ServerLevel level, BlockPos pos, Pattern p) {
        for (int i1 = p.searchMin(); i1 <= p.searchMax(); i1++) {
            for (int k1 = p.searchMin(); k1 <= p.searchMax(); k1++) {
                if (p.cross() && i1 != 0 && k1 != 0) {
                    continue;
                }
                boolean all = true;
                for (int i2 = p.min(); i2 <= p.max() && all; i2++) {
                    for (int k2 = p.min(); k2 <= p.max() && all; k2++) {
                        if (p.cross() && i2 != 0 && k2 != 0) {
                            continue;
                        }
                        BlockPos cell = pos.offset(i1 + i2, 0, k1 + k2);
                        all = level.getBlockState(cell).is(this)
                                && (!p.onElvenGrass() || level.getBlockState(cell.below()).is(LOTRTreesGen.block("lotr:elvengrass").getBlock()));
                    }
                }
                if (all) {
                    return new int[] {i1, k1};
                }
            }
        }
        return null;
    }
}
