package lotr;

import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Armor sets, swords, daggers and spears for the metal LOTRMaterials (1.7.10 LOTRMaterial numbers).
 * Armor: durability factor = round(uses*0.06), defense = round({.14,.4,.32,.14}*protection*25), no toughness.
 * Weapons: bonus damage = old damage, vanilla sword baseline 3 / speed -2.4; dagger is the 1.7.10 sword-3 damage.
 */
@Mod(LOTR.MODID)
public class LOTRArmory {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    private static final float[] SLOT = {0.14f, 0.4f, 0.32f, 0.14f}; // helmet, body, legs, boots

    static {
        //   id            uses dmg  speed prot harvest ench  weapons (S=sword D=dagger P=spear)
        m("bronze",       230, 1.5f, 5f, 0.5f, 2, 10, "SDP");
        m("galvorn",      600, 3f,   7f, 0.6f, 2, 15, "");
        m("dwarven",      700, 3f,   7f, 0.7f, 3, 10, "SDP");
        m("blue_dwarven", 650, 3f,   7f, 0.7f, 3, 12, "SDP");
        m("orc",          400, 2.5f, 6f, 0.6f, 2, 7,  "DP");
        m("uruk",         550, 3f,   6f, 0.7f, 2, 5,  "DP");
        m("black_uruk",   550, 3f,   6f, 0.7f, 2, 6,  "DP");
        m("morgul",       450, 2.5f, 6f, 0.6f, 2, 10, "");
        m("elven",        600, 3f,   7f, 0.6f, 2, 15, "SDP");
        m("high_elven",   700, 3f,   8f, 0.6f, 2, 15, "SDP");
        m("rivendell",    700, 3f,   8f, 0.6f, 2, 15, "SDP");
        m("wood_elven",   500, 3f,   9f, 0.6f, 2, 15, "SDP");
        m("gondor",       450, 2.5f, 6f, 0.6f, 2, 10, "SDP");
        m("rohan",        300, 2.5f, 6f, 0.5f, 2, 10, "SDP");
        m("dol_amroth",   500, 3f,   6f, 0.6f, 2, 10, "SD");
    }

    public LOTRArmory(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void m(String n, int uses, float dmg, float speed, float prot, int harvest, int ench, String weapons) {
        TagKey<Item> repair = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(LOTR.MODID, "repairs_" + n));
        int[] d = new int[4];
        for (int i = 0; i < 4; i++) {
            d[i] = Math.round(SLOT[i] * prot * 25f);
        }
        var armor = new ArmorMaterial(Math.round(uses * 0.06f),
                Map.of(ArmorType.HELMET, d[0], ArmorType.CHESTPLATE, d[1], ArmorType.LEGGINGS, d[2], ArmorType.BOOTS, d[3]),
                ench, SoundEvents.ARMOR_EQUIP_IRON, 0f, 0f, repair,
                ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(LOTR.MODID, n)));
        armor(n, "helmet_", ArmorType.HELMET, armor);
        armor(n, "body_", ArmorType.CHESTPLATE, armor);
        armor(n, "legs_", ArmorType.LEGGINGS, armor);
        armor(n, "boots_", ArmorType.BOOTS, armor);
        // harvest level 3 = diamond; the rest are iron-level (level 2)
        var tag = harvest >= 3 ? BlockTags.INCORRECT_FOR_DIAMOND_TOOL : BlockTags.INCORRECT_FOR_IRON_TOOL;
        var tool = new ToolMaterial(tag, uses, speed, dmg, ench, repair);
        if (weapons.contains("S")) {
            weapon("sword_" + n, tool, (p, t) -> p.sword(t, 3f, -2.4f));
        }
        if (weapons.contains("D")) {
            weapon("dagger_" + n, tool, (p, t) -> p.sword(t, 0f, -2f));
        }
        if (weapons.contains("P")) { // vanilla iron spear timings
            weapon("spear_" + n, tool, (p, t) -> p.spear(t, 0.95f, 0.95f, 0.6f, 2.5f, 11f, 6.75f, 5.1f, 11.25f, 4.6f));
        }
    }

    private static void armor(String n, String prefix, ArmorType type, ArmorMaterial m) {
        ITEMS.registerSimpleItem(prefix + n, p -> p.humanoidArmor(m, type));
    }

    private static void weapon(String id, ToolMaterial m, BiFunction<Item.Properties, ToolMaterial, Item.Properties> f) {
        ITEMS.registerSimpleItem(id, p -> f.apply(p, m));
    }
}
