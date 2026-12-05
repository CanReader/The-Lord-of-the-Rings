package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenPartyTrees (3x3 trunk); option "no_restrictions" (disableRestrictions). */
final class LOTRTreesParty extends LOTRTreesGen {
    LOTRTreesParty() {
        wood = block("minecraft:oak_log");
        leaves = block("minecraft:oak_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int trunkWidth = 1;
        int height = random.nextInt(12) + 12;
        boolean flag = true;
        if (!option("no_restrictions")) {
            if (j < worldBottom + 1 || j + height + 1 > worldTop) {
                return false;
            }
            for (int j1 = j; j1 <= j + 1 + height; ++j1) {
                int range = trunkWidth + 1;
                if (j1 == j) {
                    range = trunkWidth;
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
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth && flag; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth && flag; ++k1) {
                    if (canSustainPlant(i1, j - 1, k1)) {
                        continue;
                    }
                    flag = false;
                }
            }
            if (!flag) {
                return false;
            }
        }
        for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
            for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                onPlantGrow(i1, j - 1, k1);
            }
        }
        for (int j1 = 0; j1 < height; ++j1) {
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                    setBlockAndNotifyAdequately(i1, j + j1, k1, wood);
                }
            }
        }
        int angle = 0;
        while (angle < 360) {
            float angleR = (angle += 20 + random.nextInt(25)) / 180.0f * 3.1415927f;
            float sin = Mth.sin(angleR);
            float cos = Mth.cos(angleR);
            int boughLength = 6 + random.nextInt(6);
            int boughThickness = Math.round(boughLength / 20.0f * 1.5f);
            int boughBaseHeight = j + Mth.floor(height * (0.75f + random.nextFloat() * 0.25f));
            int boughHeight = 3 + random.nextInt(4);
            for (int l = 0; l < boughLength; ++l) {
                int i1 = i + Math.round(sin * l);
                int k1 = k + Math.round(cos * l);
                int j1 = boughBaseHeight + Math.round((float) l / boughLength * boughHeight);
                int range = boughThickness - Math.round((float) l / boughLength * boughThickness * 0.5f);
                for (int i2 = i1 - range; i2 <= i1 + range; ++i2) {
                    for (int j2 = j1 - range; j2 <= j1 + range; ++j2) {
                        for (int k2 = k1 - range; k2 <= k1 + range; ++k2) {
                            BlockState block = getBlock(i2, j2, k2);
                            if (!block.canBeReplaced() && !isLeaves(block)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i2, j2, k2, bark());
                        }
                    }
                }
                int branchAngle = angle + random.nextInt(360);
                float branchAngleR = branchAngle / 180.0f * 3.1415927f;
                float branchSin = Mth.sin(branchAngleR);
                float branchCos = Mth.cos(branchAngleR);
                int branchLength = 4 + random.nextInt(4);
                int branchHeight = random.nextInt(5);
                int leafRange = 3;
                for (int l1 = 0; l1 < branchLength; ++l1) {
                    int i2 = i1 + Math.round(branchSin * l1);
                    int k2 = k1 + Math.round(branchCos * l1);
                    int j2 = j1 + Math.round((float) l1 / branchLength * branchHeight);
                    for (int j3 = j2; j3 >= j2 - 1; --j3) {
                        BlockState block = getBlock(i2, j3, k2);
                        if (!block.canBeReplaced() && !isLeaves(block)) {
                            continue;
                        }
                        setBlockAndNotifyAdequately(i2, j3, k2, bark());
                    }
                    if (l1 != branchLength - 1) {
                        continue;
                    }
                    for (int i3 = i2 - leafRange; i3 <= i2 + leafRange; ++i3) {
                        for (int j3 = j2 - leafRange; j3 <= j2 + leafRange; ++j3) {
                            for (int k3 = k2 - leafRange; k3 <= k2 + leafRange; ++k3) {
                                int i4 = i3 - i2;
                                int j4 = j3 - j2;
                                int k4 = k3 - k2;
                                int dist = i4 * i4 + j4 * j4 + k4 * k4;
                                if (dist >= (leafRange - 1) * (leafRange - 1) && (dist >= leafRange * leafRange || random.nextInt(3) == 0)) {
                                    continue;
                                }
                                BlockState block2 = getBlock(i3, j3, k3);
                                if (!block2.canBeReplaced() && !isLeaves(block2)) {
                                    continue;
                                }
                                setBlockAndNotifyAdequately(i3, j3, k3, leaves);
                            }
                        }
                    }
                }
            }
        }
        int roots = 5 + random.nextInt(5);
        for (int l = 0; l < roots; ++l) {
            int i1 = i;
            int j1 = j + 1 + random.nextInt(5);
            int k1 = k;
            int xDirection = 0;
            int zDirection = 0;
            int rootLength = 2 + random.nextInt(4);
            if (random.nextBoolean()) {
                if (random.nextBoolean()) {
                    i1 -= trunkWidth + 1;
                    xDirection = -1;
                } else {
                    i1 += trunkWidth + 1;
                    xDirection = 1;
                }
                k1 -= trunkWidth + 1;
                k1 += random.nextInt(trunkWidth * 2 + 2);
            } else {
                if (random.nextBoolean()) {
                    k1 -= trunkWidth + 1;
                    zDirection = -1;
                } else {
                    k1 += trunkWidth + 1;
                    zDirection = 1;
                }
                i1 -= trunkWidth + 1;
                i1 += random.nextInt(trunkWidth * 2 + 2);
            }
            for (int l1 = 0; l1 < rootLength; ++l1) {
                int rootBlocks = 0;
                int j2 = j1;
                BlockState block;
                while (!isOpaque(i1, j2, k1) && ((block = getBlock(i1, j2, k1)).canBeReplaced() || isLeaves(block))) {
                    setBlockAndNotifyAdequately(i1, j2, k1, bark());
                    onPlantGrow(i1, j2 - 1, k1);
                    rootBlocks++;
                    if (rootBlocks > 5) {
                        break;
                    }
                    --j2;
                }
                --j1;
                if (!random.nextBoolean()) {
                    continue;
                }
                if (xDirection == -1) {
                    --i1;
                    continue;
                }
                if (xDirection == 1) {
                    ++i1;
                    continue;
                }
                if (zDirection == -1) {
                    --k1;
                    continue;
                }
                ++k1;
            }
        }
        return true;
    }
}
