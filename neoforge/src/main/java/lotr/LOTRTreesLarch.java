package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenLarch. */
final class LOTRTreesLarch extends LOTRTreesGen {
    LOTRTreesLarch() {
        wood = block("lotr:larch_log");
        leaves = block("lotr:larch_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = random.nextInt(9) + 8;
        int trunkBaseHeight = 2 + random.nextInt(2);
        int leafStart = height - trunkBaseHeight;
        int leafWidth = 2 + random.nextInt(2);
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + 1 + height && flag; ++j1) {
                int range = j1 - j < trunkBaseHeight ? 0 : leafWidth;
                for (int i1 = i - range; i1 <= i + range && flag; ++i1) {
                    for (int k1 = k - range; k1 <= k + range && flag; ++k1) {
                        if (j1 >= worldBottom && j1 < worldTop) {
                            BlockState block = getBlock(i1, j1, k1);
                            if (block.isAir() || isLeaves(block)) {
                                continue;
                            }
                        }
                        flag = false;
                    }
                }
            }
            if (!flag) {
                return false;
            }
            if (canSustainPlant(i, j - 1, k) && j < worldTop - height - 1) {
                onPlantGrow(i, j - 1, k);
                int leafRange = random.nextInt(2);
                int maxLeafRange = 1;
                int minLeafRange = 0;
                for (int leafLayer = 0; leafLayer <= leafStart; ++leafLayer) {
                    int j1 = j + height - leafLayer;
                    for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
                        int i2 = i1 - i;
                        for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                            int k2 = k1 - k;
                            // Block.canBeReplacedByLeaves: not an opaque cube
                            if (Math.abs(i2) == leafRange && Math.abs(k2) == leafRange && leafRange > 0 || getBlock(i1, j1, k1).isSolidRender()) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                        }
                    }
                    if (leafRange >= maxLeafRange) {
                        leafRange = minLeafRange;
                        minLeafRange = 1;
                        maxLeafRange++;
                        if (maxLeafRange <= leafWidth) {
                            continue;
                        }
                        maxLeafRange = leafWidth;
                        continue;
                    }
                    ++leafRange;
                }
                int trunkTop = random.nextInt(3);
                for (int j1 = 0; j1 < height - trunkTop; ++j1) {
                    BlockState block = getBlock(i, j + j1, k);
                    if (!block.isAir() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i, j + j1, k, wood);
                }
                return true;
            }
        }
        return false;
    }
}
