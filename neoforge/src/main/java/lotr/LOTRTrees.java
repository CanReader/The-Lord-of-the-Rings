package lotr;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The 1.7.10 tree generators (lotr.common.world.feature.LOTRWorldGen*) that vanilla tree features cannot reproduce,
 * one feature type each ({@code lotr:<kind>}). The configured features {@code lotr:tree/<LOTRTreeType>} carry the old
 * LOTRTreeType constructor arguments and setters as config.
 */
@Mod(LOTR.MODID)
public class LOTRTrees {
    public static final DeferredRegister<MapCodec<? extends Feature>> FEATURE_TYPES = DeferredRegister.create(Registries.FEATURE_TYPE, LOTR.MODID);

    static {
        for (Kind kind : Kind.values()) {
            FEATURE_TYPES.register(kind.name().toLowerCase(Locale.ROOT), () -> kind.codec);
        }
    }

    public LOTRTrees(IEventBus modBus) {
        FEATURE_TYPES.register(modBus);
    }

    enum Kind {
        GNARLED_OAK(LOTRTreesGnarledOak::new),
        FANGORN(LOTRTreesFangorn::new),
        PARTY(LOTRTreesParty::new),
        DEAD(LOTRTreesDead::new),
        DESERT(LOTRTreesDesert::new),
        CHARRED(LOTRTreesCharred::new),
        ASPEN(LOTRTreesAspen::new),
        SHIRE_PINE(LOTRTreesShirePine::new),
        MALLORN(LOTRTreesMallorn::new),
        MALLORN_EXTREME(LOTRTreesMallornExtreme::new),
        MIRK_OAK(LOTRTreesMirkOak::new),
        OLIVE(LOTRTreesOlive::new),
        HOLLY(LOTRTreesHolly::new),
        BANANA(LOTRTreesBanana::new),
        LARCH(LOTRTreesLarch::new),
        PALM(LOTRTreesPalm::new),
        MANGROVE(LOTRTreesMangrove::new),
        BAOBAB(LOTRTreesBaobab::new),
        CEDAR(LOTRTreesCedar::new),
        FIR(LOTRTreesFir::new),
        PINE(LOTRTreesPine::new),
        WILLOW(LOTRTreesWillow::new),
        CYPRESS(LOTRTreesCypress::new),
        LAIRELOSSE(LOTRTreesLairelosse::new),
        ALMOND(LOTRTreesAlmond::new),
        REDWOOD(LOTRTreesRedwood::new),
        DRAGONBLOOD(LOTRTreesDragonblood::new),
        KANUKA(LOTRTreesKanuka::new);

        final Supplier<LOTRTreesGen> factory;
        final MapCodec<Tree> codec;

        Kind(Supplier<LOTRTreesGen> factory) {
            this.factory = factory;
            this.codec = RecordCodecBuilder.mapCodec(i -> i.group(
                    BlockState.CODEC.optionalFieldOf("wood").forGetter(Tree::wood),
                    BlockState.CODEC.optionalFieldOf("leaves").forGetter(Tree::leaves),
                    Codec.INT.optionalFieldOf("min_height").forGetter(Tree::minHeight),
                    Codec.INT.optionalFieldOf("max_height").forGetter(Tree::maxHeight),
                    Codec.INT.optionalFieldOf("trunk_width").forGetter(Tree::trunkWidth),
                    Codec.INT.optionalFieldOf("extra_trunk_width").forGetter(Tree::extraTrunkWidth),
                    Codec.FLOAT.optionalFieldOf("height_factor", 1f).forGetter(Tree::heightFactor),
                    Codec.STRING.listOf().optionalFieldOf("options", List.of()).forGetter(Tree::options)
            ).apply(i, (w, l, min, max, tw, etw, hf, o) -> new Tree(this, w, l, min, max, tw, etw, hf, o)));
        }
    }

    /** Absent fields keep the old generator's defaults; options are the old boolean setters (e.g. "dead", "large"). */
    record Tree(Kind kind, Optional<BlockState> wood, Optional<BlockState> leaves, Optional<Integer> minHeight,
            Optional<Integer> maxHeight, Optional<Integer> trunkWidth, Optional<Integer> extraTrunkWidth, float heightFactor,
            List<String> options) implements Feature {
        @Override
        public MapCodec<Tree> codec() {
            return kind.codec;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            LOTRTreesGen gen = kind.factory.get();
            wood.ifPresent(s -> gen.wood = s);
            leaves.ifPresent(s -> gen.leaves = s);
            minHeight.ifPresent(h -> gen.minHeight = h);
            maxHeight.ifPresent(h -> gen.maxHeight = h);
            trunkWidth.ifPresent(w -> gen.trunkWidth = w);
            extraTrunkWidth.ifPresent(w -> gen.extraTrunkWidth = w);
            gen.heightFactor = heightFactor;
            gen.options = Set.copyOf(options);
            return gen.place(level, random, origin);
        }
    }
}
