package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenFangornTrees; options "no_leaves" (setNoLeaves), "no_restrictions" (disableRestrictions). */
final class LOTRTreesFangorn extends LOTRTreesGen {
    LOTRTreesFangorn() {
        wood = block("minecraft:oak_log");
        leaves = block("minecraft:oak_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        boolean restrictions = !option("no_restrictions");
        boolean generateLeaves = !option("no_leaves");
        if (restrictions && !canSustainPlant(i, j - 1, k)) {
            return false;
        }
        float f = 0.5f + random.nextFloat() * 0.5f;
        int height = (int) (f * 40.0f * heightFactor);
        int trunkRadiusMin = (int) (f * 5.0f);
        int trunkRadiusMax = trunkRadiusMin + 4;
        int xSlope = 4 + random.nextInt(7);
        if (random.nextBoolean()) {
            xSlope *= -1;
        }
        int zSlope = 4 + random.nextInt(7);
        if (random.nextBoolean()) {
            zSlope *= -1;
        }
        if (restrictions) {
            boolean flag = true;
            if (j < worldBottom + 1 || j + height + 5 > worldTop) {
                return false;
            }
            for (int i1 = i - 1; i1 <= i + 1; ++i1) {
                for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                    for (int j1 = j; j1 <= j + height; ++j1) {
                        for (int i2 = i1 - trunkRadiusMax; i2 <= i1 + trunkRadiusMax && flag; ++i2) {
                            for (int k2 = k1 - trunkRadiusMax; k2 <= k1 + trunkRadiusMax && flag; ++k2) {
                                if (j1 >= worldBottom && j1 < worldTop && isReplaceable(i2, j1, k2)) {
                                    continue;
                                }
                                flag = false;
                            }
                        }
                    }
                }
            }
            if (!flag) {
                return false;
            }
        }
        for (int j1 = 0; j1 < height; ++j1) {
            int width = trunkRadiusMax - (int) ((float) j1 / height * (trunkRadiusMax - trunkRadiusMin));
            for (int i1 = i - width; i1 <= i + width; ++i1) {
                for (int k1 = k - width; k1 <= k + width; ++k1) {
                    int i2 = i1 - i;
                    int k2 = k1 - k;
                    if (i2 * i2 + k2 * k2 >= width * width) {
                        continue;
                    }
                    BlockState block = getBlock(i1, j + j1, k1);
                    if (block.isAir() || isLeaves(block)) {
                        setBlockAndNotifyAdequately(i1, j + j1, k1, wood);
                    }
                    if (j1 != 0) {
                        continue;
                    }
                    onPlantGrow(i1, j - 1, k1);
                    for (int j2 = j - 1; !isOpaque(i1, j2, k1) && j2 >= worldBottom && Math.abs(j2 - j) <= 6 + random.nextInt(5); --j2) {
                        setBlockAndNotifyAdequately(i1, j2, k1, wood);
                        onPlantGrow(i1, j2 - 1, k1);
                    }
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
        int angle = 0;
        while (angle < 360) {
            float angleR = (angle += 10 + random.nextInt(20)) / 180.0f * 3.1415927f;
            float sin = Mth.sin(angleR);
            float cos = Mth.cos(angleR);
            int boughLength = 12 + random.nextInt(10);
            int boughThickness = Math.round(boughLength / 25.0f * 1.5f);
            int boughBaseHeight = j + Mth.floor(height * (0.9f + random.nextFloat() * 0.1f));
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
                int branchLength = 7 + random.nextInt(6);
                int branchHeight = random.nextInt(6);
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
                    if (!generateLeaves || l1 != branchLength - 1) {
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
                                if (!block2.isAir() && !isLeaves(block2)) {
                                    continue;
                                }
                                setBlockAndNotifyAdequately(i3, j3, k3, leaves);
                                if (random.nextInt(40) == 0 && isAirBlock(i3 - 1, j3, k3)) {
                                    growVines(random, i3 - 1, j3, k3, 8);
                                }
                                if (random.nextInt(40) == 0 && isAirBlock(i3 + 1, j3, k3)) {
                                    growVines(random, i3 + 1, j3, k3, 2);
                                }
                                if (random.nextInt(40) == 0 && isAirBlock(i3, j3, k3 - 1)) {
                                    growVines(random, i3, j3, k3 - 1, 1);
                                }
                                if (random.nextInt(40) != 0 || !isAirBlock(i3, j3, k3 + 1)) {
                                    continue;
                                }
                                growVines(random, i3, j3, k3 + 1, 4);
                            }
                        }
                    }
                }
            }
        }
        return true;
    }

    private void growVines(RandomSource random, int i, int j, int k, int meta) {
        BlockState vine = vine("minecraft:vine", meta);
        setBlockAndNotifyAdequately(i, j, k, vine);
        int length = 4 + random.nextInt(12);
        while (isAirBlock(i, --j, k) && length > 0 && j >= worldBottom) {
            setBlockAndNotifyAdequately(i, j, k, vine);
            --length;
        }
    }
}
