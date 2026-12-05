package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenDesertTrees: in world generation no space check and sand/stone count as soil, like the old isNatural. */
final class LOTRTreesDesert extends LOTRTreesGen {
    LOTRTreesDesert() {
        wood = block("minecraft:oak_log");
        leaves = block("minecraft:oak_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        boolean isNatural = !notify;
        int height = 3 + random.nextInt(3);
        boolean flag = true;
        if (!isNatural) {
            if (j >= worldBottom + 1) {
                for (int j1 = j; j1 <= j + height + 1; ++j1) {
                    int range = 1;
                    if (j1 == j) {
                        range = 0;
                    }
                    if (j1 >= j + height - 1) {
                        range = 2;
                    }
                    for (int i1 = i - range; i1 <= i + range && flag; ++i1) {
                        for (int k1 = k - range; k1 <= k + range && flag; ++k1) {
                            if (j1 >= worldBottom && j1 < worldTop && isReplaceable(i1, j1, k1)) {
                                continue;
                            }
                            flag = false;
                        }
                    }
                }
            } else {
                flag = false;
            }
        }
        BlockState below = getBlock(i, j - 1, k);
        boolean isSoil = canSustainPlant(i, j - 1, k)
                || isNatural && (below.is(Blocks.SAND) || below.is(Blocks.RED_SAND) || below.is(Blocks.STONE));
        if (!isSoil || !flag) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        for (int branch = 0; branch < 4; ++branch) {
            int branchLength = 1 + random.nextInt(3);
            int i1 = i;
            int j1 = j + height - 1 - random.nextInt(2);
            int k1 = k;
            for (int l = 0; l < branchLength; ++l) {
                if (random.nextInt(3) != 0) {
                    ++j1;
                }
                if (random.nextInt(3) != 0) {
                    switch (branch) {
                        case 0 -> --i1;
                        case 1 -> ++k1;
                        case 2 -> ++i1;
                        default -> --k1;
                    }
                }
                if (!isReplaceable(i1, j1, k1)) {
                    break;
                }
                setBlockAndNotifyAdequately(i1, j1, k1, wood);
            }
            for (int j2 = j1 - 1; j2 <= j1 + 1; ++j2) {
                int j3 = j2 - j1;
                int leafRange = 1 - j3 / 2;
                for (int i2 = i1 - leafRange; i2 <= i1 + leafRange; ++i2) {
                    int i3 = i2 - i1;
                    for (int k2 = k1 - leafRange; k2 <= k1 + leafRange; ++k2) {
                        int k3 = k2 - k1;
                        if (Math.abs(i3) == leafRange && Math.abs(k3) == leafRange && (random.nextInt(2) == 0 || j3 == 0)) {
                            continue;
                        }
                        BlockState block = getBlock(i2, j2, k2);
                        if (!block.canBeReplaced() && !isLeaves(block)) {
                            continue;
                        }
                        setBlockAndNotifyAdequately(i2, j2, k2, leaves);
                    }
                }
            }
        }
        for (int j1 = j; j1 < j + height; ++j1) {
            setBlockAndNotifyAdequately(i, j1, k, wood);
        }
        return true;
    }
}
