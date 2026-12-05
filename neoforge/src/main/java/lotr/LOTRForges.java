package lotr;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import org.jspecify.annotations.Nullable;

/**
 * The forge-family machines (old LOTRTileEntityForgeBase and subclasses, LOTRTileEntityHobbitOven): alloy/orc/dwarven/elven
 * forge, hobbit oven and unsmeltery share one block class, block entity, menu and screen, parametrised by {@link Kind}.
 * The blocks themselves are registered in LOTRFunctionalBlocks. Alloy recipes are data: lotr:alloy_forge JSONs naming the
 * forges that accept them. The unsmeltery reads the crafting and lotr:faction_crafting recipes; the old mod's
 * "uncraftableUnsmeltingRecipes" are lotr:faction_shaped recipes whose table is lotr:unsmeltery (no table crafts them).
 */
@Mod(LOTR.MODID)
public class LOTRForges {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, LOTR.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, LOTR.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, LOTR.MODID);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, LOTR.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<AlloyRecipe>> ALLOY = RECIPE_TYPES.register("alloy_forge", RecipeType::simple);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AlloyRecipe>> ALLOY_SERIALIZER =
            RECIPE_SERIALIZERS.register("alloy_forge", () -> new RecipeSerializer<>(AlloyRecipe.CODEC, AlloyRecipe.STREAM_CODEC));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Machine>> MACHINE = BLOCK_ENTITIES.register("forge",
            () -> new BlockEntityType<>(Machine::new, Set.copyOf(Arrays.stream(new String[] {"alloy_forge", "orc_forge",
                    "dwarven_forge", "elven_forge", "hobbit_oven", "unsmeltery"}).map(n -> BuiltInRegistries.BLOCK.getValue(id(n))).toList())));
    public static final Map<Kind, DeferredHolder<MenuType<?>, MenuType<Menu>>> MENUS = new EnumMap<>(Kind.class);

    static {
        for (Kind k : Kind.values()) {
            MENUS.put(k, MENU_TYPES.register(k.id, () -> new MenuType<>((id, inv) -> new Menu(k, id, inv), FeatureFlags.VANILLA_SET)));
        }
    }

    public LOTRForges(IEventBus modBus) {
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENU_TYPES.register(modBus);
        modBus.addListener(RegisterCapabilitiesEvent.class,
                e -> e.registerBlockEntity(Capabilities.Item.BLOCK, MACHINE.get(), WorldlyContainerWrapper::new));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.getValue(id(path));
    }

    /** Slot layout and timing of each old tile entity; container slot i is menu slot i, the player inventory follows. */
    public enum Kind {
        // LOTRTileEntityAlloyForgeBase: alloy slots 0-3 sit above inputs 4-7, outputs 8-11, fuel 12
        FORGE("forge", 13, new int[] {4, 5, 6, 7}, new int[] {8, 9, 10, 11}, 12, 200, "forge", 233, 151),
        OVEN("hobbit_oven", 19, IntStream.range(0, 9).toArray(), IntStream.range(9, 18).toArray(), 18, 400, "oven", 215, 133),
        UNSMELTERY("unsmeltery", 3, new int[] {0}, new int[] {2}, 1, 400, "unsmelter", 176, 84);

        final String id, texture;
        final int size, fuel, duration, height, invY;
        final int[] inputs, outputs;

        Kind(String id, int size, int[] inputs, int[] outputs, int fuel, int duration, String texture, int height, int invY) {
            this.id = id;
            this.size = size;
            this.inputs = inputs;
            this.outputs = outputs;
            this.fuel = fuel;
            this.duration = duration;
            this.texture = texture;
            this.height = height;
            this.invY = invY;
        }
    }

    /** LOTRBlockForgeBase / LOTRBlockHobbitOven / LOTRBlockUnsmeltery: facing + lit (light 13 lives in the block properties). */
    public static class MachineBlock extends AbstractFurnaceBlock {
        final Kind kind;

        public MachineBlock(Kind kind, Properties p) {
            super(p);
            this.kind = kind;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Machine(pos, state);
        }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide() ? null : createTickerHelper(type, MACHINE.get(), Machine::serverTick);
        }

        @Override
        protected void openContainer(Level level, BlockPos pos, Player player) {
            if (level.getBlockEntity(pos) instanceof Machine machine) {
                player.openMenu(machine);
            }
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (!state.getValue(LIT)) {
                return;
            }
            Direction facing = state.getValue(FACING);
            double side = random.nextDouble() * 0.6 - 0.3;
            double x = pos.getX() + 0.5 + (facing.getAxis() == Direction.Axis.X ? facing.getStepX() * 0.52 : side);
            double y = pos.getY() + random.nextDouble() * 6 / 16;
            double z = pos.getZ() + 0.5 + (facing.getAxis() == Direction.Axis.Z ? facing.getStepZ() * 0.52 : side);
            level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
            level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
            if (kind == Kind.FORGE) { // LOTRBlockForgeBase.useLargeSmoke: smoke from the top corners
                for (int i = 0; i < 6; i++) {
                    double cx = pos.getX() + (random.nextBoolean() ? 0 : 1) - 0.1 + random.nextDouble() * 0.2;
                    double cz = pos.getZ() + (random.nextBoolean() ? 0 : 1) - 0.1 + random.nextDouble() * 0.2;
                    level.addParticle(random.nextInt(3) > 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, cx, pos.getY() + 0.5, cz, 0, 0, 0);
                }
            } else if (kind == Kind.UNSMELTERY) {
                for (int i = 0; i < 3; i++) {
                    level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.25 + random.nextDouble() * 0.5,
                            pos.getY() + 0.5 + random.nextDouble() * 0.5, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0, 0);
                }
            }
        }
    }

    /** LOTRTileEntityForgeBase.updateEntity: one fuel item burns while anything can smelt; every input smelts at once. */
    public static class Machine extends BaseContainerBlockEntity implements WorldlyContainer {
        private static final Pattern MOUNT_OR_AXE = Pattern.compile("lotr:(?:\\w+_armor|throwing_axe)_(\\w+)");
        // old getEquipmentMaterial special cases, plus items the port registered without a repairable component
        private static final Map<String, String> MATERIALS = Map.of("minecraft:bucket", "minecraft:iron_ingot",
                "lotr:silver_ring", "lotr:silver_nugget", "lotr:gold_ring", "minecraft:gold_nugget",
                "lotr:mithril_ring", "lotr:mithril_nugget", "lotr:goblet_gold", "minecraft:gold_ingot",
                "lotr:goblet_silver", "lotr:silver_ingot", "lotr:goblet_copper", "lotr:bronze_ingot",
                "lotr:throwing_axe_iron", "minecraft:iron_ingot", "lotr:warg_armor_mordor", "lotr:orc_steel_ingot",
                "lotr:horse_armor_galadhrim", "lotr:elf_steel_ingot");
        private static final Set<String> CLAY = Set.of("minecraft:clay_ball", "lotr:red_clay_ball", "lotr:clay_mug",
                "lotr:clay_plate", "lotr:stoneware_plate");
        private static final Map<List<Item>, Integer> UNSMELT_COUNTS = new HashMap<>();
        private static @Nullable RecipeManager countsFor;

        final Kind kind;
        private NonNullList<ItemStack> items;
        private int burnTime, fuelValue, progress;
        private final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> smelting = RecipeManager.createCheck(RecipeType.SMELTING);
        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int i) {
                return i == 0 ? progress : i == 1 ? burnTime : fuelValue;
            }

            @Override
            public void set(int i, int value) {
            }

            @Override
            public int getCount() {
                return 3;
            }
        };

        public Machine(BlockPos pos, BlockState state) {
            super(MACHINE.get(), pos, state);
            kind = ((MachineBlock) state.getBlock()).kind;
            items = NonNullList.withSize(kind.size, ItemStack.EMPTY);
        }

        static void serverTick(Level level, BlockPos pos, BlockState state, Machine m) {
            ServerLevel server = (ServerLevel) level;
            boolean wasBurning = m.burnTime > 0, changed = false;
            if (m.burnTime > 0) {
                m.burnTime--;
            }
            if (m.burnTime == 0 && m.canSmeltAny(server)) {
                ItemStack fuel = m.items.get(m.kind.fuel);
                m.fuelValue = m.burnTime = ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime,
                        m.getLootContext(server, fuel), 0);
                if (m.burnTime > 0) {
                    changed = true;
                    ItemStackTemplate remainder = fuel.getCraftingRemainder();
                    fuel.shrink(1);
                    if (fuel.isEmpty() && remainder != null) {
                        m.items.set(m.kind.fuel, remainder.create());
                    }
                }
            }
            if (m.burnTime > 0 && m.canSmeltAny(server)) {
                if (++m.progress == m.kind.duration) {
                    m.progress = 0;
                    for (int k = 0; k < m.kind.inputs.length; k++) {
                        m.smelt(server, k);
                    }
                    changed = true;
                }
            } else {
                m.progress = 0;
            }
            if (wasBurning != m.burnTime > 0) {
                changed = true;
                state = state.setValue(AbstractFurnaceBlock.LIT, m.burnTime > 0);
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
            if (changed) {
                setChanged(level, pos, state);
            }
        }

        private boolean canSmeltAny(ServerLevel level) {
            return IntStream.range(0, kind.inputs.length).anyMatch(k -> canSmelt(level, k));
        }

        private boolean canSmelt(ServerLevel level, int k) {
            ItemStack in = items.get(kind.inputs[k]);
            return !in.isEmpty() && (fits(k, alloyResult(level, k)) || fits(k, result(level, in)));
        }

        private boolean fits(int k, ItemStack result) {
            ItemStack out = items.get(kind.outputs[k]);
            return !result.isEmpty() && (out.isEmpty() || ItemStack.isSameItemSameComponents(out, result)
                    && out.getCount() + result.getCount() <= Math.min(getMaxStackSize(), result.getMaxStackSize()));
        }

        private void smelt(ServerLevel level, int k) {
            if (!canSmelt(level, k)) {
                return;
            }
            ItemStack in = items.get(kind.inputs[k]);
            ItemStack result = alloyResult(level, k);
            if (fits(k, result)) {
                items.get(k).shrink(1); // the alloy slot of input k
            } else {
                result = kind == Kind.UNSMELTERY ? randomUnsmelt(level, in) : result(level, in);
            }
            ItemStack out = items.get(kind.outputs[k]);
            if (out.isEmpty()) {
                items.set(kind.outputs[k], result.copy());
            } else {
                out.grow(result.getCount());
            }
            in.shrink(1);
        }

        /** What one input item turns into (without an alloy); also decides what hoppers and shift-click may put in the inputs. */
        ItemStack result(ServerLevel level, ItemStack in) {
            return switch (kind) {
                case FORGE -> forgeResult(level, in);
                case OVEN -> { // LOTRTileEntityHobbitOven.isCookResultAcceptable
                    ItemStack r = furnaceResult(level, in);
                    yield r.has(DataComponents.FOOD) || r.is(item("pipeweed")) || r.is(item("dried_reeds")) ? r : ItemStack.EMPTY;
                }
                case UNSMELTERY -> largestUnsmelt(level, in);
            };
        }

        private ItemStack furnaceResult(ServerLevel level, ItemStack in) {
            SingleRecipeInput input = new SingleRecipeInput(in);
            return smelting.getRecipeFor(input, level).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
        }

        /** LOTRTileEntityAlloyForgeBase.getSmeltingResult plus the orc/dwarven overrides. */
        private ItemStack forgeResult(ServerLevel level, ItemStack in) {
            String forge = BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock()).getPath();
            if (forge.equals("orc_forge")) {
                if (in.is(ItemTags.LOGS) && !in.is(item("charred_log"))) {
                    return new ItemStack(item("charred_log"));
                }
                if (in.is(item("ore_morgul_iron")) || in.is(item("ore_morgul_iron_mordor"))) {
                    return new ItemStack(item("orc_steel_ingot"));
                }
                if (in.is(ItemTags.MEAT)) { // old ItemFood.isWolfsFavoriteMeat
                    return new ItemStack(Items.ROTTEN_FLESH);
                }
            }
            if (forge.equals("dwarven_forge") && in.is(item("ore_mithril"))) {
                return new ItemStack(item("mithril_ingot"));
            }
            // shortcut: 26.3 has no Material, so rock/sand/clay blocks = pickaxe/shovel-mineable blocks; raw ores count as the
            // 1.7.10 ore blocks they replaced
            boolean stone = in.getItem() instanceof BlockItem b && (b.getBlock().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE)
                    || b.getBlock().defaultBlockState().is(BlockTags.MINEABLE_WITH_SHOVEL));
            boolean smeltable = stone || in.is(Tags.Items.RAW_MATERIALS) || in.is(ItemTags.LOGS)
                    || CLAY.contains(BuiltInRegistries.ITEM.getKey(in.getItem()).toString());
            return smeltable ? furnaceResult(level, in) : ItemStack.EMPTY;
        }

        private ItemStack alloyResult(ServerLevel level, int k) {
            ItemStack alloy = kind == Kind.FORGE ? items.get(k) : ItemStack.EMPTY;
            if (alloy.isEmpty()) {
                return ItemStack.EMPTY;
            }
            AlloyInput input = new AlloyInput(items.get(kind.inputs[k]), alloy);
            Block forge = getBlockState().getBlock();
            return level.recipeAccess().recipeMap().getRecipesFor(ALLOY.get(), input, level).filter(r -> r.value().forges().contains(forge))
                    .findFirst().map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
        }

        /** LOTRTileEntityUnsmeltery.getRandomUnsmeltingResult: 80% of the material, scaled by durability left and 70-100%. */
        private ItemStack randomUnsmelt(ServerLevel level, ItemStack in) {
            ItemStack largest = largestUnsmelt(level, in);
            float n = largest.getCount() * 0.8f;
            if (in.isDamageableItem()) {
                n *= (float) (in.getMaxDamage() - in.getDamageValue()) / in.getMaxDamage();
            }
            return largest.copyWithCount(Math.round(n * (0.7f + level.getRandom().nextFloat() * 0.3f)));
        }

        /** LOTRTileEntityUnsmeltery.getLargestUnsmeltingResult: the equipment material times the amount its recipe used. */
        static ItemStack largestUnsmelt(ServerLevel level, ItemStack in) {
            for (Holder<Item> material : materials(in)) {
                // canBeUnsmelted: never into a fuel (wooden tools), never a burnable block
                if (material.value().components().has(DataComponents.COOKING_FUEL)
                        || in.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().ignitedByLava()) {
                    continue;
                }
                int n = resourcesUsed(level, in.getItem(), material.value(), new HashSet<>());
                if (n > 0) {
                    return new ItemStack(material, n);
                }
            }
            return ItemStack.EMPTY;
        }

        /** LOTRTileEntityUnsmeltery.getEquipmentMaterial: the repair material of tools, weapons, armour, crossbows, mount armour. */
        private static Iterable<Holder<Item>> materials(ItemStack in) {
            Repairable repairable = in.get(DataComponents.REPAIRABLE);
            if (repairable != null && (in.has(DataComponents.TOOL) || in.has(DataComponents.WEAPON) || in.has(DataComponents.EQUIPPABLE)
                    || in.getItem() instanceof CrossbowItem)) {
                return repairable.items();
            }
            String key = BuiltInRegistries.ITEM.getKey(in.getItem()).toString();
            if (MATERIALS.containsKey(key)) {
                return List.of(BuiltInRegistries.ITEM.wrapAsHolder(BuiltInRegistries.ITEM.getValue(Identifier.parse(MATERIALS.get(key)))));
            }
            // shortcut: the port registered throwing axes and mount armour without a repairable component; their old material is
            // the lotr:repairs_<suffix> tag of the same name. Give them repairable components and this goes away.
            Matcher m = MOUNT_OR_AXE.matcher(key);
            return m.matches() ? BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id("repairs_" + m.group(1)))) : List.of();
        }

        /**
         * LOTRTileEntityUnsmeltery.determineResourcesUsed: how many {@code material} the first crafting / faction recipe making
         * {@code item} uses (divided by its result count), recursing into ingredients that are not the material themselves.
         */
        static int resourcesUsed(ServerLevel level, Item item, Item material, Set<RecipeHolder<?>> checked) {
            RecipeManager recipes = level.recipeAccess();
            if (countsFor != recipes) { // a datapack reload makes a new RecipeManager
                UNSMELT_COUNTS.clear();
                countsFor = recipes;
            }
            List<Item> key = List.of(item, material);
            Integer cached = UNSMELT_COUNTS.get(key);
            if (cached != null) {
                return cached;
            }
            List<RecipeHolder<?>> all = new ArrayList<>(recipes.recipeMap().byType(RecipeType.CRAFTING));
            all.addAll(recipes.recipeMap().byType(LOTRFactionCrafting.FACTION_CRAFTING.get()));
            ContextMap context = SlotDisplayContext.fromLevel(level);
            int count = 0;
            search:
            for (RecipeHolder<?> holder : all) {
                Recipe<?> recipe = holder.value() instanceof LOTRFactionCrafting.FactionRecipe f ? f.recipe() : holder.value();
                List<RecipeDisplay> displays = checked.contains(holder) ? List.of() : recipe.display();
                if (displays.isEmpty()) {
                    continue;
                }
                ItemStack result = displays.getFirst().result().resolveForFirstStack(context);
                if (!result.is(item)) {
                    continue;
                }
                checked.add(holder);
                int n = 0;
                for (Ingredient ingredient : recipe.placementInfo().ingredients()) {
                    if (ingredient.acceptsItem(material.builtInRegistryHolder())) {
                        n++;
                    } else {
                        for (Holder<Item> sub : ingredient.items().toList()) {
                            n += resourcesUsed(level, sub.value(), material, checked);
                        }
                    }
                }
                n /= result.getCount();
                if (n > 0) {
                    count = n;
                    break search;
                }
            }
            UNSMELT_COUNTS.put(key, count);
            return count;
        }

        @Override
        public int[] getSlotsForFace(Direction side) {
            if (side == Direction.DOWN) {
                return IntStream.concat(Arrays.stream(kind.outputs), IntStream.of(kind.fuel)).toArray();
            }
            if (side == Direction.UP) { // LOTRSlotStackSize: hoppers fill the emptiest input first
                return Arrays.stream(kind.inputs).boxed().sorted(Comparator.comparingInt(s -> items.get(s).getCount()))
                        .mapToInt(Integer::intValue).toArray();
            }
            return new int[] {kind.fuel};
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot == kind.fuel) {
                return stack.has(DataComponents.COOKING_FUEL);
            }
            return Arrays.stream(kind.inputs).anyMatch(s -> s == slot) && level instanceof ServerLevel server && !result(server, stack).isEmpty();
        }

        @Override
        public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
            return canPlaceItem(slot, stack);
        }

        @Override
        public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
            return side != Direction.DOWN || slot != kind.fuel || stack.is(Items.BUCKET);
        }

        @Override
        public int getContainerSize() {
            return items.size();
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
        protected Component getDefaultName() {
            return getBlockState().getBlock().getName();
        }

        @Override
        protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
            return new Menu(kind, containerId, inventory, this, data);
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            items = NonNullList.withSize(kind.size, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input, items);
            burnTime = input.getIntOr("burn_time", 0);
            fuelValue = input.getIntOr("fuel_value", 0);
            progress = input.getIntOr("smelt_time", 0);
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items);
            output.putInt("burn_time", burnTime);
            output.putInt("fuel_value", fuelValue);
            output.putInt("smelt_time", progress);
        }
    }

    /** LOTRContainerAlloyForge / HobbitOven / Unsmeltery: old slot positions; data = smelt progress, burn time left, fuel total. */
    public static class Menu extends AbstractContainerMenu {
        final Kind kind;
        final ContainerData data;
        private final Container container;

        Menu(Kind kind, int containerId, Inventory inventory) {
            this(kind, containerId, inventory, new SimpleContainer(kind.size), new SimpleContainerData(3));
        }

        Menu(Kind kind, int containerId, Inventory inventory, Container container, ContainerData data) {
            super(MENUS.get(kind).get(), containerId);
            checkContainerSize(container, kind.size);
            checkContainerDataCount(data, 3);
            this.kind = kind;
            this.container = container;
            this.data = data;
            Player player = inventory.player;
            // shortcut: FurnaceResultSlot pays smelting XP only for vanilla furnaces, and the old "alloy bronze" / "unsmelt"
            // achievements are not awarded; add both when the XP is stored per smelt and LOTR achievements are ported
            switch (kind) {
                case FORGE -> {
                    for (int i = 0; i < 4; i++) {
                        addSlot(new Slot(container, i, 53 + i * 18, 21));
                    }
                    for (int i = 0; i < 4; i++) {
                        addSlot(new Slot(container, i + 4, 53 + i * 18, 39));
                    }
                    for (int i = 0; i < 4; i++) {
                        addSlot(new FurnaceResultSlot(player, container, i + 8, 53 + i * 18, 85));
                    }
                    addSlot(new Slot(container, 12, 80, 129));
                }
                case OVEN -> {
                    for (int i = 0; i < 9; i++) {
                        addSlot(new Slot(container, i, 8 + i * 18, 21));
                    }
                    for (int i = 0; i < 9; i++) {
                        addSlot(new FurnaceResultSlot(player, container, i + 9, 8 + i * 18, 67));
                    }
                    addSlot(new Slot(container, 18, 80, 111));
                }
                case UNSMELTERY -> {
                    addSlot(new Slot(container, 0, 56, 17));
                    addSlot(new Slot(container, 1, 56, 53));
                    addSlot(new FurnaceResultSlot(player, container, 2, 116, 35));
                }
            }
            addStandardInventorySlots(inventory, 8, kind.invY);
            addDataSlots(data);
        }

        @Override
        public boolean stillValid(Player player) {
            return container.stillValid(player);
        }

        /** The old transferStackInSlot: outputs and machine slots go to the player; player items to inputs, fuel, or across. */
        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem(), original = stack.copy();
            int inv = kind.size, hotbar = inv + 27, end = inv + 36;
            if (Arrays.stream(kind.outputs).anyMatch(s -> s == index)) {
                if (!moveItemStackTo(stack, inv, end, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stack, original);
            } else if (index >= inv) {
                // shortcut: the client has no recipes, so it predicts "not an input" and the server's slot sync corrects it
                boolean input = container instanceof Machine m && m.getLevel() instanceof ServerLevel server && !m.result(server, stack).isEmpty();
                boolean moved = input ? moveItemStackTo(stack, kind.inputs[0], kind.inputs[kind.inputs.length - 1] + 1, false)
                        : stack.has(DataComponents.COOKING_FUEL) ? moveItemStackTo(stack, kind.fuel, kind.fuel + 1, false)
                        : index < hotbar ? moveItemStackTo(stack, hotbar, end, false) : moveItemStackTo(stack, inv, hotbar, false);
                if (!moved) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, inv, end, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stack.getCount() == original.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
            return original;
        }
    }

    /** Input item (lower slot) and alloy item (the slot above it). */
    public record AlloyInput(ItemStack input, ItemStack alloy) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return index == 0 ? input : alloy;
        }

        @Override
        public int size() {
            return 2;
        }
    }

    /** One old getAlloySmeltingResult rule: input + alloy -> result, in the listed forges; bronze also takes the slots swapped. */
    public record AlloyRecipe(List<Block> forges, Ingredient input, Ingredient alloy, boolean eitherOrder, ItemStackTemplate result)
            implements Recipe<AlloyInput> {
        static final MapCodec<AlloyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().listOf().fieldOf("forges").forGetter(AlloyRecipe::forges),
                Ingredient.CODEC.fieldOf("input").forGetter(AlloyRecipe::input),
                Ingredient.CODEC.fieldOf("alloy").forGetter(AlloyRecipe::alloy),
                Codec.BOOL.optionalFieldOf("either_order", false).forGetter(AlloyRecipe::eitherOrder),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(AlloyRecipe::result)).apply(i, AlloyRecipe::new));
        static final StreamCodec<RegistryFriendlyByteBuf, AlloyRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.BLOCK).apply(ByteBufCodecs.list()), AlloyRecipe::forges,
                Ingredient.CONTENTS_STREAM_CODEC, AlloyRecipe::input, Ingredient.CONTENTS_STREAM_CODEC, AlloyRecipe::alloy,
                ByteBufCodecs.BOOL, AlloyRecipe::eitherOrder, ItemStackTemplate.STREAM_CODEC, AlloyRecipe::result, AlloyRecipe::new);

        @Override
        public boolean matches(AlloyInput in, Level level) {
            return input.test(in.input()) && alloy.test(in.alloy()) || eitherOrder && input.test(in.alloy()) && alloy.test(in.input());
        }

        @Override
        public ItemStack assemble(AlloyInput in) {
            return result.create();
        }

        @Override
        public boolean isSpecial() { // no recipe book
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
        public RecipeSerializer<AlloyRecipe> getSerializer() {
            return ALLOY_SERIALIZER.get();
        }

        @Override
        public RecipeType<AlloyRecipe> getType() {
            return ALLOY.get();
        }

        @Override
        public PlacementInfo placementInfo() {
            return PlacementInfo.NOT_PLACEABLE;
        }

        @Override
        public RecipeBookCategory recipeBookCategory() {
            return RecipeBookCategories.FURNACE_MISC;
        }
    }
}
