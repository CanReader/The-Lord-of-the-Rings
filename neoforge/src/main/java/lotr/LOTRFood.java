package lotr;

import net.minecraft.world.food.FoodProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plain foods from LOTRItemFood: old (heal, saturation ratio) map directly to nutrition/saturationModifier. */
@Mod(LOTR.MODID)
public class LOTRFood {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        food("lembas", 20, 2.0f);
        food("gammon", 8, 0.8f);
        food("apple_green", 4, 0.3f);
        food("pear", 4, 0.3f);
        food("cherry", 2, 0.2f);
        food("mallorn_nut", 4, 0.4f);
        food("rabbit_raw", 2, 0.3f);
        food("rabbit_cooked", 6, 0.6f);
        food("hobbit_pancake", 4, 0.6f);
        food("mango", 4, 0.3f);
        food("banana_bread", 5, 0.6f);
        food("cram", 8, 1.0f);
        food("lemon", 2, 0.2f);
        food("orange", 4, 0.3f);
        food("lime", 2, 0.2f);
        food("corn", 2, 0.3f);
        food("corn_cooked", 4, 0.4f);
        food("corn_bread", 5, 0.6f);
        food("olive", 1, 0.1f);
        food("almond", 2, 0.2f);
        food("plum", 4, 0.3f);
        food("chestnut_roast", 2, 0.2f);
        food("turnip_cooked", 6, 0.6f);
        food("marzipan", 6, 0.6f);
        food("yam_roast", 6, 0.6f);
        food("mutton_raw", 3, 0.3f);
        food("mutton_cooked", 8, 0.8f);
        food("deer_raw", 3, 0.3f);
        food("deer_cooked", 8, 0.8f);
        food("olive_bread", 5, 0.6f);
    }

    public LOTRFood(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void food(String name, int nutrition, float saturation) {
        ITEMS.registerSimpleItem(name, p -> p.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build()));
    }
}
