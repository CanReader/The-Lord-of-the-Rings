package lotr;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Drinks, drink vessels and the foods LOTRFood does not cover (1.7.10 LOTRItemMug/Vessel/Stew/EntDraught and friends).
 * Each drink is one item in a mug at "moderate" brew strength (x1.0, i.e. the raw old numbers); vessel and strength
 * variants are not ported. Faction alignment does not exist yet, so alignment-dependent items act as for an unaligned player.
 */
@Mod(LOTR.MODID)
public class LOTRFoodDrink {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    /** 1.7.10 Potion.isBadEffect set plus the newer harmful vanilla effects. */
    private static final HolderSet<MobEffect> HARMFUL = HolderSet.direct(MobEffects.SLOWNESS, MobEffects.MINING_FATIGUE,
        MobEffects.INSTANT_DAMAGE, MobEffects.NAUSEA, MobEffects.BLINDNESS, MobEffects.HUNGER, MobEffects.WEAKNESS, MobEffects.POISON,
        MobEffects.WITHER, MobEffects.LEVITATION, MobEffects.UNLUCK, MobEffects.DARKNESS, MobEffects.WIND_CHARGED, MobEffects.WEAVING,
        MobEffects.OOZING, MobEffects.INFESTED);

    /** Empty vessels (LOTRItemVessel); filling with water and placing as mug blocks are not ported. */
    public static final DeferredItem<Item> MUG = ITEMS.registerSimpleItem("mug");

    static {
        for (String v : new String[] {"ceramic_mug", "goblet_gold", "goblet_silver", "goblet_copper", "goblet_wood", "skull_cup",
            "wine_glass", "waterskin", "ale_horn", "ale_horn_gold"}) {
            ITEMS.registerSimpleItem(v);
        }

        // LOTRItemMug(full, food) drinks: water/milk/remedy are always drinkable, food drinks need hunger
        drink("mug_water", Item::new, MUG, null);
        drink("mug_milk", Item::new, MUG, null, ClearAllStatusEffectsConsumeEffect.INSTANCE);
        drink("mug_tauredain_cure", Item::new, MUG, null, new RemoveStatusEffectsConsumeEffect(HARMFUL));
        juice("mug_chocolate", 6, 0.6f);
        juice("mug_mango_juice", 6, 0.6f);
        juice("mug_blueberry_juice", 5, 0.5f);
        juice("mug_blackberry_juice", 5, 0.5f);
        juice("mug_raspberry_juice", 5, 0.5f);
        juice("mug_cranberry_juice", 5, 0.5f);
        juice("mug_elderberry_juice", 5, 0.5f);
        juice("mug_orange_juice", 6, 0.6f);
        juice("mug_lemonade", 5, 0.3f);
        juice("mug_apple_juice", 6, 0.6f);
        juice("mug_red_grape_juice", 5, 0.5f);
        juice("mug_white_grape_juice", 5, 0.5f);
        juice("mug_pomegranate_juice", 6, 0.6f);

        // LOTRItemMug(alcoholicity) brews
        brew("mug_ale", Item::new, 0.3f, 3, 0.3f);
        brew("mug_miruvor", Item::new, 0f, 8, 0.8f, eff(MobEffects.STRENGTH, 40), eff(MobEffects.SPEED, 40));
        brew("mug_orc_draught", p -> new Drink(p, 2, false), 0f, 6, 0.6f, eff(MobEffects.STRENGTH, 60), eff(MobEffects.SPEED, 60));
        brew("mug_mead", Item::new, 0.6f, 4, 0.4f);
        brew("mug_red_wine", Item::new, 1.0f, 4, 0.4f);
        brew("mug_cider", Item::new, 0.3f, 4, 0.4f);
        brew("mug_perry", Item::new, 0.3f, 4, 0.4f);
        brew("mug_cherry_liqueur", Item::new, 1.0f, 3, 0.3f);
        brew("mug_rum", Item::new, 1.5f, 3, 0.3f);
        drink("mug_athelas_brew", Item::new, MUG, fp(6, 0.6f, true),
            apply(eff(MobEffects.STRENGTH, 120), eff(MobEffects.REGENERATION, 60)), new RemoveStatusEffectsConsumeEffect(HARMFUL));
        brew("mug_dwarven_tonic", Item::new, 0.2f, 4, 0.4f, eff(MobEffects.NIGHT_VISION, 240));
        brew("mug_dwarven_ale", Item::new, 0.4f, 3, 0.3f);
        brew("mug_vodka", Item::new, 1.75f, 3, 0.3f);
        brew("mug_maple_beer", Item::new, 0.4f, 4, 0.6f);
        brew("mug_araq", Item::new, 1.4f, 4, 0.4f);
        brew("mug_carrot_wine", Item::new, 0.8f, 3, 0.4f);
        brew("mug_banana_beer", Item::new, 0.5f, 4, 0.6f);
        brew("mug_melon_liqueur", Item::new, 1.0f, 3, 0.3f);
        brew("mug_cactus_liqueur", Item::new, 0.8f, 2, 0.3f);
        brew("mug_torog_draught", Item::new, 0.6f, 6, 0.6f, eff(MobEffects.STRENGTH, 90));
        brew("mug_lemon_liqueur", Item::new, 1.0f, 3, 0.3f);
        brew("mug_lime_liqueur", Item::new, 1.0f, 3, 0.3f);
        brew("mug_tauredain_cocoa", Item::new, 0f, 6, 0.6f, eff(MobEffects.STRENGTH, 40), eff(MobEffects.SPEED, 40));
        brew("mug_corn_liquor", Item::new, 1.0f, 3, 0.3f);
        brew("mug_white_wine", Item::new, 0.9f, 4, 0.4f);
        // unaligned behaviour: Mordor-aligned players got night vision 300s instead of poison
        brew("mug_morgul_draught", p -> new Drink(p, 3, false), 0f, 4, 0.4f, eff(MobEffects.POISON, 5));
        brew("mug_plum_kvass", Item::new, 0.2f, 4, 0.4f);
        brew("mug_termite_tequila", p -> new Drink(p, 0, true), 1.5f, 3, 0.3f);
        brew("mug_sour_milk", Item::new, 0.2f, 5, 0.5f);
        brew("mug_pomegranate_wine", Item::new, 0.9f, 4, 0.4f);

        // LOTRItemEntDraught variants return a bowl; the golden one's Huorn summoning is not ported
        Supplier<Item> bowl = () -> Items.BOWL;
        drink("ent_draught_green", Item::new, bowl, null,
            apply(eff(MobEffects.SPEED, 120), eff(MobEffects.HASTE, 120), eff(MobEffects.STRENGTH, 120)));
        drink("ent_draught_brown", Item::new, bowl, fp(20, 3.0f, true));
        drink("ent_draught_gold", Item::new, bowl, null);
        drink("ent_draught_yellow", Item::new, bowl, null, apply(eff(MobEffects.REGENERATION, 60)));
        drink("ent_draught_red", Item::new, bowl, null, apply(eff(MobEffects.FIRE_RESISTANCE, 180)));
        drink("ent_draught_silver", Item::new, bowl, null, apply(eff(MobEffects.NIGHT_VISION, 180)));
        drink("ent_draught_blue", Item::new, bowl, null, apply(eff(MobEffects.WATER_BREATHING, 150)));
        // shortcut: vanilla poison stands in for the LOTR killing poison (which could kill); swap when that effect is ported
        drink("bottle_poison", Item::new, () -> Items.GLASS_BOTTLE, null, apply(eff(MobEffects.POISON, 15)));

        // LOTRItemFood / LOTRItemStew: old (heal, saturation modifier) map directly to FoodProperties
        food("maggoty_bread", 4, 0.5f, new ApplyStatusEffectsConsumeEffect(eff(MobEffects.HUNGER, 20), 0.4f));
        food("lion_raw", 3, 0.3f);
        food("lion_cooked", 8, 0.8f);
        food("zebra_raw", 2, 0.1f);
        food("zebra_cooked", 6, 0.6f);
        food("rhino_raw", 2, 0.1f);
        food("rhino_cooked", 7, 0.4f);
        food("camel_raw", 2, 0.2f);
        food("camel_cooked", 6, 0.6f);
        food("hobbit_pancake_maple_syrup", 5, 0.6f);
        food("grape_red", 2, 0.2f);
        food("grape_white", 2, 0.2f);
        food("marzipan_chocolate", 8, 0.8f);
        food("pomegranate", 4, 0.3f);
        food("salted_flesh", 6, 0.6f);
        food("raisins", 1, 0.1f);
        food("mushroom_pie", 8, 0.3f);
        // unaligned behaviour of LOTRItemManFlesh: only orc/troll-aligned players got 6/0.6 food from it
        ITEMS.registerSimpleItem("man_flesh",
            p -> p.food(fp(0, 0f, false), Consumables.defaultFood().onConsume(apply(eff(MobEffects.HUNGER, 30))).build()));
        for (Object[] s : new Object[][] {{"rabbit_stew", 10, 0.8f}, {"maple_syrup", 2, 0.1f}, {"torog_stew", 8, 0.6f},
            {"leek_soup", 8, 0.8f}, {"melon_soup", 5, 0.5f}}) {
            ITEMS.registerSimpleItem((String) s[0], p -> p.stacksTo(1).food(fp((int) s[1], (float) s[2], false)).usingConvertsTo(Items.BOWL));
        }

        // plain items: conker throwing, salting soil and opening crackers are not ported
        ITEMS.registerSimpleItem("chestnut", p -> p.stacksTo(16));
        ITEMS.registerSimpleItem("salt");
        for (String c : new String[] {"red", "blue", "green", "silver", "gold"}) {
            ITEMS.registerSimpleItem("dale_cracker_" + c, p -> p.stacksTo(1));
        }
    }

    public LOTRFoodDrink(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static MobEffectInstance eff(Holder<MobEffect> effect, int seconds) {
        return new MobEffectInstance(effect, seconds * 20);
    }

    private static ConsumeEffect apply(MobEffectInstance... effects) {
        return new ApplyStatusEffectsConsumeEffect(List.of(effects));
    }

    private static FoodProperties fp(int nutrition, float saturation, boolean alwaysEdible) {
        FoodProperties.Builder b = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
        return (alwaysEdible ? b.alwaysEdible() : b).build();
    }

    private static void food(String name, int nutrition, float saturation, ConsumeEffect... effects) {
        Consumable.Builder c = Consumables.defaultFood();
        for (ConsumeEffect e : effects) {
            c.onConsume(e);
        }
        ITEMS.registerSimpleItem(name, p -> p.food(fp(nutrition, saturation, false), c.build()));
    }

    private static void juice(String name, int nutrition, float saturation) {
        drink(name, Item::new, MUG, fp(nutrition, saturation, false));
    }

    /** Brewed drinks are always drinkable; alcohol gives nausea with chance = alcoholicity, for 60-90 s x alcoholicity (average used). */
    private static void brew(String name, Function<Item.Properties, Item> factory, float alcohol, int nutrition, float saturation,
        MobEffectInstance... effects) {
        List<ConsumeEffect> list = new ArrayList<>();
        if (alcohol > 0) {
            // shortcut: no alcohol tolerance (1.7.10 lowered the chance per drink taken); add with player data
            list.add(new ApplyStatusEffectsConsumeEffect(eff(MobEffects.NAUSEA, Math.round(75 * alcohol)), Math.min(alcohol, 1f)));
        }
        if (effects.length > 0) {
            list.add(apply(effects));
        }
        drink(name, factory, MUG, fp(nutrition, saturation, true), list.toArray(ConsumeEffect[]::new));
    }

    private static void drink(String name, Function<Item.Properties, Item> factory, Supplier<Item> remainder, @Nullable FoodProperties food,
        ConsumeEffect... effects) {
        ITEMS.registerItem(name, factory, p -> {
            Consumable.Builder c = Consumables.defaultDrink();
            for (ConsumeEffect e : effects) {
                c.onConsume(e);
            }
            p.stacksTo(1).usingConvertsTo(remainder.get()).component(DataComponents.CONSUMABLE, c.build());
            return food == null ? p : p.component(DataComponents.FOOD, food);
        });
    }

    /** LOTRItemMug side effects with no vanilla consume effect: magic damage and the termite tequila 1-in-6 explosion. */
    private static class Drink extends Item {
        private final float damage;
        private final boolean explosive;

        Drink(Item.Properties properties, float damage, boolean explosive) {
            super(properties);
            this.damage = damage;
            this.explosive = explosive;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            ItemStack result = super.finishUsingItem(stack, level, user);
            if (level instanceof ServerLevel server) {
                if (damage > 0) {
                    user.hurtServer(server, level.damageSources().magic(), damage);
                }
                if (explosive && level.getRandom().nextInt(6) == 0) {
                    // 1.7.10 createExplosion(..., isSmoking=false): no block damage
                    level.explode(null, user.getX(), user.getY(), user.getZ(), 3.0f, Level.ExplosionInteraction.NONE);
                }
            }
            return result;
        }
    }
}
