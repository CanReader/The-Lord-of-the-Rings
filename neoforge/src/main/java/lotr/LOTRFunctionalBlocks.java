package lotr;

import java.util.ArrayList;
import java.util.List;
import lotr.LOTRFactions.Faction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Machines, storage and beds (b7_functional) on vanilla behaviour, without custom block entities, menus or renderers:
 * faction tables open a vanilla 3x3 grid limited to their faction recipes (LOTRFactionCrafting) behind the optional alignment check, forges/oven reuse the
 * vanilla furnace/smoker block entity, chests/barrel the vanilla chest/barrel one (registered as extra valid blocks below). What is missing per block: porting/coverage/b7_functional.tsv.
 */
@Mod(LOTR.MODID)
public class LOTRFunctionalBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    private static final List<DeferredBlock<?>> FURNACES = new ArrayList<>(), SMOKERS = new ArrayList<>(),
            CHESTS = new ArrayList<>(), BARRELS = new ArrayList<>(), SPAWNERS = new ArrayList<>();
    private static final VoxelShape BARREL_SHAPE = Block.box(2, 0, 2, 14, 13, 14);
    private static final VoxelShape PORTAL_SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    static {
        // LOTRBlockCraftingTable: hardness 2.5; Material.rock tables need a pickaxe
        for (String n : new String[] {"morgul", "dwarven", "uruk", "gondorian", "dunlending", "angmar", "haradric",
                "blue_mountains", "dol_guldur", "gundabad", "half_troll", "dol_amroth", "morwaith", "dorwinion", "rhunic",
                "umbaric", "gulfen"}) {
            item(BLOCKS.registerBlock(n + "_crafting_table", p -> new FactionTable(tableFaction(n), p),
                    p -> p.strength(2.5f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
        }
        for (String n : new String[] {"galadhrim", "wood_elven", "rohirric", "lindon", "ranger", "taurethrim", "dalish",
                "hobbit", "rivendell", "bree_land"}) {
            item(BLOCKS.registerBlock(n + "_crafting_table", p -> new FactionTable(tableFaction(n), p), p -> p.strength(2.5f).sound(SoundType.WOOD).ignitedByLava()));
        }

        // LOTRBlockForgeBase: hardness 4, light 13 while active; block entity, menu and recipes in LOTRForges
        for (String n : new String[] {"dwarven_forge", "orc_forge", "elven_forge", "alloy_forge"}) {
            item(BLOCKS.registerBlock(n, p -> new LOTRForges.MachineBlock(LOTRForges.Kind.FORGE, p), p -> furnace(p, 4f)));
        }
        item(BLOCKS.registerBlock("hobbit_oven", p -> new LOTRForges.MachineBlock(LOTRForges.Kind.OVEN, p), p -> furnace(p, 3.5f)));
        item(BLOCKS.registerBlock("unsmeltery", p -> new LOTRForges.MachineBlock(LOTRForges.Kind.UNSMELTERY, p), p -> furnace(p, 4f).noOcclusion()));

        // LOTRBlockChest: hardness 3 (stone) / 2.5 (wood) / 0.5 (basket)
        CHESTS.add(item(BLOCKS.registerBlock("stone_chest", LOTRFunctionalBlocks::chest, p -> p.strength(3f).sound(SoundType.STONE).requiresCorrectToolForDrops())));
        CHESTS.add(item(BLOCKS.registerBlock("ancient_haradric_chest", LOTRFunctionalBlocks::chest, p -> p.strength(3f).sound(SoundType.STONE).requiresCorrectToolForDrops())));
        CHESTS.add(item(BLOCKS.registerBlock("lebethron_casket", LOTRFunctionalBlocks::chest, p -> p.strength(2.5f).sound(SoundType.WOOD).ignitedByLava())));
        CHESTS.add(item(BLOCKS.registerBlock("mallorn_box", LOTRFunctionalBlocks::chest, p -> p.strength(2.5f).sound(SoundType.WOOD).ignitedByLava())));
        CHESTS.add(item(BLOCKS.registerBlock("reed_basket", LOTRFunctionalBlocks::chest, p -> p.strength(0.5f).sound(SoundType.WOOL).ignitedByLava())));
        // LOTRBlockSpawnerChest: worldgen-only (no item), drops its base chest via loot table
        CHESTS.add(BLOCKS.registerBlock("spawner_chest", LOTRFunctionalBlocks::chest, p -> p.strength(2.5f).sound(SoundType.WOOD).ignitedByLava()));
        CHESTS.add(BLOCKS.registerBlock("stone_spawner_chest", LOTRFunctionalBlocks::chest, p -> p.strength(3f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
        CHESTS.add(BLOCKS.registerBlock("ancient_haradric_spawner_chest", LOTRFunctionalBlocks::chest, p -> p.strength(3f).sound(SoundType.STONE).requiresCorrectToolForDrops()));

        // LOTRBlockBarrel: hardness 3, resistance 5
        BARRELS.add(item(BLOCKS.registerBlock("barrel", p -> new BarrelBlock(p) {
            @Override
            public BlockState getStateForPlacement(BlockPlaceContext context) {
                return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); // old barrels only turn sideways
            }

            @Override
            protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return BARREL_SHAPE;
            }
        }, p -> p.strength(3f, 5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava())));

        // LOTRBlockBed: hardness 0.2; 26.3 beds are block models, so the old textures are kept
        bed("galadhrim_bed", DyeColor.WHITE);
        bed("wood_elven_bed", DyeColor.GREEN);
        bed("dwarven_bed", DyeColor.BLUE);
        bed("orc_bed", DyeColor.BLACK);
        bed("lion_fur_bed", DyeColor.YELLOW);
        bed("high_elven_bed", DyeColor.LIGHT_BLUE);
        bed("straw_bed", DyeColor.YELLOW);
        bed("fur_bed", DyeColor.BROWN);

        SPAWNERS.add(item(BLOCKS.registerBlock("mob_spawner", SpawnerBlock::new,
                p -> p.strength(5f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion())));

        // LOTRBlockOrcBomb metadata: strength 0-2, +8 = fire
        String[] strengths = {"", "double_strength_", "triple_strength_"};
        for (int fire = 0; fire <= 1; fire++) {
            for (int s = 0; s <= 2; s++) {
                int strength = s;
                boolean isFire = fire == 1;
                item(BLOCKS.registerBlock(strengths[s] + (isFire ? "fire_" : "") + "orc_bomb", p -> new OrcBomb(strength, isFire, p),
                        p -> p.strength(3f, 0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
            }
        }

        // Portals: unbreakable, no item, no teleporting (see coverage)
        portal("elven_portal", 13, PORTAL_SHAPE);
        portal("morgul_portal", 13, PORTAL_SHAPE);
        portal("utumno_portal", 0, Block.box(0, 0, 0, 16, 16, 16));
        portal("utumno_return_portal", 15, Block.box(0, 0, 0, 16, 16, 16));

        BLOCKS.registerBlock("rhun_fire", p -> new FireBlock(p) {}, p -> p.replaceable().noCollision().instabreak()
                .lightLevel(s -> 15).sound(SoundType.WOOL).pushReaction(PushReaction.POPPED));
    }

    public LOTRFunctionalBlocks(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, e -> {
            e.modify(BlockEntityTypes.FURNACE, blocks(FURNACES));
            e.modify(BlockEntityTypes.SMOKER, blocks(SMOKERS));
            e.modify(BlockEntityTypes.CHEST, blocks(CHESTS));
            e.modify(BlockEntityTypes.BARREL, blocks(BARRELS));
            e.modify(BlockEntityTypes.MOB_SPAWNER, blocks(SPAWNERS));
        });
    }

    private static Block[] blocks(List<DeferredBlock<?>> list) {
        return list.stream().map(DeferredBlock::get).toArray(Block[]::new);
    }

    private static <B extends Block> DeferredBlock<B> item(DeferredBlock<B> block) {
        ITEMS.registerSimpleBlockItem(block.getId().getPath(), block);
        return block;
    }

    /** The faction each LOTRBlock*Table subclass passed to LOTRBlockCraftingTable. */
    private static Faction tableFaction(String table) {
        return switch (table) {
            case "morgul" -> Faction.MORDOR;
            case "dwarven" -> Faction.DURINS_FOLK;
            case "uruk" -> Faction.ISENGARD;
            case "gondorian", "dol_amroth" -> Faction.GONDOR;
            case "dunlending" -> Faction.DUNLAND;
            case "angmar" -> Faction.ANGMAR;
            case "haradric", "umbaric", "gulfen" -> Faction.NEAR_HARAD;
            case "blue_mountains" -> Faction.BLUE_MOUNTAINS;
            case "dol_guldur" -> Faction.DOL_GULDUR;
            case "gundabad" -> Faction.GUNDABAD;
            case "half_troll" -> Faction.HALF_TROLL;
            case "morwaith" -> Faction.MORWAITH;
            case "dorwinion" -> Faction.DORWINION;
            case "rhunic" -> Faction.RHUDEL;
            case "galadhrim" -> Faction.LOTHLORIEN;
            case "wood_elven" -> Faction.WOOD_ELF;
            case "rohirric" -> Faction.ROHAN;
            case "lindon", "rivendell" -> Faction.HIGH_ELF;
            case "ranger" -> Faction.RANGER_NORTH;
            case "taurethrim" -> Faction.TAURETHRIM;
            case "dalish" -> Faction.DALE;
            case "hobbit" -> Faction.HOBBIT;
            case "bree_land" -> Faction.BREE;
            default -> throw new IllegalArgumentException("No faction for table " + table);
        };
    }

    private static Properties furnace(Properties p, float hardness) {
        return p.strength(hardness).sound(SoundType.STONE).requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 13 : 0);
    }

    private static ChestBlock chest(Properties p) {
        return new ChestBlock(() -> BlockEntityTypes.CHEST, SoundEvents.CHEST_OPEN, SoundEvents.CHEST_CLOSE, p);
    }

    private static void bed(String name, DyeColor color) {
        var bed = BLOCKS.registerBlock(name, p -> new BedBlock(color, p),
                p -> p.strength(0.2f).sound(SoundType.WOOD).noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED));
        ITEMS.registerSimpleBlockItem(name, bed, p -> p.stacksTo(1));
    }

    private static void portal(String name, int light, VoxelShape shape) {
        BLOCKS.registerBlock(name, p -> new Block(p) {
            @Override
            protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return shape;
            }
        }, p -> p.strength(-1f, 3600000f).noCollision().noOcclusion().noLootTable().lightLevel(s -> light)
                .sound(SoundType.GLASS).pushReaction(PushReaction.IMMOVEABLE));
    }

    /**
     * Faction table: 3x3 grid that crafts only the lotr:faction_crafting recipes naming this block (LOTRFactionCrafting).
     * Opens only with alignment >= +1 towards its faction when LOTRFactions.TABLES_NEED_ALIGNMENT is on.
     */
    static class FactionTable extends CraftingTableBlock {
        private final Faction faction;

        FactionTable(Faction faction, Properties p) {
            super(p);
            this.faction = faction;
        }

        /** LOTRBlockCraftingTable.onBlockActivated: both sides check, so the client puffs its own smoke. */
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
            if (!LOTRFactions.TABLES_NEED_ALIGNMENT.getAsBoolean() || LOTRFactions.getAlignment(player, faction) >= LOTRFactions.USE_TABLE) {
                return super.useWithoutItem(state, level, pos, player, hitResult);
            }
            for (int i = 0; i < 8; i++) {
                level.addParticle(ParticleTypes.SMOKE, pos.getX() + level.getRandom().nextFloat(), pos.getY() + 1.0, pos.getZ() + level.getRandom().nextFloat(), 0, 0, 0);
            }
            if (!level.isClientSide()) {
                LOTRFactions.notifyAlignmentNotHighEnough(player, LOTRFactions.USE_TABLE, faction);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
            return new SimpleMenuProvider((id, inventory, player) ->
                    new LOTRFactionCrafting.Menu(id, inventory, ContainerLevelAccess.create(level, pos), this), getName());
        }
    }

    /** LOTRBlockOrcBomb + LOTREntityOrcBomb numbers: power (strength+1)*4, fire variants, fuse 40+20*strength. */
    static class OrcBomb extends TntBlock {
        private final int strength;
        private final boolean fire;

        OrcBomb(int strength, boolean fire, Properties p) {
            super(p);
            this.strength = strength;
            this.fire = fire;
        }

        @Override
        public boolean onCaughtFire(BlockState state, Level level, BlockPos pos, @Nullable Direction face, @Nullable LivingEntity igniter, ItemStack item) {
            if (!(level instanceof ServerLevel server && server.getGameRules().get(GameRules.TNT_EXPLODES))) {
                return false;
            }
            prime(level, pos, igniter, 40 + 20 * strength);
            return true;
        }

        @Override
        public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
            if (level.getGameRules().get(GameRules.TNT_EXPLODES)) {
                prime(level, pos, explosion.getIndirectSourceEntity(), PrimedTnt.getRandomShortFuse(40 + 20 * strength, level.getRandom()));
            }
        }

        private void prime(Level level, BlockPos pos, @Nullable LivingEntity owner, int fuse) {
            float power = (strength + 1) * 4f;
            boolean withFire = fire;
            // shortcut: reuses vanilla PrimedTnt; after a save/reload it is a plain PrimedTnt (power kept, fire flag lost)
            PrimedTnt bomb = new PrimedTnt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, owner) {
                @Override
                protected void explode() {
                    level().explode(this, getX(), getY(0.0625), getZ(), power, withFire, Level.ExplosionInteraction.TNT);
                }

                @Override
                protected void addAdditionalSaveData(ValueOutput output) {
                    super.addAdditionalSaveData(output);
                    output.putFloat("explosion_power", power);
                }
            };
            bomb.setFuse(fuse);
            bomb.setBlockState(defaultBlockState());
            level.addFreshEntity(bomb);
            level.playSound(null, bomb.getX(), bomb.getY(), bomb.getZ(), SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1f, 1f);
        }
    }
}
