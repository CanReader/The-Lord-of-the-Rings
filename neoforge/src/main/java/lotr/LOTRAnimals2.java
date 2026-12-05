package lotr;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import lotr.LOTRAnimals2Entities.Bird;
import lotr.LOTRAnimals2Entities.Butterfly;
import lotr.LOTRAnimals2Entities.Crebain;
import lotr.LOTRAnimals2Entities.Crocodile;
import lotr.LOTRAnimals2Entities.DesertScorpion;
import lotr.LOTRAnimals2Entities.Fish;
import lotr.LOTRAnimals2Entities.Flamingo;
import lotr.LOTRAnimals2Entities.Gorcrow;
import lotr.LOTRAnimals2Entities.JungleScorpion;
import lotr.LOTRAnimals2Entities.Midges;
import lotr.LOTRAnimals2Entities.Scorpion;
import lotr.LOTRAnimals2Entities.Seagull;
import lotr.LOTRAnimals2Entities.Swan;
import lotr.LOTRAnimals2Entities.Termite;
import lotr.LOTRAnimals2Entities.ThrownTermite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 1.7.10 small, flying, water and ambient animals: entity types, attributes, spawn placement rules (the per-biome spawn
 * lists are in data/lotr/worldgen/biome/*.json), spawn eggs, sounds, the throwable termite and the infested termite mound.
 * Entity logic is in {@link LOTRAnimals2Entities}, rendering in LOTRAnimals2Client / LOTRAnimals2Models.
 */
@Mod(LOTR.MODID)
public class LOTRAnimals2 {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, LOTR.MODID);
    static final List<DeferredItem<SpawnEggItem>> EGGS = new ArrayList<>();

    // old sounds.json event names
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRD_SAY = sound("bird.say");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRD_HURT = sound("bird.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRD_CROW_SAY = sound("bird.crow.say");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRD_CROW_HURT = sound("bird.crow.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRD_SEAGULL_SAY = sound("bird.seagull.say");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRD_SEAGULL_HURT = sound("bird.seagull.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROCODILE_SAY = sound("crocodile.say");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROCODILE_DEATH = sound("crocodile.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROCODILE_SNAP = sound("crocodile.snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_SAY = sound("flamingo.say");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_HURT = sound("flamingo.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAMINGO_DEATH = sound("flamingo.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MIDGES_SWARM = sound("midges.swarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWAN_HISS = sound("swan.hiss");

    // sizes from the old setSize, categories from the old LOTRAmbientCreature / EntityWaterMob / EntityAnimal / EntityMob
    // shortcut: the old LOTRAmbient category had its own cap of 45 (vanilla AMBIENT, shared with bats, has 15) and fish shared the
    // water creature cap of 5 (WATER_AMBIENT has 20); caps are global in 26.3, add a custom MobCategory if the density matters
    public static final DeferredHolder<EntityType<?>, EntityType<Bird>> BIRD = mob("bird", Bird::new, MobCategory.AMBIENT, 0.5F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<Crebain>> CREBAIN = mob("crebain", Crebain::new, MobCategory.AMBIENT, 0.9F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<Gorcrow>> GORCROW = mob("gorcrow", Gorcrow::new, MobCategory.AMBIENT, 0.7F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<Seagull>> SEAGULL = mob("seagull", Seagull::new, MobCategory.AMBIENT, 0.7F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<Butterfly>> BUTTERFLY = mob("butterfly", Butterfly::new, MobCategory.AMBIENT, 0.5F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<Midges>> MIDGES = mob("midges", Midges::new, MobCategory.AMBIENT, 2.0F, 2.0F);
    public static final DeferredHolder<EntityType<?>, EntityType<Swan>> SWAN = mob("swan", Swan::new, MobCategory.AMBIENT, 0.5F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<Fish>> FISH = mob("fish", Fish::new, MobCategory.WATER_AMBIENT, 0.5F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<Flamingo>> FLAMINGO = mob("flamingo", Flamingo::new, MobCategory.CREATURE, 0.6F, 1.8F);
    public static final DeferredHolder<EntityType<?>, EntityType<Crocodile>> CROCODILE = mob("crocodile", Crocodile::new, MobCategory.MONSTER, 2.1F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<JungleScorpion>> JUNGLE_SCORPION = mob("jungle_scorpion", JungleScorpion::new, MobCategory.MONSTER, 1.2F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<DesertScorpion>> DESERT_SCORPION = mob("desert_scorpion", DesertScorpion::new, MobCategory.MONSTER, 1.2F, 0.9F, b -> b.fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<Termite>> TERMITE = mob("termite", Termite::new, MobCategory.MONSTER, 0.4F, 0.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownTermite>> THROWN_TERMITE = ENTITIES.registerEntityType("thrown_termite",
            ThrownTermite::new, MobCategory.MISC, b -> b.sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));

    static final Identifier INFESTED_TERMITE_MOUND = id("infested_termite_mound");

    public LOTRAnimals2(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, LOTRAnimals2::onAttributes);
        modBus.addListener(RegisterSpawnPlacementsEvent.class, LOTRAnimals2::onSpawnPlacements);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() ->
                DispenserBlock.registerProjectileBehavior(BuiltInRegistries.ITEM.getValue(id("termite")))));
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey().equals(CreativeModeTabs.SPAWN_EGGS)) {
                EGGS.forEach(egg -> e.accept(egg.get()));
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BreakBlockEvent.class, LOTRAnimals2::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ExplosionEvent.Detonate.class, LOTRAnimals2::onExplosion);
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    private static <E extends Mob> DeferredHolder<EntityType<?>, EntityType<E>> mob(String name, EntityType.EntityFactory<E> factory, MobCategory category,
            float width, float height) {
        return mob(name, factory, category, width, height, UnaryOperator.identity());
    }

    /** Also registers lotr:&lt;name&gt;_spawn_egg, the 26.3 way: a plain SpawnEggItem whose ENTITY_DATA component names the type (entity types register before items). */
    private static <E extends Mob> DeferredHolder<EntityType<?>, EntityType<E>> mob(String name, EntityType.EntityFactory<E> factory, MobCategory category,
            float width, float height, UnaryOperator<EntityType.Builder<E>> extra) {
        DeferredHolder<EntityType<?>, EntityType<E>> type = ENTITIES.registerEntityType(name, factory, category, b -> extra.apply(b.sized(width, height)));
        EGGS.add(ITEMS.registerItem(name + "_spawn_egg", SpawnEggItem::new, p -> p.spawnEgg(type.get())));
        return type;
    }

    static void onAttributes(EntityAttributeCreationEvent e) {
        e.put(BIRD.get(), Bird.createAttributes(4.0).build());
        e.put(CREBAIN.get(), Bird.createAttributes(10.0).build());
        e.put(GORCROW.get(), Bird.createAttributes(8.0).build());
        e.put(SEAGULL.get(), Bird.createAttributes(4.0).build());
        e.put(BUTTERFLY.get(), Butterfly.createAttributes().build());
        e.put(MIDGES.get(), Midges.createAttributes().build());
        e.put(SWAN.get(), Swan.createAttributes().build());
        e.put(FISH.get(), Fish.createAttributes().build());
        e.put(FLAMINGO.get(), Flamingo.createAttributes().build());
        e.put(CROCODILE.get(), Crocodile.createAttributes().build());
        e.put(JUNGLE_SCORPION.get(), Scorpion.createAttributes().build());
        e.put(DESERT_SCORPION.get(), Scorpion.createAttributes().build());
        e.put(TERMITE.get(), Termite.createAttributes().build());
    }

    /** Placement rules; the biomes they spawn in are the natural_mob_spawns attribute of data/lotr/worldgen/biome/*.json. */
    static void onSpawnPlacements(RegisterSpawnPlacementsEvent e) {
        var ground = SpawnPlacementTypes.ON_GROUND;
        var heightmap = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        var replace = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        e.register(BIRD.get(), ground, heightmap, Bird::checkBirdSpawnRules, replace);
        e.register(CREBAIN.get(), ground, heightmap, Bird::checkBirdSpawnRules, replace);
        e.register(GORCROW.get(), ground, heightmap, Bird::checkBirdSpawnRules, replace);
        e.register(SEAGULL.get(), ground, heightmap, Seagull::checkSeagullSpawnRules, replace);
        e.register(BUTTERFLY.get(), ground, heightmap, Butterfly::checkButterflySpawnRules, replace);
        e.register(MIDGES.get(), ground, heightmap, Midges::checkMidgesSpawnRules, replace);
        e.register(SWAN.get(), ground, heightmap, Swan::checkSwanSpawnRules, replace);
        e.register(FISH.get(), SpawnPlacementTypes.IN_WATER, heightmap, (type, level, reason, pos, random) -> true, replace);
        e.register(FLAMINGO.get(), ground, heightmap, Animal::checkAnimalSpawnRules, replace);
        e.register(CROCODILE.get(), ground, heightmap, Crocodile::checkCrocodileSpawnRules, replace);
        e.register(JUNGLE_SCORPION.get(), ground, heightmap, JungleScorpion::checkJungleScorpionSpawnRules, replace);
        e.register(DESERT_SCORPION.get(), ground, heightmap, DesertScorpion::checkDesertScorpionSpawnRules, replace);
        e.register(TERMITE.get(), ground, heightmap, Monster::checkMonsterSpawnRules, replace);
    }

    static boolean isInfestedMound(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(INFESTED_TERMITE_MOUND);
    }

    /** LOTRBlockTermite.onBlockDestroyedByPlayer: 50% to release 1-3 termites. */
    static void onBlockBreak(BreakBlockEvent e) {
        if (e.getLevel() instanceof ServerLevel level && isInfestedMound(e.getState()) && level.getRandom().nextBoolean()) {
            int termites = 1 + level.getRandom().nextInt(3);
            for (int l = 0; l < termites; l++) {
                Termite.spawnAt(level, e.getPos());
            }
        }
    }

    /** LOTRBlockTermite.onBlockExploded: 50% to release one termite per exploded infested mound. */
    static void onExplosion(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel level) {
            for (BlockPos pos : e.getAffectedBlocks()) {
                if (isInfestedMound(level.getBlockState(pos)) && level.getRandom().nextBoolean()) {
                    Termite.spawnAt(level, pos);
                }
            }
        }
    }
}
