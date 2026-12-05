package lotr;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenPalm. */
final class LOTRTreesPalm extends LOTRTreesGen {
    LOTRTreesPalm() {
        wood = block("lotr:palm_log");
        leaves = block("lotr:palm_leaves");
        minHeight = 5;
        maxHeight = 8;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        boolean hasDates = option("dates");
        int height = range(random, minHeight, maxHeight);
        if (j < worldBottom + 1 || j + height + 2 > worldTop || !isReplaceable(i, j, k)) {
            return false;
        }
        if (!canSustainPlant(i, j - 1, k)) {
            return false;
        }
        for (int l = 1; l < height + 2; ++l) {
            for (int i1 = i - 1; i1 <= i + 1; ++i1) {
                for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                    if (isReplaceable(i1, j + l, k1)) {
                        continue;
                    }
                    return false;
                }
            }
        }
        float trunkAngle = 6.2831855f * random.nextFloat();
        float trunkSin = Mth.sin(trunkAngle);
        float trunkCos = Mth.cos(trunkAngle);
        int trunkX = i;
        int trunkZ = k;
        int trunkSwitches = 0;
        int trunkSwitchesMax = range(random, 0, 3);
        for (int l = 0; l < height; ++l) {
            setBlockAndNotifyAdequately(trunkX, j + l, trunkZ, wood);
            if (hasDates && l == height - 3) {
                for (int d = 0; d < 4; ++d) {
                    Direction dir = Direction.from3DDataValue(d + 2);
                    setBlockAndNotifyAdequately(trunkX + dir.getOpposite().getStepX(), j + l, trunkZ + dir.getOpposite().getStepZ(),
                            hangingFruit("lotr:date", d));
                }
            }
            if (l <= height / 3 || l >= height - 1 || trunkSwitches >= trunkSwitchesMax || !random.nextBoolean()) {
                continue;
            }
            ++trunkSwitches;
            if (Math.abs(trunkCos) >= randomDoubleInRange(random, 0.25, 0.5)) {
                trunkX = (int) (trunkX + Math.signum(trunkCos));
            }
            if (Math.abs(trunkSin) < randomDoubleInRange(random, 0.25, 0.5)) {
                continue;
            }
            trunkZ = (int) (trunkZ + Math.signum(trunkSin));
        }
        int leafAngle = 0;
        block5:
        while (leafAngle < 360) {
            float angleR = (float) Math.toRadians(leafAngle += 15 + random.nextInt(15));
            float sin = Mth.sin(angleR);
            float cos = Mth.cos(angleR);
            float angleY = random.nextFloat() * 0.5235987755982988f;
            float sinY = Mth.sin(angleY);
            int i1 = trunkX;
            int j1 = j + height - 1;
            int k1 = trunkZ;
            int branchLength = 5;
            for (int l = 1; l <= branchLength; ++l) {
                if (Math.floor(sinY * l) == Math.floor(sinY * (l - 1))) {
                    double dCos = Math.abs(Math.floor(Math.abs(cos * l)) - Math.floor(Math.abs(cos * (l - 1))));
                    double dSin = Math.abs(Math.floor(Math.abs(sin * l)) - Math.floor(Math.abs(sin * (l - 1))));
                    boolean cosOrSin = dCos == dSin ? random.nextBoolean() : dCos > dSin;
                    if (cosOrSin) {
                        i1 = (int) (i1 + Math.signum(cos));
                    } else {
                        k1 = (int) (k1 + Math.signum(sin));
                    }
                } else {
                    j1 = (int) (j1 + Math.signum(sinY));
                }
                boolean placeWood = l == 1;
                BlockState block = getBlock(i1, j1, k1);
                boolean replacingWood = isWood(block);
                if (!block.canBeReplaced() && !isLeaves(block) && !replacingWood) {
                    continue block5;
                }
                if (placeWood) {
                    setBlockAndNotifyAdequately(i1, j1, k1, wood);
                } else if (!replacingWood) {
                    setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                }
                if (l == 5) {
                    continue block5;
                }
            }
        }
        onPlantGrow(i, j - 1, k);
        return true;
    }

    /** MathHelper.getRandomDoubleInRange. */
    private static double randomDoubleInRange(RandomSource random, double min, double max) {
        return min >= max ? min : random.nextDouble() * (max - min) + min;
    }
}
