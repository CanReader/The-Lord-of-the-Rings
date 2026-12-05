package lotr;

import static lotr.LOTRMiddleEarthBiomes.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/**
 * Middle-earth biome placement and terrain height, ported from the 1.7.10 LOTRGenLayerWorld layer stack and
 * LOTRChunkProvider.initializeHeightNoise. Works on quart (4-block) coordinates like the old chunk-gen layers: one map
 * pixel is 32 quarts = 128 blocks, map pixel (810, 730) is at the world origin.
 * Plain Java (no Minecraft classes) so the map lookup can be checked outside the game.
 */
final class LOTRMiddleEarthGen {
    static final String MAP_RESOURCE = "/lotr/map/map.png";
    private static final int ORIGIN_X = 810;
    private static final int ORIGIN_Z = 730;
    // shortcut: the old layers were seeded with world seed + 1954, but a 26.3 BiomeSource never sees the world seed, so
    // every world gets the random rivers and sub-biomes of seed 0. Upgrade if biome sources get access to the seed.
    private static final long LAYER_SEED = 1954L;
    private static final int TILE = 64;
    private static final int RADIUS = 6; // LOTRChunkProvider.biomeSampleRadius
    private static final int AREA = TILE + 2 * RADIUS;
    private static final int MAX_TILES = 256;
    /** LOTRBiomeVariant.RIVER: setAbsoluteHeight(-0.5F, 0.05F). */
    private static final float RIVER_HEIGHT = -0.5F - 2.0F + 0.2F;
    private static final float RIVER_HILLS = 0.05F;
    static final float DENSITY_LIMIT = 100.0F;
    private static final float[] KERNEL = new float[(2 * RADIUS + 1) * (2 * RADIUS + 1)];

    static {
        for (int i = -RADIUS; i <= RADIUS; ++i) {
            for (int k = -RADIUS; k <= RADIUS; ++k) {
                KERNEL[i + RADIUS + (k + RADIUS) * (2 * RADIUS + 1)] = 10.0F / (float) Math.sqrt(i * i + k * k + 0.2F);
            }
        }
    }

    private static volatile byte[] mapIds;
    private static int mapWidth;
    private static int mapHeight;
    private static final Map<Long, Tile> TILES = new ConcurrentHashMap<>();
    private static final ThreadLocal<Tile> LAST_TILE = new ThreadLocal<>();

    private LOTRMiddleEarthGen() {
    }

    /** Old biome id (index into {@link LOTRMiddleEarthBiomes#NAMES}) at a quart position. */
    static int biome(int quartX, int quartZ) {
        return tile(quartX, quartZ).biomes[index(quartX, quartZ)] & 0xFF;
    }

    /**
     * One noise cell corner of LOTRChunkProvider.initializeHeightNoise in modern density units (old value / 128).
     * {@code noise} is old_blended_noise, i.e. the old noise1/noise2/noise3 lerp / 128.
     */
    static float density(int blockX, int blockY, int blockZ, float noise) {
        Tile tile = tile(blockX >> 2, blockZ >> 2);
        int i = index(blockX >> 2, blockZ >> 2);
        // shortcut: no noise6 height noise, per-biome xz noise scale, variant hill factor in the noise lerp, roads or
        // flat villages; upgrade with the biome variant layers / roads system.
        double cell = blockY / 8.0;
        double centre = 33 / 2.0 + tile.base[i] * 33 / 16.0 * 4.0;
        double fall = (cell - centre) * 6.0 * 128.0 / 256.0 / tile.variation[i];
        if (fall < 0.0) {
            fall *= 4.0;
        }
        double d = noise * 128.0 - fall;
        if (cell > 29) {
            double slide = (cell - 29) / 3.0;
            d = d * (1.0 - slide) - 10.0 * slide;
        }
        return (float) Math.max(-DENSITY_LIMIT, Math.min(DENSITY_LIMIT, d / 128.0));
    }

    private static int index(int quartX, int quartZ) {
        return (quartX & (TILE - 1)) | (quartZ & (TILE - 1)) * TILE;
    }

    private static Tile tile(int quartX, int quartZ) {
        int tx = Math.floorDiv(quartX, TILE);
        int tz = Math.floorDiv(quartZ, TILE);
        Tile tile = LAST_TILE.get();
        if (tile == null || tile.x != tx || tile.z != tz) {
            long key = (long) tx << 32 | tz & 0xFFFFFFFFL;
            tile = TILES.get(key);
            if (tile == null) {
                if (TILES.size() > MAX_TILES) {
                    TILES.clear();
                }
                tile = computeTile(tx, tz);
                TILES.put(key, tile);
            }
            LAST_TILE.set(tile);
        }
        return tile;
    }

    private record Tile(int x, int z, byte[] biomes, float[] base, float[] variation) {
    }

    private static Tile computeTile(int tx, int tz) {
        Layer[] layers = createLayers(); // layers keep RNG state, so each computation gets its own stack
        int ox = tx * TILE - RADIUS;
        int oz = tz * TILE - RADIUS;
        int[] biomes = layers[0].getInts(ox, oz, AREA, AREA);
        int[] rivers = layers[1].getInts(ox, oz, AREA, AREA);
        List<int[]> structures = structuresNear(ox << 2, oz << 2, (ox + AREA) << 2, (oz + AREA) << 2);
        float[] base = new float[AREA * AREA];
        float[] variation = new float[AREA * AREA];
        for (int k = 0; k < AREA; ++k) {
            for (int i = 0; i < AREA; ++i) {
                int idx = i + k * AREA;
                int id = biomes[idx];
                int x = ox + i << 2;
                int z = oz + k << 2;
                // LOTRWorldChunkManager.getBiomeVariantsFromLayers, river variant only
                int river = rivers[idx];
                if (river == 2 || river == 1 && (FLAGS[id] & RIVER_ALLOWED) != 0 && !structureNear(structures, x, z) && !mountainAt(x, z)) {
                    base[idx] = RIVER_HEIGHT;
                    variation[idx] = RIVER_HILLS;
                } else {
                    base[idx] = HEIGHT_BASE[id] - 2.0F + 0.2F; // rootHeight
                    variation[idx] = HEIGHT_VARIATION[id] / 2.0F;
                }
            }
        }
        byte[] outBiomes = new byte[TILE * TILE];
        float[] outBase = new float[TILE * TILE];
        float[] outVariation = new float[TILE * TILE];
        for (int k = 0; k < TILE; ++k) {
            for (int i = 0; i < TILE; ++i) {
                int centre = i + RADIUS + (k + RADIUS) * AREA;
                float centreHeight = base[centre];
                float totalBase = 0.0F;
                float totalVariation = 0.0F;
                float totalWeight = 0.0F;
                for (int i2 = -RADIUS; i2 <= RADIUS; ++i2) {
                    for (int k2 = -RADIUS; k2 <= RADIUS; ++k2) {
                        int idx = centre + i2 + k2 * AREA;
                        float baseHeight = base[idx];
                        float baseHeightPlus = baseHeight + 2.0F;
                        if (baseHeightPlus == 0.0F) {
                            baseHeightPlus = 0.001F;
                        }
                        float weight = Math.abs(KERNEL[i2 + RADIUS + (k2 + RADIUS) * (2 * RADIUS + 1)] / baseHeightPlus / 2.0F);
                        if (baseHeight > centreHeight) {
                            weight /= 2.0F;
                        }
                        totalBase += baseHeight * weight;
                        totalVariation += variation[idx] * weight;
                        totalWeight += weight;
                    }
                }
                float avgBase = totalBase / totalWeight;
                float avgVariation = totalVariation / totalWeight;
                float mountain = mountainBoost((tx * TILE + i << 2) + 2, (tz * TILE + k << 2) + 2);
                if (mountain > 0.005F) {
                    avgBase += mountain;
                    avgVariation = 0.2F + (avgVariation - 0.2F) / (1.0F + mountain);
                }
                int out = i + k * TILE;
                outBase[out] = (avgBase * 4.0F - 1.0F) / 8.0F;
                outVariation[out] = avgVariation == 0.0F ? 0.001F : avgVariation;
                outBiomes[out] = (byte) biomes[centre];
            }
        }
        return new Tile(tx, tz, outBiomes, outBase, outVariation);
    }

    /** LOTRMountains.getTotalHeightBoost (Mount Doom's lava crater height included, the lava itself is not). */
    static float mountainBoost(int x, int z) {
        float total = 0.0F;
        for (int m = 0; m < MOUNTAINS.length; ++m) {
            int[] mountain = MOUNTAINS[m];
            double dx = x - mountain[0];
            double dz = z - mountain[1];
            double distSq = dx * dx + dz * dz;
            int range = mountain[2];
            int lavaRange = mountain[3];
            if (distSq < range * range) {
                if (lavaRange > 0 && distSq < lavaRange * lavaRange) {
                    total += (1.0F - (float) lavaRange / range) * MOUNTAIN_HEIGHTS[m] * 0.4F;
                } else {
                    total += (1.0F - (float) (Math.sqrt(distSq) / range)) * MOUNTAIN_HEIGHTS[m];
                }
            }
        }
        return total;
    }

    private static boolean mountainAt(int x, int z) {
        return mountainBoost(x, z) > 0.005F;
    }

    private static List<int[]> structuresNear(int minX, int minZ, int maxX, int maxZ) {
        List<int[]> near = new ArrayList<>();
        for (int s = 0; s < STRUCTURES.length; s += 2) {
            int x = STRUCTURES[s];
            int z = STRUCTURES[s + 1];
            if (x > minX - 256 && x < maxX + 256 && z > minZ - 256 && z < maxZ + 256) {
                near.add(new int[] {x, z});
            }
        }
        return near;
    }

    /** LOTRFixedStructures.structureNear / waypoint check of _mountainNear_structureNear (roads not ported). */
    private static boolean structureNear(List<int[]> structures, int x, int z) {
        for (int[] s : structures) {
            double dx = x - s[0];
            double dz = z - s[1];
            if (dx * dx + dz * dz < 256.0 * 256.0) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ map image

    private static byte[] mapIds() {
        byte[] ids = mapIds;
        if (ids == null) {
            synchronized (LOTRMiddleEarthGen.class) {
                if (mapIds == null) {
                    mapIds = loadMap();
                }
                ids = mapIds;
            }
        }
        return ids;
    }

    private static byte[] loadMap() {
        BufferedImage image;
        try (InputStream in = LOTRMiddleEarthGen.class.getResourceAsStream(MAP_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Middle-earth map image " + MAP_RESOURCE + " is missing from the lotr jar");
            }
            image = ImageIO.read(in);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the Middle-earth map image " + MAP_RESOURCE, e);
        }
        if (image == null) {
            throw new IllegalStateException("Middle-earth map image " + MAP_RESOURCE + " is not a readable image");
        }
        Map<Integer, Integer> idByColor = new HashMap<>();
        for (int id = 0; id < COLORS.length; ++id) {
            idByColor.put(COLORS[id], id);
        }
        int width = image.getWidth();
        int height = image.getHeight();
        byte[] ids = new byte[width * height];
        int[] row = new int[width];
        for (int z = 0; z < height; ++z) {
            image.getRGB(0, z, width, 1, row, 0, width);
            for (int x = 0; x < width; ++x) {
                Integer id = idByColor.get(row[x] & 0xFFFFFF);
                if (id == null) {
                    throw new IllegalStateException(String.format("Unknown biome colour #%06X at %d, %d of the Middle-earth map %s",
                            row[x] & 0xFFFFFF, x, z, MAP_RESOURCE));
                }
                ids[x + z * width] = (byte) (int) id;
            }
        }
        mapWidth = width;
        mapHeight = height;
        return ids;
    }

    // ------------------------------------------------------------------ gen layers (1.7.10 GenLayer + LOTRGenLayer*)

    /** LOTRGenLayerWorld.createWorld for Middle-earth (not the Classic world type): the biome and river layers. */
    private static Layer[] createLayers() {
        Layer rivers = new RiverInit(100L);
        rivers = zoom(1000L, rivers, 10);
        rivers = new River(1L, rivers);
        rivers = new Smooth(1000L, rivers);
        rivers = zoom(1000L, rivers, 1);
        Layer subtypes = zoom(3000L, new SubtypesInit(3000L), 2);
        Layer world = new MapLayer();
        Layer mapRivers = new ExtractMapRivers(5000L, world);
        Layer biomes = new RemoveMapRivers(1000L, world);
        biomes = new Subtypes(1000L, biomes, subtypes);
        biomes = new NearHaradRiverbanks(200L, biomes, mapRivers);
        biomes = new NearHaradOasis(500L, biomes);
        biomes = zoom(1000L, biomes, 1);
        biomes = new Beach(1000L, biomes);
        biomes = zoom(1000L, biomes, 2);
        biomes = new OasisLake(600L, biomes);
        biomes = zoom(1000L, biomes, 2);
        biomes = new Smooth(1000L, biomes);
        for (int i = 0; i < 4; ++i) {
            mapRivers = new MapRiverZoom(4000L + i, mapRivers);
        }
        mapRivers = new NarrowRivers(3000L, mapRivers, 6);
        mapRivers = zoom(4000L, mapRivers, 1);
        rivers = new IncludeMapRivers(5000L, rivers, mapRivers);
        biomes.initWorldGenSeed(LAYER_SEED);
        rivers.initWorldGenSeed(LAYER_SEED);
        return new Layer[] {biomes, rivers};
    }

    private static Layer zoom(long seed, Layer layer, int zooms) {
        for (int i = 0; i < zooms; ++i) {
            layer = new Zoom(seed + i, layer);
        }
        return layer;
    }

    private static boolean has(int id, int flag) {
        return (FLAGS[id] & flag) != 0;
    }

    private static int clamp(int id) {
        return Math.max(0, Math.min(255, id));
    }

    /** 1.7.10 GenLayer: the linear congruential seeding and helpers. */
    private abstract static class Layer {
        private final long baseSeed;
        final Layer[] parents;
        private long worldGenSeed;
        private long chunkSeed;

        Layer(long seed, Layer... parents) {
            long s = seed;
            for (int i = 0; i < 3; ++i) {
                s = mix(s, seed);
            }
            this.baseSeed = s;
            this.parents = parents;
        }

        private static long mix(long s, long add) {
            return s * (s * 6364136223846793005L + 1442695040888963407L) + add;
        }

        void initWorldGenSeed(long seed) {
            for (Layer parent : parents) {
                parent.initWorldGenSeed(seed);
            }
            long s = seed;
            for (int i = 0; i < 3; ++i) {
                s = mix(s, baseSeed);
            }
            worldGenSeed = s;
        }

        void initChunkSeed(long x, long z) {
            chunkSeed = mix(mix(mix(mix(worldGenSeed, x), z), x), z);
        }

        int nextInt(int bound) {
            int i = (int) ((chunkSeed >> 24) % bound);
            if (i < 0) {
                i += bound;
            }
            chunkSeed = mix(chunkSeed, worldGenSeed);
            return i;
        }

        int selectRandom(int... values) {
            return values[nextInt(values.length)];
        }

        int selectModeOrRandom(int a, int b, int c, int d) {
            if (b == c && c == d) {
                return b;
            }
            if (a == b && a == c || a == b && a == d || a == c && a == d || a == b && c != d || a == c && b != d || a == d && b != c) {
                return a;
            }
            if (b == c && a != d || b == d && a != c) {
                return b;
            }
            if (c == d && a != b) {
                return c;
            }
            return selectRandom(a, b, c, d);
        }

        Layer parent() {
            return parents[0];
        }

        abstract int[] getInts(int x, int z, int w, int h);
    }

    /** LOTRGenLayerWorld: map pixels, ocean outside the map. */
    private static final class MapLayer extends Layer {
        MapLayer() {
            super(0L);
        }

        @Override
        int[] getInts(int x, int z, int w, int h) {
            byte[] ids = mapIds();
            int[] out = new int[w * h];
            for (int k1 = 0; k1 < h; ++k1) {
                for (int i1 = 0; i1 < w; ++i1) {
                    int px = x + i1 + ORIGIN_X;
                    int pz = z + k1 + ORIGIN_Z;
                    out[i1 + k1 * w] = px < 0 || px >= mapWidth || pz < 0 || pz >= mapHeight ? OCEAN : ids[pz * mapWidth + px] & 0xFF;
                }
            }
            return out;
        }
    }

    private static final class Zoom extends Layer {
        Zoom(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int i1 = i >> 1;
            int k1 = k >> 1;
            int xSizeZoom = (xSize >> 1) + 2;
            int zSizeZoom = (zSize >> 1) + 2;
            int[] in = parent().getInts(i1, k1, xSizeZoom, zSizeZoom);
            int i2 = xSizeZoom - 1 << 1;
            int k2 = zSizeZoom - 1 << 1;
            int[] ints = new int[i2 * k2];
            for (int k3 = 0; k3 < zSizeZoom - 1; ++k3) {
                for (int i3 = 0; i3 < xSizeZoom - 1; ++i3) {
                    initChunkSeed((long) i3 + i1 << 1, (long) k3 + k1 << 1);
                    int int00 = clamp(in[i3 + k3 * xSizeZoom]);
                    int int01 = clamp(in[i3 + (k3 + 1) * xSizeZoom]);
                    int int10 = clamp(in[i3 + 1 + k3 * xSizeZoom]);
                    int int11 = clamp(in[i3 + 1 + (k3 + 1) * xSizeZoom]);
                    int index = (i3 << 1) + (k3 << 1) * i2;
                    int r0010 = selectRandom(int00, int10);
                    int r0001 = selectRandom(int00, int01);
                    int mode = selectModeOrRandom(int00, int10, int01, int11);
                    ints[index] = int00;
                    ints[index + 1] = r0010;
                    ints[index + i2] = r0001;
                    ints[index + i2 + 1] = mode;
                }
            }
            int[] out = new int[xSize * zSize];
            for (int k3 = 0; k3 < zSize; ++k3) {
                System.arraycopy(ints, (k3 + (k & 1)) * i2 + (i & 1), out, k3 * xSize, xSize);
            }
            return out;
        }
    }

    private static final class Smooth extends Layer {
        Smooth(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int xSizeP = xSize + 2;
            int[] in = parent().getInts(i - 1, k - 1, xSizeP, zSize + 2);
            int[] out = new int[xSize * zSize];
            for (int k2 = 0; k2 < zSize; ++k2) {
                for (int i2 = 0; i2 < xSize; ++i2) {
                    int centre = in[i2 + 1 + (k2 + 1) * xSizeP];
                    int xn = in[i2 + (k2 + 1) * xSizeP];
                    int xp = in[i2 + 2 + (k2 + 1) * xSizeP];
                    int zn = in[i2 + 1 + k2 * xSizeP];
                    int zp = in[i2 + 1 + (k2 + 2) * xSizeP];
                    if (xn == xp && zn == zp) {
                        initChunkSeed(i2 + i, k2 + k);
                        centre = nextInt(2) == 0 ? xn : zn;
                    } else {
                        if (xn == xp) {
                            centre = xn;
                        }
                        if (zn == zp) {
                            centre = zn;
                        }
                    }
                    out[i2 + k2 * xSize] = centre;
                }
            }
            return out;
        }
    }

    private static final class RiverInit extends Layer {
        RiverInit(long seed) {
            super(seed);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    initChunkSeed(i + i1, k + k1);
                    out[i1 + k1 * xSize] = 2 + nextInt(299999); // the zooms clamp this to 255, as in the old mod
                }
            }
            return out;
        }
    }

    /** 1 where the river-init region changes (random river), 0 elsewhere. */
    private static final class River extends Layer {
        River(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + 2;
            int[] in = parent().getInts(i - 1, k - 1, w, zSize + 2);
            int[] out = new int[xSize * zSize];
            for (int k3 = 0; k3 < zSize; ++k3) {
                for (int i3 = 0; i3 < xSize; ++i3) {
                    int centre = in[i3 + 1 + (k3 + 1) * w];
                    boolean same = centre == in[i3 + (k3 + 1) * w] && centre == in[i3 + 1 + k3 * w]
                            && centre == in[i3 + 2 + (k3 + 1) * w] && centre == in[i3 + 1 + (k3 + 2) * w];
                    out[i3 + k3 * xSize] = same ? 0 : 1;
                }
            }
            return out;
        }
    }

    /** 2 on map river pixels, 0 elsewhere. */
    private static final class ExtractMapRivers extends Layer {
        ExtractMapRivers(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int[] in = parent().getInts(i, k, xSize, zSize);
            int[] out = new int[xSize * zSize];
            for (int n = 0; n < out.length; ++n) {
                out[n] = clamp(in[n]) == RIVER ? 2 : 0;
            }
            return out;
        }
    }

    /** Replaces map river pixels with the most common neighbouring biome (watery neighbours first at range 1). */
    private static final class RemoveMapRivers extends Layer {
        private static final int MAX_RANGE = 4;

        RemoveMapRivers(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + MAX_RANGE * 2;
            int[] in = parent().getInts(i - MAX_RANGE, k - MAX_RANGE, w, zSize + MAX_RANGE * 2);
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    initChunkSeed(i + i1, k + k1);
                    int biomeID = in[i1 + MAX_RANGE + (k1 + MAX_RANGE) * w];
                    if (biomeID != RIVER) {
                        out[i1 + k1 * xSize] = clamp(biomeID);
                        continue;
                    }
                    int replaceID = -1;
                    for (int range = 1; range <= MAX_RANGE; ++range) {
                        // HashMap, as in the old code: the iteration order decides which tied biome nextInt picks
                        HashMap<Integer, Integer> viable = new HashMap<>();
                        HashMap<Integer, Integer> viableWateryAdjacent = new HashMap<>();
                        for (int k2 = k1 - range; k2 <= k1 + range; ++k2) {
                            for (int i2 = i1 - range; i2 <= i1 + range; ++i2) {
                                if (Math.abs(i2 - i1) != range && Math.abs(k2 - k1) != range) {
                                    continue;
                                }
                                int sub = in[i2 + MAX_RANGE + (k2 + MAX_RANGE) * w];
                                if (sub == RIVER) {
                                    continue;
                                }
                                HashMap<Integer, Integer> map = has(sub, WATERY) && range == 1 ? viableWateryAdjacent : viable;
                                map.merge(sub, 1, Integer::sum);
                            }
                        }
                        Map<Integer, Integer> priority = viableWateryAdjacent.isEmpty() ? viable : viableWateryAdjacent;
                        if (priority.isEmpty()) {
                            continue;
                        }
                        int maxCount = 0;
                        for (int count : priority.values()) {
                            maxCount = Math.max(maxCount, count);
                        }
                        List<Integer> maxCountBiomes = new ArrayList<>();
                        for (Map.Entry<Integer, Integer> e : priority.entrySet()) {
                            if (e.getValue() == maxCount) {
                                maxCountBiomes.add(e.getKey());
                            }
                        }
                        replaceID = maxCountBiomes.get(nextInt(maxCountBiomes.size()));
                        break;
                    }
                    out[i1 + k1 * xSize] = replaceID == -1 ? 0 : replaceID;
                }
            }
            return out;
        }
    }

    private static final class SubtypesInit extends Layer {
        SubtypesInit(long seed) {
            super(seed);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    initChunkSeed(i + i1, k + k1);
                    out[i1 + k1 * xSize] = nextInt(100);
                }
            }
            return out;
        }
    }

    /** LOTRGenLayerBiomeSubtypes: Shire woodlands, glaciers, Far Harad forest, Taurethrim clearings, volcanoes, islands. */
    private static final class Subtypes extends Layer {
        Subtypes(long seed, Layer biomes, Layer subtypes) {
            super(seed, biomes, subtypes);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int[] biomes = parent().getInts(i, k, xSize, zSize);
            int[] variants = parents[1].getInts(i, k, xSize, zSize);
            int[] out = new int[xSize * zSize];
            for (int n = 0; n < out.length; ++n) {
                int biome = biomes[n];
                int v = variants[n];
                if (biome == SHIRE && v < 15 && v != 0) {
                    biome = SHIRE_WOODLANDS;
                } else if (biome == FORODWAITH_MOUNTAINS && v < 5) {
                    biome = FORODWAITH_GLACIER;
                } else if (biome == FAR_HARAD && v < 20) {
                    biome = FAR_HARAD_FOREST;
                } else if (biome == FAR_HARAD_JUNGLE && v < 15) {
                    biome = TAUREDAIN_CLEARING;
                } else if (biome == PERTOROGWAITH && v < 15) {
                    biome = FAR_HARAD_VOLCANO;
                } else if (biome == OCEAN && v < 2) {
                    biome = ISLAND;
                }
                out[n] = biome;
            }
            return out;
        }
    }

    private static final class NearHaradRiverbanks extends Layer {
        NearHaradRiverbanks(long seed, Layer biomes, Layer mapRivers) {
            super(seed, biomes, mapRivers);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + 3;
            int[] biomes = parent().getInts(i - 2, k - 2, w, zSize + 3);
            int[] mapRivers = parents[1].getInts(i - 2, k - 2, w, zSize + 3);
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    int biomeID = clamp(biomes[i1 + 2 + (k1 + 2) * w]);
                    int newID = biomeID;
                    if (has(biomeID, NEAR_HARAD_TYPE)) {
                        for (int i2 = -2; i2 <= 1; ++i2) {
                            for (int k2 = -2; k2 <= 1; ++k2) {
                                if (mapRivers[i1 + 2 + i2 + (k1 + 2 + k2) * w] == 2) {
                                    newID = NEAR_HARAD_RIVERBANK;
                                }
                            }
                        }
                    }
                    out[i1 + k1 * xSize] = newID;
                }
            }
            return out;
        }
    }

    private static final class NearHaradOasis extends Layer {
        NearHaradOasis(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + 2;
            int[] biomes = parent().getInts(i - 1, k - 1, w, zSize + 2);
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    initChunkSeed(i + i1, k + k1);
                    int biomeID = clamp(biomes[i1 + 1 + (k1 + 1) * w]);
                    int newID = biomeID;
                    if (has(biomeID, NEAR_HARAD_TYPE) && nextInt(200) == 0 && surrounded(biomes, i1, k1, w, NEAR_HARAD_TYPE)) {
                        newID = NEAR_HARAD_OASIS;
                    }
                    out[i1 + k1 * xSize] = newID;
                }
            }
            return out;
        }
    }

    private static boolean surrounded(int[] biomes, int i1, int k1, int w, int flag) {
        for (int i2 = -1; i2 <= 1; ++i2) {
            for (int k2 = -1; k2 <= 1; ++k2) {
                if (!has(biomes[i1 + 1 + i2 + (k1 + 1 + k2) * w], flag)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** LOTRGenLayerBeach with target biome ocean. */
    private static final class Beach extends Layer {
        Beach(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + 2;
            int[] biomes = parent().getInts(i - 1, k - 1, w, zSize + 2);
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    initChunkSeed(i + i1, k + k1);
                    int c = i1 + 1 + (k1 + 1) * w;
                    int biomeID = clamp(biomes[c]);
                    int newID = biomeID;
                    if (biomeID != OCEAN && !has(biomeID, WATERY)
                            && (biomes[c - w] == OCEAN || biomes[c + 1] == OCEAN || biomes[c - 1] == OCEAN || biomes[c + w] == OCEAN)) {
                        if (has(biomeID, LINDON_TYPE)) {
                            newID = nextInt(3) == 0 ? LINDON_COAST : BEACH_WHITE;
                        } else if (has(biomeID, FORODWAITH_TYPE)) {
                            newID = FORODWAITH_COAST;
                        } else if (!has(biomeID, KEEP_COAST) && !has(biomeID, BEACH_TYPE)) {
                            newID = has(biomeID, WHITE_SAND) ? BEACH_WHITE : nextInt(20) == 0 ? BEACH_GRAVEL : BEACH;
                        }
                    }
                    out[i1 + k1 * xSize] = clamp(newID);
                }
            }
            return out;
        }
    }

    /** An oasis surrounded by oasis becomes a lake. */
    private static final class OasisLake extends Layer {
        OasisLake(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + 2;
            int[] biomes = parent().getInts(i - 1, k - 1, w, zSize + 2);
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    int biomeID = biomes[i1 + 1 + (k1 + 1) * w];
                    out[i1 + k1 * xSize] = has(biomeID, OASIS_TYPE) && surrounded(biomes, i1, k1, w, OASIS_TYPE) ? LAKE : biomeID;
                }
            }
            return out;
        }
    }

    /** Zooms the 0/2 map river layer, cutting corners where three neighbours disagree. */
    private static final class MapRiverZoom extends Layer {
        MapRiverZoom(long seed, Layer parent) {
            super(seed, parent);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int i1 = (i >> 1) - 1;
            int k1 = (k >> 1) - 1;
            int w = (xSize >> 1) + 4;
            int zSizeZoom = (zSize >> 1) + 4;
            int[] r = parent().getInts(i1, k1, w, zSizeZoom);
            int i2 = w - 3 << 1;
            int k2 = zSizeZoom - 3 << 1;
            int[] ints = new int[i2 * k2];
            for (int k3 = 0; k3 < zSizeZoom - 3; ++k3) {
                for (int i3 = 0; i3 < w - 3; ++i3) {
                    for (int i4 = 0; i4 <= 1; ++i4) {
                        for (int k4 = 0; k4 <= 1; ++k4) {
                            int int00 = r[i3 + 1 + (k3 + 1) * w];
                            int opp = int00 == 0 ? 2 : 0;
                            boolean replace;
                            if (i4 == 0 && k4 == 0) {
                                replace = r[i3 + k3 * w] == opp && r[i3 + 1 + k3 * w] == opp && r[i3 + (k3 + 1) * w] == opp;
                            } else if (i4 == 1 && k4 == 0) {
                                replace = r[i3 + 1 + k3 * w] == opp && r[i3 + 2 + k3 * w] == opp && r[i3 + 2 + (k3 + 1) * w] == opp;
                            } else if (i4 == 0) {
                                replace = r[i3 + (k3 + 1) * w] == opp && r[i3 + (k3 + 2) * w] == opp && r[i3 + 1 + (k3 + 2) * w] == opp;
                            } else {
                                replace = r[i3 + 2 + (k3 + 1) * w] == opp && r[i3 + 1 + (k3 + 2) * w] == opp && r[i3 + 2 + (k3 + 2) * w] == opp;
                            }
                            ints[(i3 << 1) + i4 + ((k3 << 1) + k4) * i2] = replace ? opp : int00;
                        }
                    }
                }
            }
            int[] out = new int[xSize * zSize];
            for (int k3 = 0; k3 < zSize; ++k3) {
                System.arraycopy(ints, (k3 + (k & 1)) * i2 + (i & 1), out, k3 * xSize, xSize);
            }
            return out;
        }
    }

    /** Narrows the zoomed map rivers: a river cell with a non-river cell within maxRange is cleared. */
    private static final class NarrowRivers extends Layer {
        private final int maxRange;

        NarrowRivers(long seed, Layer parent, int maxRange) {
            super(seed, parent);
            this.maxRange = maxRange;
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int w = xSize + maxRange * 2;
            int[] rivers = parent().getInts(i - maxRange, k - maxRange, w, zSize + maxRange * 2);
            int[] out = new int[xSize * zSize];
            for (int k1 = 0; k1 < zSize; ++k1) {
                for (int i1 = 0; i1 < xSize; ++i1) {
                    int isRiver = rivers[i1 + maxRange + (k1 + maxRange) * w];
                    search:
                    for (int range = 1; isRiver > 0 && range <= maxRange; ++range) {
                        for (int k2 = k1 - range; k2 <= k1 + range; ++k2) {
                            for (int i2 = i1 - range; i2 <= i1 + range; ++i2) {
                                if ((Math.abs(i2 - i1) == range || Math.abs(k2 - k1) == range)
                                        && rivers[i2 + maxRange + (k2 + maxRange) * w] == 0) {
                                    isRiver = 0;
                                    break search;
                                }
                            }
                        }
                    }
                    out[i1 + k1 * xSize] = isRiver;
                }
            }
            return out;
        }
    }

    private static final class IncludeMapRivers extends Layer {
        IncludeMapRivers(long seed, Layer rivers, Layer mapRivers) {
            super(seed, rivers, mapRivers);
        }

        @Override
        int[] getInts(int i, int k, int xSize, int zSize) {
            int[] rivers = parent().getInts(i, k, xSize, zSize);
            int[] mapRivers = parents[1].getInts(i, k, xSize, zSize);
            int[] out = new int[xSize * zSize];
            for (int n = 0; n < out.length; ++n) {
                out[n] = mapRivers[n] == 2 ? 2 : rivers[n];
            }
            return out;
        }
    }
}
