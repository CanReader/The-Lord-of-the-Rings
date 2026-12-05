package lotr;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import lotr.LOTRBrewing.Drink;
import lotr.LOTRBrewing.Vessel;
import lotr.LOTRBrewing.VesselItem;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Drinks, drink vessels and the foods LOTRFood does not cover (1.7.10 LOTRItemMug/Vessel/Stew/EntDraught and friends).
 * Mug drinks are LOTRBrewing.Drink: the vessel and the brew strength are data components on the one item per drink
 * (LOTRBrewing). Faction alignment does not exist yet, so alignment-dependent items act as for an unaligned player.
 */
@Mod(LOTR.MODID)
public class LOTRFoodDrink {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    /** Empty vessels (empty LOTRItemMug): right-click water to fill; placing them as mug blocks is not ported. */
    public static final DeferredItem<VesselItem> MUG = ITEMS.registerItem("mug", VesselItem::new);

    static {
        for (String v : new String[] {"ceramic_mug", "goblet_gold", "goblet_silver", "goblet_copper", "goblet_wood", "skull_cup",
            "wine_glass", "waterskin", "ale_horn", "ale_horn_gold"}) {
            ITEMS.registerItem(v, VesselItem::new);
        }

        // LOTRItemMug(full, food) drinks: water/milk/cure are always drinkable, food drinks need hunger
        mug("mug_water", p -> new Drink(p, false, 0f, false));
        mug("mug_milk", p -> new Drink(p, false, 0f, false).milk());
        mug("mug_tauredain_cure", p -> new Drink(p, false, 0f, false).cure());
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

        // LOTRItemMug(alcoholicity) brews: barrel-brewable, always drinkable, effects scaled by strength
        brew("mug_ale", 0.3f, 3, 0.3f);
        brew("mug_miruvor", 0f, 8, 0.8f, d -> d.effect(MobEffects.STRENGTH, 40).effect(MobEffects.SPEED, 40));
        brew("mug_orc_draught", 0f, 6, 0.6f, d -> d.effect(MobEffects.STRENGTH, 60).effect(MobEffects.SPEED, 60).damage(2));
        brew("mug_mead", 0.6f, 4, 0.4f);
        brew("mug_red_wine", 1.0f, 4, 0.4f);
        brew("mug_cider", 0.3f, 4, 0.4f);
        brew("mug_perry", 0.3f, 4, 0.4f);
        brew("mug_cherry_liqueur", 1.0f, 3, 0.3f);
        brew("mug_rum", 1.5f, 3, 0.3f);
        brew("mug_athelas_brew", 0f, 6, 0.6f, d -> d.effect(MobEffects.STRENGTH, 120).effect(MobEffects.REGENERATION, 60).cure());
        brew("mug_dwarven_tonic", 0.2f, 4, 0.4f, d -> d.effect(MobEffects.NIGHT_VISION, 240));
        brew("mug_dwarven_ale", 0.4f, 3, 0.3f);
        brew("mug_vodka", 1.75f, 3, 0.3f);
        brew("mug_maple_beer", 0.4f, 4, 0.6f);
        brew("mug_araq", 1.4f, 4, 0.4f);
        brew("mug_carrot_wine", 0.8f, 3, 0.4f);
        brew("mug_banana_beer", 0.5f, 4, 0.6f);
        brew("mug_melon_liqueur", 1.0f, 3, 0.3f);
        brew("mug_cactus_liqueur", 0.8f, 2, 0.3f);
        brew("mug_torog_draught", 0.6f, 6, 0.6f, d -> d.effect(MobEffects.STRENGTH, 90));
        brew("mug_lemon_liqueur", 1.0f, 3, 0.3f);
        brew("mug_lime_liqueur", 1.0f, 3, 0.3f);
        brew("mug_tauredain_cocoa", 0f, 6, 0.6f, d -> d.effect(MobEffects.STRENGTH, 40).effect(MobEffects.SPEED, 40));
        brew("mug_corn_liquor", 1.0f, 3, 0.3f);
        brew("mug_white_wine", 0.9f, 4, 0.4f);
        brew("mug_morgul_draught", 0f, 4, 0.4f, d -> d.effect(MobEffects.NIGHT_VISION, 300).damage(3).morgul());
        brew("mug_plum_kvass", 0.2f, 4, 0.4f);
        brew("mug_termite_tequila", 1.5f, 3, 0.3f, Drink::explosive);
        brew("mug_sour_milk", 0.2f, 5, 0.5f);
        brew("mug_pomegranate_wine", 0.9f, 4, 0.4f);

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
        ITEMS.registerItem("bottle_poison", Item::new, p -> drinkProps(p, () -> Items.GLASS_BOTTLE, null, apply(eff(MobEffects.POISON, 15)))
            .craftRemainder(Items.GLASS_BOTTLE));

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

        ITEMS.registerItem("chestnut", p -> new LOTRProjectiles.ThrowItem(p, LOTRProjectiles.CHESTNUT, 1.0F), p -> p.stacksTo(16));
        // plain items: salting soil and opening crackers are not ported
        ITEMS.registerSimpleItem("salt");
        for (String c : new String[] {"red", "blue", "green", "silver", "gold"}) {
            ITEMS.registerSimpleItem("dale_cracker_" + c, p -> p.stacksTo(1));
        }
    }

    public LOTRFoodDrink(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> {
                    if (i.get() instanceof Drink d) {
                        acceptDrink(e, d);
                    } else {
                        e.accept(i.get());
                    }
                });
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

    /** LOTRItemMug.getSubItems: the mug in the LOTR tab, every other vessel only in search; brews once per strength. */
    private static void acceptDrink(BuildCreativeModeTabContentsEvent e, Drink d) {
        for (Vessel v : Vessel.values()) {
            for (int s = 0; s < (d.brewable ? LOTRBrewing.STRENGTH_NAMES.length : 1); s++) {
                ItemStack stack = LOTRBrewing.inVessel(LOTRBrewing.withStrength(new ItemStack(d), s), v);
                if (stack.is(d)) {
                    e.accept(stack, v == Vessel.MUG ? CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS : CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY);
                }
            }
        }
    }

    private static void mug(String name, Function<Item.Properties, Drink> factory) {
        ITEMS.registerItem(name, factory, p -> p.stacksTo(1).component(DataComponents.CONSUMABLE, Consumables.defaultDrink().build()));
    }

    private static void juice(String name, int nutrition, float saturation) {
        mug(name, p -> new Drink(p, false, 0f, true).stats(nutrition, saturation));
    }

    private static void brew(String name, float alcohol, int nutrition, float saturation) {
        brew(name, alcohol, nutrition, saturation, d -> d);
    }

    private static void brew(String name, float alcohol, int nutrition, float saturation, UnaryOperator<Drink> extra) {
        mug(name, p -> extra.apply(new Drink(p, true, alcohol, false).stats(nutrition, saturation)));
    }

    private static void drink(String name, Function<Item.Properties, Item> factory, Supplier<Item> remainder, @Nullable FoodProperties food,
        ConsumeEffect... effects) {
        ITEMS.registerItem(name, factory, p -> drinkProps(p, remainder, food, effects));
    }

    private static Item.Properties drinkProps(Item.Properties p, Supplier<Item> remainder, @Nullable FoodProperties food, ConsumeEffect... effects) {
        Consumable.Builder c = Consumables.defaultDrink();
        for (ConsumeEffect e : effects) {
            c.onConsume(e);
        }
        p.stacksTo(1).usingConvertsTo(remainder.get()).component(DataComponents.CONSUMABLE, c.build());
        return food == null ? p : p.component(DataComponents.FOOD, food);
    }
}
