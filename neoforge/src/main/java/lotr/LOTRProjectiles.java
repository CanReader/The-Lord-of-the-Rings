package lotr;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * The 1.7.10 thrown/fired projectiles (lotr.common.entity.projectile) and the items that throw or fire them.
 * Throwing axe, spear, dart and crossbow bolt share LOTREntityProjectileBase, which is the vanilla arrow physics
 * (gravity 0.05, drag 0.99, 7-tick shake, crit bonus, pickup) with the old per-item damage rules; the pebble, fire pot,
 * mystery web, conker and plate were EntityThrowables. The items themselves are registered by LOTRRangedTools,
 * LOTRArmory, LOTRBlades, LOTRMiscItems2 and LOTRFoodDrink with the classes below; plates stay BlockItems.
 */
@Mod(LOTR.MODID)
public class LOTRProjectiles {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(LOTR.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, LOTR.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Thrown>> THROWING_AXE = arrow("throwing_axe");
    public static final DeferredHolder<EntityType<?>, EntityType<Thrown>> SPEAR = arrow("spear");
    public static final DeferredHolder<EntityType<?>, EntityType<Thrown>> DART = arrow("dart");
    public static final DeferredHolder<EntityType<?>, EntityType<Thrown>> CROSSBOW_BOLT = arrow("crossbow_bolt");
    // ids match the thrown item, which is also the default item (plate: fine_plate)
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownItem>> PEBBLE = thrown("pebble", 0.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownItem>> RHUN_FIRE_POT = thrown("rhun_fire_pot", 0.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownItem>> MYSTERY_WEB = thrown("mystery_web", 0.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownItem>> CHESTNUT = thrown("chestnut", 0.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownItem>> PLATE = thrown("plate", 0.5F);

    public static final DeferredHolder<SoundEvent, SoundEvent> DART_SOUND = sound("item.dart");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATE_BREAK = sound("block.plate.break");

    static final ResourceKey<LootTable> MYSTERY_WEB_LOOT = ResourceKey.create(Registries.LOOT_TABLE, id("gameplay/mystery_web"));
    private static final List<String> PLATES = List.of("fine_plate", "wooden_plate", "stoneware_plate");

    public LOTRProjectiles(IEventBus modBus) {
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(LOTRProjectiles::registerDispensers));
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, LOTRProjectiles::throwPlate);
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }

    static Item item(String path) {
        return BuiltInRegistries.ITEM.getValue(id(path));
    }

    private static DeferredHolder<EntityType<?>, EntityType<Thrown>> arrow(String name) {
        return ENTITIES.registerEntityType(name, Thrown::new, MobCategory.MISC,
                b -> b.noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20));
    }

    private static DeferredHolder<EntityType<?>, EntityType<ThrownItem>> thrown(String name, float size) {
        return ENTITIES.registerEntityType(name, ThrownItem::new, MobCategory.MISC,
                b -> b.noLootTable().sized(size, size).clientTrackingRange(4).updateInterval(10));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    /** LOTRItemSpear: vanilla iron spear stab timings, but right-click charges the old throw instead of the kinetic lunge. */
    static DeferredItem<Spear> spear(DeferredRegister.Items items, String id, ToolMaterial m) {
        return items.registerItem(id, p -> new Spear(p, m.attackDamageBonus()),
                p -> p.spear(m, 0.95f, 0.95f, 0.6f, 2.5f, 11f, 6.75f, 5.1f, 11.25f, 4.6f)
                        .component(DataComponents.KINETIC_WEAPON, null).component(DataComponents.USE_EFFECTS, null));
    }

    private static void registerDispensers() {
        // old LOTRDispenseThrowingAxe/Spear/Dart/CrossbowBolt/Pebble/FirePot/MysteryWeb/Conker
        BuiltInRegistries.ITEM.stream().filter(i -> i instanceof ThrownWeapon || i instanceof Ammo || i instanceof ThrowItem)
                .forEach(DispenserBlock::registerProjectileBehavior);
        // LOTRDispensePlate (plates are BlockItems, so not ProjectileItems)
        DefaultDispenseItemBehavior plate = new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                Direction d = source.state().getValue(DispenserBlock.FACING);
                Position pos = DispenserBlock.getDispensePosition(source, 0.7, new Vec3(0.0, 0.1, 0.0));
                Projectile.spawnProjectileUsingShoot(new ThrownItem(PLATE.get(), pos, source.level(), stack), source.level(), stack,
                        d.getStepX(), d.getStepY(), d.getStepZ(), 1.1F, 6.0F);
                stack.shrink(1);
                return stack;
            }

            @Override
            protected void playSound(BlockSource source) {
                source.level().levelEvent(1002, source.pos(), 0);
            }
        };
        PLATES.forEach(p -> DispenserBlock.registerBehavior(item(p), plate));
    }

    /** LOTRItemPlate.onItemRightClick: a plate not placed on a block is thrown. */
    private static void throwPlate(PlayerInteractEvent.RightClickItem e) {
        ItemStack stack = e.getItemStack();
        if (PLATES.stream().noneMatch(p -> stack.is(item(p)))) {
            return;
        }
        Player player = e.getEntity();
        Level level = e.getLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 1.0F,
                1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + 0.25F);
        if (level instanceof ServerLevel serverLevel) {
            Projectile.spawnProjectileFromRotation((l, o, s) -> new ThrownItem(PLATE.get(), o, s), serverLevel, stack, player, 0.0F, 1.5F, 1.0F);
        }
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        stack.consume(1, player);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean fiery(ServerLevel level, ItemStack stack) {
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        return EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.FIRE_ASPECT), stack)
                + EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.FLAME), stack) > 0;
    }

    /** LOTREntityProjectileBase + LOTREntityThrowingAxe/Spear/Dart/CrossbowBolt: damage = ceil(speed * factor) (+ crit bonus). */
    public static class Thrown extends AbstractArrow implements ItemSupplier {
        private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Thrown.class, EntityDataSerializers.ITEM_STACK);
        private boolean dealtDamage;

        public Thrown(EntityType<? extends Thrown> type, Level level) {
            super(type, level);
        }

        Thrown(EntityType<? extends Thrown> type, LivingEntity owner, ItemStack stack, @Nullable ItemStack weapon) {
            super(type, owner, owner.level(), stack, weapon);
            entityData.set(ITEM, getPickupItemStackOrigin().copy());
        }

        /** Dispensed: old dispensers always let it be picked up again. */
        Thrown(EntityType<? extends Thrown> type, Position pos, Level level, ItemStack stack, @Nullable ItemStack weapon) {
            super(type, pos.x(), pos.y(), pos.z(), level, stack, weapon);
            entityData.set(ITEM, getPickupItemStackOrigin().copy());
            pickup = Pickup.ALLOWED;
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(ITEM, ItemStack.EMPTY);
        }

        @Override
        public ItemStack getItem() {
            return entityData.get(ITEM);
        }

        @Override
        protected void setPickupItemStack(ItemStack stack) {
            super.setPickupItemStack(stack);
            entityData.set(ITEM, getPickupItemStackOrigin().copy());
        }

        @Override
        protected ItemStack getDefaultPickupItem() {
            EntityType<?> t = getType();
            return new ItemStack(item(t == THROWING_AXE.get() ? "throwing_axe_iron" : t == SPEAR.get() ? "spear_bronze"
                    : t == DART.get() ? "tauredain_dart" : "crossbow_bolt"));
        }

        @Override
        public boolean isInGround() {
            return super.isInGround();
        }

        @Override
        protected float getWaterInertia() {
            return 0.8F;
        }

        @Override
        protected void tickDespawn() {
            // old maxTicksInGround: 6000 for an axe/spear a player can pick up, else 1200 (the vanilla arrow time)
            if (pickup == Pickup.ALLOWED && getPickupItemStackOrigin().getItem() instanceof ThrownWeapon) {
                if (inGroundTime >= 6000) {
                    discard();
                }
            } else {
                super.tickDespawn();
            }
        }

        @Override
        protected ItemStack getPickupItem() {
            // old createPickupDrop: an axe/spear loses 1 durability when picked up and is gone if that breaks it
            ItemStack stack = super.getPickupItem();
            if (stack.isDamageableItem()) {
                stack.setDamageValue(stack.getDamageValue() + 1);
                if (stack.getDamageValue() >= stack.getMaxDamage()) {
                    return ItemStack.EMPTY;
                }
            }
            return stack;
        }

        @Override
        protected boolean tryPickup(Player player) {
            return pickup == Pickup.ALLOWED && getPickupItem().isEmpty() || super.tryPickup(player);
        }

        @Override
        protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
            return dealtDamage ? List.of() : super.findHitEntities(from, to);
        }

        @Override
        protected void onHitEntity(EntityHitResult hit) {
            Entity target = hit.getEntity();
            Entity owner = getOwner();
            DamageSource source = damageSources().thrown(this, owner == null ? this : owner);
            ItemStack stack = getPickupItemStackOrigin();
            float factor;
            if (stack.getItem() instanceof ThrownWeapon w) { // (weapon damage + enchantment bonus) * 0.5 axe / 0.7 spear
                float damage = level() instanceof ServerLevel serverLevel
                        ? EnchantmentHelper.modifyDamage(serverLevel, stack, target, source, w.damage) : w.damage;
                factor = damage * w.factor;
            } else { // bolt: 2 * boltDamageFactor 2 (twice an arrow); dart: dartDamageFactor 1
                factor = getType() == CROSSBOW_BOLT.get() ? 4.0F : 1.0F;
            }
            int damage = Mth.ceil(getDeltaMovement().length() * factor);
            if (isCritArrow()) {
                damage += random.nextInt(damage / 2 + 2);
            }
            Vec3 motion = target.getDeltaMovement();
            if (target.hurtOrSimulate(source, damage)) {
                if (getType() == DART.get()) { // LOTREntityDart.getKnockbackFactor 0.5
                    target.setDeltaMovement(motion.add(target.getDeltaMovement().subtract(motion).scale(0.5)));
                }
                if (isOnFire()) {
                    target.igniteForSeconds(5.0F);
                }
                if (owner instanceof LivingEntity livingOwner) {
                    livingOwner.setLastHurtMob(target);
                }
                if (target instanceof LivingEntity mob && level() instanceof ServerLevel serverLevel) {
                    doKnockback(mob, source);
                    EnchantmentHelper.doPostAttackEffectsWithItemSource(serverLevel, mob, source, getWeaponItem());
                    if (stack.getItem() instanceof Ammo ammo && ammo.poisoned) {
                        LOTRBlades.PoisonedDagger.applyStandardPoison(mob);
                    }
                    if (mob instanceof Player && owner instanceof ServerPlayer player && mob != player) {
                        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.PLAY_ARROW_HIT_SOUND, 0.0F));
                    }
                }
                playSound(getHitGroundSoundEvent(), 1.0F, 1.2F / (random.nextFloat() * 0.2F + 0.9F));
                if (stack.isDamageableItem()) { // axe/spear survive the hit and drop near the target, like a trident
                    dealtDamage = true;
                    setDeltaMovement(getDeltaMovement().multiply(-0.01, -0.1, -0.01));
                } else { // darts and bolts break
                    discard();
                }
            } else { // old: bounce back
                setDeltaMovement(getDeltaMovement().scale(-0.1));
                setYRot(getYRot() + 180.0F);
                yRotO += 180.0F;
            }
        }
    }

    /** LOTRItemThrowingAxe / LOTRItemSpear: ranged damage factor = (old melee damage + enchantment bonus) * factor. */
    public abstract static class ThrownWeapon extends Item implements ProjectileItem {
        final float damage;
        final float factor;

        ThrownWeapon(Item.Properties properties, float damage, float factor) {
            super(properties);
            this.damage = damage;
            this.factor = factor;
        }

        private EntityType<Thrown> type() {
            return this instanceof Spear ? SPEAR.get() : THROWING_AXE.get();
        }

        void throwFrom(Level level, Player player, ItemStack stack, float power, boolean crit, float pitch) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F,
                    1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + pitch);
            if (level instanceof ServerLevel serverLevel) {
                ItemStack thrown = stack.consumeAndReturn(1, player);
                Thrown entity = Projectile.spawnProjectileFromRotation((l, o, s) -> new Thrown(type(), o, s, s), serverLevel, thrown,
                        player, 0.0F, power, 1.0F);
                entity.setCritArrow(crit);
                if (fiery(serverLevel, thrown)) {
                    entity.igniteForSeconds(100.0F);
                }
                if (player.hasInfiniteMaterials()) {
                    entity.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                }
            }
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        @Override
        public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
            ItemStack one = stack.copyWithCount(1);
            return new Thrown(type(), pos, level, one, one);
        }
    }

    /** LOTRItemThrowingAxe: right-click throws at once (charge 2 = speed 3), always critical; damage (material + 4) * 0.5. */
    public static class ThrowingAxe extends ThrownWeapon {
        public ThrowingAxe(Item.Properties properties, float materialDamage) {
            super(properties, materialDamage + 4.0F, 0.5F);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            throwFrom(level, player, player.getItemInHand(hand), 3.0F, true, 0.25F);
            return InteractionResult.SUCCESS;
        }
    }

    /** LOTRItemSpear: hold right-click up to 20 ticks, speed up to 3, critical when fully drawn; damage (material + 3) * 0.7. */
    public static class Spear extends ThrownWeapon {
        public Spear(Item.Properties properties, float materialDamage) {
            super(properties, materialDamage + 3.0F, 0.7F);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.TRIDENT; // old EnumAction.bow
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
            float charge = (getUseDuration(stack, entity) - remainingTime) / 20.0F;
            if (!(entity instanceof Player player) || charge < 0.1F) {
                return false;
            }
            charge = Math.min((charge * charge + charge * 2.0F) / 3.0F, 1.0F);
            throwFrom(level, player, stack, charge * 3.0F, charge >= 1.0F, charge * 0.5F);
            return true;
        }
    }

    /** LOTRItemDart / LOTRItemCrossbowBolt: blowgun / crossbow ammo, dispensed at speed 1.5 (dart) or 1.1 (bolt). */
    public static class Ammo extends ArrowItem {
        final Supplier<EntityType<Thrown>> type;
        final boolean poisoned;

        public Ammo(Item.Properties properties, Supplier<EntityType<Thrown>> type, boolean poisoned) {
            super(properties);
            this.type = type;
            this.poisoned = poisoned;
        }

        @Override
        public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity owner, @Nullable ItemStack weapon) {
            return new Thrown(type.get(), owner, stack.copyWithCount(1), weapon);
        }

        @Override
        public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
            return new Thrown(type.get(), pos, level, stack.copyWithCount(1), null);
        }

        @Override
        public DispenseConfig createDispenseConfig() {
            return type == DART ? DispenseConfig.builder().power(1.5F).build() : DispenseConfig.DEFAULT;
        }
    }

    /** LOTRItemBlowgun: shoots the first dart in the inventory; full draw in 5 ticks, needs 65% of it, speed up to 3. */
    public static class Blowgun extends BowItem {
        private static final Predicate<ItemStack> DARTS = s -> s.getItem() instanceof Ammo a && a.type == DART;

        public Blowgun(Item.Properties properties) {
            super(properties);
        }

        @Override
        public Predicate<ItemStack> getAllSupportedProjectiles() {
            return DARTS;
        }

        @Override
        public ItemStack getDefaultCreativeAmmo(@Nullable Player player, ItemStack weapon) {
            return new ItemStack(item("tauredain_dart"));
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
            if (!(entity instanceof Player player)) {
                return false;
            }
            ItemStack dart = player.getProjectile(stack);
            float charge = (getUseDuration(stack, entity) - remainingTime) / 5.0F;
            if (dart.isEmpty() || charge < 0.65F) {
                return false;
            }
            charge = Math.min((charge * charge + charge * 2.0F) / 3.0F, 1.0F);
            List<ItemStack> darts = draw(stack, dart, player);
            if (level instanceof ServerLevel serverLevel && !darts.isEmpty()) {
                shoot(serverLevel, player, player.getUsedItemHand(), stack, darts, charge * 3.0F, 1.0F, charge == 1.0F, null);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), DART_SOUND.get(), SoundSource.PLAYERS, 1.0F,
                    1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + charge * 0.5F);
            player.awardStat(Stats.ITEM_USED.get(this));
            return true;
        }
    }

    /** LOTRItemSling: right-click uses up a pebble from the inventory (not needed in creative) and 1 durability. */
    public static class Sling extends Item {
        public Sling(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack pebble = new ItemStack(item("pebble"));
            int slot = player.getInventory().findSlotMatchingItem(pebble);
            if (slot < 0 && !player.hasInfiniteMaterials()) {
                return InteractionResult.FAIL;
            }
            if (!player.hasInfiniteMaterials()) {
                player.getInventory().removeItem(slot, 1);
            }
            player.getItemInHand(hand).hurtAndBreak(1, player, hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5F,
                    0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel serverLevel) {
                Projectile.spawnProjectileFromRotation((l, o, s) -> {
                    ThrownItem shot = new ThrownItem(PEBBLE.get(), o, s);
                    shot.sling = true;
                    return shot;
                }, serverLevel, pebble, player, 0.0F, 1.0F, 1.0F);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResult.SUCCESS;
        }
    }

    /** LOTRItemPebble / FirePot / MysteryWeb / Conker: thrown like a snowball at the old EntityThrowable speed. */
    public static class ThrowItem extends Item implements ProjectileItem {
        private final Supplier<EntityType<ThrownItem>> type;
        private final float power;

        public ThrowItem(Item.Properties properties, Supplier<EntityType<ThrownItem>> type, float power) {
            super(properties);
            this.type = type;
            this.power = power;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5F,
                    0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (level instanceof ServerLevel serverLevel) {
                Projectile.spawnProjectileFromRotation((l, o, s) -> new ThrownItem(type.get(), o, s), serverLevel, stack, player, 0.0F, power, 1.0F);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResult.SUCCESS;
        }

        @Override
        public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
            return new ThrownItem(type.get(), pos, level, stack);
        }
    }

    /** LOTREntityPebble, FirePot, MysteryWeb, Conker and Plate, told apart by entity type. */
    public static class ThrownItem extends ThrowableItemProjectile {
        boolean sling; // LOTREntityPebble.isSling: 2 damage instead of 1

        public ThrownItem(EntityType<? extends ThrownItem> type, Level level) {
            super(type, level);
        }

        ThrownItem(EntityType<? extends ThrownItem> type, LivingEntity owner, ItemStack stack) {
            super(type, owner, owner.level(), stack);
        }

        ThrownItem(EntityType<? extends ThrownItem> type, Position pos, Level level, ItemStack stack) {
            super(type, pos.x(), pos.y(), pos.z(), level, stack);
        }

        @Override
        protected Item getDefaultItem() {
            return getType() == PLATE.get() ? item("fine_plate") : BuiltInRegistries.ITEM.getValue(EntityType.getKey(getType()));
        }

        @Override
        protected double getDefaultGravity() {
            return getType() == PLATE.get() ? 0.02 : getType() == MYSTERY_WEB.get() ? 0.01 : 0.04;
        }

        @Override
        public void tick() {
            super.tick();
            Vec3 m = getDeltaMovement();
            // pebbles and plates skim across water
            if ((getType() == PEBBLE.get() || getType() == PLATE.get()) && m.horizontalDistance() > 0.1 && m.y < 0.0 && isInWater()) {
                float f = Mth.randomBetween(random, 0.4F, 0.8F);
                setDeltaMovement(m.x * f, m.y + f, m.z * f);
            }
        }

        @Override
        protected void onHit(HitResult hit) {
            EntityType<?> t = getType();
            Entity target = hit instanceof EntityHitResult e ? e.getEntity() : null;
            if (target != null && target == getOwner() && (t == MYSTERY_WEB.get() || t == PLATE.get())) {
                return;
            }
            super.onHit(hit);
            if (!(level() instanceof ServerLevel level)) {
                return;
            }
            DamageSource source = damageSources().thrown(this, getOwner());
            if (t == RHUN_FIRE_POT.get()) {
                List<LivingEntity> burnt = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.0)));
                if (target instanceof LivingEntity living && !burnt.contains(living)) {
                    burnt.add(living);
                }
                for (LivingEntity e : burnt) {
                    boolean direct = e == target;
                    if (e.hurtServer(level, source, direct ? 3.0F : 1.0F)) {
                        e.igniteForSeconds(2 + random.nextInt(3) + (direct ? 2 + random.nextInt(3) : 0));
                    }
                }
                // shortcut: hitting a Rhun fire jar (lotr:khamuls_fire) does not burst it, the jar's burst is not ported; add it with the jar
                playSound(PLATE_BREAK.get(), 1.0F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
                level.broadcastEntityEvent(this, (byte) 3);
            } else if (t == MYSTERY_WEB.get()) {
                // shortcut: the old 1-in-4 Mirkwood spider ambush needs the Mirkwood spider NPC; until it exists the web always gives loot
                List<ItemStack> loot = level.getServer().reloadableRegistries().getLootTable(MYSTERY_WEB_LOOT).getRandomItems(
                        new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, position()).create(LootContextParamSets.CHEST));
                ItemStack drop = random.nextInt(500) == 0 ? new ItemStack(Items.MELON_SLICE, 64) : loot.isEmpty() ? ItemStack.EMPTY : loot.getFirst();
                if (!drop.isEmpty()) {
                    ItemEntity entity = new ItemEntity(level, getX(), getY(), getZ(), drop);
                    entity.setPickUpDelay(10);
                    level.addFreshEntity(entity);
                }
                playSound(SoundEvents.ITEM_PICKUP, 0.2F, ((random.nextFloat() - random.nextFloat()) * 0.7F + 1.0F) * 2.0F);
            } else if (t == PLATE.get()) {
                if (target != null) {
                    target.hurtServer(level, source, 1.0F);
                } else if (hit instanceof BlockHitResult b && breakGlass(level, b.getBlockPos())) {
                    for (BlockPos pos : BlockPos.betweenClosed(b.getBlockPos().offset(-2, -2, -2), b.getBlockPos().offset(2, 2, 2))) {
                        if (random.nextInt(4) != 0) {
                            breakGlass(level, pos);
                        }
                    }
                    return; // flies on through the broken glass
                }
                SoundType sound = plateBlock().getSoundType(); // old: wooden plates break like wood, the others with the plate sound
                playSound(sound == SoundType.WOOD ? sound.getBreakSound() : PLATE_BREAK.get(), 1.0F,
                        (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
                level.broadcastEntityEvent(this, (byte) 3);
            } else { // pebble, conker: 1 damage (sling pebble 2), drops itself
                if (target != null) {
                    target.hurtServer(level, source, sling ? 2.0F : 1.0F);
                }
                spawnAtLocation(level, getItem().copy());
            }
            discard();
        }

        private BlockState plateBlock() {
            return Block.byItem(getItem().getItem()).defaultBlockState();
        }

        private boolean breakGlass(ServerLevel level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            // shortcut: LOTRBannerProtection is not ported, so glass in protected land breaks too; check it once banners exist
            return (state.is(Tags.BlockItems.GLASS_BLOCKS.block()) || state.is(Tags.BlockItems.GLASS_PANES.block()))
                    && level.destroyBlock(pos, false, this);
        }

        @Override
        public void handleEntityEvent(byte id) {
            if (id != 3) {
                super.handleEntityEvent(id);
                return;
            }
            boolean pot = getType() == RHUN_FIRE_POT.get();
            BlockState state = pot ? BuiltInRegistries.BLOCK.getValue(id("khamuls_fire")).defaultBlockState() : plateBlock();
            for (int i = 0; i < 8; i++) {
                level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), getX() + Mth.randomBetween(random, -0.25F, 0.25F),
                        getY() + Mth.randomBetween(random, -0.25F, 0.25F), getZ() + Mth.randomBetween(random, -0.25F, 0.25F), 0.0, 0.0, 0.0);
            }
            for (int i = 0; pot && i < 16; i++) {
                level().addParticle(random.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.SMOKE, getX(), getY(), getZ(),
                        Mth.randomBetween(random, -0.1F, 0.1F), Mth.randomBetween(random, 0.2F, 0.3F), Mth.randomBetween(random, -0.1F, 0.1F));
            }
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putBoolean("Sling", sling);
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            sling = input.getBooleanOr("Sling", false);
        }
    }
}
