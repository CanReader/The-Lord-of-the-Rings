package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenCedar. */
final class LOTRTreesCedar extends LOTRTreesGen {
    LOTRTreesCedar() {
        wood = block("lotr:cedar_log");
        leaves = block("lotr:cedar_leaves");
        minHeight = 10;
        maxHeight = 16;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        boolean flag = true;
        if (j >= worldBottom + 1 && height + 1 <= worldTop) {
            for (int j12 = j; j12 <= j + height + 1; ++j12) {
                int range = 1;
                if (j12 == j) {
                    range = 0;
                }
                if (j12 >= j + height - 1) {
                    range = 2;
                }
                for (int i1 = i - range; i1 <= i + range && flag; ++i1) {
                    for (int k1 = k - range; k1 <= k + range && flag; ++k1) {
                        if (j12 >= worldBottom && j12 < worldTop && isReplaceable(i1, j12, k1)) {
                            continue;
                        }
                        flag = false;
                    }
                }
            }
        } else {
            flag = false;
        }
        if (!canSustainPlant(i, j - 1, k)) {
            flag = false;
        }
        if (!flag) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        int canopyMin = j + height - 2;
        for (int j1 = canopyMin; j1 <= j + height; ++j1) {
            int leafRange = 2 - (j1 - (j + height));
            spawnLeaves(random, i, j1, k, leafRange);
            if (j1 != canopyMin) {
                continue;
            }
            for (int i1 = i - 1; i1 <= i + 1; ++i1) {
                for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                    if (i1 != i && k1 != k) {
                        continue;
                    }
                    BlockState block = getBlock(i1, j1, k1);
                    if (!block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i1, j1, k1, wood);
                }
            }
        }
        for (int j1 = j + height - 1; j1 > j + height / 2; j1 -= 1 + random.nextInt(3)) {
            int branches = 1 + random.nextInt(3);
            block7:
            for (int l = 0; l < branches; ++l) {
                float angle = random.nextFloat() * 3.1415927f * 2.0f;
                int i1 = i;
                int k1 = k;
                int j2 = j1;
                int length = range(random, 4, 7);
                int leafMin = 1 + random.nextInt(2);
                for (int l1 = 0; l1 < length; ++l1) {
                    i1 = i + (int) (0.5f + Mth.cos(angle) * (l1 + 1));
                    j2 = j1 - 3 + l1 / 2;
                    k1 = k + (int) (0.5f + Mth.sin(angle) * (l1 + 1));
                    BlockState block = getBlock(i1, j2, k1);
                    if (!block.canBeReplaced() && !isWood(block) && !isLeaves(block)) {
                        continue block7;
                    }
                    setBlockAndNotifyAdequately(i1, j2, k1, wood);
                    if (l1 != length - 1 || leafMin < 2) {
                        continue;
                    }
                    for (int i2 = i1 - 1; i2 <= i1 + 1; ++i2) {
                        for (int k2 = k1 - 1; k2 <= k1 + 1; ++k2) {
                            int j3 = j2 - 1;
                            if (i2 != i1 && k2 != k1) {
                                continue;
                            }
                            BlockState block1 = getBlock(i2, j3, k2);
                            if (!block1.canBeReplaced() && !isLeaves(block1)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i2, j3, k2, wood);
                        }
                    }
                }
                for (int j3 = j2 - leafMin; j3 <= j2; ++j3) {
                    int leafRange = 1 - (j3 - j2);
                    spawnLeaves(random, i1, j3, k1, leafRange);
                }
            }
        }
        for (int j1 = 0; j1 < height; ++j1) {
            setBlockAndNotifyAdequately(i, j + j1, k, wood);
        }
        for (int i1 = i - 1; i1 <= i + 1; ++i1) {
            for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                int i2 = i1 - i;
                int k2 = k1 - k;
                if (Math.abs(i2) == Math.abs(k2)) {
                    continue;
                }
                int rootY = j + random.nextInt(2);
                while (rootY >= worldBottom && getBlock(i1, rootY, k1).canBeReplaced()) {
                    setBlockAndNotifyAdequately(i1, rootY, k1, bark());
                    onPlantGrow(i1, rootY - 1, k1);
                    --rootY;
                    random.nextInt(3);
                }
            }
        }
        return true;
    }

    private void spawnLeaves(RandomSource random, int i, int j, int k, int leafRange) {
        boolean hangingLeaves = option("hanging_leaves");
        int leafRangeSq = leafRange * leafRange;
        for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
            for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                int i2 = i1 - i;
                int k2 = k1 - k;
                if (i2 * i2 + k2 * k2 > leafRangeSq) {
                    continue;
                }
                BlockState block = getBlock(i1, j, k1);
                if (!block.canBeReplaced() && !isLeaves(block)) {
                    continue;
                }
                setBlockAndNotifyAdequately(i1, j, k1, leaves);
                if (!hangingLeaves || random.nextInt(10) != 0) {
                    continue;
                }
                setBlockAndNotifyAdequately(i1, j, k1, wood);
                BlockState block1 = getBlock(i1, j + 1, k1);
                if (block1.canBeReplaced() || isLeaves(block1)) {
                    setBlockAndNotifyAdequately(i1, j + 1, k1, leaves);
                }
                int hang = 2 + random.nextInt(3);
                for (int j1 = j - 1; j1 >= j - hang; --j1) {
                    BlockState block2 = getBlock(i1, j1, k1);
                    if (!block2.canBeReplaced() && !isLeaves(block2)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                }
            }
        }
    }
}
