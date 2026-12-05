package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * LOTRWorldGenMirkOak (also the red, green and weirwood oaks via wood/leaves): min/max height and trunk_width from the old
 * constructor; options "mirky" (constructor flag: hanging leaves and mirkwood vines), "dead" (setDead),
 * "no_restrictions" (disableRestrictions), "no_roots" (disableRoots).
 */
final class LOTRTreesMirkOak extends LOTRTreesGen {
    LOTRTreesMirkOak() {
        wood = block("lotr:mirk_oak_log");
        leaves = block("lotr:mirk_oak_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        boolean restrictions = !option("no_restrictions");
        int height = range(random, minHeight, maxHeight);
        boolean flag = true;
        if (restrictions && (j < worldBottom + 1 || j + height + 5 > worldTop)) {
            return false;
        }
        if (restrictions) {
            for (int j1 = j; j1 <= j + height + 5; ++j1) {
                int range = trunkWidth + 1;
                if (j1 == j) {
                    range = trunkWidth;
                }
                if (j1 >= j + height + 2) {
                    range = trunkWidth + 2;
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
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                    onPlantGrow(i1, j - 1, k1);
                }
            }
        }
        for (int j1 = 0; j1 < height; ++j1) {
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                    setBlockAndNotifyAdequately(i1, j + j1, k1, wood);
                }
            }
        }
        if (trunkWidth >= 1) {
            int deg = 0;
            while (deg < 360) {
                float angle = (float) Math.toRadians(deg += (40 + random.nextInt(30)) / trunkWidth);
                float cos = Mth.cos(angle);
                float sin = Mth.sin(angle);
                float angleY = random.nextFloat() * 0.6981317007977318f;
                float sinY = Mth.sin(angleY);
                int length = 3 + random.nextInt(6);
                int i1 = i;
                int k1 = k;
                int j1 = j + height - 1 - random.nextInt(5);
                for (int l = 0; l < (length *= 1 + random.nextInt(trunkWidth)); ++l) {
                    if (Math.floor(cos * l) != Math.floor(cos * (l - 1))) {
                        i1 = (int) (i1 + Math.signum(cos));
                    }
                    if (Math.floor(sin * l) != Math.floor(sin * (l - 1))) {
                        k1 = (int) (k1 + Math.signum(sin));
                    }
                    if (Math.floor(sinY * l) != Math.floor(sinY * (l - 1))) {
                        j1 = (int) (j1 + Math.signum(sinY));
                    }
                    BlockState block = getBlock(i1, j1, k1);
                    if (!block.canBeReplaced() && !isWood(block) && !isLeaves(block)) {
                        break;
                    }
                    setBlockAndNotifyAdequately(i1, j1, k1, wood);
                }
                growLeafCanopy(random, i1, j1, k1);
            }
            if (trunkWidth == 2) {
                int platforms = 0;
                if (random.nextInt(3) != 0) {
                    platforms = random.nextBoolean() ? 1 + random.nextInt(3) : 4 + random.nextInt(5);
                }
                for (int l = 0; l < platforms; ++l) {
                    range(random, 10, height);
                    // shortcut: LOTRWorldGenWoodElfPlatform (wood-elf platforms on the extreme green oaks) is a structure
                    // the port lacks; upgrade when the wood-elf structures are ported
                }
            }
        } else {
            growLeafCanopy(random, i, j + height - 1, k);
        }
        if (!option("no_roots")) {
            int roots = 4 + random.nextInt(5 * trunkWidth + 1);
            for (int l = 0; l < roots; ++l) {
                int i1 = i;
                int j1 = j + 1 + random.nextInt(trunkWidth * 2 + 1);
                int k1 = k;
                int xDirection = 0;
                int zDirection = 0;
                int rootLength = 1 + random.nextInt(4);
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
                    while (!isOpaque(i1, j2, k1)) {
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
        }
        return true;
    }

    private void growLeafCanopy(RandomSource random, int i, int j, int k) {
        boolean isMirky = option("mirky");
        int leafStart = j + 2;
        int leafTop = j + 5;
        int maxRange = 3;
        if (!option("dead")) {
            for (int j1 = leafStart; j1 <= leafTop; ++j1) {
                int j2 = j1 - leafTop;
                int leafRange = maxRange - j2;
                int leafRangeSq = leafRange * leafRange;
                for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
                    for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                        int i2 = Math.abs(i1 - i);
                        int k2 = Math.abs(k1 - k);
                        int dist = i2 * i2 + k2 * k2;
                        boolean grow = dist < leafRangeSq;
                        if (i2 == leafRange - 1 || k2 == leafRange - 1) {
                            grow = grow && random.nextInt(4) > 0;
                        }
                        if (!grow) {
                            continue;
                        }
                        int below = 0;
                        if (isMirky && j1 == leafStart && i2 <= 3 && k2 <= 3 && random.nextInt(3) == 0) {
                            ++below;
                        }
                        for (int j3 = j1; j3 >= j1 - below; --j3) {
                            BlockState block = getBlock(i1, j3, k1);
                            if (!block.canBeReplaced() && !isLeaves(block)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i1, j3, k1, leaves);
                            if (!isMirky) {
                                continue;
                            }
                            if (random.nextInt(20) == 0 && isAirBlock(i1 - 1, j3, k1)) {
                                growVines(random, i1 - 1, j3, k1, 8);
                            }
                            if (random.nextInt(20) == 0 && isAirBlock(i1 + 1, j3, k1)) {
                                growVines(random, i1 + 1, j3, k1, 2);
                            }
                            if (random.nextInt(20) == 0 && isAirBlock(i1, j3, k1 - 1)) {
                                growVines(random, i1, j3, k1 - 1, 1);
                            }
                            if (random.nextInt(20) != 0 || !isAirBlock(i1, j3, k1 + 1)) {
                                continue;
                            }
                            growVines(random, i1, j3, k1 + 1, 4);
                        }
                    }
                }
            }
        }
        for (int j1 = j; j1 <= j + 2; ++j1) {
            for (int i1 = i - maxRange; i1 <= i + maxRange; ++i1) {
                for (int k1 = k - maxRange; k1 <= k + maxRange; ++k1) {
                    int i2 = Math.abs(i1 - i);
                    int k2 = Math.abs(k1 - k);
                    int j2 = j1 - j;
                    if ((i2 != 0 || k2 != 0) && (i2 != k2 || i2 != j2) && (i2 != 0 && k2 != 0 || i2 != j2 + 1 && k2 != j2 + 1)) {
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
    }

    private void growVines(RandomSource random, int i, int j, int k, int meta) {
        BlockState vine = vine("lotr:mirkwood_vines", meta);
        setBlockAndNotifyAdequately(i, j, k, vine);
        int length = 4 + random.nextInt(8);
        while (isAirBlock(i, --j, k) && length > 0 && j >= worldBottom) {
            setBlockAndNotifyAdequately(i, j, k, vine);
            --length;
        }
    }
}
