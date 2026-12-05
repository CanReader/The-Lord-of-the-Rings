package lotr;

import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Placeable foods, plates, drink vessels, potted LOTR flowers and the decorative stand-ins for blocks whose
 * block entity / renderer is not ported yet (b7_functional). Missing mechanics per block: porting/coverage/b7_functional.tsv.
 */
@Mod(LOTR.MODID)
public class LOTRFunctionalDecor {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    private static final VoxelShape CUBE = Shapes.block();
    private static final VoxelShape FIRE_JAR = Block.box(2, 0, 2, 14, 16, 14);

    static {
        // LOTRBlockPlaceableFood(halfWidth, height) in pixels; default food stats 2 / 0.1
        for (String n : new String[] {"apple_crumble", "cherry_pie", "banana_cake", "berry_pie", "lemon_cake"}) {
            food(n, 7, 8, 2, 0.1f);
        }
        food("dalish_pastry", 5, 6, 2, 0.1f);
        food("marzipan_block", 7, 6, 3, 0.3f);

        ITEMS.registerSimpleBlockItem("hearth", BLOCKS.registerSimpleBlock("hearth",
                p -> p.strength(1f, 8f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
        ITEMS.registerSimpleBlockItem("kebab_block", BLOCKS.registerSimpleBlock("kebab_block", p -> p.strength(0.5f).sound(SoundType.WOOD)));
        ITEMS.registerSimpleItem("kebab", p -> p.food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).build()));
        ITEMS.registerSimpleItem("shish_kebab", p -> p.food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).build()));

        // LOTRBlockPlate: hardness 0, 12x2x12
        VoxelShape plate = Block.box(2, 0, 2, 14, 2, 14);
        deco("fine_plate", plate, true, p -> p.instabreak().sound(SoundType.STONE));
        deco("wooden_plate", plate, true, p -> p.instabreak().sound(SoundType.WOOD));
        deco("stoneware_plate", plate, true, p -> p.instabreak().sound(SoundType.STONE));

        // LOTRBlockMug(width, height) * 0.75; no item: placed by the LOTRFoodDrink vessel items, so the ids match those items
        vessel("mug", 3, 8, SoundType.WOOD);
        vessel("ceramic_mug", 3, 8, SoundType.STONE);
        vessel("goblet_gold", 2.5, 9, SoundType.METAL);
        vessel("goblet_silver", 2.5, 9, SoundType.METAL);
        vessel("goblet_copper", 2.5, 9, SoundType.METAL);
        vessel("goblet_wood", 2.5, 9, SoundType.WOOD);
        vessel("skull_cup", 4, 10, SoundType.STONE);
        vessel("wine_glass", 2.5, 10, SoundType.GLASS);
        vessel("glass_bottle", 3, 10, SoundType.GLASS);
        vessel("ale_horn", 5, 12, SoundType.STONE);
        vessel("ale_horn_gold", 5, 12, SoundType.STONE);

        // Stand-ins: old bounds and hardness only
        deco("beacon_of_gondor", Block.box(0, 0, 0, 16, 13, 16), true, p -> p.strength(0f, 5f).sound(SoundType.WOOD).ignitedByLava());
        deco("weapon_rack", Block.box(0, 0, 3.2, 16, 14.4, 12.8), true, p -> p.strength(0.5f, 1f).sound(SoundType.WOOD));
        deco("ent_jar", Block.box(4, 0, 4, 12, 14, 12), true, p -> p.strength(1f).sound(SoundType.GLASS));
        deco("butterfly_jar", Block.box(3, 0, 3, 13, 12, 13), true, p -> p.instabreak().sound(SoundType.GLASS));
        for (String n : new String[] {"troll_totem_head", "troll_totem_body", "troll_totem_base"}) {
            deco(n, CUBE, true, p -> p.strength(5f, 20f).sound(SoundType.STONE).requiresCorrectToolForDrops());
        }
        for (String n : new String[] {"bronze_bird_cage", "iron_bird_cage", "silver_bird_cage", "golden_bird_cage"}) {
            deco(n, CUBE, true, p -> p.strength(0.5f).sound(SoundType.METAL));
        }
        deco("wooden_bird_cage", CUBE, true, p -> p.strength(0.5f).sound(SoundType.WOOD));
        for (String n : new String[] {"carved_sign", "carved_ithildin_sign"}) {
            deco(n, Block.box(0, 0, 14, 16, 16, 16), false, p -> p.strength(0.5f).sound(SoundType.STONE).noCollision());
        }
        deco("kebab_stand", CUBE, true, p -> p.strength(0f, 1f).sound(SoundType.WOOD));
        deco("sandstone_kebab_stand", CUBE, true, p -> p.strength(0f, 1f).sound(SoundType.WOOD));
        for (String n : new String[] {"taurethrim_dart_trap", "golden_taurethrim_dart_trap", "obsidian_taurethrim_dart_trap",
                "unsmeltery", "millstone"}) {
            deco(n, CUBE, true, p -> p.strength(4f).sound(SoundType.STONE).requiresCorrectToolForDrops());
        }
        deco("table_of_command", CUBE, true, p -> p.strength(2.5f).sound(SoundType.METAL).requiresCorrectToolForDrops());
        // LOTRBlockUtumnoReturnPortalBase at 0 sacrifices: unbreakable 1px plate, no item
        deco("utumno_return_portal_base", Block.box(0, 0, 0, 16, 1, 16), false,
                p -> p.strength(-1f, 3600000f).sound(SoundType.STONE).noLootTable().pushReaction(PushReaction.IMMOVEABLE));

        // LOTRBlockRhunFireJar is a falling block (12x16x12)
        var fireJar = BLOCKS.registerBlock("khamuls_fire", p -> new FallingBlock(p) {
            @Override
            public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) {
                return 0x8B6B3E;
            }

            @Override
            protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return FIRE_JAR;
            }
        }, p -> p.strength(0.5f).sound(SoundType.STONE).noOcclusion());
        ITEMS.registerSimpleBlockItem("khamuls_fire", fireJar);

        // LOTRBlockFlowerPot held any LOTRBlockFlower; 26.3 uses one FlowerPotBlock per plant (registered flowers only)
        for (String n : new String[] {"simbelmyne", "shire_heather", "athelas", "niphredil", "elanor", "morgul_flower",
                "red_sand_gem", "yellow_sand_gem", "harad_daisy", "southbells", "blue_chrysanthemum", "orange_chrysanthemum",
                "pink_chrysanthemum", "yellow_chrysanthemum", "white_chrysanthemum"}) {
            DeferredBlock<Block> plant = DeferredBlock.createBlock(Identifier.fromNamespaceAndPath(LOTR.MODID, n));
            BLOCKS.registerBlock("potted_" + n, p -> new FlowerPotBlock(() -> (FlowerPotBlock) Blocks.FLOWER_POT, plant, p),
                    p -> p.instabreak().noOcclusion().pushReaction(PushReaction.POPPED));
        }
    }

    public LOTRFunctionalDecor(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void food(String name, int halfWidth, int height, int nutrition, float saturation) {
        var b = BLOCKS.registerBlock(name, p -> new PlaceableFood(halfWidth, height, nutrition, saturation, p),
                p -> p.strength(0.5f).sound(SoundType.WOOL).pushReaction(PushReaction.POPPED));
        ITEMS.registerSimpleBlockItem(name, b, p -> p.stacksTo(1));
    }

    private static void vessel(String name, double width, double height, SoundType sound) {
        double half = width * 0.75;
        deco(name, Block.box(8 - half, 0, 8 - half, 8 + half, height * 0.75, 8 + half), false, p -> p.instabreak().sound(sound));
    }

    private static void deco(String name, VoxelShape north, boolean withItem, UnaryOperator<Properties> props) {
        var b = BLOCKS.registerBlock(name, p -> new Deco(north, p), p -> props.apply(p).noOcclusion());
        if (withItem) {
            ITEMS.registerSimpleBlockItem(name, b);
        }
    }

    /** Decorative stand-in: fixed shape (given facing north), turned to face the player when placed. */
    static class Deco extends HorizontalDirectionalBlock {
        private final Map<Direction, VoxelShape> shapes;

        Deco(VoxelShape north, Properties p) {
            super(p);
            shapes = Shapes.rotateHorizontal(north);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shapes.get(state.getValue(FACING));
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }
    }

    /** LOTRBlockPlaceableFood: 6 slices (old MAX_EATS), each restoring the old food stats; needs a solid block below. */
    static class PlaceableFood extends Block {
        static final IntegerProperty BITES = IntegerProperty.create("bites", 0, 5);
        private final VoxelShape[] shapes = new VoxelShape[6];
        private final int nutrition;
        private final float saturation;

        PlaceableFood(int halfWidth, int height, int nutrition, float saturation, Properties p) {
            super(p);
            this.nutrition = nutrition;
            this.saturation = saturation;
            for (int i = 0; i < 6; i++) {
                shapes[i] = Block.box(8 - halfWidth + 2 * halfWidth * i / 6.0, 0, 8 - halfWidth, 8 + halfWidth, height, 8 + halfWidth);
            }
            registerDefaultState(stateDefinition.any().setValue(BITES, 0));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shapes[state.getValue(BITES)];
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
            if (!player.canEat(false)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                player.getFoodData().eat(nutrition, saturation);
                level.playSound(null, pos, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5f, level.getRandom().nextFloat() * 0.1f + 0.9f);
                int bites = state.getValue(BITES);
                if (bites < 5) {
                    level.setBlockAndUpdate(pos, state.setValue(BITES, bites + 1));
                } else {
                    level.removeBlock(pos, false);
                }
                level.gameEvent(player, GameEvent.EAT, pos);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return direction == Direction.DOWN && !state.canSurvive(level, pos)
                    ? Blocks.AIR.defaultBlockState()
                    : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isSolid();
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BITES);
        }
    }
}
