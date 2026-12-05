package lotr;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/** LOTRWorldGenBanana: trunk, four drooping leaf arms and a banana hanging under each arm. */
final class LOTRTreesBanana extends LOTRTreesGen {
    LOTRTreesBanana() {
        wood = block("lotr:banana_log");
        leaves = block("lotr:banana_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = 2 + random.nextInt(3);
        int[] leafArms = new int[4];
        for (int l = 0; l < 4; ++l) {
            leafArms[l] = 1 + random.nextInt(3);
        }
        if (j < worldBottom + 1 || j + height + 5 > worldTop || !isReplaceable(i, j, k) || !canSustainPlant(i, j - 1, k)) {
            return false;
        }
        for (int l = 0; l < height + 2; ++l) {
            if (!isReplaceable(i, j + l, k)) {
                return false;
            }
        }
        for (int l = 0; l < 4; ++l) {
            Direction dir = Direction.from3DDataValue(l + 2);
            for (int l1 = -1; l1 < leafArms[l]; ++l1) {
                if (!isReplaceable(i + dir.getStepX(), j + height + l1, k + dir.getStepZ())) {
                    return false;
                }
            }
            for (int l1 = -1; l1 < 1; ++l1) {
                if (!isReplaceable(i + dir.getStepX() * 2, j + height + leafArms[l] + l1, k + dir.getStepZ() * 2)) {
                    return false;
                }
            }
        }
        for (int l = 0; l < height + 2; ++l) {
            setBlockAndNotifyAdequately(i, j + l, k, wood);
        }
        for (int l = 0; l < 4; ++l) {
            Direction dir = Direction.from3DDataValue(l + 2);
            for (int l1 = 0; l1 < leafArms[l]; ++l1) {
                setBlockAndNotifyAdequately(i + dir.getStepX(), j + height + l1, k + dir.getStepZ(), leaves);
            }
            Direction opposite = dir.getOpposite();
            setBlockAndNotifyAdequately(i + opposite.getStepX(), j + height - 1, k + opposite.getStepZ(), hangingFruit("lotr:banana", l));
            for (int l1 = -1; l1 < 1; ++l1) {
                setBlockAndNotifyAdequately(i + dir.getStepX() * 2, j + height + leafArms[l] + l1, k + dir.getStepZ() * 2, leaves);
            }
        }
        onPlantGrow(i, j - 1, k);
        return true;
    }
}
