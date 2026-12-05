package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenMallorn. */
final class LOTRTreesMallorn extends LOTRTreesGen {
    LOTRTreesMallorn() {
        wood = block("lotr:mallorn_log");
        leaves = block("lotr:mallorn_leaves");
        minHeight = 10;
        maxHeight = 14;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        int leafMin = j + (int) (height * 0.6f);
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + height + 1; ++j1) {
                int range = 1;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 >= leafMin) {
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
            if (!flag) {
                return false;
            }
            if (canSustainPlant(i, j - 1, k)) {
                onPlantGrow(i, j - 1, k);
                int deg = 0;
                for (int j1 = j + height; j1 >= leafMin; --j1) {
                    int branches = 1 + random.nextInt(2);
                    for (int b = 0; b < branches; ++b) {
                        float angle = (float) Math.toRadians(deg += 50 + random.nextInt(70));
                        float cos = Mth.cos(angle);
                        float sin = Mth.sin(angle);
                        float angleY = random.nextFloat() * 0.8726646259971648f;
                        float sinY = Mth.sin(angleY);
                        int length = 4 + random.nextInt(6);
                        int i1 = i;
                        int k1 = k;
                        int j2 = j1;
                        for (int l = 0; l < length; ++l) {
                            if (Math.floor(cos * l) != Math.floor(cos * (l - 1))) {
                                i1 = (int) (i1 + Math.signum(cos));
                            }
                            if (Math.floor(sin * l) != Math.floor(sin * (l - 1))) {
                                k1 = (int) (k1 + Math.signum(sin));
                            }
                            if (Math.floor(sinY * l) != Math.floor(sinY * (l - 1))) {
                                j2 = (int) (j2 + Math.signum(sinY));
                            }
                            BlockState block = getBlock(i1, j2, k1);
                            if (!block.canBeReplaced() && !isWood(block) && !isLeaves(block)) {
                                break;
                            }
                            setBlockAndNotifyAdequately(i1, j2, k1, bark());
                        }
                        growLeafCanopy(random, i1, j2, k1);
                    }
                }
                for (int j1 = j; j1 < j + height; ++j1) {
                    setBlockAndNotifyAdequately(i, j1, k, wood);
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
        }
        return false;
    }

    private void growLeafCanopy(RandomSource random, int i, int j, int k) {
        int leafStart = j - 1;
        int leafTop = j + 2;
        int maxRange = 3 + random.nextInt(2);
        int[] ranges = {-2, 0, -1, -2};
        for (int j1 = leafStart; j1 <= leafTop; ++j1) {
            int leafRange = maxRange + ranges[j1 - leafStart];
            int leafRangeSq = leafRange * leafRange;
            for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
                for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                    int i2 = Math.abs(i1 - i);
                    int k2 = Math.abs(k1 - k);
                    int j2 = Math.abs(j1 - j);
                    int dSq = i2 * i2 + k2 * k2;
                    int dCh = i2 + j2 + k2;
                    boolean grow = dSq < leafRangeSq && dCh <= 4;
                    if (i2 == leafRange - 1 || k2 == leafRange - 1) {
                        grow = grow && random.nextInt(4) != 0;
                    }
                    if (!grow) {
                        continue;
                    }
                    BlockState block = getBlock(i1, j1, k1);
                    if (!block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                }
            }
        }
    }
}
