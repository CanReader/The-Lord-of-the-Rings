package lotr;

import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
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
 * Second half of the 1.7.10 armor sets, the extra helmets, cosmetic hats and mount armor.
 * Same numbers as {@link LOTRArmory}: durability factor = round(uses*0.06),
 * defense = round({.14,.4,.32,.14}*protection*25); horse armor = old body+legs defense.
 */
@Mod(LOTR.MODID)
public class LOTRArmor2 {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    private static final float[] SLOT = {0.14f, 0.4f, 0.32f, 0.14f}; // helmet, body, legs, boots

    static {
        //   set                uses prot   ench  helmet asset (null = the set's own layer)
        set("wood_elven_scout",   300, 0.4f,  15, null);
        set("ranger",             350, 0.48f, 12, null);
        set("utumno",             400, 0.7f,  12, null);
        set("rohan_marshal",      400, 0.6f,  10, "rohan_marshal_helmet");
        set("tauredain",          300, 0.5f,  10, null);
        set("tauredain_gold",     400, 0.6f,  10, "tauredain_gold_helmet");
        set("ranger_ithilien",    350, 0.48f, 12, null);
        set("pelargir",           450, 0.6f,  10, null);
        set("pinnath_gelin",      400, 0.6f,  10, null);
        set("rhun",               400, 0.5f,  10, null);
        set("rhun_gold",          450, 0.6f,  10, "rhun_gold_helmet");
        set("umbar",              450, 0.6f,  10, "umbar_helmet");
        set("nomad",              200, 0.4f,  8,  null);
        // lone helmets made of another set's material: id, uses, prot, ench, repairs_<tag>
        helmet("near_harad_warlord",  300, 0.5f, 10, "bronze");
        helmet("tauredain_chieftain", 300, 0.5f, 10, "tauredain");
        helmet("uruk_berserker",      550, 0.7f, 5,  "uruk");
        helmet("rhun_warlord",        450, 0.6f, 10, "rhun_gold");
        // undamageable, zero-armor cosmetic hats, dyeable through their equipment layer + crafting_dye recipe
        hat("leather_hat");
        hat("party_hat");
        horse("gondor", 0.6f);
        horse("rohan", 0.5f);
        horse("high_elven", 0.6f);
        horse("galadhrim", 0.6f);
        horse("morgul", 0.6f);
        horse("mithril", 0.8f);
        horse("dol_amroth", 0.6f);
        horse("near_harad", 0.5f);
        horse("dale", 0.6f);
        horse("lamedon", 0.5f);
        horse("rhun_gold", 0.6f);
        horse("rivendell", 0.6f);
        horse("umbar", 0.6f);
        // shortcut: plain items until the LOTR warg mount exists to wear them
        for (String id : new String[] {"warg_armor_uruk", "warg_armor_mordor", "warg_armor_angmar"}) {
            ITEMS.registerSimpleItem(id, p -> p.stacksTo(1));
        }
        mountArmor("elk_armor_wood_elven", 0.6f, "elk_wood_elven", LOTRAnimals1.ELK);
        mountArmor("rhino_armor_half_troll", 0.5f, "rhino_half_troll", LOTRAnimals1.RHINO);
        mountArmor("boar_armor_dwarven", 0.7f, "boar_dwarven", LOTRAnimals1.BOAR);
        mountArmor("boar_armor_blue_dwarven", 0.7f, "boar_blue_dwarven", LOTRAnimals1.BOAR);
    }

    public LOTRArmor2(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }

    private static ArmorMaterial material(int uses, float prot, int ench, String repair, String asset) {
        int[] d = new int[4];
        for (int i = 0; i < 4; i++) {
            d[i] = Math.round(SLOT[i] * prot * 25f);
        }
        return new ArmorMaterial(Math.round(uses * 0.06f),
                Map.of(ArmorType.HELMET, d[0], ArmorType.CHESTPLATE, d[1], ArmorType.LEGGINGS, d[2], ArmorType.BOOTS, d[3],
                        ArmorType.BODY, d[1] + d[2]),
                ench, SoundEvents.ARMOR_EQUIP_IRON, 0f, 0f, TagKey.create(Registries.ITEM, id("repairs_" + repair)),
                ResourceKey.create(EquipmentAssets.ROOT_ID, id(asset)));
    }

    private static void set(String n, int uses, float prot, int ench, String helmetAsset) {
        ArmorMaterial m = material(uses, prot, ench, n, n);
        piece("helmet_" + n, helmetAsset == null ? m : material(uses, prot, ench, n, helmetAsset), ArmorType.HELMET);
        piece("body_" + n, m, ArmorType.CHESTPLATE);
        piece("legs_" + n, m, ArmorType.LEGGINGS);
        piece("boots_" + n, m, ArmorType.BOOTS);
    }

    private static void helmet(String n, int uses, float prot, int ench, String repair) {
        piece("helmet_" + n, material(uses, prot, ench, repair, n), ArmorType.HELMET);
    }

    private static void piece(String id, ArmorMaterial m, ArmorType type) {
        ITEMS.registerSimpleItem(id, p -> p.humanoidArmor(m, type));
    }

    private static void hat(String n) {
        var equippable = Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER)
                .setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, id(n))).build();
        ITEMS.registerSimpleItem(n, p -> p.stacksTo(1).component(DataComponents.EQUIPPABLE, equippable));
    }

    private static void horse(String n, float prot) {
        // horseArmor() ignores durability and the repair tag: old mount armor was undamageable
        ArmorMaterial m = material(0, prot, 0, n, "horse_" + n);
        ITEMS.registerSimpleItem("horse_armor_" + n, p -> p.horseArmor(m));
    }

    /** LOTRItemMountArmor for one LOTR mount: horse-armor behaviour, but only that animal may wear it. */
    private static void mountArmor(String id, float prot, String asset, Supplier<? extends EntityType<?>> mount) {
        ArmorMaterial m = material(0, prot, 0, "none", asset);
        ITEMS.registerSimpleItem(id, p -> p.attributes(m.createAttributes(ArmorType.BODY)).stacksTo(1).component(DataComponents.EQUIPPABLE,
                Equippable.builder(EquipmentSlot.BODY).setEquipSound(SoundEvents.HORSE_ARMOR).setAsset(m.assetId())
                        .setAllowedEntities(mount.get()).setDamageOnHurt(false).setCanBeSheared(true)
                        .setShearingSound(SoundEvents.HORSE_ARMOR_UNEQUIP).build()));
    }
}
