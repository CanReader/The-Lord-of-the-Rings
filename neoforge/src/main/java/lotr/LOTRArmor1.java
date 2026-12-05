package lotr;

import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Armor sets not covered by LOTRArmory (first half of the 1.7.10 sets), same LOTRMaterial conversion:
 * durability factor = round(uses*0.06), defense = round({.14,.4,.32,.14}*protection*25), no toughness.
 * Pieces listed in "own" use their own equipment asset (set_helmet / set_body) for the old distinct helmet/body texture.
 */
@Mod(LOTR.MODID)
public class LOTRArmor1 {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    private static final float[] SLOT = {0.14f, 0.4f, 0.32f, 0.14f};
    private static final ArmorType[] TYPES = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};
    private static final String[] PIECE = {"helmet", "body", "legs", "boots"};

    static {
        //  set                  repair tag        uses  prot   ench pieces own asset
        a("mithril",             "mithril",        2400, 0.8f,  8,  "HBLF", "");
        a("fur",                 "fur",            180,  0.4f,  8,  "HBLF", "");
        a("gondor_winged",       "gondor",         450,  0.6f,  10, "H",    "");
        a("dunlending",          "dunlending",     250,  0.5f,  8,  "HBLF", "");
        a("angmar",              "angmar",         350,  0.6f,  8,  "HBLF", "");
        a("near_harad",          "near_harad",     300,  0.5f,  10, "HBLF", "");
        a("gemsbok",             "gemsbok",        180,  0.4f,  10, "HBLF", "");
        a("dol_guldur",          "dol_guldur",     350,  0.6f,  10, "HBLF", "");
        a("half_troll",          "half_troll",     300,  0.5f,  5,  "HBLF", "");
        a("dwarven_silver",      "dwarven",        700,  0.7f,  10, "HBLF", "");
        a("dwarven_gold",        "dwarven",        700,  0.7f,  10, "HBLF", "");
        a("dwarven_mithril",     "dwarven",        700,  0.7f,  10, "HBLF", "");
        a("moredain",            "moredain",       250,  0.48f, 10, "HBLF", "");
        a("moredain_lion",       "moredain_lion",  300,  0.4f,  8,  "HBLF", "H");
        a("harad_robes",         null,             0,    0f,    0,  "HBLF", "H");
        a("bone",                "bone",           150,  0.3f,  10, "HBLF", "");
        a("gondolin",            "gondolin",       1500, 0.7f,  15, "HBLF", "H");
        a("hithlain",            "hithlain",       300,  0.3f,  15, "HBLF", "");
        a("gundabad_uruk",       "gundabad_uruk",  500,  0.7f,  5,  "HBLF", "H");
        a("dale",                "dale",           300,  0.6f,  10, "HBLF", "");
        a("dorwinion",           "dorwinion",      400,  0.5f,  10, "HBLF", "");
        a("dorwinion_elf",       "dorwinion_elf",  500,  0.6f,  15, "HBLF", "H");
        a("lossarnach",          "lossarnach",     300,  0.5f,  10, "HBLF", "");
        a("blackroot",           "blackroot",      400,  0.6f,  10, "HBLF", "");
        a("dol_amroth_gambeson", "gambeson",       200,  0.4f,  10, "BL",   "");
        a("gondor_gambeson",     "gambeson",       200,  0.4f,  10, "B",    "");
        a("lebennin_gambeson",   "gambeson",       200,  0.4f,  10, "B",    "");
        a("lamedon",             "lamedon",        300,  0.5f,  10, "HBLF", "");
        a("lamedon_jacket",      "jacket",         150,  0.4f,  10, "B",    "");
        a("dale_gambeson",       "gambeson",       200,  0.4f,  10, "B",    "");
        a("arnor",               "arnor",          450,  0.6f,  10, "HBLF", "H");
        a("kaftan",              null,             0,    0f,    0,  "BL",   "");
        a("gulf_harad",          "gulf_harad",     350,  0.5f,  10, "HBLF", "B");
        a("corsair",             "corsair",        300,  0.5f,  10, "HBLF", "");
        a("harnedor",            "harnedor",       250,  0.5f,  8,  "HBLF", "HB");
        a("black_numenorean",    "black_numenorean", 450, 0.6f, 10, "HBLF", "H");
    }

    public LOTRArmor1(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void a(String n, String repair, int uses, float prot, int ench, String pieces, String own) {
        int[] d = new int[4];
        for (int i = 0; i < 4; i++) {
            d[i] = Math.round(SLOT[i] * prot * 25f);
        }
        var defense = Map.of(ArmorType.HELMET, d[0], ArmorType.CHESTPLATE, d[1], ArmorType.LEGGINGS, d[2], ArmorType.BOOTS, d[3]);
        for (int i = 0; i < 4; i++) {
            char c = "HBLF".charAt(i);
            if (pieces.indexOf(c) < 0) {
                continue;
            }
            ArmorType type = TYPES[i];
            var asset = ResourceKey.create(EquipmentAssets.ROOT_ID,
                    Identifier.fromNamespaceAndPath(LOTR.MODID, own.indexOf(c) >= 0 ? n + "_" + PIECE[i] : n));
            if (repair == null) {
                // 1.7.10 robes/kaftan: undamageable, 0 protection, not enchantable -> plain cosmetic equippable
                ITEMS.registerSimpleItem(PIECE[i] + "_" + n,
                        p -> p.stacksTo(1).component(DataComponents.EQUIPPABLE, Equippable.builder(type.getSlot()).setAsset(asset).build()));
                continue;
            }
            var material = new ArmorMaterial(Math.round(uses * 0.06f), defense, ench, SoundEvents.ARMOR_EQUIP_IRON, 0f, 0f,
                    TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(LOTR.MODID, "repairs_" + repair)), asset);
            ITEMS.registerSimpleItem(PIECE[i] + "_" + n, p -> p.humanoidArmor(material, type));
        }
    }
}
