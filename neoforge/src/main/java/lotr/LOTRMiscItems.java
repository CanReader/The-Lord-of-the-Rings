package lotr;

import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plain crafting-ingredient and misc items (1.7.10 bare Item instances). */
@Mod(LOTR.MODID)
public class LOTRMiscItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        for (String n : new String[] {
            "pipeweed",
            "pipeweed_leaf",
            "clay_mug",
            "clay_plate",
            "warg_fur",
            "hobbit_ring",
            "dwarven_ring",
            "warg_bone",
            "orc_bone",
            "elf_bone",
            "dwarf_bone",
            "hobbit_bone",
            "troll_bone",
            "lion_fur",
            "rhino_horn",
            "gemsbok_hide",
            "gemsbok_horn",
            "flax",
            "swan_feather",
            "obsidian_shard",
            "hithlain",
            "tauredain_amulet",
            "gate_gear",
            "kine_araw_horn",
            "blackroot_stick",
            "horn",
            "ithildin",
            "gilded_iron",
            "mithril_mail",
            "red_clay_ball",
            "iron_nugget"
        }) {
            ITEMS.registerSimpleItem(n);
        }
        // 1.7.10 burn time 100 (same as a vanilla stick)
        ITEMS.registerSimpleItem("mallorn_stick", p -> p.cookingFuel(ContextIntProviders.COOKING_TIME_DRY_PLANTS));
    }

    public LOTRMiscItems(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }
}
