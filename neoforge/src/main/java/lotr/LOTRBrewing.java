package lotr;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.RecipeMatcher;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * 1.7.10 LOTRItemMug drinks: vessel, brew strength and poison as data components (the old item damage was vessel*100 +
 * strength), alcohol tolerance as a player attachment, vessel filling/milking, and the vessel/poison crafting recipes.
 */
@Mod(LOTR.MODID)
public class LOTRBrewing {
    public static final String[] STRENGTH_NAMES = {"weak", "light", "moderate", "strong", "potent"};
    private static final float[] STRENGTHS = {0.25f, 0.5f, 1.0f, 2.0f, 3.0f};
    private static final float[] FOOD_STRENGTHS = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f};

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, LOTR.MODID);
    /** Absent = MUG, like old damage 0. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Vessel>> VESSEL = COMPONENTS.registerComponentType("vessel",
            b -> b.persistent(Vessel.CODEC).networkSynchronized(Vessel.STREAM_CODEC));
    /** Index into STRENGTH_NAMES; absent = weak, like old damage % 100 == 0. Only brewable drinks read it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DRINK_STRENGTH = COMPONENTS.registerComponentType(
            "drink_strength", b -> b.persistent(ExtraCodecs.intRange(0, 4)).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** Old PoisonDrink + PoisonerUUID NBT: present = poisoned; NIL_UUID = poisoner unknown (visible to everyone, as in 1.7.10). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> POISONER = COMPONENTS.registerComponentType("poisoner",
            b -> b.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, LOTR.MODID);
    /** LOTRPlayerData.alcoholTolerance (kept across death like the old level data). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> ALCOHOL_TOLERANCE = ATTACHMENTS.register("alcohol_tolerance",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("value")).copyOnDeath().build());

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, LOTR.MODID);

    static {
        SERIALIZERS.register("vessel_drink", () -> VesselDrinkRecipe.SERIALIZER);
        SERIALIZERS.register("poison_drink", () -> PoisonDrinkRecipe.SERIALIZER);
    }

    public LOTRBrewing(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        SERIALIZERS.register(modBus);
        // LOTRPlayerData.decreaseAlcoholTolerance: -1 every 24000 player ticks
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            Player p = e.getEntity();
            int tolerance = p.getData(ALCOHOL_TOLERANCE);
            if (!p.level().isClientSide() && p.tickCount % 24000 == 0 && tolerance > 0) {
                p.setData(ALCOHOL_TOLERANCE, tolerance - 1);
            }
        });
        // LOTREventHandler.onEntityInteract: an empty vessel on a cow gives milk in that vessel
        // shortcut: zebras also gave milk; add LOTREntityZebra here when it is ported
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            Vessel v = Vessel.ofEmpty(e.getItemStack());
            if (v != null && e.getTarget() instanceof AbstractCow) {
                Player p = e.getEntity();
                p.setItemInHand(e.getHand(), ItemUtils.createFilledResult(e.getItemStack(), p, inVessel(new ItemStack(item("mug_milk")), v)));
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
        // LOTREventHandler.onItemUseFinish: any poisoned drink poisons whoever finishes it
        // shortcut: vanilla poison stands in for the LOTR killing poison (can kill); swap when that effect is ported
        NeoForge.EVENT_BUS.addListener(LivingEntityUseItemEvent.Finish.class, e -> {
            if (!e.getEntity().level().isClientSide() && e.getItem().has(POISONER.get())) {
                e.getEntity().addEffect(new MobEffectInstance(MobEffects.POISON, 300));
            }
        });
    }

    static Item item(String path) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(LOTR.MODID, path));
    }

    public static int strength(ItemStack drink) {
        return drink.getOrDefault(DRINK_STRENGTH.get(), 0);
    }

    /** Weak (0) is stored as no component, so a weak brew equals a freshly made drink. */
    public static ItemStack withStrength(ItemStack drink, int strength) {
        if (strength == 0) {
            drink.remove(DRINK_STRENGTH);
        } else {
            drink.set(DRINK_STRENGTH, strength);
        }
        return drink;
    }

    /** LOTRItemMug.setVessel(..., correctItem=true): a mug of water in a bottle is the vanilla water bottle. */
    public static ItemStack inVessel(ItemStack drink, Vessel v) {
        if (v == Vessel.BOTTLE && drink.is(item("mug_water"))) {
            return PotionContents.createItemStack(Items.POTION, Potions.WATER);
        }
        if (v == Vessel.MUG) {
            drink.remove(VESSEL);
        } else {
            drink.set(VESSEL, v);
        }
        return drink;
    }

    /** LOTRItemMug.getEquivalentDrink: the vanilla water bottle counts as a mug of water in a bottle. */
    public static ItemStack equivalent(ItemStack stack) {
        if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            ItemStack water = new ItemStack(item("mug_water"));
            water.set(VESSEL, Vessel.BOTTLE);
            return water;
        }
        return stack;
    }

    /** LOTRItemMug.Vessel; serialized names match the drink_&lt;name&gt; vessel textures. */
    public enum Vessel implements StringRepresentable {
        MUG("mug", "lotr:mug"), CLAY("clay", "lotr:ceramic_mug"), GOBLET_GOLD("goblet_gold", "lotr:goblet_gold"),
        GOBLET_SILVER("goblet_silver", "lotr:goblet_silver"), GOBLET_COPPER("goblet_copper", "lotr:goblet_copper"),
        GOBLET_WOOD("goblet_wood", "lotr:goblet_wood"), SKULL("skull", "lotr:skull_cup"), GLASS("glass", "lotr:wine_glass"),
        BOTTLE("bottle", "minecraft:glass_bottle"), SKIN("skin", "lotr:waterskin"), HORN("horn", "lotr:ale_horn"),
        HORN_GOLD("horn_gold", "lotr:ale_horn_gold");

        public static final Codec<Vessel> CODEC = StringRepresentable.fromEnum(Vessel::values);
        public static final StreamCodec<ByteBuf, Vessel> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);
        private final String name;
        private final Identifier empty;

        Vessel(String name, String empty) {
            this.name = name;
            this.empty = Identifier.parse(empty);
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public Item empty() {
            return BuiltInRegistries.ITEM.getValue(empty);
        }

        public static @Nullable Vessel ofEmpty(ItemStack stack) {
            for (Vessel v : values()) {
                if (stack.is(v.empty())) {
                    return v;
                }
            }
            return null;
        }

        public static Vessel of(ItemStack drink) {
            return equivalent(drink).getOrDefault(VESSEL.get(), MUG);
        }
    }

    /** LOTRItemMug (full): drinking applies food, alcohol and effects scaled by brew strength and returns the empty vessel. */
    public static class Drink extends Item {
        public final boolean brewable;
        public final float alcohol;
        private final boolean foodDrink;
        private int nutrition;
        private float saturation;
        private final List<MobEffectInstance> effects = new ArrayList<>();
        private float damage;
        private boolean milk, cure, morgul, explosive;

        public Drink(Item.Properties p, boolean brewable, float alcohol, boolean foodDrink) {
            super(p);
            this.brewable = brewable;
            this.alcohol = alcohol;
            this.foodDrink = foodDrink;
        }

        public Drink stats(int nutrition, float saturation) {
            this.nutrition = nutrition;
            this.saturation = saturation;
            return this;
        }

        public Drink effect(Holder<MobEffect> effect, int seconds) {
            effects.add(new MobEffectInstance(effect, seconds * 20));
            return this;
        }

        public Drink damage(float damage) {
            this.damage = damage;
            return this;
        }

        /** setCuresEffects: milk. */
        public Drink milk() {
            milk = true;
            return this;
        }

        /** Athelas brew / Tauredain cure: removes every harmful effect. */
        public Drink cure() {
            cure = true;
            return this;
        }

        /** LOTRItemMugMorgulDraught for a player not aligned to Mordor: no listed effects, poison 5 s instead. */
        public Drink morgul() {
            morgul = true;
            return this;
        }

        /** LOTRItemMugTermite: 1 in 6 explodes. */
        public Drink explosive() {
            explosive = true;
            return this;
        }

        private float strength(ItemStack stack) {
            return brewable ? STRENGTHS[LOTRBrewing.strength(stack)] : 1f;
        }

        private List<MobEffectInstance> effects(float strength) {
            return effects.stream().map(e -> new MobEffectInstance(e.getEffect(), (int) (e.getDuration() * strength))).toList();
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            return foodDrink && !player.canEat(false) ? InteractionResult.FAIL : super.use(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            Vessel vessel = Vessel.of(stack);
            float strength = strength(stack);
            float foodStrength = brewable ? FOOD_STRENGTHS[LOTRBrewing.strength(stack)] : 1f;
            ItemStack result = super.finishUsingItem(stack, level, user);
            if (level instanceof ServerLevel server) {
                if (user instanceof Player player) {
                    if (player.canEat(false)) {
                        player.getFoodData().eat(Math.round(nutrition * foodStrength), saturation * foodStrength);
                    }
                    if (alcohol > 0) {
                        drunk(player, alcohol * strength, level.getRandom());
                    }
                }
                if (!morgul) {
                    effects(strength).forEach(user::addEffect);
                }
                if (damage > 0) {
                    user.hurtServer(server, level.damageSources().magic(), damage * strength);
                }
                if (milk) {
                    user.removeAllEffects();
                }
                if (cure) {
                    List.copyOf(user.getActiveEffects()).stream().filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                            .forEach(e -> user.removeEffect(e.getEffect()));
                }
                if (morgul) {
                    // shortcut: Mordor-aligned players got the listed effects (night vision) instead; needs the alignment system
                    user.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
                }
                if (explosive && level.getRandom().nextInt(6) == 0) {
                    level.explode(null, user.getX(), user.getY(), user.getZ(), 3.0f, Level.ExplosionInteraction.NONE);
                }
            }
            if (user instanceof Player p && p.hasInfiniteMaterials()) {
                return result;
            }
            ItemStack empty = new ItemStack(vessel.empty());
            if (result.isEmpty()) {
                return empty;
            }
            user.handleExtraItemsCreatedOnUse(empty);
            return result;
        }

        /** LOTRItemMug.onEaten alcohol: chance and nausea length grow with strength, each drink raises tolerance. */
        private static void drunk(Player player, float power, RandomSource random) {
            int tolerance = player.getData(ALCOHOL_TOLERANCE);
            if (tolerance > 0) {
                power *= (float) Math.pow(0.99, tolerance);
            }
            int duration;
            if (random.nextFloat() < power && (duration = (int) (60f * (1f + random.nextFloat() * 0.5f) * power)) >= 1) {
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, duration * 20));
                player.setData(ALCOHOL_TOLERANCE, tolerance + Math.round(duration / 20f));
            }
        }

        @Override
        public void onCraftedBy(ItemStack stack, Player player) {
            if (Util.NIL_UUID.equals(stack.get(POISONER.get()))) {
                stack.set(POISONER, player.getUUID());
            }
            super.onCraftedBy(stack, player);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
            if (brewable) {
                float strength = strength(stack);
                out.accept(Component.translatable("item.lotr.drink." + STRENGTH_NAMES[LOTRBrewing.strength(stack)]).withStyle(ChatFormatting.GRAY));
                if (alcohol > 0) {
                    float f = alcohol * strength * 10f;
                    ChatFormatting c = f < 2 ? ChatFormatting.GREEN : f < 5 ? ChatFormatting.YELLOW : f < 10 ? ChatFormatting.GOLD
                            : f < 20 ? ChatFormatting.RED : ChatFormatting.DARK_RED;
                    out.accept(Component.translatable("item.lotr.drink.alcoholicity").append(String.format(Locale.ROOT, ": %.2f%%", f)).withStyle(c));
                }
                PotionContents.addPotionTooltip(effects(strength), out, 1f, context.tickRate());
            }
            if (explosive) {
                out.accept(Component.translatable("item.lotr.drink.explode").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    /** LOTRItemVessel: right-click on a water source fills it with water. */
    public static class VesselItem extends Item {
        public VesselItem(Item.Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() != HitResult.Type.BLOCK) {
                return InteractionResult.PASS;
            }
            BlockPos pos = hit.getBlockPos();
            if (!level.mayInteract(player, pos) || !level.getFluidState(pos).is(FluidTags.WATER)) {
                return InteractionResult.PASS;
            }
            // shortcut: vanilla bottle-fill sound instead of lotr:item.mug_fill (needs a sounds.json entry)
            level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.5f,
                    0.8f + level.getRandom().nextFloat() * 0.4f);
            ItemStack water = inVessel(new ItemStack(item("mug_water")), Vessel.ofEmpty(stack));
            return InteractionResult.SUCCESS.heldItemTransformedTo(ItemUtils.createFilledResult(stack, player, water));
        }
    }

    /** LOTRVesselRecipes: a base (an empty vessel, or a base drink in any vessel) plus shapeless ingredients; the result keeps the vessel. */
    public static class VesselDrinkRecipe extends CustomRecipe {
        public static final MapCodec<VesselDrinkRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC.optionalFieldOf("base").forGetter(r -> r.base),
                Ingredient.CODEC.listOf().fieldOf("ingredients").forGetter(r -> r.ingredients),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result)
        ).apply(i, VesselDrinkRecipe::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, VesselDrinkRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC), r -> r.base,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.ingredients,
                ItemStackTemplate.STREAM_CODEC, r -> r.result,
                VesselDrinkRecipe::new);
        public static final RecipeSerializer<VesselDrinkRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);
        private final Optional<Ingredient> base;
        private final List<Ingredient> ingredients;
        private final ItemStackTemplate result;

        public VesselDrinkRecipe(Optional<Ingredient> base, List<Ingredient> ingredients, ItemStackTemplate result) {
            this.base = base;
            this.ingredients = ingredients;
            this.result = result;
        }

        private @Nullable Vessel baseVessel(ItemStack stack) {
            ItemStack drink = equivalent(stack);
            return base.map(b -> b.test(drink) ? Vessel.of(drink) : null).orElseGet(() -> Vessel.ofEmpty(stack));
        }

        /** The base slot's vessel when the other stacks match the ingredients, else null. */
        private @Nullable Vessel match(CraftingInput input) {
            if (input.ingredientCount() != ingredients.size() + 1) {
                return null;
            }
            List<ItemStack> stacks = input.items().stream().filter(s -> !s.isEmpty()).toList();
            for (int i = 0; i < stacks.size(); i++) {
                Vessel v = baseVessel(stacks.get(i));
                List<ItemStack> rest = new ArrayList<>(stacks);
                rest.remove(i);
                if (v != null && RecipeMatcher.findMatches(rest, ingredients) != null) {
                    return v;
                }
            }
            return null;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return match(input) != null;
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            Vessel v = match(input);
            return v == null ? ItemStack.EMPTY : inVessel(result.create(), v);
        }

        @Override
        public RecipeSerializer<VesselDrinkRecipe> getSerializer() {
            return SERIALIZER;
        }
    }

    /** LOTRRecipesPoisonDrinks: one full drink + one poison = the drink poisoned by the crafting player (set in Drink.onCraftedBy). */
    public static class PoisonDrinkRecipe extends CustomRecipe {
        public static final MapCodec<PoisonDrinkRecipe> MAP_CODEC = Ingredient.CODEC.fieldOf("poison").xmap(PoisonDrinkRecipe::new, r -> r.poison);
        public static final StreamCodec<RegistryFriendlyByteBuf, PoisonDrinkRecipe> STREAM_CODEC =
                Ingredient.CONTENTS_STREAM_CODEC.map(PoisonDrinkRecipe::new, r -> r.poison);
        public static final RecipeSerializer<PoisonDrinkRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);
        private final Ingredient poison;

        public PoisonDrinkRecipe(Ingredient poison) {
            this.poison = poison;
        }

        /** LOTRPoisonedDrinks.canPoison: any full drink, the vanilla water bottle included. */
        private static boolean canPoison(ItemStack stack) {
            return equivalent(stack).getItem() instanceof Drink;
        }

        private @Nullable ItemStack drink(CraftingInput input) {
            ItemStack drink = null;
            boolean hasPoison = false;
            for (ItemStack s : input.items()) {
                if (s.isEmpty()) {
                    continue;
                }
                if (canPoison(s) && drink == null) {
                    drink = s;
                } else if (poison.test(s) && !hasPoison) {
                    hasPoison = true;
                } else {
                    return null;
                }
            }
            return hasPoison ? drink : null;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return drink(input) != null;
        }

        @Override
        public ItemStack assemble(CraftingInput input) {
            ItemStack drink = drink(input);
            if (drink == null) {
                return ItemStack.EMPTY;
            }
            ItemStack result = drink.copyWithCount(1);
            // shortcut: a poisoned water bottle keeps NIL_UUID (seen by everyone) since only LOTR drinks get onCraftedBy
            result.set(POISONER, Util.NIL_UUID);
            return result;
        }

        @Override
        public RecipeSerializer<PoisonDrinkRecipe> getSerializer() {
            return SERIALIZER;
        }
    }
}
