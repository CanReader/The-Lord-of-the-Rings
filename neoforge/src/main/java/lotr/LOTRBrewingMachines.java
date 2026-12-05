package lotr;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lotr.LOTRBrewing.Drink;
import lotr.LOTRBrewing.Vessel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.util.RecipeMatcher;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * 1.7.10 drink and food machines: the barrel (LOTRTileEntityBarrel, recipe type lotr:brewing), the millstone
 * (LOTRTileEntityMillstone, recipe type lotr:millstone), the Ent jar (LOTRTileEntityEntJar) and the kebab stands
 * (LOTRTileEntityKebabStand).
 */
@Mod(LOTR.MODID)
public class LOTRBrewingMachines {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LOTR.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, LOTR.MODID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, LOTR.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, LOTR.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, LOTR.MODID);

    // LOTRBlockBarrel: hardness 3, resistance 5; LOTRBlockMillstone: hardness 4, rock; LOTRBlockEntJar: hardness 1, glass;
    // LOTRBlockKebabStand: hardness 0, resistance 1, no collision
    public static final DeferredBlock<BarrelBlock> BARREL = BLOCKS.registerBlock("barrel", BarrelBlock::new,
            p -> p.strength(3f, 5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredBlock<MillstoneBlock> MILLSTONE = BLOCKS.registerBlock("millstone", MillstoneBlock::new,
            p -> p.strength(4f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<EntJarBlock> ENT_JAR = BLOCKS.registerBlock("ent_jar", EntJarBlock::new,
            p -> p.strength(1f).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredBlock<KebabStandBlock> KEBAB_STAND = BLOCKS.registerBlock("kebab_stand", KebabStandBlock::new,
            p -> p.strength(0f, 1f).sound(SoundType.WOOD).noOcclusion().noCollision());
    public static final DeferredBlock<KebabStandBlock> SANDSTONE_KEBAB_STAND = BLOCKS.registerBlock("sandstone_kebab_stand",
            KebabStandBlock::new, p -> p.strength(0f, 1f).sound(SoundType.WOOD).noOcclusion().noCollision());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BarrelEntity>> BARREL_BE = BLOCK_ENTITIES.register("barrel",
            () -> new BlockEntityType<>(BarrelEntity::new, BARREL.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MillstoneEntity>> MILLSTONE_BE = BLOCK_ENTITIES.register("millstone",
            () -> new BlockEntityType<>(MillstoneEntity::new, MILLSTONE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EntJarEntity>> ENT_JAR_BE = BLOCK_ENTITIES.register("ent_jar",
            () -> new BlockEntityType<>(EntJarEntity::new, ENT_JAR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KebabStandEntity>> KEBAB_STAND_BE = BLOCK_ENTITIES.register(
            "kebab_stand", () -> new BlockEntityType<>(KebabStandEntity::new, KEBAB_STAND.get(), SANDSTONE_KEBAB_STAND.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<BarrelMenu>> BARREL_MENU = MENUS.register("barrel",
            () -> new MenuType<>(BarrelMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<MillstoneMenu>> MILLSTONE_MENU = MENUS.register("millstone",
            () -> new MenuType<>(MillstoneMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<RecipeType<?>, RecipeType<BrewingRecipe>> BREWING = RECIPE_TYPES.register("brewing", RecipeType::simple);
    public static final DeferredHolder<RecipeType<?>, RecipeType<MillstoneRecipe>> MILLING = RECIPE_TYPES.register("millstone", RecipeType::simple);

    /** What the old barrel item kept in NBT once brewing had started: mode, brewing time and the drink (up to 16 of a 1-stack item). */
    public record BarrelBrew(int mode, int time, ItemStackTemplate drink) {
        static final Codec<BarrelBrew> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("mode").forGetter(BarrelBrew::mode),
                Codec.INT.fieldOf("time").forGetter(BarrelBrew::time),
                ItemStackTemplate.CODEC.fieldOf("drink").forGetter(BarrelBrew::drink)
        ).apply(i, BarrelBrew::new));
        static final StreamCodec<RegistryFriendlyByteBuf, BarrelBrew> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BarrelBrew::mode, ByteBufCodecs.VAR_INT, BarrelBrew::time,
                ItemStackTemplate.STREAM_CODEC, BarrelBrew::drink, BarrelBrew::new);
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BarrelBrew>> BARREL_BREW = COMPONENTS.registerComponentType(
            "barrel_brew", b -> b.persistent(BarrelBrew.CODEC).networkSynchronized(BarrelBrew.STREAM_CODEC));

    static {
        for (DeferredBlock<?> b : List.of(BARREL, MILLSTONE, ENT_JAR, KEBAB_STAND, SANDSTONE_KEBAB_STAND)) {
            ITEMS.registerSimpleBlockItem(b.getId().getPath(), b);
        }
        SERIALIZERS.register("brewing", () -> BrewingRecipe.SERIALIZER);
        SERIALIZERS.register("millstone", () -> MillstoneRecipe.SERIALIZER);
    }

    public LOTRBrewingMachines(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        SERIALIZERS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void playFill(Level level, BlockPos pos) {
        // shortcut: vanilla bottle-fill sound instead of lotr:item.mug_fill (needs a sounds.json entry)
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.5f, 0.8f + level.getRandom().nextFloat() * 0.4f);
    }

    private static void sync(BlockEntity be) {
        if (be.getLevel() instanceof ServerLevel level) {
            level.sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The barrel's drink slot holds up to 16 drinks, which stack to 1 everywhere else (both the block entity and the client menu copy). */
    private static int drinkStackSize(ItemStack stack, int normal) {
        return stack.getItem() instanceof Drink ? BarrelEntity.CAPACITY : normal;
    }

    // ---------------------------------------------------------------- recipes

    /** Barrel slots 0-5. */
    public record BrewingInput(List<ItemStack> items) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return items.get(index);
        }

        @Override
        public int size() {
            return items.size();
        }
    }

    /** LOTRBrewingRecipes: exactly six shapeless ingredients (water buckets in the three bottom slots are checked by the barrel). */
    public record BrewingRecipe(List<Ingredient> ingredients, ItemStackTemplate result) implements Recipe<BrewingInput> {
        static final MapCodec<BrewingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC.listOf(6, 6).fieldOf("ingredients").forGetter(BrewingRecipe::ingredients),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(BrewingRecipe::result)
        ).apply(i, BrewingRecipe::new));
        static final StreamCodec<RegistryFriendlyByteBuf, BrewingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), BrewingRecipe::ingredients,
                ItemStackTemplate.STREAM_CODEC, BrewingRecipe::result, BrewingRecipe::new);
        public static final RecipeSerializer<BrewingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

        @Override
        public boolean matches(BrewingInput input, Level level) {
            List<ItemStack> stacks = input.items().stream().filter(s -> !s.isEmpty()).toList();
            return stacks.size() == ingredients.size() && RecipeMatcher.findMatches(stacks, ingredients) != null;
        }

        @Override
        public ItemStack assemble(BrewingInput input) {
            return result.create();
        }

        @Override
        public boolean isSpecial() {
            return true;
        }

        @Override
        public boolean showNotification() {
            return false;
        }

        @Override
        public String group() {
            return "";
        }

        @Override
        public RecipeSerializer<BrewingRecipe> getSerializer() {
            return SERIALIZER;
        }

        @Override
        public RecipeType<BrewingRecipe> getType() {
            return BREWING.get();
        }

        @Override
        public PlacementInfo placementInfo() {
            return PlacementInfo.NOT_PLACEABLE;
        }

        @Override
        public RecipeBookCategory recipeBookCategory() {
            return RecipeBookCategories.CRAFTING_MISC; // never shown: isSpecial
        }
    }

    /** LOTRMillstoneRecipes.MillstoneResult: the result is produced with probability chance, the input is used up either way. */
    public record MillstoneRecipe(Ingredient ingredient, ItemStackTemplate result, float chance) implements Recipe<SingleRecipeInput> {
        static final MapCodec<MillstoneRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC.fieldOf("ingredient").forGetter(MillstoneRecipe::ingredient),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(MillstoneRecipe::result),
                Codec.floatRange(0f, 1f).optionalFieldOf("chance", 1f).forGetter(MillstoneRecipe::chance)
        ).apply(i, MillstoneRecipe::new));
        static final StreamCodec<RegistryFriendlyByteBuf, MillstoneRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, MillstoneRecipe::ingredient, ItemStackTemplate.STREAM_CODEC, MillstoneRecipe::result,
                ByteBufCodecs.FLOAT, MillstoneRecipe::chance, MillstoneRecipe::new);
        public static final RecipeSerializer<MillstoneRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

        @Override
        public boolean matches(SingleRecipeInput input, Level level) {
            return ingredient.test(input.item());
        }

        @Override
        public ItemStack assemble(SingleRecipeInput input) {
            return result.create();
        }

        @Override
        public boolean isSpecial() {
            return true;
        }

        @Override
        public boolean showNotification() {
            return false;
        }

        @Override
        public String group() {
            return "";
        }

        @Override
        public RecipeSerializer<MillstoneRecipe> getSerializer() {
            return SERIALIZER;
        }

        @Override
        public RecipeType<MillstoneRecipe> getType() {
            return MILLING.get();
        }

        @Override
        public PlacementInfo placementInfo() {
            return PlacementInfo.NOT_PLACEABLE;
        }

        @Override
        public RecipeBookCategory recipeBookCategory() {
            return RecipeBookCategories.CRAFTING_MISC; // never shown: isSpecial
        }
    }

    // ---------------------------------------------------------------- barrel

    public static class BarrelBlock extends BaseEntityBlock {
        public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);

        public BarrelBlock(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new BarrelEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, BARREL_BE.get(), BarrelEntity::serverTick);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BarrelEntity barrel) {
                player.openMenu(barrel);
            }
            return InteractionResult.SUCCESS;
        }

        /** LOTRBlockBarrel.onBlockActivated: the tap side fills vessels / takes drinks back in; a poison bottle poisons the drink. */
        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof BarrelEntity barrel)) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            boolean server = !level.isClientSide();
            ItemStack drink = barrel.mode == BarrelEntity.FULL ? barrel.items.get(9) : ItemStack.EMPTY;
            if (hit.getDirection() == state.getValue(FACING)) {
                Vessel vessel = Vessel.ofEmpty(stack);
                if (!drink.isEmpty() && vessel != null) {
                    if (server) {
                        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, LOTRBrewing.inVessel(drink.copyWithCount(1), vessel)));
                        barrel.consumeMugRefill();
                        playFill(level, pos);
                    }
                    return InteractionResult.SUCCESS;
                }
                if (stack.getItem() instanceof Drink d && d.brewable && (barrel.mode == BarrelEntity.EMPTY || !drink.isEmpty()
                        && drink.getCount() < BarrelEntity.CAPACITY && drink.is(stack.getItem())
                        && LOTRBrewing.strength(drink) == LOTRBrewing.strength(stack))) {
                    if (server) {
                        barrel.addDrink(stack);
                        if (!player.hasInfiniteMaterials()) {
                            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Vessel.of(stack).empty())));
                        }
                        playFill(level, pos);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            if (stack.is(LOTRBrewing.item("bottle_poison")) && barrel.canPoison()) {
                if (server) {
                    barrel.items.get(9).set(LOTRBrewing.POISONER, player.getUUID());
                    barrel.setChanged();
                    if (!player.hasInfiniteMaterials()) {
                        player.setItemInHand(hand, new ItemStack(Items.GLASS_BOTTLE));
                    }
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
    }

    public static class BarrelEntity extends BaseContainerBlockEntity implements WorldlyContainer {
        static final int EMPTY = 0, BREWING = 1, FULL = 2, BREW_TIME = 12000, CAPACITY = 16;
        private static final int[] INGREDIENT_SLOTS = {0, 1, 2, 3, 4, 5}, BUCKET_SLOTS = {6, 7, 8};
        private NonNullList<ItemStack> items = NonNullList.withSize(10, ItemStack.EMPTY);
        int mode, time;
        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int i) {
                return i == 0 ? mode : time;
            }

            @Override
            public void set(int i, int value) {
                if (i == 0) {
                    mode = value;
                } else {
                    time = value;
                }
            }

            @Override
            public int getCount() {
                return 2;
            }
        };

        public BarrelEntity(BlockPos pos, BlockState state) {
            super(BARREL_BE.get(), pos, state);
        }

        static void serverTick(Level level, BlockPos pos, BlockState state, BarrelEntity be) {
            int prevMode = be.mode;
            ItemStack drink = be.items.get(9);
            if (be.mode == BREWING) {
                if (drink.isEmpty()) {
                    be.mode = EMPTY;
                } else if (++be.time >= BREW_TIME) {
                    be.time = 0;
                    if (LOTRBrewing.strength(drink) < 4) {
                        LOTRBrewing.withStrength(drink, LOTRBrewing.strength(drink) + 1);
                    } else {
                        be.mode = FULL;
                    }
                    be.setChanged();
                }
                setChanged(level, pos, state);
            } else {
                be.time = 0;
            }
            if (be.mode == FULL && drink.isEmpty()) {
                be.mode = EMPTY;
            }
            if (be.mode != prevMode) {
                be.setChanged();
            }
        }

        /** handleBrewingButtonPress: start brewing (using up one of each ingredient and water bucket), or stop one strength early. */
        void pressButton() {
            ItemStack drink = items.get(9);
            if (mode == EMPTY && !drink.isEmpty()) {
                mode = BREWING;
                for (int i = 0; i < 9; i++) {
                    ItemStack stack = items.get(i);
                    if (stack.isEmpty()) {
                        continue;
                    }
                    ItemStackTemplate remainder = stack.getItem().getCraftingRemainder(stack);
                    stack.shrink(1);
                    if (stack.isEmpty() && remainder != null) {
                        items.set(i, remainder.create());
                    }
                }
                setChanged();
            } else if (mode == BREWING && LOTRBrewing.strength(drink) > 0) {
                mode = FULL;
                time = 0;
                LOTRBrewing.withStrength(drink, LOTRBrewing.strength(drink) - 1);
                setChanged();
            }
        }

        void consumeMugRefill() {
            if (mode == FULL && !items.get(9).isEmpty()) {
                items.get(9).shrink(1);
                if (items.get(9).isEmpty()) {
                    mode = EMPTY;
                }
                setChanged();
            }
        }

        void addDrink(ItemStack stack) {
            if (mode == FULL) {
                items.get(9).grow(1);
            } else {
                items.set(9, LOTRBrewing.inVessel(stack.copyWithCount(1), Vessel.MUG));
            }
            mode = FULL;
            setChanged();
        }

        boolean canPoison() {
            return mode != EMPTY && !items.get(9).isEmpty() && !items.get(9).has(LOTRBrewing.POISONER.get());
        }

        /** In EMPTY mode slot 9 previews the matching brew (LOTRTileEntityBarrel.updateBrewingRecipe); every change is sent to clients. */
        @Override
        public void setChanged() {
            if (level instanceof ServerLevel server && mode == EMPTY) {
                items.set(9, preview(server));
            }
            sync(this);
            super.setChanged();
        }

        private ItemStack preview(ServerLevel level) {
            for (int i : BUCKET_SLOTS) {
                if (!items.get(i).is(Items.WATER_BUCKET)) {
                    return ItemStack.EMPTY;
                }
            }
            BrewingInput input = new BrewingInput(items.subList(0, 6));
            return level.recipeAccess().getRecipeFor(LOTRBrewingMachines.BREWING.get(), input, level).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
        }

        @Override
        protected Component getDefaultName() {
            return Component.translatable("container.lotr.barrel");
        }

        @Override
        protected NonNullList<ItemStack> getItems() {
            return items;
        }

        @Override
        protected void setItems(NonNullList<ItemStack> items) {
            this.items = items;
        }

        @Override
        public int getContainerSize() {
            return items.size();
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return drinkStackSize(stack, super.getMaxStackSize(stack));
        }

        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
            return new BarrelMenu(id, inventory, this, data);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot < 6 || slot < 9 && stack.is(Items.WATER_BUCKET);
        }

        /** Bottom and sides: water buckets in, empty buckets out; top: ingredients, fullest slots last. */
        @Override
        public int[] getSlotsForFace(Direction side) {
            if (side != Direction.UP) {
                return BUCKET_SLOTS;
            }
            return Arrays.stream(INGREDIENT_SLOTS).boxed().sorted(Comparator.comparingInt(i -> items.get(i).getCount()))
                    .mapToInt(Integer::intValue).toArray();
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
            return canPlaceItem(slot, stack);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return slot >= 6 && slot < 9 && !canPlaceItem(slot, stack);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input, items);
            mode = input.getIntOr("barrel_mode", EMPTY);
            time = input.getIntOr("brewing_time", 0);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items);
            output.putInt("barrel_mode", mode);
            output.putInt("brewing_time", time);
        }

        /** Breaking drops the ingredients; the item keeps the brew (LOTRBlockBarrel item NBT), not the recipe preview. */
        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null) {
                for (int i = 0; i < 9; i++) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.get(i));
                    items.set(i, ItemStack.EMPTY);
                }
            }
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder components) {
            super.collectImplicitComponents(components);
            components.set(DataComponents.CONTAINER, null); // drinks above stack size 1 fail container validation
            if (mode != EMPTY && !items.get(9).isEmpty()) {
                components.set(BARREL_BREW.get(), new BarrelBrew(mode, time, ItemStackTemplate.fromNonEmptyStack(items.get(9))));
            }
        }

        @Override
        protected void applyImplicitComponents(DataComponentGetter components) {
            super.applyImplicitComponents(components);
            BarrelBrew brew = components.get(BARREL_BREW.get());
            if (brew != null) {
                mode = brew.mode();
                time = brew.time();
                items.set(9, brew.drink().create());
            }
        }

        @Override
        public void removeComponentsFromTag(ValueOutput output) {
            super.removeComponentsFromTag(output);
            output.discard("barrel_mode");
            output.discard("brewing_time");
        }

        @Override
        public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }
    }

    /** LOTRContainerBarrel: 3x3 grid (bottom row water buckets), the drink slot, and the brewing button (id 0). */
    public static class BarrelMenu extends AbstractContainerMenu {
        public static final Identifier BUCKET_SLOT = Identifier.fromNamespaceAndPath(LOTR.MODID, "container/slot/barrel_bucket");
        public static final Identifier MUG_SLOT = Identifier.fromNamespaceAndPath(LOTR.MODID, "container/slot/barrel_mug");
        private final Container barrel;
        private final ContainerData data;

        public BarrelMenu(int id, Inventory inventory) {
            this(id, inventory, new SimpleContainer(10) {
                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return drinkStackSize(stack, super.getMaxStackSize(stack));
                }
            }, new SimpleContainerData(2));
        }

        BarrelMenu(int id, Inventory inventory, Container barrel, ContainerData data) {
            super(BARREL_MENU.get(), id);
            checkContainerSize(barrel, 10);
            checkContainerDataCount(data, 2);
            this.barrel = barrel;
            this.data = data;
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    boolean water = i == 2;
                    Slot slot = addSlot(new Slot(barrel, j + i * 3, 14 + j * 18, 34 + i * 18) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return mode() == BarrelEntity.EMPTY && (!water || stack.is(Items.WATER_BUCKET));
                        }
                    });
                    if (water) {
                        slot.setBackground(BUCKET_SLOT);
                    }
                }
            }
            addSlot(new Slot(barrel, 9, 108, 52) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            }).setBackground(MUG_SLOT);
            addStandardInventorySlots(inventory, 25, 139);
            addDataSlots(data);
        }

        public int mode() {
            return data.get(0);
        }

        public int brewingTime() {
            return data.get(1);
        }

        public ItemStack drink() {
            return barrel.getItem(9);
        }

        @Override
        public boolean clickMenuButton(Player player, int id) {
            if (id == 0 && barrel instanceof BarrelEntity be) {
                be.pressButton();
                return true;
            }
            return false;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem();
            ItemStack copy = stack.copy();
            if (index < 9) {
                if (!moveItemStackTo(stack, 10, 46, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index != 9) {
                boolean moved = slots.get(0).mayPlace(stack)
                        && (stack.is(Items.WATER_BUCKET) ? moveItemStackTo(stack, 6, 9, false) : moveItemStackTo(stack, 0, 6, false));
                if (!moved && (index < 37 ? !moveItemStackTo(stack, 37, 46, false) : !moveItemStackTo(stack, 10, 37, false))) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stack.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
            return copy;
        }

        @Override
        public boolean stillValid(Player player) {
            return barrel.stillValid(player);
        }
    }

    // ---------------------------------------------------------------- millstone

    public static class MillstoneBlock extends BaseEntityBlock {
        /** Old metadata bit 8: milling (active textures, smoke). */
        public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

        public MillstoneBlock(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(ACTIVE);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new MillstoneEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, MILLSTONE_BE.get(), MillstoneEntity::serverTick);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MillstoneEntity millstone) {
                player.openMenu(millstone);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
            Containers.updateNeighboursAfterDestroy(state, level, pos);
        }

        @Override
        protected boolean hasAnalogOutputSignal(BlockState state) {
            return true;
        }

        @Override
        protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (state.getValue(ACTIVE)) {
                for (int i = 0; i < 6; i++) {
                    level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + (random.nextFloat() * 0.4 - 0.2), pos.getY() + 0.9 + random.nextFloat() * 0.2,
                            pos.getZ() + 0.5 + (random.nextFloat() * 0.4 - 0.2), 0, 0, 0);
                }
            }
        }
    }

    public static class MillstoneEntity extends BaseContainerBlockEntity implements WorldlyContainer {
        private static final int MILL_TIME = 200;
        private NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);
        private boolean milling;
        private int millTime;
        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int i) {
                return i == 0 ? millTime : milling ? 1 : 0;
            }

            @Override
            public void set(int i, int value) {
                if (i == 0) {
                    millTime = value;
                } else {
                    milling = value != 0;
                }
            }

            @Override
            public int getCount() {
                return 2;
            }
        };

        public MillstoneEntity(BlockPos pos, BlockState state) {
            super(MILLSTONE_BE.get(), pos, state);
        }

        private static Optional<MillstoneRecipe> recipe(ServerLevel level, ItemStack stack) {
            return level.recipeAccess().getRecipeFor(MILLING.get(), new SingleRecipeInput(stack), level).map(r -> r.value());
        }

        /** Mills while redstone-powered: one item per 200 ticks. */
        static void serverTick(Level level, BlockPos pos, BlockState state, MillstoneEntity be) {
            ServerLevel server = (ServerLevel) level;
            boolean changed = false;
            boolean powered = level.hasNeighborSignal(pos);
            if (powered != be.milling) {
                be.milling = powered;
                be.millTime = 0;
                level.setBlock(pos, state.setValue(MillstoneBlock.ACTIVE, powered), Block.UPDATE_CLIENTS);
                changed = true;
            }
            Optional<MillstoneRecipe> recipe = be.items.get(0).isEmpty() ? Optional.empty() : recipe(server, be.items.get(0));
            if (be.milling && recipe.isPresent() && be.canMill(recipe.get())) {
                if (++be.millTime == MILL_TIME) {
                    be.millTime = 0;
                    if (level.getRandom().nextFloat() < recipe.get().chance()) {
                        ItemStack out = be.items.get(1);
                        if (out.isEmpty()) {
                            be.items.set(1, recipe.get().result().create());
                        } else {
                            out.grow(recipe.get().result().count());
                        }
                    }
                    be.items.get(0).shrink(1);
                    changed = true;
                }
            } else if (be.millTime != 0) {
                be.millTime = 0;
                changed = true;
            }
            if (changed) {
                setChanged(level, pos, state);
            }
        }

        private boolean canMill(MillstoneRecipe recipe) {
            ItemStack out = items.get(1);
            if (out.isEmpty()) {
                return true;
            }
            ItemStack result = recipe.result().create();
            int size = out.getCount() + result.getCount();
            return ItemStack.isSameItemSameComponents(out, result) && size <= getMaxStackSize() && size <= result.getMaxStackSize();
        }

        @Override
        protected Component getDefaultName() {
            return Component.translatable("container.lotr.millstone");
        }

        @Override
        protected NonNullList<ItemStack> getItems() {
            return items;
        }

        @Override
        protected void setItems(NonNullList<ItemStack> items) {
            this.items = items;
        }

        @Override
        public int getContainerSize() {
            return items.size();
        }

        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
            return new MillstoneMenu(id, inventory, this, data);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == 0 && level instanceof ServerLevel server && recipe(server, stack).isPresent();
        }

        @Override
        public int[] getSlotsForFace(Direction side) {
            return side == Direction.DOWN ? new int[] {1} : new int[] {0};
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
            return canPlaceItem(slot, stack);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return true;
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input, items);
            milling = input.getBooleanOr("milling", false);
            millTime = input.getIntOr("mill_time", 0);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items);
            output.putBoolean("milling", milling);
            output.putInt("mill_time", millTime);
        }
    }

    /** LOTRContainerMillstone: input over output, progress arrow between. */
    public static class MillstoneMenu extends AbstractContainerMenu {
        private final Container millstone;
        private final ContainerData data;

        public MillstoneMenu(int id, Inventory inventory) {
            this(id, inventory, new SimpleContainer(2), new SimpleContainerData(2));
        }

        MillstoneMenu(int id, Inventory inventory, Container millstone, ContainerData data) {
            super(MILLSTONE_MENU.get(), id);
            checkContainerSize(millstone, 2);
            checkContainerDataCount(data, 2);
            this.millstone = millstone;
            this.data = data;
            // recipes only exist on the server, so the client accepts anything and the server corrects it
            addSlot(new Slot(millstone, 0, 84, 25) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !(millstone instanceof MillstoneEntity m) || m.canPlaceItem(0, stack);
                }
            });
            addSlot(new Slot(millstone, 1, 84, 71) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addStandardInventorySlots(inventory, 8, 100);
            addDataSlots(data);
        }

        public boolean isMilling() {
            return data.get(1) != 0;
        }

        public int millProgress(int scale) {
            return data.get(0) * scale / MillstoneEntity.MILL_TIME;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem();
            ItemStack copy = stack.copy();
            if (index == 1) {
                if (!moveItemStackTo(stack, 2, 38, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stack, copy);
            } else if (index != 0) {
                if (slots.get(0).mayPlace(stack)) {
                    if (!moveItemStackTo(stack, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < 29 ? !moveItemStackTo(stack, 29, 38, false) : !moveItemStackTo(stack, 2, 29, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, 2, 38, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stack.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
            return copy;
        }

        @Override
        public boolean stillValid(Player player) {
            return millstone.stillValid(player);
        }
    }

    // ---------------------------------------------------------------- ent jar

    /** LOTREntJarRecipes, same index: fangornPlant meta 0-5 and fangornRiverweed give entDraught meta 0-6. */
    private static final String[] PLANTS = {"lotr:tears_of_yavanna", "lotr:fangorns_beard", "lotr:huorn_leaf", "lotr:elfsong", "lotr:sunfruit",
            "lotr:moonflower", "lotr:riverweed"};
    private static final String[] DRAUGHTS = {"lotr:ent_draught_green", "lotr:ent_draught_brown", "lotr:ent_draught_gold",
            "lotr:ent_draught_yellow", "lotr:ent_draught_red", "lotr:ent_draught_silver", "lotr:ent_draught_blue"};
    // shortcut: no Fangorn biome exists yet, so plants never turn jar water into a draught; it matches once lotr:fangorn is added
    private static final ResourceKey<Biome> FANGORN = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(LOTR.MODID, "fangorn"));

    private static int indexOf(String[] ids, ItemStack stack) {
        return IntStream.range(0, ids.length).filter(i -> stack.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse(ids[i]))))
                .findFirst().orElse(-1);
    }

    public static class EntJarBlock extends BaseEntityBlock {
        private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 14, 12);

        public EntJarBlock(Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new EntJarEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, ENT_JAR_BE.get(), EntJarEntity::serverTick);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(4) == 0 && level.getBlockEntity(pos) instanceof EntJarEntity jar && jar.drink >= 0) {
                level.addParticle(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.25 + random.nextFloat() * 0.5, pos.getY() + 1.0,
                        pos.getZ() + 0.25 + random.nextFloat() * 0.5, 0, 0.2, 0);
            }
        }

        /** LOTRBlockEntJar.onBlockActivated. */
        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof EntJarEntity jar)) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            boolean server = !level.isClientSide();
            boolean creative = player.hasInfiniteMaterials();
            int draught = indexOf(DRAUGHTS, stack);
            if (draught >= 0 && (jar.drink == -1 && jar.amount == 0 || jar.drink == draught && jar.amount < EntJarEntity.MAX_CAPACITY)) {
                if (server) {
                    jar.drink = draught;
                    jar.amount++;
                    jar.setChanged();
                    if (!creative) {
                        player.setItemInHand(hand, new ItemStack(Items.BOWL));
                    }
                    playFill(level, pos);
                }
                return InteractionResult.SUCCESS;
            }
            if (jar.drink >= 0) {
                if (!stack.is(Items.BOWL)) {
                    return InteractionResult.TRY_WITH_EMPTY_HAND;
                }
                if (server) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player,
                            new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse(DRAUGHTS[jar.drink])))));
                    jar.consume();
                    playFill(level, pos);
                }
                return InteractionResult.SUCCESS;
            }
            int plant = indexOf(PLANTS, stack);
            if (plant >= 0 && jar.amount > 0 && level.getBiome(pos).is(FANGORN)) {
                if (server) {
                    jar.drink = plant;
                    jar.setChanged();
                    if (!creative) {
                        stack.shrink(1);
                    }
                    level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
                }
                return InteractionResult.SUCCESS;
            }
            Vessel vessel = Vessel.ofEmpty(stack);
            if (jar.amount > 0 && (stack.is(Items.BUCKET) || vessel != null)) {
                if (server) {
                    boolean bucket = stack.is(Items.BUCKET);
                    for (int i = 0; i < (bucket ? EntJarEntity.MAX_CAPACITY : 1); i++) {
                        jar.consume();
                    }
                    if (!creative) {
                        ItemStack filled = bucket ? new ItemStack(Items.WATER_BUCKET)
                                : LOTRBrewing.inVessel(new ItemStack(LOTRBrewing.item("mug_water")), vessel);
                        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
                    }
                    playFill(level, pos);
                }
                return InteractionResult.SUCCESS;
            }
            boolean water = LOTRBrewing.equivalent(stack).is(LOTRBrewing.item("mug_water"));
            if (jar.amount < EntJarEntity.MAX_CAPACITY && (stack.is(Items.WATER_BUCKET) || water)) {
                if (server) {
                    boolean bucket = stack.is(Items.WATER_BUCKET);
                    jar.amount = Math.min(jar.amount + (bucket ? EntJarEntity.MAX_CAPACITY : 1), EntJarEntity.MAX_CAPACITY);
                    jar.setChanged();
                    if (!creative) {
                        player.setItemInHand(hand, bucket ? new ItemStack(Items.BUCKET) : new ItemStack(Vessel.of(stack).empty()));
                    }
                    playFill(level, pos);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
    }

    public static class EntJarEntity extends BlockEntity {
        static final int MAX_CAPACITY = 6;
        /** Index into DRAUGHTS, or -1 for water. */
        int drink = -1;
        int amount;

        public EntJarEntity(BlockPos pos, BlockState state) {
            super(ENT_JAR_BE.get(), pos, state);
        }

        /** Rain slowly fills the jar with water. */
        static void serverTick(Level level, BlockPos pos, BlockState state, EntJarEntity jar) {
            if ((level.isRainingAt(pos) || level.isRainingAt(pos.above())) && level.getRandom().nextInt(2500) == 0 && jar.drink == -1
                    && jar.amount < MAX_CAPACITY) {
                jar.amount++;
                jar.setChanged();
            }
        }

        void consume() {
            amount = Math.max(amount - 1, 0);
            if (amount == 0) {
                drink = -1;
            }
            setChanged();
        }

        @Override
        public void setChanged() {
            super.setChanged();
            sync(this);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            drink = input.getIntOr("drink", -1);
            amount = input.getIntOr("amount", 0);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            output.putInt("drink", drink);
            output.putInt("amount", amount);
        }

        @Override
        public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }
    }

    // ---------------------------------------------------------------- kebab stand

    public static class KebabStandBlock extends BaseEntityBlock {
        public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
        /** Client-side copy of the stand for the meat model: meat count, any meat cooked, and cooking (fuel burning). */
        public static final IntegerProperty MEATS = IntegerProperty.create("meats", 0, KebabStandEntity.MEAT_SLOTS);
        public static final BooleanProperty COOKED = BooleanProperty.create("cooked");
        public static final BooleanProperty LIT = BlockStateProperties.LIT;

        public KebabStandBlock(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MEATS, 0).setValue(COOKED, false).setValue(LIT, false));
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, MEATS, COOKED, LIT);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new KebabStandEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            BlockEntityTicker<KebabStandEntity> ticker = level.isClientSide() ? KebabStandBlock::clientTick : KebabStandEntity::serverTick;
            return createTickerHelper(type, KEBAB_STAND_BE.get(), ticker);
        }

        /** LOTRTileEntityKebabStand client update: smoke and flame while cooking. */
        private static void clientTick(Level level, BlockPos pos, BlockState state, KebabStandEntity be) {
            // shortcut: the old stand also spun the meat while cooking; needs a block entity renderer
            RandomSource random = level.getRandom();
            if (state.getValue(LIT) && random.nextInt(4) == 0) {
                double x = pos.getX() + random.nextFloat(), y = pos.getY() + random.nextFloat() * 0.2, z = pos.getZ() + random.nextFloat();
                level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
                level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
            }
        }

        /** LOTRBlockKebabStand.onBlockActivated: raw meat goes on until anything is cooked; otherwise take one off (cooked first). */
        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof KebabStandEntity stand)) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            boolean meat = level instanceof ServerLevel server ? stand.isMeat(server, stack) : stack.is(ItemTags.MEAT);
            if (!state.getValue(COOKED) && meat) {
                if (state.getValue(MEATS) >= KebabStandEntity.MEAT_SLOTS) {
                    return InteractionResult.PASS;
                }
                if (!level.isClientSide() && stand.addMeat(stack) && !player.hasInfiniteMaterials()) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (state.getValue(MEATS) == 0 || !(level.getBlockEntity(pos) instanceof KebabStandEntity stand)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                ItemStack meat = stand.removeFirstMeat();
                if (!meat.isEmpty()) {
                    if (!player.getInventory().add(meat)) {
                        Block.popResource(level, pos, meat);
                    }
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5f, 0.5f + level.getRandom().nextFloat() * 0.5f);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static class KebabStandEntity extends BaseContainerBlockEntity {
        static final int MEAT_SLOTS = 8, COOK_TIME = 200;
        private NonNullList<ItemStack> items = NonNullList.withSize(MEAT_SLOTS, ItemStack.EMPTY);
        private int cookTime, fuelTime;

        public KebabStandEntity(BlockPos pos, BlockState state) {
            super(KEBAB_STAND_BE.get(), pos, state);
        }

        /** A slot is cooked once its meat has turned into a kebab. */
        private boolean cooked(int i) {
            return items.get(i).is(LOTRBrewing.item("kebab"));
        }

        private boolean isCooked() {
            return IntStream.range(0, MEAT_SLOTS).anyMatch(this::cooked);
        }

        private int meats() {
            return (int) items.stream().filter(s -> !s.isEmpty()).count();
        }

        private boolean canCook() {
            return IntStream.range(0, MEAT_SLOTS).anyMatch(i -> !items.get(i).isEmpty() && !cooked(i));
        }

        /** isWolfsFavoriteMeat with a smelting result. */
        boolean isMeat(ServerLevel level, ItemStack stack) {
            return stack.is(ItemTags.MEAT)
                    && level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level).isPresent();
        }

        boolean addMeat(ItemStack meat) {
            for (int i = 0; i < MEAT_SLOTS; i++) {
                if (items.get(i).isEmpty()) {
                    items.set(i, meat.copyWithCount(1));
                    changed();
                    return true;
                }
            }
            return false;
        }

        ItemStack removeFirstMeat() {
            int slot = IntStream.iterate(MEAT_SLOTS - 1, i -> i >= 0, i -> i - 1).filter(this::cooked).findFirst()
                    .orElse(IntStream.iterate(MEAT_SLOTS - 1, i -> i >= 0, i -> i - 1).filter(i -> !items.get(i).isEmpty()).findFirst().orElse(-1));
            if (slot < 0) {
                return ItemStack.EMPTY;
            }
            ItemStack meat = items.set(slot, ItemStack.EMPTY);
            if (meats() == 0) {
                cookTime = 0;
                fuelTime = 0;
            }
            changed();
            return meat;
        }

        /** Burns the first fuel item of the container below (the fuel's container item is not given back, as in 1.7.10). */
        private int takeFuelFromBelow(ServerLevel level) {
            if (level.getBlockEntity(worldPosition.below()) instanceof Container below) {
                for (int i = 0; i < below.getContainerSize(); i++) {
                    ItemStack stack = below.getItem(i);
                    int fuel = stack.isEmpty() ? 0 : ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime,
                            getLootContext(level, stack), 0);
                    if (fuel > 0) {
                        stack.shrink(1);
                        below.setItem(i, stack);
                        return fuel;
                    }
                }
            }
            return 0;
        }

        static void serverTick(Level level, BlockPos pos, BlockState state, KebabStandEntity be) {
            ServerLevel server = (ServerLevel) level;
            int prevFuel = be.fuelTime;
            if (be.fuelTime > 0) {
                if (be.canCook()) {
                    if (++be.cookTime > be.fuelTime) {
                        int fuel = be.takeFuelFromBelow(server);
                        if (fuel > 0) {
                            be.fuelTime += fuel;
                        } else {
                            be.cookTime = be.fuelTime = 0;
                        }
                    } else if (be.cookTime >= COOK_TIME) {
                        be.cookTime = 0;
                        be.fuelTime -= COOK_TIME;
                        for (int i = MEAT_SLOTS - 1; i >= 0; i--) {
                            if (!be.items.get(i).isEmpty() && !be.cooked(i)) {
                                be.items.set(i, new ItemStack(LOTRBrewing.item("kebab")));
                                break;
                            }
                        }
                    }
                } else {
                    be.cookTime = be.fuelTime = 0;
                }
            } else if (be.canCook()) {
                be.fuelTime = be.takeFuelFromBelow(server);
                be.cookTime = 0;
            }
            if (be.fuelTime != prevFuel) {
                setChanged(level, pos, state);
            }
            be.updateState();
        }

        private void changed() {
            setChanged();
            updateState();
        }

        private void updateState() {
            if (level != null) {
                BlockState state = getBlockState();
                BlockState now = state.setValue(KebabStandBlock.MEATS, meats()).setValue(KebabStandBlock.COOKED, isCooked())
                        .setValue(KebabStandBlock.LIT, fuelTime > 0);
                if (now != state) {
                    level.setBlock(worldPosition, now, Block.UPDATE_ALL);
                }
            }
        }

        @Override
        protected Component getDefaultName() {
            return getBlockState().getBlock().getName();
        }

        @Override
        protected NonNullList<ItemStack> getItems() {
            return items;
        }

        @Override
        protected void setItems(NonNullList<ItemStack> items) {
            this.items = items;
        }

        @Override
        public int getContainerSize() {
            return MEAT_SLOTS;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public boolean canTakeItem(Container into, int slot, ItemStack stack) {
            return false;
        }

        @Override
        protected @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory) {
            return null; // no GUI
        }

        /** The meats stay with the stand item (copied by the loot table). */
        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder components) {
            super.collectImplicitComponents(components);
            if (meats() == 0) {
                components.set(DataComponents.CONTAINER, null);
            }
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            items = NonNullList.withSize(MEAT_SLOTS, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input, items);
            cookTime = input.getIntOr("cook_time", 0);
            fuelTime = input.getIntOr("fuel_time", 0);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items);
            output.putInt("cook_time", cookTime);
            output.putInt("fuel_time", fuelTime);
        }
    }
}
