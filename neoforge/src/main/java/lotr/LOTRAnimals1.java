package lotr;

import java.util.EnumSet;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.pig.PigSoundVariant;
import net.minecraft.world.entity.animal.pig.PigSoundVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Land mammals of the 1.7.10 mod (lotr.common.entity.animal): entity types, attributes, AI, sounds, spawn eggs and
 * spawn placement rules. Every LOTREntityHorse subclass becomes an AbstractHorse so it can be tamed, saddled and ridden.
 * Renderers and models: {@link LOTRAnimals1Client}. Drops: data/lotr/loot_table/entities/*.json.
 * The per-biome spawn lists are the natural_mob_spawns attribute of data/lotr/worldgen/biome/*.json.
 */
@Mod(LOTR.MODID)
public class LOTRAnimals1 {
    public static final DeferredRegister.Entities ENTITY_TYPES = DeferredRegister.createEntities(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, LOTR.MODID);

    static final TagKey<Item> APPLES = TagKey.create(Registries.ITEM, id("apples")); // old ore dictionary "apple"

    static final DeferredHolder<SoundEvent, SoundEvent> AUROCHS_SAY = sound("aurochs.say"), AUROCHS_HURT = sound("aurochs.hurt"),
            BEAR_SAY = sound("bear.say"), BEAR_HURT = sound("bear.hurt"), BEAR_DEATH = sound("bear.death"),
            DEER_SAY = sound("deer.say"), DEER_HURT = sound("deer.hurt"), DEER_DEATH = sound("deer.death"),
            ELK_SAY = sound("elk.say"), ELK_HURT = sound("elk.hurt"), ELK_DEATH = sound("elk.death"),
            LION_SAY = sound("lion.say"), LION_HURT = sound("lion.hurt"), LION_DEATH = sound("lion.death"),
            RABBIT_HURT = sound("rabbit.hurt"), RABBIT_DEATH = sound("rabbit.death"), RABBIT_FLEE = sound("rabbit.flee"),
            RHINO_SAY = sound("rhino.say"), RHINO_HURT = sound("rhino.hurt"), RHINO_DEATH = sound("rhino.death"),
            ZEBRA_SAY = sound("zebra.say"), ZEBRA_HURT = sound("zebra.hurt"), ZEBRA_DEATH = sound("zebra.death"),
            OLOG_HAI_HAMMER = sound("troll.olog_hai_hammer");

    // old setSize(width, height); mounts seat the rider at height/2 (LOTREntityHorse.getMountedYOffset) + the player's 0.6 vehicle attachment
    public static final DeferredHolder<EntityType<?>, EntityType<LotrHorse>> HORSE = ENTITY_TYPES.registerEntityType("horse",
            (t, l) -> new LotrHorse(t, l, false), MobCategory.CREATURE, b -> mount(b, 1.4F, 1.6F));
    public static final DeferredHolder<EntityType<?>, EntityType<LotrHorse>> SHIRE_PONY = ENTITY_TYPES.registerEntityType("shire_pony",
            (t, l) -> new LotrHorse(t, l, true), MobCategory.CREATURE, b -> mount(b, 1.4F, 1.6F)); // x0.8 by its scale attribute
    public static final DeferredHolder<EntityType<?>, EntityType<Zebra>> ZEBRA = ENTITY_TYPES.registerEntityType("zebra",
            Zebra::new, MobCategory.CREATURE, b -> mount(b, 1.4F, 1.6F));
    public static final DeferredHolder<EntityType<?>, EntityType<Camel>> CAMEL = ENTITY_TYPES.registerEntityType("camel",
            Camel::new, MobCategory.CREATURE, b -> mount(b, 1.6F, 1.8F));
    public static final DeferredHolder<EntityType<?>, EntityType<Elk>> ELK = ENTITY_TYPES.registerEntityType("elk",
            Elk::new, MobCategory.CREATURE, b -> mount(b, 1.6F, 1.8F));
    public static final DeferredHolder<EntityType<?>, EntityType<Boar>> BOAR = ENTITY_TYPES.registerEntityType("boar",
            Boar::new, MobCategory.CREATURE, b -> mount(b, 0.9F, 0.8F));
    public static final DeferredHolder<EntityType<?>, EntityType<Rhino>> RHINO = ENTITY_TYPES.registerEntityType("rhino",
            Rhino::new, MobCategory.CREATURE, b -> mount(b, 1.7F, 1.9F));
    public static final DeferredHolder<EntityType<?>, EntityType<Giraffe>> GIRAFFE = ENTITY_TYPES.registerEntityType("giraffe",
            Giraffe::new, MobCategory.CREATURE, b -> mount(b, 1.7F, 4.0F));
    public static final DeferredHolder<EntityType<?>, EntityType<Aurochs>> AUROCHS = ENTITY_TYPES.registerEntityType("aurochs",
            (t, l) -> new Aurochs(t, l, 1.7), MobCategory.CREATURE, b -> b.sized(1.5F, 1.7F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Aurochs>> KINE_ARAW = ENTITY_TYPES.registerEntityType("kine_araw",
            (t, l) -> new Aurochs(t, l, 1.9), MobCategory.CREATURE, b -> b.sized(1.5F * 1.15F, 1.7F * 1.15F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Bear>> BEAR = ENTITY_TYPES.registerEntityType("bear",
            Bear::new, MobCategory.CREATURE, b -> b.sized(1.6F, 1.8F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Lion>> LION = ENTITY_TYPES.registerEntityType("lion",
            (t, l) -> new Lion(t, l, true), MobCategory.CREATURE, b -> b.sized(1.4F, 1.6F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Lion>> LIONESS = ENTITY_TYPES.registerEntityType("lioness",
            (t, l) -> new Lion(t, l, false), MobCategory.CREATURE, b -> b.sized(1.4F, 1.6F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Deer>> DEER = ENTITY_TYPES.registerEntityType("deer",
            Deer::new, MobCategory.CREATURE, b -> b.sized(0.8F, 1.0F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Gemsbok>> GEMSBOK = ENTITY_TYPES.registerEntityType("gemsbok",
            (t, l) -> new Gemsbok(t, l, 0.8F), MobCategory.CREATURE, b -> b.sized(0.9F, 1.4F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Gemsbok>> WHITE_ORYX = ENTITY_TYPES.registerEntityType("white_oryx",
            (t, l) -> new Gemsbok(t, l, 0.9F), MobCategory.CREATURE, b -> b.sized(0.9F * 0.9F, 1.4F * 0.9F).clientTrackingRange(10));
    // old LOTRAmbientCreature: despawns like ambient mobs
    public static final DeferredHolder<EntityType<?>, EntityType<DikDik>> DIK_DIK = ENTITY_TYPES.registerEntityType("dik_dik",
            DikDik::new, MobCategory.AMBIENT, b -> b.sized(0.6F, 1.0F).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Rabbit>> RABBIT = ENTITY_TYPES.registerEntityType("rabbit",
            Rabbit::new, MobCategory.AMBIENT, b -> b.sized(0.5F, 0.5F).clientTrackingRange(10));

    static {
        // lotr:<id>_spawn_egg; the old egg colours are the tints in assets/lotr/items/<id>_spawn_egg.json
        for (var type : List.of(HORSE, SHIRE_PONY, ZEBRA, CAMEL, ELK, BOAR, RHINO, GIRAFFE, AUROCHS, KINE_ARAW, BEAR, LION, LIONESS,
                DEER, GEMSBOK, WHITE_ORYX, DIK_DIK, RABBIT)) {
            ITEMS.registerItem(type.getId().getPath() + "_spawn_egg", SpawnEggItem::new, p -> p.spawnEgg(type.get()));
        }
    }

    public LOTRAnimals1(IEventBus modBus) {
        SOUNDS.register(modBus);
        ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, LOTRAnimals1::attributes);
        modBus.addListener(RegisterSpawnPlacementsEvent.class, LOTRAnimals1::spawnPlacements);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    private static <E extends Entity> EntityType.Builder<E> mount(EntityType.Builder<E> b, float width, float height) {
        return b.sized(width, height).passengerAttachments(height * 0.5F + 0.6F).clientTrackingRange(10);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        AttributeSupplier.Builder horse = AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 20.0);
        e.put(HORSE.get(), horse.build());
        e.put(SHIRE_PONY.get(), AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.SCALE, 0.8).build());
        e.put(ZEBRA.get(), horse.build());
        e.put(CAMEL.get(), horse.build());
        e.put(GIRAFFE.get(), horse.build());
        e.put(ELK.get(), AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ATTACK_DAMAGE, 3.0).build());
        e.put(BOAR.get(), AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ATTACK_DAMAGE, 3.0).build());
        e.put(RHINO.get(), AbstractHorse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ATTACK_DAMAGE, 4.0).build());
        e.put(AUROCHS.get(), AbstractCow.createAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 4.0).build());
        e.put(KINE_ARAW.get(), AbstractCow.createAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 5.0).build());
        AttributeSupplier beast = Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.ATTACK_DAMAGE, 4.0).build();
        e.put(BEAR.get(), beast);
        e.put(LION.get(), beast);
        e.put(LIONESS.get(), beast);
        e.put(DEER.get(), Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.25).build());
        e.put(GEMSBOK.get(), Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 22.0).add(Attributes.MOVEMENT_SPEED, 0.25).build());
        e.put(WHITE_ORYX.get(), Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 16.0).add(Attributes.MOVEMENT_SPEED, 0.25).build());
        e.put(DIK_DIK.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.MOVEMENT_SPEED, 0.25).build());
        e.put(RABBIT.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.25).build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent e) {
        // old EntityAnimal.getCanSpawnHere (grass below, light > 8) = Animal.checkAnimalSpawnRules
        for (var type : List.of(HORSE, SHIRE_PONY, ZEBRA, CAMEL, ELK, BOAR, RHINO, GIRAFFE, AUROCHS, KINE_ARAW, BEAR, LION, LIONESS, DEER, GEMSBOK, WHITE_ORYX)) {
            @SuppressWarnings("unchecked")
            EntityType<Animal> animal = (EntityType<Animal>) type.get();
            e.register(animal, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        // shortcut: bears also needed >= 1 tree per chunk in the biome variant (42 of their 61 biomes have 0 trees without the forest
        // variants, which the dimension lacks), and rabbits no LOTR farmhand within 16 blocks; add with the biome variants/NPCs
        e.register(DIK_DIK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, LOTRAnimals1::plantsNearby,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(RABBIT.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, LOTRAnimals1::plantsNearby,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** LOTRAmbientSpawnChecks.canSpawn(entity, 8, 4, 32, 4, plants, vine): more than 4 of 32 random nearby blocks are plants. */
    static boolean plantsNearby(EntityType<?> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON)) {
            return false;
        }
        int light = level.getMaxLocalRawBrightness(pos);
        if (!(pos.getY() >= 62 && light >= random.nextInt(8) || light >= 8)) {
            return false;
        }
        int counted = 0;
        for (int l = 0; l < 32; l++) {
            BlockPos p = pos.offset(random.nextInt(8) - random.nextInt(8), random.nextInt(4) - random.nextInt(4), random.nextInt(8) - random.nextInt(8));
            BlockState state = level.getBlockState(p);
            if (level.hasChunkAt(p) && (state.getBlock() instanceof VegetationBlock || state.getBlock() instanceof VineBlock) && ++counted > 4) {
                return true;
            }
        }
        return false;
    }

    static void multiplyBase(LivingEntity e, net.minecraft.core.Holder<Attribute> attribute, double factor) {
        AttributeInstance a = e.getAttribute(attribute);
        a.setBaseValue(a.getBaseValue() * factor);
    }

    static boolean isRawFish(ItemStack s) { // old Items.fish, any metadata
        return s.is(Items.COD) || s.is(Items.SALMON) || s.is(Items.TROPICAL_FISH) || s.is(Items.PUFFERFISH);
    }

    static boolean invalidTarget(@Nullable LivingEntity target) {
        return target != null && (!target.isAlive() || target instanceof Player p && p.getAbilities().instabuild);
    }

    // ---------------------------------------------------------------- LOTREntityHorse logic shared by every mount

    /** onSpawnWithEgg of a 1.7.10 horse (= vanilla Horse.randomizeAttributes), then the LOTR per-animal tweak, then full health. */
    static void spawnStats(AbstractHorse h, RandomSource r) {
        h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(15 + r.nextInt(8) + r.nextInt(9));
        h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue((0.45 + r.nextDouble() * 0.3 + r.nextDouble() * 0.3 + r.nextDouble() * 0.3) * 0.25);
        h.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.4 + r.nextDouble() * 0.2 + r.nextDouble() * 0.2 + r.nextDouble() * 0.2);
        ((LotrMount) h).onLotrSpawn(r);
        h.setHealth(h.getMaxHealth());
    }

    /** LOTREntityHorse.createChild: each stat uniform between the parents' values +- variance, then clamped per animal. */
    static void offspringStats(AbstractHorse parent, AgeableMob other, AbstractHorse child, double[] clamp) {
        RandomSource r = parent.getRandom();
        child.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Mth.clamp(childStat(parent, other, Attributes.MAX_HEALTH, 3.0, r), clamp[0], clamp[1]));
        child.setHealth(child.getMaxHealth());
        child.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(Mth.clamp(childStat(parent, other, Attributes.JUMP_STRENGTH, 0.1, r), clamp[2], clamp[3]));
        child.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Mth.clamp(childStat(parent, other, Attributes.MOVEMENT_SPEED, 0.03, r), clamp[4], clamp[5]));
        if (parent.isTamed() && other instanceof AbstractHorse o && o.isTamed()) {
            child.setTamed(true);
        }
    }

    private static double childStat(LivingEntity a, LivingEntity b, net.minecraft.core.Holder<Attribute> stat, double variance, RandomSource r) {
        double v1 = a.getAttributeBaseValue(stat), v2 = b.getAttributeBaseValue(stat);
        return Mth.nextDouble(r, Math.min(v1, v2) - variance, Math.max(v1, v2) + variance);
    }

    /**
     * LOTREntityHorse.interact: the LOTR breeding item makes a tamed adult fall in love; vanilla feeding still heals/ages,
     * but love from vanilla's golden food is cancelled.
     */
    static boolean eat(AbstractHorse h, Player player, ItemStack stack, boolean breedingItem, BooleanSupplier vanillaEating) {
        if (breedingItem && h.isTamed() && h.getAge() == 0 && !h.isInLove()) {
            if (!h.level().isClientSide()) {
                h.setInLove(player);
            }
            return true;
        }
        boolean wasInLove = h.isInLove();
        boolean used = vanillaEating.getAsBoolean();
        if (h.isInLove() && !wasInLove) {
            h.resetLove();
        }
        return used;
    }

    static boolean sameTypeCanParent(AbstractHorse self, Animal partner) {
        return partner != self && partner.getType() == self.getType() && ((LotrMount) self).canParentNow() && ((LotrMount) partner).canParentNow();
    }

    /** LOTREntityHorse.onLivingUpdate: a player-ridden mount floats up in water. */
    static void floatWithRider(AbstractHorse h) {
        if (h.getFirstPassenger() instanceof Player && h.isLocalInstanceAuthoritative() && h.isInWater() && h.getDeltaMovement().y < 0.0
                && h.level().noBlockCollision(h, h.getBoundingBox().expandTowards(0.0, -1.0, 0.0)) && h.getRandom().nextFloat() < 0.55F) {
            h.push(0.0, 0.05, 0.0);
        }
    }

    /** The hooks the shared helpers need from the three mount base classes (Horse, AbstractHorse, AbstractChestedHorse). */
    interface LotrMount {
        void onLotrSpawn(RandomSource r);

        boolean canParentNow();
    }

    /** LOTREntityHorse sprint charge: a ridden mount moving fast enough sprints and tramples what is in front of it. */
    static final class Charge {
        private @Nullable Vec3 lastPos;
        private boolean sprinting;
        double momentum;

        void tick(AbstractHorse h) {
            if (h.level().isClientSide()) {
                return;
            }
            // players steer their mount client-side, so the server sees no delta movement: measure the position change instead
            Vec3 pos = h.position();
            momentum = lastPos == null ? 0.0 : pos.subtract(lastPos).horizontalDistance();
            lastPos = pos;
            if (h.getFirstPassenger() instanceof LivingEntity rider) {
                boolean sprint = momentum > 0.15;
                if (sprint != sprinting) {
                    h.setSprinting(sprint);
                    sprinting = sprint;
                }
                // the old mob.horse.sprint/stop_sprint/attack_sprint sounds never existed, so this stays silent
                if (sprinting && momentum >= 0.25) {
                    trample(h, rider, (float) momentum * 9.0F, 1.0, 0.03F, false);
                }
            } else if (sprinting) {
                h.setSprinting(false);
                sprinting = false;
            }
        }

        /** Damages living entities ahead; true if any was hurt. retarget: hit mobs that were targeting the mount now target the rider. */
        static boolean trample(AbstractHorse h, LivingEntity rider, float strength, double range, float knockback, boolean onlyIfHurt) {
            ServerLevel level = (ServerLevel) h.level();
            boolean hitAny = false;
            for (Entity e : level.getEntities(h, h.getBoundingBox().expandTowards(h.getLookAngle().scale(range)))) {
                if (!(e instanceof LivingEntity target) || target == rider || !riderMayAttack(rider, target)) {
                    continue;
                }
                boolean hurt = target.hurtServer(level, h.damageSources().mobAttack(h), strength);
                if (onlyIfHurt && !hurt) {
                    continue;
                }
                float kb = strength * knockback;
                float yaw = h.getYRot() * Mth.DEG_TO_RAD;
                target.push(-Mth.sin(yaw) * kb, kb, Mth.cos(yaw) * kb);
                hitAny = true;
                if (onlyIfHurt && target instanceof Mob m && m.getTarget() == h) {
                    m.getNavigation().stop();
                    m.setTarget(rider);
                }
            }
            return hitAny;
        }

        // shortcut: old LOTRMod.canPlayerAttackEntity/canNPCAttackEntity also spared allies by faction alignment; only PvP rules here until factions exist
        private static boolean riderMayAttack(LivingEntity rider, LivingEntity target) {
            return rider instanceof Player p && (!(target instanceof Player tp) || p.canHarmPlayer(tp));
        }
    }

    // ---------------------------------------------------------------- mounts

    /** LOTREntityHorse / LOTREntityShirePony: a vanilla Horse (variants, markings, horse armor) with the old LOTR stats and breeding. */
    public static class LotrHorse extends Horse implements LotrMount {
        private final boolean pony;
        private final Charge charge = new Charge();

        public LotrHorse(EntityType<? extends Horse> type, Level level, boolean pony) {
            this.pony = pony;
            super(type, level);
        }

        @Override
        protected void addBehaviourGoals() { // the 1.7.10 horse had no tempt goal
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.2));
        }

        @Override
        protected void randomizeAttributes(RandomSource random) {
            spawnStats(this, random);
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
            // shortcut: horses spawned in Rohan / Dor-en-Ernil got up to +50%/+30% health, +30%/+20% speed and +0.2/+0.1 jump; needs the LOTR biomes
            if (pony) {
                multiplyBase(this, Attributes.MAX_HEALTH, 0.75);
                multiplyBase(this, Attributes.JUMP_STRENGTH, 0.5);
                multiplyBase(this, Attributes.MOVEMENT_SPEED, 0.8);
            }
        }

        @Override
        public boolean canParentNow() {
            return canParent();
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return super.isFood(stack) || stack.is(APPLES);
        }

        @Override
        protected boolean handleEating(Player player, ItemStack stack) {
            return eat(this, player, stack, stack.is(APPLES), () -> super.handleEating(player, stack));
        }

        @Override
        public boolean canMate(Animal partner) {
            return sameTypeCanParent(this, partner);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
            AgeableMob vanillaFoal = super.getBreedOffspring(level, partner); // vanilla variant + markings inheritance
            LotrHorse foal = (LotrHorse) getType().create(level, EntitySpawnReason.BREEDING);
            if (foal != null && vanillaFoal != null) {
                double scale = foal.getAttributeBaseValue(Attributes.SCALE); // the pony's 0.8, which restoreFrom would overwrite
                foal.restoreFrom(vanillaFoal);
                foal.getAttribute(Attributes.SCALE).setBaseValue(scale);
                offspringStats(this, partner, foal, pony ? new double[] {10, 28, 0.2, 1.0, 0.08, 0.3} : new double[] {12, 48, 0.3, 1.0, 0.08, 0.45});
            }
            return foal;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            floatWithRider(this);
            charge.tick(this);
        }
    }

    /**
     * LOTREntityHorse subclasses without horse variants. Hostile ones (attackSpeed > 0: elk, boar, rhino) attack what hurts them,
     * babies call adults of their kind for help, and an enraged mount cannot be interacted with.
     */
    public static class Mount extends AbstractHorse implements LotrMount {
        private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(Mount.class, EntityDataSerializers.BOOLEAN);
        private final double attackSpeed;
        private final double[] clamp; // health, jump, speed: min, max
        final Charge charge = new Charge();

        Mount(EntityType<? extends Mount> type, Level level, double attackSpeed, double... clamp) {
            this.attackSpeed = attackSpeed;
            this.clamp = clamp;
            super(type, level);
        }

        @Override
        protected void addBehaviourGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            // hostile mounts swap panic for attack when they grow up
            goalSelector.addGoal(1, new PanicGoal(this, 1.2) {
                @Override
                public boolean canUse() {
                    return (attackSpeed == 0 || isBaby()) && super.canUse();
                }
            });
            if (attackSpeed > 0) {
                goalSelector.addGoal(1, new MeleeAttackGoal(this, attackSpeed, true) {
                    @Override
                    public boolean canUse() {
                        return !isBaby() && super.canUse();
                    }
                });
                targetSelector.addGoal(1, new HurtByTargetGoal(this));
            }
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_ENRAGED, false);
        }

        public boolean isEnraged() {
            return entityData.get(DATA_ENRAGED);
        }

        boolean isBreedingItem(ItemStack stack) {
            return false;
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
        }

        @Override
        public boolean canParentNow() {
            return canParent();
        }

        @Override
        protected void randomizeAttributes(RandomSource random) {
            spawnStats(this, random);
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return super.isFood(stack) || isBreedingItem(stack);
        }

        @Override
        protected boolean handleEating(Player player, ItemStack stack) {
            return eat(this, player, stack, isBreedingItem(stack), () -> super.handleEating(player, stack));
        }

        @Override
        public boolean canMate(Animal partner) {
            return sameTypeCanParent(this, partner);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
            Mount foal = (Mount) getType().create(level, EntitySpawnReason.BREEDING);
            if (foal != null) {
                offspringStats(this, partner, foal, clamp);
            }
            return foal;
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (isEnraged()) {
                return InteractionResult.PASS;
            }
            // as vanilla Horse.mobInteract: feed, or an untamed mount rears at a non-food item
            boolean openInventory = !isBaby() && isTamed() && player.isSecondaryUseActive();
            if (!isVehicle() && !openInventory && (!isBaby() || !player.isHolding(Items.GOLDEN_DANDELION))) {
                ItemStack stack = player.getItemInHand(hand);
                if (!stack.isEmpty()) {
                    if (isFood(stack)) {
                        return fedFood(player, stack);
                    }
                    if (!isTamed()) {
                        makeMad();
                        return InteractionResult.SUCCESS;
                    }
                }
            }
            return super.mobInteract(player, hand);
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && isBaby() && attackSpeed > 0 && source.getEntity() instanceof LivingEntity attacker) {
                for (Mount m : level.getEntitiesOfClass(Mount.class, getBoundingBox().inflate(12.0), m -> m.getType() == getType() && !m.isBaby() && !m.isTamed())) {
                    m.setTarget(attacker);
                }
            }
            return hurt;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide() && attackSpeed > 0) {
                if (invalidTarget(getTarget()) || getFirstPassenger() instanceof Player) {
                    setTarget(null);
                }
                entityData.set(DATA_ENRAGED, getTarget() != null);
            }
            floatWithRider(this);
            charge.tick(this);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.HORSE_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.HORSE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.HORSE_DEATH;
        }

        @Override
        protected @Nullable SoundEvent getAngrySound() {
            return SoundEvents.HORSE_ANGRY;
        }

        @Override
        protected @Nullable SoundEvent getEatingSound() {
            return SoundEvents.HORSE_EAT;
        }

        /** LOTRItemMountArmor.isValid: only armor made for this animal (its Equippable names this entity type directly). */
        static boolean ownArmor(LivingEntity e, ItemStack stack) {
            Equippable eq = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
            return eq != null && eq.slot() == EquipmentSlot.BODY
                    && eq.allowedEntities().filter(set -> set.unwrapKey().isEmpty() && set.contains(e.typeHolder())).isPresent();
        }
    }

    /** LOTREntityZebra: horse model and stats, apples, milkable with a bucket. */
    public static class Zebra extends Mount {
        public Zebra(EntityType<? extends Mount> type, Level level) {
            super(type, level, 0, 12, 48, 0.3, 1.0, 0.08, 0.45);
        }

        @Override
        boolean isBreedingItem(ItemStack stack) {
            return stack.is(APPLES);
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(Items.BUCKET) && !player.hasInfiniteMaterials()) {
                player.playSound(SoundEvents.COW_MILK, 1.0F, 1.0F);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, Items.MILK_BUCKET.getDefaultInstance()));
                return InteractionResult.SUCCESS;
            }
            return super.mobInteract(player, hand);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return ZEBRA_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return ZEBRA_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return ZEBRA_DEATH.get();
        }

        @Override
        protected SoundEvent getAngrySound() {
            return ZEBRA_HURT.get();
        }
    }

    /** LOTREntityElk: hostile, wheat, wears elk armor. */
    public static class Elk extends Mount {
        public Elk(EntityType<? extends Mount> type, Level level) {
            super(type, level, 1.25, 16, 50, 0.3, 1.0, 0.08, 0.34);
        }

        @Override
        boolean isBreedingItem(ItemStack stack) {
            return stack.is(Items.WHEAT);
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
            multiplyBase(this, Attributes.MAX_HEALTH, 1.0F + r.nextFloat() * 0.5F);
        }

        @Override
        public boolean isEquippableInSlot(ItemStack stack, EquipmentSlot slot) {
            return slot == EquipmentSlot.BODY ? ownArmor(this, stack) && canUseSlot(slot) : super.isEquippableInSlot(stack, slot);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return ELK_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return ELK_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return ELK_DEATH.get();
        }
    }

    /** LOTREntityWildBoar: hostile, carrots, pig sounds, wears boar armor. */
    public static class Boar extends Mount {
        public Boar(EntityType<? extends Mount> type, Level level) {
            super(type, level, 1.2, 10, 30, 0.3, 1.0, 0.08, 0.29);
        }

        @Override
        boolean isBreedingItem(ItemStack stack) {
            return stack.is(Items.CARROT);
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
            AttributeInstance health = getAttribute(Attributes.MAX_HEALTH), speed = getAttribute(Attributes.MOVEMENT_SPEED);
            health.setBaseValue(Math.min(health.getBaseValue(), 25.0));
            speed.setBaseValue(Mth.clamp(speed.getBaseValue(), 0.08, 0.29));
        }

        @Override
        public boolean isEquippableInSlot(ItemStack stack, EquipmentSlot slot) {
            return slot == EquipmentSlot.BODY ? ownArmor(this, stack) && canUseSlot(slot) : super.isEquippableInSlot(stack, slot);
        }

        private static PigSoundVariant.PigSoundSet pig() {
            return SoundEvents.PIG_SOUNDS.get(PigSoundVariants.SoundSet.CLASSIC).adultSounds();
        }

        @Override
        protected void playStepSound(BlockPos pos, BlockState state) {
            playSound(SoundEvents.PIG_STEP.value(), 0.15F, 1.0F);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return pig().ambientSound().value();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return pig().ambientSound().value(); // old mob.pig.say
        }

        @Override
        protected SoundEvent getDeathSound() {
            return pig().deathSound().value();
        }

        @Override
        protected SoundEvent getAngrySound() {
            return pig().ambientSound().value();
        }
    }

    /** LOTREntityRhino: hostile, wheat, wears rhino armor; a ridden rhino charges harder than other mounts. */
    public static class Rhino extends Mount {
        public Rhino(EntityType<? extends Mount> type, Level level) {
            super(type, level, 1.0, 20, 50, 0.2, 0.8, 0.12, 0.42);
        }

        @Override
        boolean isBreedingItem(ItemStack stack) {
            return stack.is(Items.WHEAT);
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
            AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
            health.setBaseValue(Math.max(health.getBaseValue() * 1.5, 40.0));
            multiplyBase(this, Attributes.MOVEMENT_SPEED, 1.2);
            multiplyBase(this, Attributes.JUMP_STRENGTH, 0.5);
        }

        @Override
        public boolean isEquippableInSlot(ItemStack stack, EquipmentSlot slot) {
            return slot == EquipmentSlot.BODY ? ownArmor(this, stack) && canUseSlot(slot) : super.isEquippableInSlot(stack, slot);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide()) {
                if (getFirstPassenger() instanceof LivingEntity rider) {
                    setSprinting(charge.momentum > 0.2);
                    if (charge.momentum >= 0.32 && Charge.trample(this, rider, (float) charge.momentum * 15.0F, 0.5, 0.05F, true)) {
                        playSound(OLOG_HAI_HAMMER.get(), 1.0F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
                    }
                } else {
                    setSprinting(getTarget() != null && charge.momentum > 0.2);
                }
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return RHINO_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return RHINO_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return RHINO_DEATH.get();
        }

        @Override
        protected SoundEvent getAngrySound() {
            return RHINO_SAY.get();
        }
    }

    /** LOTREntityGiraffe: any leaves, horse sounds. */
    public static class Giraffe extends Mount {
        public Giraffe(EntityType<? extends Mount> type, Level level) {
            super(type, level, 0, 12, 34, 0.2, 1.0, 0.08, 0.35);
        }

        @Override
        boolean isBreedingItem(ItemStack stack) {
            return stack.is(ItemTags.LEAVES);
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
            multiplyBase(this, Attributes.JUMP_STRENGTH, 0.8);
        }
    }

    /** LOTREntityCamel: carries a chest, wears a wool carpet, wheat; it was a 1.7.10 "donkey type" horse, so donkey sounds. */
    public static class Camel extends AbstractChestedHorse implements LotrMount {
        private static final double[] CLAMP = {12, 36, 0.1, 0.6, 0.1, 0.35};
        private final Charge charge = new Charge();

        public Camel(EntityType<? extends AbstractChestedHorse> type, Level level) {
            super(type, level);
        }

        @Override
        protected void addBehaviourGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.2));
        }

        @Override
        protected void randomizeAttributes(RandomSource random) {
            spawnStats(this, random);
        }

        @Override
        public void onLotrSpawn(RandomSource r) {
            multiplyBase(this, Attributes.JUMP_STRENGTH, 0.5);
        }

        @Override
        public boolean canParentNow() {
            return canParent();
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return super.isFood(stack) || stack.is(Items.WHEAT);
        }

        @Override
        protected boolean handleEating(Player player, ItemStack stack) {
            return eat(this, player, stack, stack.is(Items.WHEAT), () -> super.handleEating(player, stack));
        }

        @Override
        public boolean canMate(Animal partner) {
            return sameTypeCanParent(this, partner);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
            Camel foal = (Camel) getType().create(level, EntitySpawnReason.BREEDING);
            if (foal != null) {
                offspringStats(this, partner, foal, CLAMP);
            }
            return foal;
        }

        @Override
        public boolean isEquippableInSlot(ItemStack stack, EquipmentSlot slot) {
            return slot == EquipmentSlot.BODY ? stack.is(ItemTags.WOOL_CARPETS) && canUseSlot(slot) : super.isEquippableInSlot(stack, slot);
        }

        /** LOTREntityCamel.getCamelCarpetColor: the carpet's dye colour (1.7.10 ItemDye colours = DyeColor firework colours), or -1. */
        public int getCarpetColor() {
            return getBodyArmorItem().getItem() instanceof BlockItem b && b.getBlock() instanceof WoolCarpetBlock c ? c.getColor().getFireworkColor() : -1;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            floatWithRider(this);
            charge.tick(this);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.DONKEY_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.DONKEY_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.DONKEY_DEATH;
        }

        @Override
        protected @Nullable SoundEvent getAngrySound() {
            return SoundEvents.DONKEY_ANGRY;
        }

        @Override
        protected @Nullable SoundEvent getEatingSound() {
            return SoundEvents.DONKEY_EAT;
        }
    }

    // ---------------------------------------------------------------- other animals

    /** LOTREntityAurochs / LOTREntityKineAraw: a cow (milkable) that charges whatever hurts it or its calves. */
    public static class Aurochs extends AbstractCow {
        private static final EntityDataAccessor<Boolean> DATA_ENRAGED = SynchedEntityData.defineId(Aurochs.class, EntityDataSerializers.BOOLEAN);
        private final double attackSpeed;

        public Aurochs(EntityType<? extends Aurochs> type, Level level, double attackSpeed) {
            this.attackSpeed = attackSpeed;
            super(type, level);
        }

        @Override
        protected void registerGoals() { // 1.7.10 EntityCow tasks, panic only while a calf, attack once grown
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 2.0) {
                @Override
                public boolean canUse() {
                    return isBaby() && super.canUse();
                }
            });
            goalSelector.addGoal(1, new MeleeAttackGoal(this, attackSpeed, true) {
                @Override
                public boolean canUse() {
                    return !isBaby() && super.canUse();
                }
            });
            goalSelector.addGoal(2, new BreedGoal(this, 1.0));
            goalSelector.addGoal(3, new TemptGoal(this, 1.25, s -> s.is(ItemTags.COW_FOOD), false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.25));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_ENRAGED, false);
        }

        public boolean isEnraged() {
            return entityData.get(DATA_ENRAGED);
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && isBaby() && source.getEntity() instanceof LivingEntity attacker) {
                for (Aurochs a : level.getEntitiesOfClass(Aurochs.class, getBoundingBox().inflate(12.0), a -> a.getType() == getType() && !a.isBaby())) {
                    a.setTarget(attacker);
                }
            }
            return hurt;
        }

        @Override
        public boolean doHurtTarget(ServerLevel level, Entity target) {
            boolean hit = super.doHurtTarget(level, target);
            if (hit) {
                float yaw = getYRot() * Mth.DEG_TO_RAD;
                target.push(-Mth.sin(yaw) * 0.375, 0.0, Mth.cos(yaw) * 0.375);
            }
            return hit;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide()) {
                if (invalidTarget(getTarget())) {
                    setTarget(null);
                }
                entityData.set(DATA_ENRAGED, getTarget() != null);
            }
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            return isEnraged() ? InteractionResult.PASS : super.mobInteract(player, hand);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
            return (AgeableMob) getType().create(level, EntitySpawnReason.BREEDING);
        }

        @Override
        public EntityDimensions getDefaultDimensions(Pose pose) { // AbstractCow would use the cow's baby size
            return getType().getDimensions().scale(getAgeScale());
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return AUROCHS_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return AUROCHS_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return AUROCHS_HURT.get();
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.75F;
        }

        @Override
        protected float getSoundVolume() {
            return 1.0F;
        }

        @Override
        public int getAmbientSoundInterval() {
            return 200;
        }
    }

    /**
     * LOTREntityBear / LOTREntityLionBase: neutral beasts. Hurting an adult (or a cub near adults) makes the adults angry for
     * 200 ticks without a target; while angry they attack and also hunt nearby players. Cubs panic instead.
     */
    public abstract static class Beast extends Animal {
        private static final EntityDataAccessor<Boolean> DATA_HOSTILE = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);
        private final double attackSpeed;
        int hostileTick;

        Beast(EntityType<? extends Beast> type, Level level, double attackSpeed) {
            this.attackSpeed = attackSpeed;
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, attackSpeed, false) {
                @Override
                public boolean canUse() {
                    return angryAdult() && super.canUse();
                }
            });
            goalSelector.addGoal(2, new PanicGoal(this, 1.5) {
                @Override
                public boolean canUse() {
                    return isBaby() && super.canUse();
                }
            });
            goalSelector.addGoal(3, new BreedGoal(this, 1.0, Beast.class));
            goalSelector.addGoal(4, new TemptGoal(this, 1.4, LOTRAnimals1::isRawFish, false));
            goalSelector.addGoal(5, new FollowParentGoal(this, 1.4));
            goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(9, new RandomLookAroundGoal(this));
            targetSelector.addGoal(0, new HurtByTargetGoal(this));
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true) {
                @Override
                public boolean canUse() {
                    return angryAdult() && super.canUse();
                }
            });
        }

        private boolean angryAdult() {
            return !isBaby() && hostileTick > 0;
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_HOSTILE, false);
        }

        public boolean isHostile() {
            return entityData.get(DATA_HOSTILE);
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return isRawFish(stack);
        }

        abstract boolean isKin(Beast other);

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (hurt && source.getEntity() instanceof LivingEntity attacker) {
                if (isBaby()) {
                    for (Beast b : level.getEntitiesOfClass(Beast.class, getBoundingBox().inflate(12.0), b -> b != this && isKin(b) && !b.isBaby())) {
                        b.becomeAngryAt(attacker);
                    }
                } else {
                    becomeAngryAt(attacker);
                }
            }
            return hurt;
        }

        void becomeAngryAt(LivingEntity entity) {
            setTarget(entity);
            hostileTick = 200;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide()) {
                if (invalidTarget(getTarget())) {
                    setTarget(null);
                }
                if (hostileTick > 0 && getTarget() == null) {
                    hostileTick--;
                }
                entityData.set(DATA_HOSTILE, hostileTick > 0);
                if (hostileTick > 0) {
                    resetLove();
                }
            }
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            return isHostile() ? InteractionResult.PASS : super.mobInteract(player, hand);
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putInt("Angry", hostileTick);
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            hostileTick = input.getIntOr("Angry", 0);
        }

        @Override
        protected int getBaseExperienceReward(ServerLevel level) {
            return 2 + random.nextInt(3);
        }
    }

    /** LOTREntityBear: light, dark or black; cubs take after a parent; groups are half cubs; one in 10000 is named Wojtek. */
    public static class Bear extends Beast {
        private static final EntityDataAccessor<Integer> DATA_TYPE = SynchedEntityData.defineId(Bear.class, EntityDataSerializers.INT);
        public static final String[] TYPES = {"light", "dark", "black"};

        public Bear(EntityType<? extends Beast> type, Level level) {
            super(type, level, 1.7);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_TYPE, 0);
        }

        public int getBearType() {
            return entityData.get(DATA_TYPE);
        }

        void setBearType(int type) {
            entityData.set(DATA_TYPE, Mth.clamp(type, 0, TYPES.length - 1));
        }

        @Override
        boolean isKin(Beast other) {
            return other instanceof Bear;
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
            setBearType(random.nextInt(TYPES.length));
            if (random.nextInt(10000) == 0) {
                setCustomName(Component.literal("Wojtek"));
            }
            // the first bear of a group is an adult, each further one a cub with chance 1/2
            return super.finalizeSpawn(level, difficulty, reason, data == null ? new AgeableMobGroupData(0.5F) : data);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob mate) {
            Bear cub = (Bear) getType().create(level, EntitySpawnReason.BREEDING);
            if (cub != null) {
                cub.setBearType(random.nextBoolean() || !(mate instanceof Bear b) ? getBearType() : b.getBearType());
            }
            return cub;
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putByte("BearType", (byte) getBearType());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            setBearType(input.getByteOr("BearType", (byte) 0));
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return BEAR_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return BEAR_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return BEAR_DEATH.get();
        }

        @Override
        public int getAmbientSoundInterval() {
            return 200;
        }
    }

    /** LOTREntityLion / LOTREntityLioness: mate only with the other sex, cubs are either; adults sometimes chase prey. */
    public static class Lion extends Beast {
        private final boolean male;

        public Lion(EntityType<? extends Beast> type, Level level, boolean male) {
            this.male = male;
            super(type, level, 1.5);
        }

        @Override
        protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(6, new LionChaseGoal(this, 1.5));
        }

        @Override
        boolean isKin(Beast other) {
            return other instanceof Lion;
        }

        @Override
        public boolean canMate(Animal other) { // LOTREntityAnimalMF.canMateWith
            return other != this && other instanceof Lion l && l.male != male && isInLove() && other.isInLove();
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob mate) {
            return (random.nextBoolean() ? LION : LIONESS).get().create(level, EntitySpawnReason.BREEDING);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return LION_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return LION_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return LION_DEATH.get();
        }

        @Override
        public int getAmbientSoundInterval() {
            return 300;
        }
    }

    /** LOTREntityAILionChase: now and then an adult lion chases a random harmless animal for 15-35 seconds; the prey flees. */
    static class LionChaseGoal extends Goal {
        private final Lion lion;
        private final double speed;
        private @Nullable Animal target;
        private int chaseTimer;
        private int rePathDelay;

        LionChaseGoal(Lion lion, double speed) {
            this.lion = lion;
            this.speed = speed;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (lion.isBaby() || lion.isInLove() || lion.getRandom().nextInt(800) != 0) {
                return false;
            }
            List<Animal> prey = lion.level().getEntitiesOfClass(Animal.class, lion.getBoundingBox().inflate(12.0),
                    a -> !a.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE));
            if (prey.isEmpty()) {
                return false;
            }
            target = prey.get(lion.getRandom().nextInt(prey.size()));
            return true;
        }

        @Override
        public void start() {
            chaseTimer = 300 + lion.getRandom().nextInt(400);
        }

        @Override
        public boolean canContinueToUse() {
            return target != null && target.isAlive() && chaseTimer > 0 && lion.distanceToSqr(target) < 256.0;
        }

        @Override
        public void stop() {
            chaseTimer = 0;
            rePathDelay = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            chaseTimer--;
            lion.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--rePathDelay <= 0) {
                rePathDelay = 10;
                lion.getNavigation().moveTo(target, speed);
            }
            if (target.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(target, 16, 7, lion.position());
                if (away != null) {
                    target.getNavigation().moveTo(away.x, away.y, away.z, 2.0);
                }
            }
        }
    }

    /** LOTREntityDeer: random sex (only stags have antlers), mates with the other sex. */
    public static class Deer extends Animal {
        private static final EntityDataAccessor<Boolean> DATA_MALE = SynchedEntityData.defineId(Deer.class, EntityDataSerializers.BOOLEAN);

        public Deer(EntityType<? extends Deer> type, Level level) {
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.8));
            goalSelector.addGoal(2, new BreedGoal(this, 1.0));
            goalSelector.addGoal(3, new TemptGoal(this, 1.2, s -> s.is(Items.WHEAT), false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.4));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.4));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_MALE, false);
        }

        public boolean isMale() {
            return entityData.get(DATA_MALE);
        }

        @Override
        public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
            entityData.set(DATA_MALE, random.nextBoolean());
            return super.finalizeSpawn(level, difficulty, reason, data);
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return stack.is(Items.WHEAT);
        }

        @Override
        public boolean canMate(Animal other) { // LOTREntityAnimalMF.canMateWith
            return other != this && other.getType() == getType() && isInLove() && other.isInLove() && ((Deer) other).isMale() != isMale();
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob mate) {
            Deer fawn = (Deer) getType().create(level, EntitySpawnReason.BREEDING);
            if (fawn != null) {
                fawn.entityData.set(DATA_MALE, random.nextBoolean());
            }
            return fawn;
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            output.putBoolean("DeerMale", isMale());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            entityData.set(DATA_MALE, input.getBooleanOr("DeerMale", false));
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return DEER_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return DEER_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return DEER_DEATH.get();
        }

        @Override
        protected float getSoundVolume() {
            return 0.5F;
        }

        @Override
        public int getAmbientSoundInterval() {
            return 300;
        }
    }

    /** LOTREntityGemsbok / LOTREntityWhiteOryx: deer sounds at a lower pitch. */
    public static class Gemsbok extends Animal {
        private final float pitch;

        public Gemsbok(EntityType<? extends Gemsbok> type, Level level, float pitch) {
            this.pitch = pitch;
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new PanicGoal(this, 1.3));
            goalSelector.addGoal(2, new BreedGoal(this, 1.0));
            goalSelector.addGoal(3, new TemptGoal(this, 1.2, s -> s.is(Items.WHEAT), false));
            goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        }

        @Override
        public boolean isFood(ItemStack stack) {
            return stack.is(Items.WHEAT);
        }

        @Override
        public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob mate) {
            return (AgeableMob) getType().create(level, EntitySpawnReason.BREEDING);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return DEER_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return DEER_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return DEER_DEATH.get();
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * pitch;
        }
    }

    /** LOTREntityDikDik: shy ambient antelope, runs from lions and sometimes from players. */
    public static class DikDik extends PathfinderMob {
        public DikDik(EntityType<? extends DikDik> type, Level level) {
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Lion.class, 12.0F, 1.5, 2.0));
            goalSelector.addGoal(1, new AvoidWithChance<>(this, Player.class, 12.0F, 1.5, 2.0, 0.1F, null));
            goalSelector.addGoal(2, new PanicGoal(this, 2.0));
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.2));
            goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        }

        @Override
        public float getWalkTargetValue(BlockPos pos, LevelReader level) { // old getBlockPathWeight
            return level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) ? 10.0F : level.getPathfindingCostFromLightLevels(pos);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return DEER_SAY.get();
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return DEER_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return DEER_DEATH.get();
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 1.3F;
        }

        @Override
        public int getAmbientSoundInterval() {
            return 300;
        }
    }

    /** LOTREntityRabbit: ambient, flees from attackers and (rarely) players, eats crops when mob griefing is on. */
    public static class Rabbit extends PathfinderMob {
        private static final EntityDataAccessor<Boolean> DATA_EATING = SynchedEntityData.defineId(Rabbit.class, EntityDataSerializers.BOOLEAN);

        public Rabbit(EntityType<? extends Rabbit> type, Level level) {
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, new FleeGoal(this, 2.0));
            goalSelector.addGoal(2, new AvoidWithChance<>(this, Player.class, 4.0F, 1.3, 1.5, 0.05F, RABBIT_FLEE));
            // shortcut: the old rabbit also avoided LOTR NPCs the same way; add when NPCs exist
            goalSelector.addGoal(3, new EatCropsGoal(this, 1.2));
            goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(5, new LookAtPlayerGoal(this, LivingEntity.class, 8.0F, 0.05F));
            goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(DATA_EATING, false);
        }

        public boolean isEating() {
            return entityData.get(DATA_EATING);
        }

        void setEating(boolean eating) {
            entityData.set(DATA_EATING, eating);
        }

        @Override
        public float getWalkTargetValue(BlockPos pos, LevelReader level) {
            return level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) ? 10.0F : level.getPathfindingCostFromLightLevels(pos);
        }

        @Override
        protected @Nullable SoundEvent getAmbientSound() {
            return null;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return RABBIT_HURT.get();
        }

        @Override
        protected SoundEvent getDeathSound() {
            return RABBIT_DEATH.get();
        }

        @Override
        protected int getBaseExperienceReward(ServerLevel level) {
            return 1 + random.nextInt(2);
        }
    }

    /** LOTREntityAIRabbitEatCrops: walk to a crop within 16 blocks and eat it (3 seconds, then the crop is gone). */
    static class EatCropsGoal extends Goal {
        private final Rabbit rabbit;
        private final double speed;
        private BlockPos crop = BlockPos.ZERO;
        private int pathingTick;
        private int eatingTick;
        private int rePathDelay;

        EatCropsGoal(Rabbit rabbit, double speed) {
            this.rabbit = rabbit;
            this.speed = speed;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        // shortcut: crops near LOTR farmhand NPCs were safe; add the check when NPCs exist
        private boolean canEat(BlockPos pos) {
            return rabbit.level().getBlockState(pos).getBlock() instanceof CropBlock;
        }

        private boolean griefing() {
            return EventHooks.canEntityGrief((ServerLevel) rabbit.level(), rabbit);
        }

        @Override
        public boolean canUse() {
            if (!griefing() || rabbit.getRandom().nextInt(20) != 0) {
                return false;
            }
            RandomSource r = rabbit.getRandom();
            for (int l = 0; l < 32; l++) {
                BlockPos pos = BlockPos.containing(rabbit.getX(), rabbit.getBoundingBox().minY, rabbit.getZ())
                        .offset(Mth.nextInt(r, -16, 16), Mth.nextInt(r, -8, 8), Mth.nextInt(r, -16, 16));
                if (canEat(pos)) {
                    crop = pos;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return griefing() && pathingTick < 200 && eatingTick < 60 && canEat(crop);
        }

        @Override
        public void stop() {
            pathingTick = 0;
            eatingTick = 0;
            rePathDelay = 0;
            rabbit.setEating(false);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Vec3 target = Vec3.atBottomCenterOf(crop);
            if (rabbit.distanceToSqr(target) > 1.0) {
                rabbit.setEating(false);
                rabbit.getLookControl().setLookAt(target.x, target.y - 0.5, target.z, 10.0F, rabbit.getMaxHeadXRot());
                if (--rePathDelay <= 0) {
                    rePathDelay = 10;
                    rabbit.getNavigation().moveTo(target.x, target.y, target.z, speed);
                }
                pathingTick++;
            } else {
                rabbit.setEating(true);
                eatingTick++;
                if (eatingTick % 6 == 0) {
                    rabbit.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, (rabbit.getRandom().nextFloat() - rabbit.getRandom().nextFloat()) * 0.2F + 1.0F);
                }
                if (eatingTick >= 60) {
                    rabbit.level().removeBlock(crop, false);
                }
            }
        }
    }

    /** LOTREntityAIFlee: for 3-5 seconds, run to random spots away from where the attacker stood. */
    static class FleeGoal extends Goal {
        private final PathfinderMob mob;
        private final double speed;
        private Vec3 from = Vec3.ZERO;
        private int timer;
        private boolean firstPath;

        FleeGoal(PathfinderMob mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity attacker = mob.getLastHurtByMob();
            if (attacker == null) {
                return false;
            }
            from = attacker.position();
            return true;
        }

        @Override
        public void start() {
            timer = 60 + mob.getRandom().nextInt(50);
        }

        @Override
        public boolean canContinueToUse() {
            return timer > 0;
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            timer = 0;
            firstPath = false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            timer--;
            if (!firstPath || mob.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, from);
                if (away != null && mob.getNavigation().moveTo(away.x, away.y, away.z, speed)) {
                    mob.setLastHurtByMob(null);
                    firstPath = true;
                }
            }
        }
    }

    /** LOTREntityAIAvoidWithChance: avoid only on a random fraction of checks, with an optional startle sound. */
    static class AvoidWithChance<T extends LivingEntity> extends AvoidEntityGoal<T> {
        private final float chance;
        private final @Nullable Supplier<SoundEvent> sound;

        AvoidWithChance(PathfinderMob mob, Class<T> avoid, float dist, double walk, double sprint, float chance, @Nullable Supplier<SoundEvent> sound) {
            super(mob, avoid, dist, walk, sprint);
            this.chance = chance;
            this.sound = sound;
        }

        @Override
        public boolean canUse() {
            return mob.getRandom().nextFloat() < chance && super.canUse();
        }

        @Override
        public void start() {
            super.start();
            if (sound != null) {
                mob.playSound(sound.get(), 0.5F, (mob.getRandom().nextFloat() - mob.getRandom().nextFloat()) * 0.2F + 1.0F);
            }
        }
    }
}
