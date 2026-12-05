package lotr;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Interval;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Middle-earth dimension {@code lotr:middle_earth} (old LOTRDimension.MIDDLE_EARTH): the map biome source, the
 * terrain density function (both backed by {@link LOTRMiddleEarthGen}) and the {@code /lotr travel} op command.
 * Dimension, biomes, noise settings and surface rule are data under {@code data/lotr/}.
 */
@Mod(LOTR.MODID)
public class LOTRMiddleEarth {
    public static final ResourceKey<Level> DIMENSION =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(LOTR.MODID, "middle_earth"));
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, LOTR.MODID);
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, LOTR.MODID);

    static {
        BIOME_SOURCES.register("middle_earth", () -> MapBiomeSource.CODEC);
        DENSITY_FUNCTION_TYPES.register("middle_earth_terrain", () -> Terrain.CODEC);
    }

    public LOTRMiddleEarth(IEventBus modBus) {
        BIOME_SOURCES.register(modBus);
        DENSITY_FUNCTION_TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, LOTRMiddleEarth::registerCommands);
    }

    /** Biomes from the old map image through the ported LOTRGenLayerWorld layers (biomes are 2D, the same at every y). */
    static final class MapBiomeSource extends BiomeSource implements BiomeResolver {
        static final MapCodec<MapBiomeSource> CODEC = RecordCodecBuilder.mapCodec(
                i -> i.group(RegistryOps.<Biome, MapBiomeSource>retrieveGetter(Registries.BIOME)).apply(i, MapBiomeSource::new));
        /** Indexed by old biome id. */
        private final List<Holder<Biome>> biomes;

        private MapBiomeSource(HolderGetter<Biome> getter) {
            biomes = Arrays.stream(LOTRMiddleEarthBiomes.NAMES)
                    .<Holder<Biome>>map(name -> getter.getOrThrow(
                            ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(LOTR.MODID, name))))
                    .toList();
        }

        @Override
        protected MapCodec<MapBiomeSource> codec() {
            return CODEC;
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() {
            return biomes.stream();
        }

        @Override
        public BiomeResolver createResolver(Climate.Sampler sampler) {
            return this;
        }

        @Override
        public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ) {
            return biomes.get(LOTRMiddleEarthGen.biome(quartX, quartZ));
        }
    }

    /**
     * LOTRChunkProvider's terrain: the old 3D noise lerp ({@code noise}, an old_blended_noise) minus the falloff around
     * the smoothed per-biome base height and variation from the map. Use inside {@code interpolated} with 4x8 cells.
     */
    record Terrain(DensityFunction noise) implements DensityFunction {
        static final MapCodec<Terrain> CODEC = RecordCodecBuilder.mapCodec(
                i -> i.group(DensityFunction.CODEC.fieldOf("noise").forGetter(Terrain::noise)).apply(i, Terrain::new));

        @Override
        public DensitySampler compileSampler(DensityFunction.CompileContext context) {
            DensitySampler noiseSampler = noise.compileSampler(context);
            return new DensitySampler() {
                @Override
                public float sampleValue(SamplerContext ctx, int blockX, int blockY, int blockZ) {
                    return LOTRMiddleEarthGen.density(blockX, blockY, blockZ, noiseSampler.sampleValue(ctx, blockX, blockY, blockZ));
                }

                @Override
                public void sampleVolume(SamplerContext ctx, DensityBuffer out, DensityVolume volume) {
                    noiseSampler.sampleVolume(ctx, out, volume);
                    int i = 0; // DensityVolume order: z, then x, then y
                    for (int z = 0; z < volume.sizeZ(); ++z) {
                        for (int x = 0; x < volume.sizeX(); ++x) {
                            for (int y = 0; y < volume.sizeY(); ++y, ++i) {
                                out.set(i, LOTRMiddleEarthGen.density(volume.blockX(x), volume.blockY(y), volume.blockZ(z), out.get(i)));
                            }
                        }
                    }
                }
            };
        }

        @Override
        public DensityFunction rewriteChildren(DfRewriteRule rule) {
            DensityFunction rewritten = rule.rewrite(noise);
            return rewritten == noise ? this : new Terrain(rewritten);
        }

        @Override
        public Interval range() {
            return Interval.of(-LOTRMiddleEarthGen.DENSITY_LIMIT, LOTRMiddleEarthGen.DENSITY_LIMIT);
        }

        @Override
        public int domainAxes() {
            return ALL_AXES;
        }

        @Override
        public MapCodec<Terrain> codec() {
            return CODEC;
        }
    }

    // shortcut: op command instead of the old ring portal (LOTRBlockPortal frame + LOTREntityPortal from a burning gold
    // ring) and the Elven/Morgul portals; upgrade when the portal blocks, portal entity and faction alignment are ported.
    private static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(LOTR.MODID)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("travel").executes(c -> travel(c.getSource()))));
    }

    /** Overworld -> Middle-earth surface at 0, 0 (old LOTRTeleporter arrival, in the Shire); back -> world spawn. */
    private static int travel(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        boolean toMiddleEarth = !player.level().dimension().equals(DIMENSION);
        ServerLevel level = source.getServer().getLevel(toMiddleEarth ? DIMENSION : Level.OVERWORLD);
        if (level == null) {
            source.sendFailure(Component.literal("Dimension " + DIMENSION.identifier() + " is not loaded"));
            return 0;
        }
        BlockPos column = toMiddleEarth ? BlockPos.ZERO : level.getRespawnData().globalPos().pos();
        level.getChunk(column.getX() >> 4, column.getZ() >> 4); // generate it so the heightmap is valid
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        Vec3 pos = new Vec3(column.getX() + 0.5, y, column.getZ() + 0.5);
        player.teleport(new TeleportTransition(level, pos, Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
        source.sendSuccess(() -> Component.literal("Travelled to " + level.dimension().identifier()), false);
        return 1;
    }
}
