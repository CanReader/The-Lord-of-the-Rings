package lotr;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** 1.7.10 utility blocks: bars, ladders, ropes, orc chain, torches, chandeliers, buttons, pressure plates, gates, mechanised rails. */
@Mod(LOTR.MODID)
public class LOTRUtilityBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static final DeferredBlock<MechanisedRail> MECHANISED_RAIL_ON;
    static final DeferredBlock<MechanisedRail> MECHANISED_RAIL_OFF;

    static {
        // LOTRBlockBars: hardness 5, resistance 10, metal
        for (String n : new String[] {"orc_steel_bars", "bronze_bars", "gold_bars", "silver_bars", "mithril_bars", "uruk_steel_bars",
                "high_elven_steel_bars", "galadhrim_steel_bars", "wood_elven_steel_bars", "dwarven_steel_bars", "blue_dwarven_steel_bars"}) {
            block(n, IronBarsBlock::new, p -> p.strength(5f, 10f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
        }
        // LOTRBlockWoodBars: hardness 2, resistance 5, wood; LOTRBlockReedBars: hardness 0.5, grass
        for (String n : new String[] {"high_elven_wood_bars", "galadhrim_wood_bars", "wood_elven_wood_bars"}) {
            block(n, IronBarsBlock::new, p -> p.strength(2f, 5f).sound(SoundType.WOOD).noOcclusion());
        }
        block("reed_bars", IronBarsBlock::new, p -> p.strength(0.5f).sound(SoundType.GRASS).noOcclusion());

        // ladder hardness 0.4 (LOTRBlockLadder/LOTRBlockRope); Elven Rope light 0.375 -> 5
        block("mallorn_ladder", LadderBlock::new, p -> ladder(p).sound(SoundType.LADDER));
        block("rope", Rope::new, p -> ladder(p).sound(SoundType.WOOL));
        block("elven_rope", Rope::new, p -> ladder(p).sound(SoundType.WOOL).lightLevel(s -> 5));
        block("orc_chain", ChainBlock::new, p -> p.strength(1f).sound(SoundType.METAL).noOcclusion().forceSolidOn());

        // light = (int) (15 * old light level); the old LOTR particles (elvenGlow, leafRed, morgulPortal) map to the nearest vanilla ones
        torch("silver_mallorn_torch", 13, ParticleTypes.END_ROD);
        torch("blue_mallorn_torch", 13, ParticleTypes.END_ROD);
        torch("golden_mallorn_torch", 13, ParticleTypes.END_ROD);
        torch("green_mallorn_torch", 13, ParticleTypes.END_ROD);
        torch("wood_elven_torch", 14, ParticleTypes.CHERRY_LEAVES);
        torch("high_elven_torch", 13, ParticleTypes.END_ROD);
        torch("morgul_torch", 13, ParticleTypes.GLOW);
        for (String n : new String[] {"orc_torch", "taurethrim_torch"}) {
            var b = BLOCKS.registerBlock(n, DoubleTorch::new, p -> p.noCollision().instabreak().sound(SoundType.WOOD)
                    .lightLevel(s -> s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER ? 14 : 0).pushReaction(PushReaction.POPPED));
            ITEMS.registerItem(n, p -> new DoubleHighBlockItem(b.get(), p), p -> p.useBlockDescriptionPrefix());
        }

        // LOTRBlockChandelier metadata 0-15, light 0.9375 -> 14
        String[] chandeliers = {"bronze", "iron", "silver", "gold", "mithril", "silver_mallorn", "wood_elven", "orc", "dwarven", "uruk",
                "high_elven", "blue_dwarven", "morgul", "blue_mallorn", "golden_mallorn", "green_mallorn"};
        for (String n : chandeliers) {
            SimpleParticleType particle = n.contains("mallorn") || n.equals("high_elven") ? ParticleTypes.END_ROD
                    : n.equals("wood_elven") ? ParticleTypes.CHERRY_LEAVES : n.equals("morgul") ? ParticleTypes.GLOW : ParticleTypes.FLAME;
            block(n + "_chandelier", p -> new Chandelier(particle, p), p -> p.noCollision().instabreak().sound(SoundType.METAL)
                    .lightLevel(s -> 14).noOcclusion().pushReaction(PushReaction.POPPED));
        }

        // LOTRBlockButton(false) = stone button; LOTRBlockPressurePlate(Sensitivity.mobs) = stone plate; hardness 0.5
        for (String r : new String[] {"mordor_rock", "gondor_rock", "rohan_rock", "blue_rock", "red_rock", "chalk"}) {
            block(r + "_button", p -> new ButtonBlock(BlockSetType.STONE, 20, p), p -> p.noCollision().strength(0.5f).pushReaction(PushReaction.POPPED));
            block(r + "_pressure_plate", p -> new PressurePlateBlock(BlockSetType.STONE, p), p -> p.mapColor(MapColor.STONE).forceSolidOn()
                    .instrument(NoteBlockInstrument.BASEDRUM).noCollision().strength(0.5f).pushReaction(PushReaction.POPPED));
        }

        // LOTRBlockGate.createWooden/createMetal/createStone: hardness 4, resistance 5 (wood) or 10
        for (String n : new String[] {"wooden_gate", "wooden_portcullis", "galadhrim_gate", "gondorian_gate", "high_elven_gate", "wood_elven_gate",
                "haradric_gate", "taurethrim_gate", "dol_amroth_gate", "green_hobbit_gate", "blue_hobbit_gate", "red_hobbit_gate",
                "yellow_hobbit_gate", "rohirric_gate", "rhunic_gate"}) {
            gate(n, false, SoundEvents.FENCE_GATE_OPEN, SoundEvents.FENCE_GATE_CLOSE, p -> p.strength(4f, 5f).sound(SoundType.WOOD));
        }
        for (String n : new String[] {"iron_portcullis", "bronze_portcullis", "orc_gate", "uruk_gate", "silver_gate", "golden_gate", "mithril_gate"}) {
            gate(n, false, SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_DOOR_CLOSE,
                    p -> p.strength(4f, 10f).sound(SoundType.METAL).requiresCorrectToolForDrops());
        }
        UnaryOperator<BlockBehaviour.Properties> stone = p -> p.strength(4f, 10f).sound(SoundType.STONE).requiresCorrectToolForDrops();
        gate("dwarven_gate", false, SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_DOOR_CLOSE, stone);
        // LOTRBlockGateDwarven(.setFullBlock): looks like stone and is a full block while closed
        gate("dwarven_door", true, SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_DOOR_CLOSE, stone);
        gate("ithildin_dwarven_door", true, SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_DOOR_CLOSE, stone);

        // LOTRBlockMechanisedRail: hardness 0.7, metal
        MECHANISED_RAIL_ON = block("mechanised_rail_on", p -> new MechanisedRail(true, p), p -> p.noCollision().strength(0.7f).sound(SoundType.METAL));
        MECHANISED_RAIL_OFF = block("mechanised_rail_off", p -> new MechanisedRail(false, p), p -> p.noCollision().strength(0.7f).sound(SoundType.METAL));
    }

    public LOTRUtilityBlocks(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    // Mineable/climbable/button/rail tags are in data/minecraft/tags/
    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> factory,
            UnaryOperator<BlockBehaviour.Properties> props) {
        var b = BLOCKS.registerBlock(name, factory, props);
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }

    private static BlockBehaviour.Properties ladder(BlockBehaviour.Properties p) {
        return p.forceSolidOff().strength(0.4f).noOcclusion().pushReaction(PushReaction.POPPED);
    }

    private static BlockBehaviour.Properties torchProps(BlockBehaviour.Properties p, int light) {
        return p.noCollision().instabreak().lightLevel(s -> light).sound(SoundType.WOOD).pushReaction(PushReaction.POPPED);
    }

    private static void torch(String name, int light, SimpleParticleType particle) {
        var standing = BLOCKS.registerBlock(name, p -> new TorchBlock(particle, p), p -> torchProps(p, light));
        var wall = BLOCKS.registerBlock(name.replace("_torch", "_wall_torch"), p -> new WallTorchBlock(particle, p),
                p -> torchProps(p, light).overrideLootTable(standing.get().getLootTable()).overrideDescription(standing.get().getDescriptionId()));
        ITEMS.registerItem(name, p -> new StandingAndWallBlockItem(standing.get(), wall.get(), Direction.DOWN, p), p -> p.useBlockDescriptionPrefix());
    }

    private static void gate(String name, boolean full, SoundEvent open, SoundEvent close, UnaryOperator<BlockBehaviour.Properties> props) {
        block(name, p -> new Gate(full, open, close, p), props);
    }

    /** LOTRBlockRope: a ladder that can also hang from the rope block above it. */
    static class Rope extends LadderBlock {
        Rope(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.above()).is(this) || super.canSurvive(state, level, pos);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return dir == Direction.UP && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                    : super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
        }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState above = context.getLevel().getBlockState(context.getClickedPos().above());
            return above.is(this) ? above.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER))
                    : super.getStateForPlacement(context);
        }
    }

    /** LOTRBlockDoubleTorch: two blocks tall, only the top half burns. */
    static class DoubleTorch extends DoublePlantBlock {
        private static final VoxelShape LOWER = Block.box(7, 0, 7, 9, 16, 9);
        private static final VoxelShape UPPER = Block.box(7, 0, 7, 9, 8, 9);

        DoubleTorch(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.isFaceSturdy(level, pos, Direction.UP, SupportType.CENTER);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
                level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 0, 0, 0);
                level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 0, 0, 0);
            }
        }
    }

    /** LOTRBlockChandelier: hangs from a fence, wall, chain or solid underside above it. */
    static class Chandelier extends Block {
        private static final VoxelShape SHAPE = Block.box(1, 3, 1, 15, 16, 15);
        private final SimpleParticleType particle;

        Chandelier(SimpleParticleType particle, BlockBehaviour.Properties p) {
            super(p);
            this.particle = particle;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return dir == Direction.UP && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            for (double dx : new double[] {0.13, 0.87}) {
                for (double dz : new double[] {0.13, 0.87}) {
                    double x = pos.getX() + dx, y = pos.getY() + 0.6875, z = pos.getZ() + dz;
                    if (particle == ParticleTypes.FLAME) {
                        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
                    }
                    level.addParticle(particle, x, y, z, 0, 0, 0);
                }
            }
        }
    }

    /**
     * LOTRBlockGate as a door-like single-block gate on the vanilla fence gate (same centred 4px panel, click/redstone toggle,
     * no collision when open). Like the old gate, every gate block connected to it in the same plane opens and closes with it.
     */
    static class Gate extends FenceGateBlock {
        private final boolean full;

        Gate(boolean full, SoundEvent open, SoundEvent close, BlockBehaviour.Properties p) {
            super(p, open, close);
            this.full = full;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return full && !state.getValue(OPEN) ? Shapes.block() : super.getShape(state, level, pos, context);
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return full && !state.getValue(OPEN) ? Shapes.block() : super.getCollisionShape(state, level, pos, context);
        }

        @Override
        protected VoxelShape getOcclusionShape(BlockState state) {
            return full && !state.getValue(OPEN) ? Shapes.block() : super.getOcclusionShape(state);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
            InteractionResult result = super.useWithoutItem(state, level, pos, player, hitResult);
            toggleConnected(level, pos, state);
            return result;
        }

        @Override
        protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
            super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
            toggleConnected(level, pos, state);
        }

        // LOTRBlockGate.getConnectedGates: flood fill over gates in the same plane with the old open state, up to 16 blocks away
        private static void toggleConnected(Level level, BlockPos origin, BlockState before) {
            boolean open = before.getValue(OPEN);
            if (level.isClientSide() || level.getBlockState(origin).getValue(OPEN) == open) {
                return;
            }
            Direction.Axis axis = before.getValue(FACING).getAxis();
            Direction side = before.getValue(FACING).getClockWise();
            Deque<BlockPos> todo = new ArrayDeque<>();
            todo.add(origin);
            while (!todo.isEmpty()) {
                BlockPos pos = todo.poll();
                for (Direction d : new Direction[] {Direction.UP, Direction.DOWN, side, side.getOpposite()}) {
                    BlockPos next = pos.relative(d);
                    BlockState s = level.getBlockState(next);
                    // toggled gates no longer match `open`, so each one is visited once
                    if (s.getBlock() instanceof Gate && s.getValue(OPEN) == open && s.getValue(FACING).getAxis() == axis
                            && next.distManhattan(origin) <= 16) {
                        level.setBlock(next, s.setValue(OPEN, !open), 2);
                        todo.add(next);
                    }
                }
            }
        }
    }

    /**
     * LOTRBlockMechanisedRail: a powered rail. "On" boosts carts unless it gets a redstone signal, "off" only with one (vanilla
     * powered rail). POWERED means "boosting" for both, so vanilla minecarts and the on/off textures follow it. Right-click swaps them.
     */
    static class MechanisedRail extends PoweredRailBlock {
        private final boolean on;

        MechanisedRail(boolean on, BlockBehaviour.Properties p) {
            super(p, true);
            this.on = on;
        }

        @Override
        protected void updateState(BlockState state, Level level, BlockPos pos, Block block) {
            if (!on) {
                super.updateState(state, level, pos, block);
                return;
            }
            // shortcut: the "on" rail only reads its own redstone signal (no propagation along the track); copy findPoweredRailSignal if needed
            boolean boost = !level.hasNeighborSignal(pos);
            if (boost != state.getValue(POWERED)) {
                level.setBlockAndUpdate(pos, state.setValue(POWERED, boost));
            }
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
            if (player.getMainHandItem().getItem() instanceof MinecartItem) {
                return InteractionResult.PASS;
            }
            level.setBlockAndUpdate(pos, (on ? MECHANISED_RAIL_OFF : MECHANISED_RAIL_ON).get().withPropertiesOf(state));
            level.playSound(player, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, on ? 0.5f : 0.6f);
            return InteractionResult.SUCCESS;
        }
    }
}
