package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenBaobab. */
final class LOTRTreesBaobab extends LOTRTreesGen {
    LOTRTreesBaobab() {
        wood = block("lotr:baobab_log");
        leaves = block("lotr:baobab_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int trunkCircleWidth = 4;
        int height = 16 + random.nextInt(10);
        int xSlope = 5 + random.nextInt(10);
        if (random.nextBoolean()) {
            xSlope *= -1;
        }
        int zSlope = 5 + random.nextInt(10);
        if (random.nextBoolean()) {
            zSlope *= -1;
        }
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 5 <= worldTop) {
            for (int i1 = i - trunkCircleWidth - 1; i1 <= i + trunkCircleWidth + 1 && flag; ++i1) {
                for (int k1 = k - trunkCircleWidth - 1; k1 <= k + trunkCircleWidth + 1 && flag; ++k1) {
                    int i2 = Math.abs(i1 - i);
                    int k2 = Math.abs(k1 - k);
                    if (i2 * i2 + k2 * k2 > trunkCircleWidth * trunkCircleWidth) {
                        continue;
                    }
                    for (int j1 = j; j1 <= j + 1 + height; ++j1) {
                        if (j1 >= worldBottom && j1 < worldTop && (isReplaceable(i1, j1, k1) || getBlock(i1, j1, k1).canBeReplaced())) {
                            continue;
                        }
                        flag = false;
                    }
                    if (canSustainPlant(i1, j - 1, k1)) {
                        continue;
                    }
                    flag = false;
                }
            }
        } else {
            flag = false;
        }
        if (!flag) {
            return false;
        }
        for (int j1 = 0; j1 < height; ++j1) {
            for (int i1 = i - trunkCircleWidth - 1; i1 <= i + trunkCircleWidth + 1; ++i1) {
                for (int k1 = k - trunkCircleWidth - 1; k1 <= k + trunkCircleWidth + 1; ++k1) {
                    int i2 = Math.abs(i1 - i);
                    int k2 = Math.abs(k1 - k);
                    if (i2 * i2 + k2 * k2 > trunkCircleWidth * trunkCircleWidth) {
                        continue;
                    }
                    if (j1 == 0) {
                        onPlantGrow(i1, j - 1, k1);
                    }
                    setBlockAndNotifyAdequately(i1, j + j1, k1, wood);
                }
            }
            if (j1 % xSlope == 0) {
                if (xSlope > 0) {
                    ++i;
                } else {
                    --i;
                }
            }
            if (j1 % zSlope != 0) {
                continue;
            }
            if (zSlope > 0) {
                ++k;
                continue;
            }
            --k;
        }
        for (int j1 = j + height - 1; j1 > j + (int) (height * 0.75f); --j1) {
            int branches = 2 + random.nextInt(3);
            for (int l = 0; l < branches; ++l) {
                float angle = random.nextFloat() * 3.1415927f * 2.0f;
                int i13 = i;
                int k13 = k;
                int j2 = j1;
                int length = range(random, 4, 6);
                for (int l1 = trunkCircleWidth; l1 < trunkCircleWidth + length; ++l1) {
                    // the old loop condition assigned the position before testing it
                    i13 = i + (int) (1.5f + Mth.cos(angle) * l1);
                    j2 = j1 - 3 + l1 / 2;
                    k13 = k + (int) (1.5f + Mth.sin(angle) * l1);
                    if (!isReplaceable(i13, j2, k13)) {
                        break;
                    }
                    setBlockAndNotifyAdequately(i13, j2, k13, wood);
                }
                int leafMin = 1 + random.nextInt(2);
                for (int j3 = j2 - leafMin; j3 <= j2; ++j3) {
                    int leafRange = 1 - (j3 - j2);
                    spawnLeaves(i13, j3, k13, leafRange);
                }
            }
        }
        for (int i1 = i - trunkCircleWidth - 1; i1 <= i + trunkCircleWidth + 1; ++i1) {
            for (int k1 = k - trunkCircleWidth - 1; k1 <= k + trunkCircleWidth + 1; ++k1) {
                int i2 = Math.abs(i1 - i);
                int k2 = Math.abs(k1 - k);
                if (i2 * i2 + k2 * k2 > trunkCircleWidth * trunkCircleWidth || random.nextInt(5) != 0) {
                    continue;
                }
                int j1 = j + height;
                int topHeight = 2 + random.nextInt(3);
                for (int l = 0; l < topHeight; ++l) {
                    setBlockAndNotifyAdequately(i1, j1, k1, wood);
                    ++j1;
                }
                int leafMin = 2;
                for (int j2 = j1 - leafMin; j2 <= j1; ++j2) {
                    int leafRange = 1 - (j2 - j1);
                    spawnLeaves(i1, j2, k1, leafRange);
                }
            }
        }
        return true;
    }

    private void spawnLeaves(int i, int j, int k, int leafRange) {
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
            }
        }
    }
}
