package lotr;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/**
 * Ports of the 1.7.10 small / flying / water animals (lotr.common.entity.animal): birds, butterflies, midges, fish,
 * swan, flamingo, crocodile, scorpions, termite, plus the thrown termite and its item. The old hand-written flight and
 * swim steering (motion nudged towards a random target block) is kept as is, in customServerAiStep like vanilla Bat.
 */
public final class LOTRAnimals2Entities {
    static final TagKey<Item> MAGPIE_VALUABLES = TagKey.create(Registries.ITEM, LOTRAnimals2.id("magpie_valuables"));
    static final ResourceKey<Biome> FAR_HARAD_SWAMP = ResourceKey.create(Registries.BIOME, LOTRAnimals2.id("far_harad_swamp"));

    private LOTRAnimals2Entities() {
    }

    static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(LOTRAnimals2.id(name));
    }

    // ---- spawn checks ----

    /**
     * LOTRAmbientSpawnChecks.canSpawn: biome top block underfoot, enough light, and more than {@code required} of
     * {@code attempts} random nearby blocks match {@code material}.
     */
    static boolean ambientSpawnCheck(LevelAccessor level, BlockPos pos, RandomSource rand, int xzRange, int yRange, int attempts, int required,
            Predicate<BlockState> material) {
        if (!onTopBlock(level, pos)) {
            return false;
        }
        int light = level.getMaxLocalRawBrightness(pos);
        if (!(pos.getY() >= 62 && light >= rand.nextInt(8) || light >= 8)) {
            return false;
        }
        int counted = 0;
        for (int l = 0; l < attempts; l++) {
            int dx = rand.nextInt(xzRange) - rand.nextInt(xzRange);
            int dz = rand.nextInt(xzRange) - rand.nextInt(xzRange);
            int dy = rand.nextInt(yRange) - rand.nextInt(yRange);
            BlockPos p = pos.offset(dx, dy, dz);
            if (level.hasChunkAt(p) && material.test(level.getBlockState(p)) && ++counted > required) {
                return true;
            }
        }
        return false;
    }

    // shortcut: the old "block below == biome.topBlock" is approximated by grass/dirt or sand (26.3 #dirt has no grass_block); exact per
    // biome once the Middle-earth surface top blocks are exposed to code
    static boolean onTopBlock(LevelAccessor level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.GRASS_BLOCKS) || below.is(BlockTags.DIRT) || below.is(BlockTags.SAND);
    }

    static final Predicate<BlockState> LEAVES = s -> s.is(BlockTags.LEAVES);
    static final Predicate<BlockState> PLANTS = s -> s.getBlock() instanceof VegetationBlock || s.getBlock() instanceof VineBlock;
    static final Predicate<BlockState> WATER = s -> s.getFluidState().is(FluidTags.WATER);

    /** LOTRScarecrows: a fence with a pumpkin or skull 2-6 blocks above it (on a full block), within 16 / 8 blocks. */
    static boolean anyScarecrowsNearby(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-16, -8, -16), pos.offset(16, 8, 16))) {
            if (level.getBlockState(p).is(BlockTags.FENCES)) {
                for (int j = 2; j <= 6; j++) {
                    BlockState above = level.getBlockState(p.above(j));
                    BlockPos under = p.above(j - 1);
                    if ((above.is(Blocks.PUMPKIN) || above.is(Blocks.CARVED_PUMPKIN) || above.is(Blocks.JACK_O_LANTERN)
                            || above.getBlock() instanceof AbstractSkullBlock) && level.getBlockState(under).isRedstoneConductor(level, under)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** LOTRRandomSkins.getRandomSkin: the same skin index per entity UUID as 1.7.10 (seeded with the old skin path). */
    static int randomSkin(Entity entity, String oldSkinPath, int skinCount) {
        long l = entity.getUUID().getLeastSignificantBits();
        long hash = oldSkinPath.hashCode();
        l = l * 39603773L ^ l * 6583690632L ^ hash;
        l = l * hash * 2906920L + l * 65936063L;
        return new java.util.Random(l).nextInt(skinCount);
    }

    // ---- shared steering of the old flyers / swimmers ----

    /** The old target steering: motion nudged towards the target block centre, body turned to the motion. */
    static void steer(Mob mob, BlockPos target, double speed, double vertical) {
        double dx = target.getX() + 0.5 - mob.getX();
        double dy = target.getY() + 0.5 - mob.getY();
        double dz = target.getZ() + 0.5 - mob.getZ();
        Vec3 m = mob.getDeltaMovement();
        m = m.add((Math.signum(dx) * 0.5 - m.x) * speed, (Math.signum(dy) * vertical - m.y) * speed, (Math.signum(dz) * 0.5 - m.z) * speed);
        mob.setDeltaMovement(m);
        float yaw = (float) (Mth.atan2(m.z, m.x) * 180.0 / Math.PI) - 90.0F;
        mob.zza = 0.5F;
        mob.setYRot(mob.getYRot() + Mth.wrapDegrees(yaw - mob.getYRot()));
    }

    // ---- Bird (LOTREntityBird and the Crebain / Gorcrow / Seagull subclasses) ----

    public static class Bird extends AmbientCreature {
        public enum BirdType {
            COMMON("common", 9), CROW("crow", 1), MAGPIE("magpie", 1), FAR_HARAD("farHarad", 9);

            public final String textureDir;
            public final int skins;

            BirdType(String textureDir, int skins) {
                this.textureDir = textureDir;
                this.skins = skins;
            }
        }

        static final EntityDataAccessor<Byte> DATA_TYPE = SynchedEntityData.defineId(Bird.class, EntityDataSerializers.BYTE);
        static final EntityDataAccessor<Boolean> DATA_STILL = SynchedEntityData.defineId(Bird.class, EntityDataSerializers.BOOLEAN);
        // the stolen item shown in the beak (old: equipment slot 4, never dropped); the real items sit in birdInv
        static final EntityDataAccessor<ItemStack> DATA_STOLEN = SynchedEntityData.defineId(Bird.class, EntityDataSerializers.ITEM_STACK);

        final SimpleContainer birdInv = new SimpleContainer(9);
        @Nullable BlockPos currentFlightTarget;
        int flightTargetTime;
        public int flapTime;
        @Nullable ItemEntity stealTargetItem;
        @Nullable Player stealTargetPlayer;
        int stolenTime;
        boolean stealingCrops;

        public Bird(EntityType<? extends Bird> type, Level level) {
            super(type, level);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Mth.nextDouble(random, 0.08, 0.13));
        }

        public static AttributeSupplier.Builder createAttributes(double health) {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, 0.1);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, 12.0F, 0.05F));
            goalSelector.addGoal(1, new LookAtPlayerGoal(this, Mob.class, 12.0F, 0.1F));
            goalSelector.addGoal(2, new RandomLookAroundGoal(this));
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_TYPE, (byte) 0);
            builder.define(DATA_STILL, true);
            builder.define(DATA_STOLEN, ItemStack.EMPTY);
        }

        public BirdType getBirdType() {
            int i = entityData.get(DATA_TYPE);
            return BirdType.values()[i < 0 || i >= BirdType.values().length ? 0 : i];
        }

        public void setBirdType(BirdType type) {
            entityData.set(DATA_TYPE, (byte) type.ordinal());
        }

        /** Old skin dir under lotr:mob/bird/ (kept for the per-UUID skin hash); subclasses use their own. */
        public String getBirdTextureDir() {
            return getBirdType().textureDir;
        }

        public int getSkinCount() {
            return getBirdType().skins;
        }

        public boolean isBirdStill() {
            return entityData.get(DATA_STILL);
        }

        public void setBirdStill(boolean still) {
            entityData.set(DATA_STILL, still);
        }

        public ItemStack getStolenItem() {
            return entityData.get(DATA_STOLEN);
        }

        void setStolenItem(ItemStack stack) {
            entityData.set(DATA_STOLEN, stack);
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                @Nullable SpawnGroupData data) {
            data = super.finalizeSpawn(level, difficulty, reason, data);
            // shortcut: in Far Harad biomes the old bird was 1/8 crow else FAR_HARAD; add that branch once the LOTR biomes exist
            if (random.nextInt(6) == 0) {
                setBirdType(BirdType.CROW);
            } else if (random.nextInt(10) == 0) {
                setBirdType(BirdType.MAGPIE);
            } else {
                setBirdType(BirdType.COMMON);
            }
            return data;
        }

        @Override
        protected @Nullable SoundEvent getAmbientSound() {
            return getBirdType() == BirdType.CROW ? LOTRAnimals2.BIRD_CROW_SAY.get() : LOTRAnimals2.BIRD_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return getBirdType() == BirdType.CROW ? LOTRAnimals2.BIRD_CROW_HURT.get() : LOTRAnimals2.BIRD_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return getHurtSound(damageSources().generic());
        }

        @Override
        public int getAmbientSoundInterval() {
            return 60;
        }

        @Override
        public void playAmbientSound() {
            if (level().isBrightOutside() || random.nextInt(20) == 0) {
                super.playAmbientSound();
            }
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        protected void doPush(Entity entity) {
        }

        @Override
        protected void pushEntities() {
        }

        @Override
        protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
        }

        @Override
        public boolean isIgnoringBlockTriggers() {
            return true;
        }

        @Override
        protected Entity.MovementEmission getMovementEmission() {
            return Entity.MovementEmission.EVENTS;
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && isBirdStill()) {
                setBirdStill(false);
            }
            return hurt;
        }

        @Override
        protected void dropEquipment(ServerLevel level) {
            super.dropEquipment(level);
            setStolenItem(ItemStack.EMPTY);
            birdInv.removeAllItems().forEach(stack -> spawnAtLocation(level, stack));
        }

        @Override
        public void tick() {
            super.tick();
            if (isBirdStill()) {
                setDeltaMovement(Vec3.ZERO);
                setPos(getX(), Mth.floor(getY()), getZ());
                if (level().isClientSide()) {
                    if (random.nextInt(200) == 0) {
                        flapTime = 40;
                    }
                    if (flapTime > 0) {
                        flapTime--;
                    }
                }
            } else {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.6, 1.0));
                if (level().isClientSide()) {
                    flapTime = 0;
                }
            }
        }

        boolean canBirdSit() {
            BlockPos pos = blockPosition();
            return !level().getBlockState(pos).isSolid() && level().getBlockState(pos.below()).isFaceSturdy(level(), pos.below(), Direction.UP);
        }

        boolean isValidFlightTarget(BlockPos pos) {
            return pos.getY() > level().getMinY() && !level().getBlockState(pos).isSolid();
        }

        boolean canStealItems() {
            return true; // every old BirdType had canSteal = true
        }

        boolean isStealable(ItemStack stack) {
            return switch (getBirdType()) {
                // IPlantable of plant type Crop: seeds, carrot, potato
                case COMMON -> stack.getItem() instanceof BlockItem b && (b.getBlock() instanceof CropBlock || b.getBlock() instanceof StemBlock);
                case CROW -> stack.has(DataComponents.FOOD) || stack.is(Tags.Items.BONES);
                case MAGPIE -> stack.is(MAGPIE_VALUABLES);
                default -> false;
            };
        }

        boolean canStealCrops(BlockPos pos) {
            BlockState state = level().getBlockState(pos);
            if (state.getBlock() instanceof CropBlock) {
                return true;
            }
            return state.getBlock() instanceof LOTRPlants2Blocks.BerryBush && state.getValue(LOTRPlants2Blocks.BerryBush.BERRIES);
        }

        void eatCropBlock(BlockPos pos) {
            BlockState state = level().getBlockState(pos);
            if (state.getBlock() instanceof LOTRPlants2Blocks.BerryBush) {
                level().setBlockAndUpdate(pos, state.setValue(LOTRPlants2Blocks.BerryBush.BERRIES, false));
            } else {
                level().removeBlock(pos, false);
            }
        }

        boolean canStealPlayer(Player player) {
            return !player.isCreative() && !player.isSpectator() && player.isAlive() && isStealable(player.getInventory().getSelectedItem());
        }

        boolean canStealItem(ItemEntity entity) {
            return entity.isAlive() && isStealable(entity.getItem());
        }

        static BlockPos playerFlightTarget(Player player) {
            return BlockPos.containing(player.getX(), player.getBoundingBox().minY + 1.0, player.getZ());
        }

        static BlockPos itemFlightTarget(ItemEntity entity) {
            return BlockPos.containing(entity.getX(), entity.getBoundingBox().minY, entity.getZ());
        }

        double distanceSqToFlightTarget() {
            return distanceToSqr(currentFlightTarget.getX() + 0.5, currentFlightTarget.getY() + 0.5, currentFlightTarget.getZ() + 0.5);
        }

        void newFlight() {
            flightTargetTime = 0;
        }

        void cancelFlight() {
            currentFlightTarget = null;
            flightTargetTime = 0;
            stealTargetItem = null;
            stealTargetPlayer = null;
            stealingCrops = false;
        }

        @Override
        protected void customServerAiStep(ServerLevel level) {
            super.customServerAiStep(level);
            if (!getStolenItem().isEmpty() && ++stolenTime >= 200) {
                setStolenItem(ItemStack.EMPTY);
                stolenTime = 0;
            }
            if (isBirdStill()) {
                if (!canBirdSit() || random.nextInt(400) == 0 || level.getNearestPlayer(this, 6.0) != null) {
                    setBirdStill(false);
                }
                return;
            }
            boolean grief = EventHooks.canEntityGrief(level, this);
            if (canStealItems() && !stealingCrops && stealTargetItem == null && stealTargetPlayer == null && !isInventoryFull() && random.nextInt(100) == 0) {
                List<Player> players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(16.0),
                        p -> canStealPlayer(p) && isValidFlightTarget(playerFlightTarget(p)));
                if (players.isEmpty()) {
                    List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(16.0),
                            e -> canStealItem(e) && isValidFlightTarget(itemFlightTarget(e)));
                    if (!items.isEmpty()) {
                        stealTargetItem = items.get(random.nextInt(items.size()));
                        currentFlightTarget = itemFlightTarget(stealTargetItem);
                        newFlight();
                    }
                } else {
                    stealTargetPlayer = players.get(random.nextInt(players.size()));
                    currentFlightTarget = playerFlightTarget(stealTargetPlayer);
                    newFlight();
                }
            }
            if (stealTargetItem != null || stealTargetPlayer != null) {
                if (isInventoryFull() || currentFlightTarget == null || !isValidFlightTarget(currentFlightTarget)) {
                    cancelFlight();
                } else if (stealTargetItem != null && !canStealItem(stealTargetItem) || stealTargetPlayer != null && !canStealPlayer(stealTargetPlayer)) {
                    cancelFlight();
                } else {
                    currentFlightTarget = stealTargetItem != null ? itemFlightTarget(stealTargetItem) : playerFlightTarget(stealTargetPlayer);
                    if (distanceSqToFlightTarget() < 1.0) {
                        steal();
                        cancelFlight();
                    }
                }
            } else if (stealingCrops) {
                if (!grief) {
                    stealingCrops = false;
                } else if (currentFlightTarget == null || !isValidFlightTarget(currentFlightTarget)) {
                    cancelFlight();
                } else if (distanceSqToFlightTarget() < 1.0) {
                    if (canStealCrops(currentFlightTarget)) {
                        eatCropBlock(currentFlightTarget);
                        playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
                    }
                    cancelFlight();
                } else if (!canStealCrops(currentFlightTarget) || flightTargetTime % 100 == 0 && anyScarecrowsNearby(level, currentFlightTarget)) {
                    cancelFlight();
                }
            } else {
                BlockPos pos = blockPosition();
                if (grief && random.nextInt(100) == 0) {
                    for (int l = 0; l < 32; l++) {
                        BlockPos crop = pos.offset(Mth.nextInt(random, -16, 16), Mth.nextInt(random, -8, 8), Mth.nextInt(random, -16, 16));
                        if (canStealCrops(crop) && !anyScarecrowsNearby(level, crop)) {
                            stealingCrops = true;
                            currentFlightTarget = crop;
                            newFlight();
                            break;
                        }
                    }
                }
                if (!stealingCrops) {
                    if (currentFlightTarget != null && !isValidFlightTarget(currentFlightTarget)) {
                        cancelFlight();
                    }
                    if (currentFlightTarget == null || random.nextInt(50) == 0 || distanceSqToFlightTarget() < 4.0) {
                        currentFlightTarget = pos.offset(random.nextInt(16) - random.nextInt(16), Mth.nextInt(random, -2, 3),
                                random.nextInt(16) - random.nextInt(16));
                        newFlight();
                    }
                }
            }
            if (currentFlightTarget != null) {
                steer(this, currentFlightTarget, getAttributeValue(Attributes.MOVEMENT_SPEED), 0.8);
                if (++flightTargetTime >= 400) {
                    cancelFlight();
                }
            }
            if (random.nextInt(200) == 0 && canBirdSit()) {
                setBirdStill(true);
                cancelFlight();
            }
        }

        boolean isInventoryFull() {
            for (int i = 0; i < birdInv.getContainerSize(); i++) {
                if (birdInv.getItem(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        /** Take 1-4 of the target stack into the bird inventory and show it in the beak. */
        void steal() {
            ItemStack source = stealTargetItem != null ? stealTargetItem.getItem() : stealTargetPlayer.getInventory().getSelectedItem();
            int count = Mth.nextInt(random, 1, Math.min(source.getCount(), 4));
            ItemStack shown = source.copyWithCount(count);
            int taken = count - birdInv.addItem(source.copyWithCount(count)).getCount();
            if (taken > 0) {
                source.shrink(taken);
                if (stealTargetItem != null && source.isEmpty()) {
                    stealTargetItem.discard();
                }
                stolenTime = 0;
                setStolenItem(shown);
                playSound(SoundEvents.ITEM_PICKUP, 0.5F, ((random.nextFloat() - random.nextFloat()) * 0.7F + 1.0F) * 2.0F);
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putInt("BirdType", getBirdType().ordinal());
            output.putBoolean("BirdStill", isBirdStill());
            birdInv.storeAsItemList(output.list("BirdItems", ItemStack.CODEC));
            output.putShort("StealTime", (short) stolenTime);
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            entityData.set(DATA_TYPE, (byte) input.getIntOr("BirdType", 0));
            setBirdStill(input.getBooleanOr("BirdStill", false));
            input.list("BirdItems", ItemStack.CODEC).ifPresent(birdInv::fromItemList);
            stolenTime = input.getShortOr("StealTime", (short) 0);
        }

        static boolean checkBirdSpawnRules(EntityType<? extends Bird> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            return Mob.checkMobSpawnRules(type, level, reason, pos, random) && ambientSpawnCheck(level, pos, random, 8, 12, 40, 4, LEAVES);
        }
    }

    /** LOTREntityCrebain: a bigger crow (x1.8), lower voice, health 10. */
    public static class Crebain extends Bird {
        public Crebain(EntityType<? extends Crebain> type, Level level) {
            super(type, level);
        }

        @Override
        public String getBirdTextureDir() {
            return "crebain";
        }

        @Override
        public int getSkinCount() {
            return 1;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.85F;
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                @Nullable SpawnGroupData data) {
            data = super.finalizeSpawn(level, difficulty, reason, data);
            setBirdType(BirdType.CROW);
            return data;
        }
    }

    /** LOTREntityGorcrow: a bigger crow (x1.4), lower voice, health 8. */
    public static class Gorcrow extends Bird {
        public Gorcrow(EntityType<? extends Gorcrow> type, Level level) {
            super(type, level);
        }

        @Override
        public String getBirdTextureDir() {
            return "gorcrow";
        }

        @Override
        public int getSkinCount() {
            return 1;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.75F;
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                @Nullable SpawnGroupData data) {
            data = super.finalizeSpawn(level, difficulty, reason, data);
            setBirdType(BirdType.CROW);
            return data;
        }
    }

    /** LOTREntitySeagull: x1.4, own calls, also steals fish; at most 2 gulls per 16 blocks. */
    public static class Seagull extends Bird {
        public Seagull(EntityType<? extends Seagull> type, Level level) {
            super(type, level);
        }

        @Override
        public String getBirdTextureDir() {
            return "seagull";
        }

        @Override
        public int getSkinCount() {
            return 1;
        }

        @Override
        boolean isStealable(ItemStack stack) {
            return stack.is(ItemTags.FISHES) || super.isStealable(stack);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return LOTRAnimals2.BIRD_SEAGULL_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return LOTRAnimals2.BIRD_SEAGULL_HURT.get();
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                @Nullable SpawnGroupData data) {
            data = super.finalizeSpawn(level, difficulty, reason, data);
            setBirdType(BirdType.COMMON);
            return data;
        }

        static boolean checkSeagullSpawnRules(EntityType<Seagull> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            return Mob.checkMobSpawnRules(type, level, reason, pos, random)
                    && ambientSpawnCheck(level, pos, random, 8, 4, 40, 4, LEAVES.or(s -> s.is(BlockTags.SAND)))
                    && level.getEntitiesOfClass(Seagull.class, type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5).inflate(16.0)).size() < 2;
        }
    }

    // ---- Butterfly ----

    public static class Butterfly extends AmbientCreature {
        public enum ButterflyType {
            MIRKWOOD("mirkwood", 1), LORIEN("lorien", 1), COMMON("common", 5), JUNGLE("jungle", 5);

            public final String textureDir;
            public final int skins;

            ButterflyType(String textureDir, int skins) {
                this.textureDir = textureDir;
                this.skins = skins;
            }
        }

        static final EntityDataAccessor<Byte> DATA_TYPE = SynchedEntityData.defineId(Butterfly.class, EntityDataSerializers.BYTE);
        static final EntityDataAccessor<Boolean> DATA_STILL = SynchedEntityData.defineId(Butterfly.class, EntityDataSerializers.BOOLEAN);

        @Nullable BlockPos currentFlightTarget;
        public int flapTime;

        public Butterfly(EntityType<? extends Butterfly> type, Level level) {
            super(type, level);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Mth.nextDouble(random, 0.08, 0.12));
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.1);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_TYPE, (byte) 0);
            builder.define(DATA_STILL, false);
        }

        public ButterflyType getButterflyType() {
            int i = entityData.get(DATA_TYPE);
            return ButterflyType.values()[i < 0 || i >= ButterflyType.values().length ? 0 : i];
        }

        public boolean isButterflyStill() {
            return entityData.get(DATA_STILL);
        }

        void setButterflyStill(boolean still) {
            entityData.set(DATA_STILL, still);
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                @Nullable SpawnGroupData data) {
            data = super.finalizeSpawn(level, difficulty, reason, data);
            // shortcut: old type by biome (Mirkwood / Woodland Realm -> MIRKWOOD, Lothlorien -> LORIEN, Far Harad jungle -> JUNGLE), add once the LOTR biomes exist
            entityData.set(DATA_TYPE, (byte) ButterflyType.COMMON.ordinal());
            return data;
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        protected void doPush(Entity entity) {
        }

        @Override
        protected void pushEntities() {
        }

        @Override
        protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
        }

        @Override
        public boolean isIgnoringBlockTriggers() {
            return true;
        }

        @Override
        protected Entity.MovementEmission getMovementEmission() {
            return Entity.MovementEmission.EVENTS;
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && isButterflyStill()) {
                setButterflyStill(false);
            }
            return hurt;
        }

        @Override
        public void tick() {
            super.tick();
            if (isButterflyStill()) {
                setDeltaMovement(Vec3.ZERO);
                setPos(getX(), Mth.floor(getY()), getZ());
                if (level().isClientSide()) {
                    if (random.nextInt(200) == 0) {
                        flapTime = 40;
                    }
                    if (flapTime > 0) {
                        flapTime--;
                    }
                }
            } else {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.6, 1.0));
                if (level().isClientSide()) {
                    flapTime = 0;
                    // the old Lorien butterfly trailed a mallorn-torch glow (1/3 per tick); mallorn torches use END_ROD in this port
                    if (getButterflyType() == ButterflyType.LORIEN && random.nextInt(3) == 0) {
                        level().addParticle(ParticleTypes.END_ROD, getX(), getY() - 0.1, getZ(), 0.0, 0.0, 0.0);
                    }
                }
            }
        }

        @Override
        protected void customServerAiStep(ServerLevel level) {
            super.customServerAiStep(level);
            BlockPos below = BlockPos.containing(getX(), (int) getY() - 1, getZ());
            if (isButterflyStill()) {
                if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || random.nextInt(400) == 0
                        || level.getNearestPlayer(this, 3.0) != null) {
                    setButterflyStill(false);
                }
                return;
            }
            if (currentFlightTarget != null && (!level.isEmptyBlock(currentFlightTarget) || currentFlightTarget.getY() <= level.getMinY())) {
                currentFlightTarget = null;
            }
            BlockPos here = new BlockPos((int) getX(), (int) getY(), (int) getZ());
            if (currentFlightTarget == null || random.nextInt(30) == 0 || currentFlightTarget.distSqr(here) < 4.0) {
                currentFlightTarget = here.offset(random.nextInt(7) - random.nextInt(7), random.nextInt(6) - 2, random.nextInt(7) - random.nextInt(7));
            }
            steer(this, currentFlightTarget, getAttributeValue(Attributes.MOVEMENT_SPEED), 0.7);
            if (random.nextInt(150) == 0 && level.getBlockState(below).isRedstoneConductor(level, below)) {
                setButterflyStill(true);
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putInt("ButterflyType", getButterflyType().ordinal());
            output.putBoolean("ButterflyStill", isButterflyStill());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            entityData.set(DATA_TYPE, (byte) input.getIntOr("ButterflyType", 0));
            setButterflyStill(input.getBooleanOr("ButterflyStill", false));
        }

        static boolean checkButterflySpawnRules(EntityType<Butterfly> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            return Mob.checkMobSpawnRules(type, level, reason, pos, random) && ambientSpawnCheck(level, pos, random, 8, 4, 32, 4, PLANTS);
        }
    }

    // ---- Midges: one entity drawn as a swarm of 3-8 tiny flies ----

    public static class Midges extends AmbientCreature {
        @Nullable BlockPos currentFlightTarget;
        @Nullable Player playerTarget;
        public final Midge[] midges;

        public Midges(EntityType<? extends Midges> type, Level level) {
            super(type, level);
            midges = new Midge[3 + random.nextInt(6)];
            for (int l = 0; l < midges.length; l++) {
                midges[l] = new Midge(random);
            }
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0);
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        protected void doPush(Entity entity) {
        }

        @Override
        protected void pushEntities() {
        }

        @Override
        protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
        }

        @Override
        public boolean isIgnoringBlockTriggers() {
            return true;
        }

        @Override
        protected Entity.MovementEmission getMovementEmission() {
            return Entity.MovementEmission.EVENTS;
        }

        @Override
        public void tick() {
            super.tick();
            setDeltaMovement(getDeltaMovement().multiply(1.0, 0.6, 1.0));
            for (Midge midge : midges) {
                midge.update();
            }
            if (level() instanceof ServerLevel level && isAlive()) {
                if (random.nextInt(5) == 0) {
                    level.playSound(null, getX(), getY(), getZ(), LOTRAnimals2.MIDGES_SWARM.get(), SoundSource.AMBIENT, getSoundVolume(), getVoicePitch());
                }
                // shortcut: Midgewater used chance 100 / range 16 / up to 6 swarms; add once the LOTR biomes exist
                if (random.nextInt(500) == 0 && level.getEntitiesOfClass(Midges.class, getBoundingBox().inflate(24.0)).size() < 5) {
                    Midges more = LOTRAnimals2.MIDGES.get().create(level, EntitySpawnReason.NATURAL);
                    if (more != null) {
                        more.snapTo(getX(), getY(), getZ(), random.nextFloat() * 360.0F, 0.0F);
                        more.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), EntitySpawnReason.NATURAL, null);
                        level.addFreshEntity(more);
                    }
                }
            }
        }

        @Override
        protected void customServerAiStep(ServerLevel level) {
            super.customServerAiStep(level);
            if (currentFlightTarget != null && !level.isEmptyBlock(currentFlightTarget)) {
                currentFlightTarget = null;
            }
            if (playerTarget != null && (!playerTarget.isAlive() || distanceToSqr(playerTarget) > 256.0)) {
                playerTarget = null;
            }
            if (playerTarget != null) {
                if (random.nextInt(400) == 0) {
                    playerTarget = null;
                } else {
                    currentFlightTarget = new BlockPos((int) playerTarget.getX(), (int) playerTarget.getY() + 3, (int) playerTarget.getZ());
                }
            } else if (random.nextInt(100) == 0) {
                Player closest = level.getNearestPlayer(this, 12.0);
                if (closest != null && random.nextInt(7) == 0) {
                    playerTarget = closest;
                } else {
                    int i = (int) getX() + random.nextInt(7) - random.nextInt(7);
                    int j = (int) getY() + random.nextInt(4) - random.nextInt(3);
                    int k = (int) getZ() + random.nextInt(7) - random.nextInt(7);
                    j = Math.max(j, level.getMinY() + 1);
                    j = Math.min(j, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, i, k) + 8);
                    currentFlightTarget = new BlockPos(i, j, k);
                }
            }
            if (currentFlightTarget != null) {
                double dx = currentFlightTarget.getX() + 0.5 - getX();
                double dy = currentFlightTarget.getY() + 0.5 - getY();
                double dz = currentFlightTarget.getZ() + 0.5 - getZ();
                Vec3 m = getDeltaMovement();
                setDeltaMovement(m.add((Math.signum(dx) * 0.5 - m.x) * 0.1, (Math.signum(dy) * 0.7 - m.y) * 0.1, (Math.signum(dz) * 0.5 - m.z) * 0.1));
                zza = 0.2F;
            } else {
                setDeltaMovement(Vec3.ZERO);
            }
        }

        // shortcut: the old achievement for midges shot down by a hired NPC is skipped, needs NPCs and achievements

        static boolean checkMidgesSpawnRules(EntityType<Midges> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            return pos.getY() >= 62 && onTopBlock(level, pos) && Mob.checkMobSpawnRules(type, level, reason, pos, random);
        }

        /** One fly of the swarm: client-side offset bobbing up and down, like LOTREntityMidges.Midge. */
        public static class Midge {
            public float posX, posY, posZ, prevPosX, prevPosY, prevPosZ;
            final float initialPosY;
            public final float rotation;
            int midgeTick;

            Midge(RandomSource rand) {
                posX = -1.0F + rand.nextFloat() * 2.0F;
                initialPosY = posY = rand.nextFloat() * 2.0F;
                posZ = -1.0F + rand.nextFloat() * 2.0F;
                rotation = rand.nextFloat() * 360.0F;
                midgeTick = rand.nextInt(80);
            }

            void update() {
                prevPosX = posX;
                prevPosY = posY;
                prevPosZ = posZ;
                if (++midgeTick > 80) {
                    midgeTick = 0;
                }
                posY = initialPosY + 0.5F * Mth.sin(midgeTick / 6.2831855F);
            }
        }
    }

    // ---- Fish ----

    public static class Fish extends WaterAnimal {
        public enum FishType {
            COMMON("common", 4), SALMON("salmon", 1), CLOWNFISH("clownfish", 1);

            public final String textureDir;
            public final int skins;

            FishType(String textureDir, int skins) {
                this.textureDir = textureDir;
                this.skins = skins;
            }
        }

        static final EntityDataAccessor<Byte> DATA_TYPE = SynchedEntityData.defineId(Fish.class, EntityDataSerializers.BYTE);
        @Nullable BlockPos currentSwimTarget;
        int swimTargetTime;

        public Fish(EntityType<? extends Fish> type, Level level) {
            super(type, level);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Mth.nextDouble(random, 0.04, 0.08));
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.06);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_TYPE, (byte) 0);
        }

        public FishType getFishType() {
            int i = entityData.get(DATA_TYPE);
            return FishType.values()[i < 0 || i >= FishType.values().length ? 0 : i];
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                @Nullable SpawnGroupData data) {
            data = super.finalizeSpawn(level, difficulty, reason, data);
            FishType type = random.nextInt(30) == 0 ? FishType.CLOWNFISH : random.nextInt(8) == 0 ? FishType.SALMON : FishType.COMMON;
            entityData.set(DATA_TYPE, (byte) type.ordinal());
            return data;
        }

        @Override
        protected Entity.MovementEmission getMovementEmission() {
            return Entity.MovementEmission.EVENTS;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!isInWater() && !level().isClientSide()) {
                setDeltaMovement(0.0, (getDeltaMovement().y - 0.08) * 0.98, 0.0);
            }
        }

        boolean isValidSwimTarget(BlockPos pos) {
            return level().getFluidState(pos).is(FluidTags.WATER);
        }

        @Override
        protected void customServerAiStep(ServerLevel level) {
            super.customServerAiStep(level);
            if (currentSwimTarget != null && !isValidSwimTarget(currentSwimTarget)) {
                currentSwimTarget = null;
                swimTargetTime = 0;
            }
            if (currentSwimTarget == null || random.nextInt(200) == 0
                    || distanceToSqr(currentSwimTarget.getX() + 0.5, currentSwimTarget.getY() + 0.5, currentSwimTarget.getZ() + 0.5) < 4.0) {
                for (int l = 0; l < 16; l++) {
                    BlockPos p = blockPosition().offset(random.nextInt(16) - random.nextInt(16), Mth.nextInt(random, -2, 4),
                            random.nextInt(16) - random.nextInt(16));
                    if (isValidSwimTarget(p)) {
                        currentSwimTarget = p;
                        swimTargetTime = 0;
                        break;
                    }
                }
            }
            if (currentSwimTarget != null) {
                steer(this, currentSwimTarget, getAttributeValue(Attributes.MOVEMENT_SPEED), 0.5);
                if (++swimTargetTime >= 200) {
                    currentSwimTarget = null;
                    swimTargetTime = 0;
                }
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putInt("FishType", getFishType().ordinal()); // read by the loot table (entity nbt predicate)
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            entityData.set(DATA_TYPE, (byte) input.getIntOr("FishType", 0));
        }
    }

    // ---- Swan ----

    public static class Swan extends PathfinderMob {
        public float flapPhase, flapPower, prevFlapPower, prevFlapPhase;
        float flapAccel = 1.0F;
        public int peckTime, peckLength;
        int timeUntilHiss;
        boolean assignedAttackOrFlee;

        public Swan(EntityType<? extends Swan> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 2.0);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new RandomStrollGoal(this, 1.0));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, LivingEntity.class, 10.0F, 0.05F));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(0, new HurtByTargetGoal(this));
            // shortcut: the old wreckBalrogs easter egg (off by default) is skipped, needs the Balrog NPC
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, (target, level) -> distanceToSqr(target) < 16.0));
        }

        /** Half the swans attack (1.4) and half flee (1.8), fixed per UUID like the old violenceRand. */
        boolean isViolentSwan() {
            return new java.util.Random(getUUID().getLeastSignificantBits()).nextBoolean();
        }

        @Override
        public boolean doHurtTarget(ServerLevel level, Entity target) {
            boolean hit = super.doHurtTarget(level, target);
            if (hit) {
                level.broadcastEntityEvent(this, (byte) 20);
            }
            return hit;
        }

        @Override
        public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
            return false;
        }

        @Override
        public float getWalkTargetValue(BlockPos pos, LevelReader level) {
            return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) ? 10.0F : level.getPathfindingCostFromLightLevels(pos);
        }

        @Override
        protected int getBaseExperienceReward(ServerLevel level) {
            return 1 + random.nextInt(2);
        }

        public float getPeckAngle(float partialTick) {
            if (peckLength == 0) {
                return 0.0F;
            }
            float peck = (peckTime + partialTick) / peckLength;
            float cutoff = 0.2F;
            if (peck < cutoff) {
                return peck / cutoff;
            }
            if (peck < 1.0F - cutoff) {
                return 1.0F;
            }
            return (1.0F - peck) / cutoff;
        }

        @Override
        public void handleEntityEvent(byte id) {
            if (id == 20) {
                peckLength = 10;
            } else if (id == 21) {
                peckLength = 40;
            } else {
                super.handleEntityEvent(id);
            }
        }

        @Override
        public void aiStep() {
            super.aiStep();
            prevFlapPhase = flapPhase;
            prevFlapPower = flapPower;
            flapPower = Mth.clamp(flapPower + (onGround() ? -0.02F : 0.05F), 0.0F, 1.0F);
            if (!onGround()) {
                flapAccel = 0.6F;
            }
            flapPhase += flapAccel;
            flapAccel *= 0.95F;
            if (!onGround() && getDeltaMovement().y < 0.0) {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.6, 1.0));
            }
            if (isInWater() && getDeltaMovement().y < 0.0) {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.01, 1.0));
            }
            if (peckLength > 0) {
                if (++peckTime >= peckLength) {
                    peckTime = 0;
                    peckLength = 0;
                }
            } else {
                peckTime = 0;
            }
        }

        @Override
        protected void customServerAiStep(ServerLevel level) {
            if (!assignedAttackOrFlee) {
                goalSelector.addGoal(1, isViolentSwan() ? new MeleeAttackGoal(this, 1.4, true) : new PanicGoal(this, 1.8));
                assignedAttackOrFlee = true;
            }
            super.customServerAiStep(level);
            if (timeUntilHiss > 0) {
                timeUntilHiss--;
            } else if (getTarget() == null && random.nextInt(3) == 0) {
                List<Player> players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(8.0), EntitySelector.NO_CREATIVE_OR_SPECTATOR);
                if (!players.isEmpty()) {
                    Player player = players.get(random.nextInt(players.size()));
                    getNavigation().stop();
                    float hissLook = (float) Math.toDegrees(Math.atan2(player.getZ() - getZ(), player.getX() - getX())) - 90.0F;
                    setYRot(hissLook);
                    setYHeadRot(hissLook);
                    level.broadcastEntityEvent(this, (byte) 21);
                    playSound(LOTRAnimals2.SWAN_HISS.get(), getSoundVolume(), getVoicePitch());
                    timeUntilHiss = 80 + random.nextInt(80);
                }
            }
        }

        static boolean checkSwanSpawnRules(EntityType<Swan> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
            return Mob.checkMobSpawnRules(type, level, reason, pos, random) && ambientSpawnCheck(level, pos, random, 16, 8, 40, 2, WATER);
        }
    }

    // ---- Flamingo ----

    public static class Flamingo extends Animal {
        static final EntityDataAccessor<Integer> DATA_FISHING = SynchedEntityData.defineId(Flamingo.class, EntityDataSerializers.INT);
        // chicken-style wing flap (old field_752_b / destPos / field_757_d / field_756_e / field_755_h)
        public float flap, flapSpeed, oFlap, oFlapSpeed;
        float flapping = 5.0F;

        public Flamingo(EntityType<? extends Flamingo> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.25);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.3));
            goalSelector.addGoal(2, new BreedGoal(this, 1.0));
            goalSelector.addGoal(3, new TemptGoal(this, 1.2, this::isFood, false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.2));
            goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_FISHING, 0);
        }

        /** Raw fish of any kind, like the old Items.fish. */
        @Override
        public boolean isFood(ItemStack stack) {
            return stack.is(Items.COD) || stack.is(Items.SALMON) || stack.is(Items.TROPICAL_FISH) || stack.is(Items.PUFFERFISH);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
            return LOTRAnimals2.FLAMINGO.get().create(level, EntitySpawnReason.BREEDING);
        }

        public int getFishingTickCur() {
            return entityData.get(DATA_FISHING) & 0xFFFF;
        }

        public int getFishingTickPre() {
            return entityData.get(DATA_FISHING) >> 16;
        }

        void setFishingTick(int pre, int cur) {
            entityData.set(DATA_FISHING, pre << 16 | cur & 0xFFFF);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return LOTRAnimals2.FLAMINGO_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return LOTRAnimals2.FLAMINGO_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return LOTRAnimals2.FLAMINGO_DEATH.get();
        }

        @Override
        public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
            return false;
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && getFishingTickCur() > 20) {
                setFishingTick(20, 20);
            }
            return hurt;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            oFlap = flap;
            oFlapSpeed = flapSpeed;
            flapSpeed = Mth.clamp(flapSpeed + (onGround() || isInWater() ? -1 : 4) * 0.3F, 0.0F, 1.0F);
            if (!onGround() && !isInWater() && flapping < 1.0F) {
                flapping = 1.0F;
            }
            flapping *= 0.9F;
            if (!onGround() && !isInWater() && getDeltaMovement().y < 0.0) {
                setDeltaMovement(getDeltaMovement().multiply(1.0, 0.6, 1.0));
            }
            flap += flapping * 2.0F;
            if (!level().isClientSide() && !isBaby() && !isInLove() && getFishingTickCur() == 0 && random.nextInt(600) == 0
                    && level().getBlockState(blockPosition()).is(Blocks.WATER)) {
                setFishingTick(200, 200);
            }
            if (getFishingTickCur() > 0) {
                if (level().isClientSide()) {
                    for (int i = 0; i < 3; i++) {
                        level().addParticle(ParticleTypes.BUBBLE, getX() + Mth.nextDouble(random, -0.3, 0.3), getY() + Mth.nextDouble(random, -0.3, 0.3),
                                getZ() + Mth.nextDouble(random, -0.3, 0.3), 0.0, 0.0, 0.0);
                    }
                } else {
                    int cur = getFishingTickCur();
                    setFishingTick(cur, cur - 1);
                }
            }
            if (!level().isClientSide() && isInLove() && getFishingTickCur() > 20) {
                setFishingTick(20, 20);
            }
        }
    }

    // ---- Crocodile ----

    public static class Crocodile extends Monster {
        static final EntityDataAccessor<Integer> DATA_SNAP = SynchedEntityData.defineId(Crocodile.class, EntityDataSerializers.INT);

        public Crocodile(EntityType<? extends Crocodile> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 4.0);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.5, false));
            goalSelector.addGoal(2, new RandomStrollGoal(this, 1.0));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Mob.class, 12.0F));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(0, new HurtByTargetGoal(this));
            // players only in the dark (old: target task added/removed when brightness crosses 0.5)
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null) {
                @Override
                public boolean canUse() {
                    return isDark() && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return isDark() && super.canContinueToUse();
                }
            });
            // shortcut: the old crocodile also hunted LOTR NPCs (every ~400 ticks), add once NPCs exist
        }

        boolean isDark() {
            return getLightLevelDependentMagicValue() < 0.5F;
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_SNAP, 0);
        }

        public int getSnapTime() {
            return entityData.get(DATA_SNAP);
        }

        @Override
        public boolean doHurtTarget(ServerLevel level, Entity target) {
            boolean hit = super.doHurtTarget(level, target);
            if (hit) {
                entityData.set(DATA_SNAP, 20);
                playSound(LOTRAnimals2.CROCODILE_SNAP.get(), getSoundVolume(), getVoicePitch());
            }
            return hit;
        }

        @Override
        public boolean canBreatheUnderwater() {
            return true;
        }

        @Override
        public void travel(Vec3 input) {
            if (!level().isClientSide() && isInWater() && getTarget() != null) {
                moveRelative(0.1F, input);
            }
            super.travel(input);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level() instanceof ServerLevel level) {
                if (isInWater()) {
                    setDeltaMovement(getDeltaMovement().add(0.0, 0.02, 0.0));
                }
                int snap = getSnapTime();
                if (snap > 0) {
                    entityData.set(DATA_SNAP, snap - 1);
                }
                if (getTarget() == null && random.nextInt(1000) == 0) {
                    List<Animal> animals = level.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(12.0, 6.0, 12.0));
                    if (!animals.isEmpty()) {
                        Animal animal = animals.get(random.nextInt(animals.size()));
                        if (animal.getAttribute(Attributes.ATTACK_DAMAGE) == null) {
                            setTarget(animal);
                        }
                    }
                }
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return LOTRAnimals2.CROCODILE_SAY.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return LOTRAnimals2.CROCODILE_DEATH.get();
        }

        static boolean checkCrocodileSpawnRules(EntityType<Crocodile> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            // old isValidLightLevel: any light in the Far Harad swamp
            boolean anyLight = level.getBiome(pos).is(FAR_HARAD_SWAMP);
            if (!(anyLight ? Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random) : Monster.checkMonsterSpawnRules(type, level, reason, pos, random))
                    || level.getEntitiesOfClass(Crocodile.class, type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5).inflate(24.0, 12.0, 24.0)).size() > 3) {
                return false;
            }
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-8, -8, -8), pos.offset(8, 8, 8))) {
                if (level.hasChunkAt(p) && level.getFluidState(p).is(FluidTags.WATER) && (pos.getY() > 60 || random.nextInt(50) == 0)) {
                    return true;
                }
            }
            return false;
        }
    }

    // ---- Scorpions ----

    public abstract static class Scorpion extends Monster {
        static final EntityDataAccessor<Byte> DATA_SCALE = SynchedEntityData.defineId(Scorpion.class, EntityDataSerializers.BYTE);
        static final EntityDataAccessor<Integer> DATA_STRIKE = SynchedEntityData.defineId(Scorpion.class, EntityDataSerializers.INT);

        protected Scorpion(EntityType<? extends Scorpion> type, Level level) {
            super(type, level);
            applyScaleAttributes();
            setHealth(getMaxHealth());
            refreshDimensions();
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.ATTACK_DAMAGE, 2.0);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2, false));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F, 0.05F));
            goalSelector.addGoal(4, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
            // shortcut: the old scorpions also attacked LOTR NPCs (except pyramid wraiths), add once NPCs exist
        }

        int randomScorpionScale() {
            return random.nextInt(3);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_SCALE, (byte) randomScorpionScale());
            builder.define(DATA_STRIKE, 0);
        }

        public int getScorpionScale() {
            return entityData.get(DATA_SCALE);
        }

        public float getScorpionScaleAmount() {
            return 0.5F + getScorpionScale() / 2.0F;
        }

        public int getStrikeTime() {
            return entityData.get(DATA_STRIKE);
        }

        void applyScaleAttributes() {
            int s = getScorpionScale();
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(12.0 + s * 6.0);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.35 - s * 0.05);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2.0 + s);
        }

        @Override
        protected EntityDimensions getDefaultDimensions(Pose pose) {
            return super.getDefaultDimensions(pose).scale(getScorpionScaleAmount());
        }

        @Override
        public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
            if (DATA_SCALE.equals(accessor)) {
                refreshDimensions();
            }
            super.onSyncedDataUpdated(accessor);
        }

        @Override
        public boolean doHurtTarget(ServerLevel level, Entity target) {
            if (!super.doHurtTarget(level, target)) {
                return false;
            }
            entityData.set(DATA_STRIKE, 20);
            int difficulty = level.getDifficulty().getId();
            int duration = difficulty * (difficulty + 5) / 2;
            if (target instanceof LivingEntity living && duration > 0) {
                living.addEffect(new MobEffectInstance(MobEffects.POISON, duration * 20, 0), this);
            }
            return true;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            int strike = getStrikeTime();
            if (!level().isClientSide() && strike > 0) {
                entityData.set(DATA_STRIKE, strike - 1);
            }
        }

        @Override
        public boolean canBeAffected(MobEffectInstance effect) {
            return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
        }

        @Override
        protected InteractionResult mobInteract(Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(Items.GLASS_BOTTLE)) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(item("bottle_poison"))));
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }

        @Override
        public boolean checkSpawnRules(LevelAccessor level, EntitySpawnReason reason) {
            return EntitySpawnReason.isSpawner(reason) || super.checkSpawnRules(level, reason); // old getBlockPathWeight 0 for spawners
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.SPIDER_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.SPIDER_AMBIENT; // 1.7.10 mob.spider.say
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.SPIDER_DEATH;
        }

        @Override
        protected void playStepSound(BlockPos pos, BlockState state) {
            playSound(SoundEvents.SPIDER_STEP, 0.15F, 1.0F);
        }

        @Override
        protected int getBaseExperienceReward(ServerLevel level) {
            int s = getScorpionScale();
            return 2 + s + random.nextInt(s + 2);
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putByte("ScorpionScale", (byte) getScorpionScale());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            entityData.set(DATA_SCALE, input.getByteOr("ScorpionScale", (byte) 0));
            applyScaleAttributes();
        }
    }

    /** LOTREntityDesertScorpion: fire immune (on the entity type), scale 0-1, deep (y < 60) or from spawners. */
    public static class DesertScorpion extends Scorpion {
        public DesertScorpion(EntityType<? extends DesertScorpion> type, Level level) {
            super(type, level);
        }

        @Override
        int randomScorpionScale() {
            return random.nextInt(2);
        }

        // shortcut: the Harad pyramid flag (spawn anywhere, ignore light) waits for the pyramid structure
        static boolean checkDesertScorpionSpawnRules(EntityType<DesertScorpion> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                    && (EntitySpawnReason.isSpawner(reason) || pos.getY() < 60 || random.nextInt(500) == 0);
        }
    }

    /** LOTREntityJungleScorpion: scale 0-2, mostly below y 60. */
    public static class JungleScorpion extends Scorpion {
        public JungleScorpion(EntityType<? extends JungleScorpion> type, Level level) {
            super(type, level);
        }

        static boolean checkJungleScorpionSpawnRules(EntityType<JungleScorpion> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
                RandomSource random) {
            return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                    && (EntitySpawnReason.isSpawner(reason) || pos.getY() < 60 || random.nextInt(100) == 0);
        }
    }

    // ---- Termite ----

    /** LOTREntityTermite: runs at its target, primes like a creeper within 3 blocks and explodes after 20 ticks. */
    public static class Termite extends Monster {
        int fuseTime;

        public Termite(EntityType<? extends Termite> type, Level level) {
            super(type, level);
            xpReward = 2;
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.3);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
            // shortcut: the old termite also targeted LOTR NPCs, add once NPCs exist
        }

        @Override
        public boolean doHurtTarget(ServerLevel level, Entity target) {
            return true; // no bite, it only explodes
        }

        @Override
        public boolean removeWhenFarAway(double distSqr) {
            return false;
        }

        @Override
        public void tick() {
            super.tick();
            if (level() instanceof ServerLevel level) {
                LivingEntity target = getTarget();
                if (target != null && distanceTo(target) < 3.0F) {
                    if (fuseTime == 0) {
                        playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F);
                    }
                    if (++fuseTime >= 20) {
                        level.explode(this, getX(), getY(), getZ(), 2.0F, Level.ExplosionInteraction.MOB);
                        discard();
                    }
                } else {
                    fuseTime--;
                }
                fuseTime = Mth.clamp(fuseTime, 0, 20);
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.SILVERFISH_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.SILVERFISH_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.SILVERFISH_DEATH;
        }

        /** LOTRBlockTermite.spawnTermite: centred on the block, random facing. */
        static void spawnAt(ServerLevel level, BlockPos pos) {
            Termite termite = LOTRAnimals2.TERMITE.get().create(level, EntitySpawnReason.EVENT);
            if (termite != null) {
                termite.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
                level.addFreshEntity(termite);
            }
        }
    }

    /** LOTREntityThrownTermite: a snowball-like throw that explodes (size 2, always breaks blocks) where it lands. */
    public static class ThrownTermite extends ThrowableItemProjectile {
        public ThrownTermite(EntityType<? extends ThrownTermite> type, Level level) {
            super(type, level);
        }

        ThrownTermite(Level level, LivingEntity owner, ItemStack stack) {
            super(LOTRAnimals2.THROWN_TERMITE.get(), owner, level, stack);
        }

        ThrownTermite(Level level, double x, double y, double z, ItemStack stack) {
            super(LOTRAnimals2.THROWN_TERMITE.get(), x, y, z, level, stack);
        }

        @Override
        protected Item getDefaultItem() {
            return item("termite");
        }

        @Override
        protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!level().isClientSide()) {
                level().explode(this, getX(), getY(), getZ(), 2.0F, Level.ExplosionInteraction.TNT);
                discard();
            }
        }
    }

    /** LOTRItemTermite: thrown like a snowball (and by dispensers). */
    public static class TermiteItem extends Item implements ProjectileItem {
        public TermiteItem(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5F,
                    0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel serverLevel) {
                Projectile.spawnProjectileFromRotation(ThrownTermite::new, serverLevel, stack, player, 0.0F, 1.5F, 1.0F);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
            return new ThrownTermite(level, position.x(), position.y(), position.z(), stack);
        }
    }
}
