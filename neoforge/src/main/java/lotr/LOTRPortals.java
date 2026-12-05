package lotr;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lotr.LOTRFactions.Faction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * The ways into Middle-earth: the Ring Portal (LOTREntityPortal, made by burning the gold ring in the overworld) and the
 * Elven / Morgul portals (LOTRBlockElvenPortal / LOTRBlockMorgulPortal, made by dropping elanor / niphredil or a bone into
 * their frame), with the LOTRTeleporter* arrival rules. Teleporting uses the 26.3 Portal / PortalProcessor path.
 */
@Mod(LOTR.MODID)
public class LOTRPortals {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LOTR.MODID);
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(LOTR.MODID);
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, LOTR.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, LOTR.MODID);

    // LOTRMod: hardness -1, glass sound, light 0.875 (13), no item, no drops
    public static final DeferredBlock<PortalBlock> ELVEN_PORTAL = BLOCKS.registerBlock("elven_portal", p -> new PortalBlock(p, false), LOTRPortals::portalProperties);
    public static final DeferredBlock<PortalBlock> MORGUL_PORTAL = BLOCKS.registerBlock("morgul_portal", p -> new PortalBlock(p, true), LOTRPortals::portalProperties);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortalBlockEntity>> PORTAL_BE = BLOCK_ENTITIES.register("portal",
            () -> new BlockEntityType<>(PortalBlockEntity::new, ELVEN_PORTAL.get(), MORGUL_PORTAL.get()));
    // the 26.3 PortalForcer finds nether portals through POIs; this replaces the old 257-block column scan of placeInExistingPortal
    public static final DeferredHolder<PoiType, PoiType> ELVEN_PORTAL_POI = POI_TYPES.register("elven_portal",
            () -> new PoiType(Set.copyOf(ELVEN_PORTAL.get().getStateDefinition().getPossibleStates()), 0, 1));
    public static final DeferredHolder<PoiType, PoiType> MORGUL_PORTAL_POI = POI_TYPES.register("morgul_portal",
            () -> new PoiType(Set.copyOf(MORGUL_PORTAL.get().getStateDefinition().getPossibleStates()), 0, 1));
    // old entity id "Portal", tracking range 80 blocks, update interval 3
    public static final DeferredHolder<EntityType<?>, EntityType<RingPortal>> RING_PORTAL = ENTITIES.registerEntityType("portal", RingPortal::new,
            MobCategory.MISC, b -> b.sized(3.0F, 1.5F).clientTrackingRange(5).updateInterval(3));
    /** LOTRLevelData madePortal / madeMiddleEarthPortal / overworldPortalX,Y,Z; kept on the overworld level. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PortalData>> PORTAL_DATA = ATTACHMENT_TYPES.register("portals",
            () -> AttachmentType.builder(() -> PortalData.DEFAULT).serialize(PortalData.CODEC).build());

    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ENABLE_PORTALS = CONFIG
            .comment("Enable or disable the buildable Middle-earth portals (excluding the Ring Portal). If disabled, portals can still be made, but will not function")
            .define("enablePortals", true);
    private static final ModConfigSpec CONFIG_SPEC = CONFIG.build();

    private static final DeferredItem<Item> GOLD_RING = DeferredItem.createItem(id("gold_ring"));
    private static final DeferredItem<Item> ELANOR = DeferredItem.createItem(id("elanor"));
    private static final DeferredItem<Item> NIPHREDIL = DeferredItem.createItem(id("niphredil"));
    private static final DeferredBlock<Block> QUENDITE_GRASS = DeferredBlock.createBlock(id("elvengrass"));
    private static final DeferredBlock<Block> MORDOR_ROCK = DeferredBlock.createBlock(id("mordor_rock"));
    /** LOTRMod.guldurilBrick, any metadata. */
    private static final List<DeferredBlock<Block>> GULDURIL_BRICKS = Arrays.stream(new String[] {"mordor_brick", "mordor_brick_cracked",
            "angmar_brick", "angmar_brick_cracked", "dol_guldur_brick", "dol_guldur_brick_cracked", "gondor_brick", "gondor_brick_mossy",
            "gondor_brick_cracked", "numenorean_brick"}).map(n -> DeferredBlock.<Block>createBlock(id("gulduril_" + n))).toList();

    public LOTRPortals(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        POI_TYPES.register(modBus);
        ATTACHMENT_TYPES.register(modBus);
        container.registerConfig(ModConfig.Type.LOCAL, CONFIG_SPEC, "lotr-portals.toml");
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, LOTRPortals::onPlayerTick);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }

    private static Block.Properties portalProperties(Block.Properties p) {
        return p.strength(-1f, 3600000f).noCollision().noOcclusion().noLootTable().lightLevel(s -> 13).sound(SoundType.GLASS)
                .pushReaction(PushReaction.IMMOVEABLE);
    }

    static boolean isPortalDimension(Level level) {
        return level.dimension() == Level.OVERWORLD || level.dimension() == LOTRMiddleEarth.DIMENSION;
    }

    /** Overworld <-> Middle-earth, as LOTRBlockPortal.transferEntity / LOTREntityPortal.transferEntity. */
    private static @Nullable ServerLevel otherLevel(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD ? level.getServer().getLevel(LOTRMiddleEarth.DIMENSION) : level.getServer().overworld();
    }

    public record PortalData(boolean madePortal, boolean madeMiddleEarthPortal, BlockPos overworldPortal) {
        static final PortalData DEFAULT = new PortalData(false, false, BlockPos.ZERO);
        static final MapCodec<PortalData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.fieldOf("made_portal").forGetter(PortalData::madePortal),
                Codec.BOOL.fieldOf("made_middle_earth_portal").forGetter(PortalData::madeMiddleEarthPortal),
                BlockPos.CODEC.fieldOf("overworld_portal").forGetter(PortalData::overworldPortal)).apply(i, PortalData::new));
    }

    /** LOTRTickHandlerServer.onPlayerTick: burning gold ring -> Ring Portal, flowers / bones in a frame -> Elven / Morgul portal. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !isPortalDimension(level)) {
            return;
        }
        Player player = event.getEntity();
        ServerLevel overworld = level.getServer().overworld();
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16.0))) {
            if (item.isRemoved()) {
                continue;
            }
            ItemStack stack = item.getItem();
            if (level == overworld && stack.is(GOLD_RING.get()) && item.isOnFire() && !overworld.getData(PORTAL_DATA).madePortal()) {
                overworld.setData(PORTAL_DATA, new PortalData(true, overworld.getData(PORTAL_DATA).madeMiddleEarthPortal(), item.blockPosition()));
                item.discard();
                // createExplosion(player, ..., 3, smoking = true): breaks blocks, no fire, the player is the excluded source
                level.explode(player, item.getX(), item.getY() + 3.0, item.getZ(), 3.0F, Level.ExplosionInteraction.BLOCK);
                RingPortal portal = new RingPortal(RING_PORTAL.get(), level);
                portal.snapTo(item.getX(), item.getY() + 3.0, item.getZ(), 0.0F, 0.0F);
                level.addFreshEntity(portal);
                continue;
            }
            if ((stack.is(ELANOR.get()) || stack.is(NIPHREDIL.get())) && ELVEN_PORTAL.get().isAligned(player)) {
                ELVEN_PORTAL.get().tryActivate(level, item);
            } else if (stack.is(Tags.Items.BONES) && MORGUL_PORTAL.get().isAligned(player)) {
                MORGUL_PORTAL.get().tryActivate(level, item);
            }
        }
    }

    /** LOTRTeleporter: Middle-earth arrival at (0, top, 0) with a Ring Portal there the first time; return to the burnt ring. */
    private static @Nullable TeleportTransition ringDestination(ServerLevel level, Entity entity) {
        ServerLevel overworld = level.getServer().overworld();
        ServerLevel target = otherLevel(level);
        if (target == null) {
            return null;
        }
        PortalData data = overworld.getData(PORTAL_DATA);
        BlockPos pos;
        if (target == overworld) {
            pos = data.overworldPortal();
        } else {
            target.getChunk(0, 0);
            // shortcut: heightmap top instead of LOTRMod.getTrueTopBlock, so over water this lands on the surface, not the sea bed
            pos = new BlockPos(0, target.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0);
            if (!data.madeMiddleEarthPortal()) {
                overworld.setData(PORTAL_DATA, new PortalData(data.madePortal(), true, data.overworldPortal()));
                RingPortal portal = new RingPortal(RING_PORTAL.get(), target);
                portal.snapTo(0.5, pos.getY() + 3.5, 0.5, 0.0F, 0.0F);
                target.addFreshEntity(portal);
            }
        }
        return new TeleportTransition(target, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5), Vec3.ZERO, entity.getYRot(), 0.0F,
                TeleportTransition.PLACE_PORTAL_TICKET);
    }

    public static class PortalBlock extends BaseEntityBlock implements Portal {
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);
        final boolean morgul;
        private final Faction[] factions;

        PortalBlock(Properties properties, boolean morgul) {
            super(properties);
            this.morgul = morgul;
            factions = morgul ? new Faction[] {Faction.MORDOR, Faction.ANGMAR, Faction.DOL_GULDUR} : new Faction[] {Faction.LOTHLORIEN, Faction.HIGH_ELF};
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new PortalBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, PORTAL_BE.get(), (l, pos, s, be) -> checkFrame(l, pos));
        }

        boolean isAligned(Player player) {
            return Arrays.stream(factions).anyMatch(f -> LOTRFactions.getAlignment(player, f) >= 1.0F);
        }

        /** LOTRBlockPortal.canUsePortal. */
        boolean canUse(Entity entity) {
            if (entity instanceof Player player) {
                return player.isCreative() || isAligned(player);
            }
            // shortcut: every non-player is UNALIGNED (neutral to all portal factions) until NPCs are ported; then also refuse NPCs whose faction is an enemy of all of them
            return !entity.isPassenger() && !entity.isVehicle() && !entity.isOnPortalCooldown();
        }

        /** Same rule as the client overlay: usable, not riding and not ridden. */
        boolean canEnter(Entity entity) {
            return ENABLE_PORTALS.get() && canUse(entity) && !entity.isPassenger() && !entity.isVehicle();
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
            if (!level.isClientSide() && !isPortalDimension(level)) {
                level.removeBlock(pos, false);
            }
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean isPrecise) {
            if (!ENABLE_PORTALS.get()) {
                return;
            }
            if (canUse(entity)) {
                if (!entity.isPassenger() && !entity.isVehicle()) {
                    entity.setAsInsidePortal(this, pos);
                }
            } else if (level instanceof ServerLevel serverLevel) {
                entity.igniteForSeconds(4);
                entity.hurtServer(serverLevel, level.damageSources().inFire(), 2.0F);
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.GENERIC_EXTINGUISH_FIRE, entity.getSoundSource(), 0.5F,
                        1.5F + (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.5F);
            }
        }

        /** Players wait EntityPlayer.getMaxInPortalTime() (80 ticks, 0 in creative), other entities go at once: the nether portal rule. */
        @Override
        public int getPortalTransitionTime(ServerLevel level, Entity entity) {
            return ((Portal) Blocks.NETHER_PORTAL).getPortalTransitionTime(level, entity);
        }

        /** LOTRTeleporterElvenPortal / LOTRTeleporterMorgulPortal.placeInPortal. */
        @Override
        public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos portalPos) {
            ServerLevel target = otherLevel(level);
            if (target == null) {
                return null;
            }
            BlockPos center = findPortal(target, entity.position());
            if (center == null) {
                center = makePortal(target, entity);
            }
            RandomSource random = target.getRandom();
            double x = center.getX(), z = center.getZ();
            switch (random.nextInt(4)) {
                case 0 -> { x += -2 + 0.5; z += -1 + 0.25 + random.nextFloat() * 2.0F; }
                case 1 -> { x += 2 + 0.5; z += -1 + 0.25 + random.nextFloat() * 2.0F; }
                case 2 -> { x += -1 + 0.25 + random.nextFloat() * 2.0F; z += -2 + 0.25; }
                default -> { x += -1 + 0.25 + random.nextFloat() * 2.0F; z += 2 + 0.25; }
            }
            return new TeleportTransition(target, new Vec3(x, center.getY() + 1, z), Vec3.ZERO, entity.getYRot(), entity.getXRot(),
                    TeleportTransition.PLACE_PORTAL_TICKET);
        }

        /** placeInExistingPortal: the nearest complete 3x3 of this portal within 128 blocks. */
        private @Nullable BlockPos findPortal(ServerLevel level, Vec3 near) {
            PoiManager poi = level.getPoiManager();
            BlockPos origin = BlockPos.containing(near);
            poi.ensureLoadedAndValid(level, origin, 128);
            DeferredHolder<PoiType, PoiType> type = morgul ? MORGUL_PORTAL_POI : ELVEN_PORTAL_POI;
            Set<BlockPos> blocks = poi.getInSquare(h -> h.value() == type.get(), origin, 128, PoiManager.Occupancy.ANY)
                    .map(PoiRecord::getPos).collect(Collectors.toSet());
            return blocks.stream()
                    .filter(c -> BlockPos.betweenClosedStream(c.offset(-1, 0, -1), c.offset(1, 0, 1)).allMatch(blocks::contains))
                    .min(Comparator.comparingDouble(c -> c.distToCenterSqr(near))).orElse(null);
        }

        /** makePortal: the nearest flat 5x5 spot within 16 blocks, else a floating frame on dirt / Mordor rock at y 70+. */
        private BlockPos makePortal(ServerLevel level, Entity entity) {
            int air = morgul ? 3 : 2; // free height above the frame: the Morgul one has gulduril pillars on its corners
            int ex = Mth.floor(entity.getX()), ez = Mth.floor(entity.getZ());
            int bestX = ex, bestY = Mth.floor(entity.getY()), bestZ = ez;
            double best = -1.0;
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int x = ex - 16; x <= ex + 16; x++) {
                for (int z = ez - 16; z <= ez + 16; z++) {
                    for (int y = level.getMaxY(); y >= level.getMinY(); y--) {
                        if (!level.isEmptyBlock(m.set(x, y, z))) {
                            continue;
                        }
                        while (y > level.getMinY() && level.isEmptyBlock(m.set(x, y - 1, z))) {
                            y--;
                        }
                        if (!fits(level, m, x, y, z, air)) {
                            continue;
                        }
                        double d = Mth.square(x + 0.5 - entity.getX()) + Mth.square(y + 0.5 - entity.getY()) + Mth.square(z + 0.5 - entity.getZ());
                        if (best < 0.0 || d < best) {
                            best = d;
                            bestX = x;
                            bestY = y;
                            bestZ = z;
                        }
                    }
                }
            }
            boolean floating = best < 0.0;
            if (floating) {
                bestY = Mth.clamp(bestY, 70, level.getMaxY() + 1 - 10);
            }
            BlockState frame = (morgul ? MORDOR_ROCK : QUENDITE_GRASS).get().defaultBlockState();
            BlockState base = morgul ? MORDOR_ROCK.get().defaultBlockState() : Blocks.DIRT.defaultBlockState();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2, corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    for (int dy = floating ? -1 : 0; dy <= air; dy++) {
                        BlockState state = dy > 0 ? (morgul && corner ? GULDURIL_BRICKS.getFirst().get().defaultBlockState() : Blocks.AIR.defaultBlockState())
                                : dy < 0 ? base : edge ? frame : defaultBlockState();
                        // UPDATE_ALL stands in for the old notifyBlocksOfNeighborChange pass over the area
                        level.setBlock(m.set(bestX + dx, bestY + dy, bestZ + dz), state, Block.UPDATE_ALL);
                    }
                }
            }
            return new BlockPos(bestX, bestY, bestZ);
        }

        private static boolean fits(ServerLevel level, BlockPos.MutableBlockPos m, int x, int y, int z, int air) {
            for (int i = x - 2; i <= x + 2; i++) {
                for (int k = z - 2; k <= z + 2; k++) {
                    for (int dy = -1; dy <= air; dy++) {
                        BlockState state = level.getBlockState(m.set(i, y + dy, k));
                        if (dy < 0 ? !state.isSolidRender() : !state.isAir()) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        /** isValidPortalLocation: frame ring around (center), the inner 3x3 water / lava (or this portal once made) on opaque blocks. */
        boolean isValidLocation(Level level, BlockPos center, boolean made) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = center.offset(dx, 0, dz);
                    boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2, edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    boolean ok;
                    if (corner) {
                        ok = !morgul || isGuldurilPillar(level, p);
                    } else if (edge) {
                        ok = morgul ? level.getBlockState(p).isSolidRender() : level.getBlockState(p).is(QUENDITE_GRASS.get());
                    } else {
                        ok = level.getBlockState(p).is(made ? this : morgul ? Blocks.LAVA : Blocks.WATER) && level.getBlockState(p.below()).isSolidRender();
                    }
                    if (!ok) {
                        return false;
                    }
                }
            }
            return true;
        }

        private static boolean isGuldurilPillar(Level level, BlockPos corner) {
            for (int dy = 1; dy <= 3; dy++) {
                BlockState state = level.getBlockState(corner.above(dy));
                if (GULDURIL_BRICKS.stream().noneMatch(b -> state.is(b.get()))) {
                    return false;
                }
            }
            return true;
        }

        /** The item lies within 2 blocks of a valid frame centre: eat it and fill the 3x3 with the portal. */
        void tryActivate(ServerLevel level, ItemEntity item) {
            BlockPos at = item.blockPosition();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos center = at.offset(dx, 0, dz);
                    if (isValidLocation(level, center, false)) {
                        item.discard();
                        for (BlockPos p : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
                            level.setBlock(p, defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                        return;
                    }
                }
            }
        }

        /** LOTRTileEntityPortalBase.updateEntity: vanish once no complete frame around this block is left. */
        private void checkFrame(Level level, BlockPos pos) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (isValidLocation(level, pos.offset(dx, 0, dz), true)) {
                        return;
                    }
                }
            }
            level.removeBlock(pos, false);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            double x = pos.getX() + random.nextFloat(), y = pos.getY() + 0.8, z = pos.getZ() + random.nextFloat();
            if (morgul) {
                // morgulPortal FX (green spell particle, 0.2 / 0.8 / 0.4); the Morgul portal has no ambient sound
                level.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0.2F, 0.8F, 0.4F), x, y, z,
                        -0.05 + random.nextFloat() * 0.1, 0.1 + random.nextFloat() * 0.1, -0.05 + random.nextFloat() * 0.1);
                return;
            }
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, 0.3, 0.0); // elvenGlow, as the ported mallorn torches
            }
            if (random.nextInt(100) == 0) {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.5F,
                        random.nextFloat() * 0.4F + 0.8F, false);
            }
        }
    }

    /** LOTRTileEntityElvenPortal / LOTRTileEntityMorgulPortal: frame check and the portal renderer. */
    public static class PortalBlockEntity extends BlockEntity {
        public PortalBlockEntity(BlockPos pos, BlockState state) {
            super(PORTAL_BE.get(), pos, state);
        }
    }

    /** LOTREntityPortal: grows for 6 seconds, spins, and sends whoever touches it between the overworld and Middle-earth. */
    public static class RingPortal extends Entity implements Portal {
        public static final int MAX_SCALE = 120;
        private static final EntityDataAccessor<Integer> SCALE = SynchedEntityData.defineId(RingPortal.class, EntityDataSerializers.INT);
        float rotation, prevRotation;

        public RingPortal(EntityType<? extends RingPortal> type, Level level) {
            super(type, level);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            builder.define(SCALE, 0);
        }

        public int getScale() {
            return entityData.get(SCALE);
        }

        @Override
        public void tick() {
            prevRotation = rotation % 360.0F;
            rotation = prevRotation + 4.0F;
            if (!(level() instanceof ServerLevel level)) {
                if (getScale() >= MAX_SCALE) {
                    flames();
                }
                return;
            }
            if (!isPortalDimension(level)) {
                discard();
                return;
            }
            if (getScale() < MAX_SCALE) {
                entityData.set(SCALE, getScale() + 1);
            }
            boolean full = getScale() >= MAX_SCALE;
            if (full && random.nextInt(50) == 0) {
                playSound(SoundEvents.PORTAL_AMBIENT, 0.5F, random.nextFloat() * 0.4F + 0.8F);
            }
            // players go when touching it at any size (onEntityCollision), anything else only once it is fully grown
            for (Entity entity : level.getEntities(this, getBoundingBox().inflate(0.25))) {
                boolean touching = entity instanceof Player || full && entity.getBoundingBox().intersects(getBoundingBox());
                if (touching && !entity.isPassenger() && !entity.isVehicle()) {
                    entity.setAsInsidePortal(this, blockPosition());
                }
            }
        }

        private void flames() {
            for (int i = 0; i < 2; i++) {
                double x = getX() - 3.0 + random.nextFloat() * 6.0F, y = getY() - 0.75 + random.nextFloat() * 3.0F, z = getZ() - 3.0 + random.nextFloat() * 6.0F;
                double dx = (getX() - x) / 8.0, dy = (getY() + 1.5 - y) / 8.0, dz = (getZ() - z) / 8.0;
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz), pull = 1.0 - length;
                double vx = 0.0, vy = 0.0, vz = 0.0;
                if (pull > 0.0) {
                    pull *= pull;
                    vx = dx / length * pull * 0.2;
                    vy = dy / length * pull * 0.2;
                    vz = dz / length * pull * 0.2;
                }
                level().addParticle(ParticleTypes.FLAME, x, y, z, vx, vy, vz);
            }
        }

        @Override
        public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos portalPos) {
            return ringDestination(level, entity);
        }

        /** Only a creative player can break it: glass sound, gold ring crumbs. */
        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            if (source.getEntity() instanceof Player player && player.isCreative()) {
                playSound(SoundEvents.GLASS_BREAK, 1.0F, 0.8F);
                level.broadcastEntityEvent(this, (byte) 16);
                discard();
                return true;
            }
            return false;
        }

        @Override
        public void handleEntityEvent(byte id) {
            if (id != 16) {
                super.handleEntityEvent(id);
                return;
            }
            for (int i = 0; i < 16; i++) {
                level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, GOLD_RING.get()), getX() + (random.nextDouble() - 0.5) * getBbWidth(),
                        getY() + random.nextDouble() * getBbHeight(), getZ() + (random.nextDouble() - 0.5) * getBbWidth(), 0.0, 0.0, 0.0);
            }
        }

        @Override
        public boolean isPickable() {
            return true;
        }

        @Override
        public boolean isIgnoringBlockTriggers() {
            return true;
        }

        @Override
        public @Nullable ItemStack getPickResult() {
            return new ItemStack(GOLD_RING.get());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            entityData.set(SCALE, input.getIntOr("Scale", 0));
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            output.putInt("Scale", getScale());
        }
    }
}
