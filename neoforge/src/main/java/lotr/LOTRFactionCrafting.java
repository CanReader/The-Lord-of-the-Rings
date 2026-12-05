package lotr;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Faction crafting tables (LOTRContainerCraftingTable): lotr:faction_shaped / lotr:faction_shapeless recipes are vanilla
 * shaped/shapeless JSON plus a "table" block id. Their type is lotr:faction_crafting, so the vanilla crafting table (which
 * only looks up RecipeType.CRAFTING) never crafts them, and a faction table only crafts the ones naming its own block.
 */
@Mod(LOTR.MODID)
public class LOTRFactionCrafting {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, LOTR.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, LOTR.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<FactionRecipe>> FACTION_CRAFTING =
            RECIPE_TYPES.register("faction_crafting", RecipeType::simple);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FactionRecipe>> FACTION_SHAPED =
            RECIPE_SERIALIZERS.register("faction_shaped", () -> serializer(ShapedRecipe.MAP_CODEC, ShapedRecipe.STREAM_CODEC));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FactionRecipe>> FACTION_SHAPELESS =
            RECIPE_SERIALIZERS.register("faction_shapeless", () -> serializer(ShapelessRecipe.MAP_CODEC, ShapelessRecipe.STREAM_CODEC));

    public LOTRFactionCrafting(IEventBus modBus) {
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
    }

    /** The vanilla codecs with one extra "table" field next to them. */
    @SuppressWarnings("unchecked")
    private static <R extends CraftingRecipe> RecipeSerializer<FactionRecipe> serializer(MapCodec<R> codec, StreamCodec<RegistryFriendlyByteBuf, R> stream) {
        return new RecipeSerializer<>(
                RecordCodecBuilder.mapCodec(i -> i.group(
                        BuiltInRegistries.BLOCK.byNameCodec().fieldOf("table").forGetter(FactionRecipe::table),
                        codec.forGetter(r -> (R) r.recipe())).apply(i, FactionRecipe::new)),
                StreamCodec.composite(ByteBufCodecs.registry(Registries.BLOCK), FactionRecipe::table, stream, r -> (R) r.recipe(), FactionRecipe::new));
    }

    /** A vanilla shaped/shapeless recipe that only the faction table {@code table} crafts. */
    public record FactionRecipe(Block table, CraftingRecipe recipe) implements Recipe<CraftingInput> {
        @Override
        public boolean matches(CraftingInput input, Level level) {
            return recipe.matches(input, level);
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            return recipe.assemble(input);
        }

        // special = never learnable, so it stays out of the vanilla recipe book (display() is empty too) and the
        // limitedCrafting gamerule cannot lock it behind a recipe book entry it can never get
        @Override
        public boolean isSpecial() {
            return true;
        }

        @Override
        public boolean showNotification() {
            return recipe.showNotification();
        }

        @Override
        public String group() {
            return recipe.group();
        }

        @Override
        public RecipeSerializer<FactionRecipe> getSerializer() {
            return (recipe instanceof ShapedRecipe ? FACTION_SHAPED : FACTION_SHAPELESS).get();
        }

        @Override
        public RecipeType<FactionRecipe> getType() {
            return FACTION_CRAFTING.get();
        }

        @Override
        public PlacementInfo placementInfo() {
            return recipe.placementInfo();
        }

        @Override
        public RecipeBookCategory recipeBookCategory() {
            return recipe.recipeBookCategory();
        }
    }

    /**
     * Server-side vanilla CraftingMenu that crafts only its table's faction recipes. It keeps MenuType.CRAFTING and the vanilla
     * slot layout, so the client opens the plain vanilla CraftingMenu/CraftingScreen titled with the table's name.
     */
    public static class Menu extends CraftingMenu {
        private final ContainerLevelAccess access;
        private final Block table;
        private boolean placingRecipe;

        public Menu(int containerId, Inventory inventory, ContainerLevelAccess access, Block table) {
            super(containerId, inventory, access);
            this.access = access;
            this.table = table;
        }

        private Optional<RecipeHolder<FactionRecipe>> find(ServerLevel level, CraftingInput input) {
            return level.recipeAccess().recipeMap().getRecipesFor(FACTION_CRAFTING.get(), input, level)
                    .filter(r -> r.value().table() == table).findFirst();
        }

        /** CraftingMenu.slotChangedCraftingGrid with the faction lookup instead of RecipeType.CRAFTING. */
        private void updateResult(ServerLevel level) {
            CraftingInput input = craftSlots.asCraftInput();
            ServerPlayer player = (ServerPlayer) owner();
            ItemStack result = find(level, input).filter(r -> resultSlots.setRecipeUsed(player, r)).map(r -> r.value().assemble(input))
                    .filter(stack -> stack.isItemEnabled(level.enabledFeatures())).orElse(ItemStack.EMPTY);
            resultSlots.setItem(0, result);
            setRemoteSlot(0, result);
            player.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), 0, result));
        }

        @Override
        public void slotsChanged(Container container) {
            if (!placingRecipe) {
                access.execute((level, pos) -> {
                    if (level instanceof ServerLevel serverLevel) {
                        updateResult(serverLevel);
                    }
                });
            }
        }

        @Override
        public void beginPlacingRecipe() {
            placingRecipe = true;
        }

        @Override
        public void finishPlacingRecipe(ServerLevel level, RecipeHolder<CraftingRecipe> recipe) {
            placingRecipe = false;
            updateResult(level);
        }

        @Override
        public boolean stillValid(Player player) {
            return stillValid(access, player, table);
        }

        // Called by the CraftingMenu constructor, before table is set; the slot only reads it later, in onTake.
        @Override
        protected Slot addResultSlot(Player player, int x, int y) {
            return addSlot(new ResultSlot(player, craftSlots, resultSlots, 0, x, y) {
                /** Vanilla ResultSlot.onTake, but the remainders come from the faction recipe (vanilla looks up RecipeType.CRAFTING). */
                @Override
                public void onTake(Player taker, ItemStack carried) {
                    checkTakeAchievements(carried);
                    var grid = Menu.this.craftSlots;
                    CraftingInput.Positioned positioned = grid.asPositionedCraftInput();
                    CraftingInput input = positioned.input();
                    CommonHooks.setCraftingPlayer(taker);
                    NonNullList<ItemStack> remaining = taker.level() instanceof ServerLevel level
                            ? find(level, input).map(r -> r.value().recipe().getRemainingItems(input))
                                    .orElseGet(() -> CraftingRecipe.defaultCraftingReminder(input))
                            : CraftingRecipe.defaultCraftingReminder(input);
                    CommonHooks.setCraftingPlayer(null);

                    for (int y = 0; y < input.height(); y++) {
                        for (int x = 0; x < input.width(); x++) {
                            int slot = x + positioned.left() + (y + positioned.top()) * grid.getWidth();
                            ItemStack itemStack = grid.getItem(slot);
                            ItemStack replacement = remaining.get(x + y * input.width());
                            if (!itemStack.isEmpty()) {
                                grid.removeItem(slot, 1);
                                itemStack = grid.getItem(slot);
                            }

                            if (!replacement.isEmpty()) {
                                if (itemStack.isEmpty()) {
                                    grid.setItem(slot, replacement);
                                } else if (ItemStack.isSameItemSameComponents(itemStack, replacement)) {
                                    replacement.grow(itemStack.getCount());
                                    grid.setItem(slot, replacement);
                                } else if (!taker.getInventory().add(replacement)) {
                                    taker.drop(replacement, false, Prediction.PREDICTED);
                                }
                            }
                        }
                    }
                }
            });
        }
    }
}
