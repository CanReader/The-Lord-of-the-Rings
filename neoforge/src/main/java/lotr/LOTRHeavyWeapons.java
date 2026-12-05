package lotr;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Warhammers, maces, clubs, battleaxes, polearms, pikes, longspears, lances, tridents, mattocks and the named staffs/mace/whip
 * (1.7.10 LOTRMaterial numbers, PR #13 formula: new damage baseline = old LOTRItemSword damage - 1, i.e. sword 3).
 * Hammers and battleaxes get the old +2. Attack speed = 1.6 * old LOTRWeaponStats melee speed factor - 4.
 * Reach = old reach factor on the 3-block entity interaction range; hammers/lances keep the old +1 extra knockback.
 */
@Mod(LOTR.MODID)
public class LOTRHeavyWeapons {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);
    public static final TagKey<Block> MINEABLE_MATTOCK = TagKey.create(Registries.BLOCK, id("mineable/mattock"));
    private static final Identifier REACH = id("polearm_reach");
    private static final Identifier KNOCKBACK = id("heavy_weapon_knockback");
    // old harvest level 0..4 -> wood, stone, iron, diamond, netherite (mithril)
    private static final List<TagKey<Block>> HARVEST = List.of(BlockTags.INCORRECT_FOR_WOODEN_TOOL, BlockTags.INCORRECT_FOR_STONE_TOOL,
            BlockTags.INCORRECT_FOR_IRON_TOOL, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL);
    private static final float HAMMER = speed(0.667f), BATTLEAXE = speed(0.75f), POLEARM = speed(0.667f), LONG = speed(0.5f);

    // mat(uses, damage, mining speed, harvest level, enchantability, repair tag) from 1.7.10 LOTRMaterial
    private static final ToolMaterial MORDOR = mat(400, 2.5f, 6f, 2, 7, tag("repairs_orc"));
    private static final ToolMaterial ANGMAR = mat(350, 2.5f, 6f, 2, 8, tag("repairs_orc"));
    private static final ToolMaterial DOL_GULDUR = mat(350, 2.5f, 6f, 2, 10, tag("repairs_orc"));
    private static final ToolMaterial UTUMNO = mat(400, 3.5f, 6f, 2, 12, tag("repairs_orc"));
    private static final ToolMaterial URUK = mat(550, 3f, 6f, 2, 5, tag("repairs_uruk"));
    private static final ToolMaterial GUNDABAD_URUK = mat(500, 3f, 6f, 2, 5, tag("repairs_uruk"));
    private static final ToolMaterial BLACK_URUK = mat(550, 3f, 6f, 2, 6, tag("repairs_black_uruk"));
    private static final ToolMaterial DWARVEN = mat(700, 3f, 7f, 3, 10, tag("repairs_dwarven"));
    private static final ToolMaterial BLUE_DWARVEN = mat(650, 3f, 7f, 3, 12, tag("repairs_blue_dwarven"));
    private static final ToolMaterial MITHRIL = mat(2400, 5f, 9f, 4, 8, tag("repairs_mithril_tool"));
    private static final ToolMaterial GALADHRIM = mat(600, 3f, 7f, 2, 15, tag("repairs_elven"));
    private static final ToolMaterial HIGH_ELVEN = mat(700, 3f, 8f, 2, 15, tag("repairs_high_elven"));
    private static final ToolMaterial WOOD_ELVEN = mat(500, 3f, 9f, 2, 15, tag("repairs_wood_elven"));
    private static final ToolMaterial RIVENDELL = mat(700, 3f, 8f, 2, 15, tag("repairs_rivendell"));
    private static final ToolMaterial BRONZE = mat(230, 1.5f, 5f, 2, 10, tag("repairs_bronze"));
    private static final ToolMaterial NEAR_HARAD = mat(300, 2.5f, 6f, 2, 10, tag("repairs_bronze"));
    private static final ToolMaterial GONDOR = mat(450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial ROHAN = mat(300, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial DOL_AMROTH = mat(500, 3f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial UMBAR = mat(450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial DALE = mat(300, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial LOSSARNACH = mat(300, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial PELARGIR = mat(450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial RHUN = mat(400, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial CORSAIR = mat(300, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial BLACK_NUMENOREAN = mat(450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
    private static final ToolMaterial HALF_TROLL = mat(300, 2.5f, 5f, 1, 5, tag("repairs_half_troll"));
    private static final ToolMaterial MOREDAIN = mat(250, 2f, 6f, 2, 10, tag("repairs_moredain"));
    private static final ToolMaterial TAUREDAIN = mat(300, 2.5f, 8f, 3, 10, tag("repairs_tauredain"));
    // the old MOREDAIN_WOOD / MALLORN_MACE materials had no repair item
    private static final ToolMaterial MOREDAIN_WOOD = mat(250, 2f, 6f, 2, 10, tag("repairs_none"));
    private static final ToolMaterial MALLORN_MACE = mat(1500, 4.5f, 0f, 0, 15, tag("repairs_none"));

    static {
        hammer("blacksmith_hammer", GONDOR);
        hammer("hammer_dwarven", DWARVEN);
        hammer("hammer_blue_dwarven", BLUE_DWARVEN);
        hammer("hammer_orc", MORDOR);
        hammer("hammer_mithril", MITHRIL);
        hammer("hammer_gondor", GONDOR);
        hammer("hammer_uruk", URUK);
        hammer("hammer_angmar", ANGMAR);
        hammer("hammer_dol_guldur", DOL_GULDUR);
        hammer("hammer_black_uruk", BLACK_URUK);
        hammer("hammer_utumno", UTUMNO);
        hammer("hammer_half_troll", HALF_TROLL);
        hammer("hammer_gundabad_uruk", GUNDABAD_URUK);
        hammer("hammer_tauredain", TAUREDAIN);
        hammer("mace_half_troll", HALF_TROLL);
        hammer("mace_mallorn_charred", MALLORN_MACE);
        hammer("mace_near_harad", UMBAR);
        hammer("mace_black_numenorean", BLACK_NUMENOREAN);
        hammer("club_moredain", MOREDAIN_WOOD);
        weapon("dunlending_club", ToolMaterial.WOOD, 3f, HAMMER, 0, 1); // vanilla-material hammer ctor had no +2

        battleaxe("battleaxe_orc", MORDOR);
        battleaxe("battleaxe_dwarven", DWARVEN);
        battleaxe("battleaxe_blue_dwarven", BLUE_DWARVEN);
        battleaxe("battleaxe_mithril", MITHRIL);
        battleaxe("battleaxe_uruk", URUK);
        battleaxe("battleaxe_angmar", ANGMAR);
        battleaxe("battleaxe_rohan", ROHAN);
        battleaxe("battleaxe_dol_guldur", DOL_GULDUR);
        battleaxe("battleaxe_black_uruk", BLACK_URUK);
        battleaxe("battleaxe_utumno", UTUMNO);
        battleaxe("battleaxe_iron", ToolMaterial.IRON);
        battleaxe("battleaxe_bronze", BRONZE);
        battleaxe("battleaxe_half_troll", HALF_TROLL);
        battleaxe("battleaxe_moredain", MOREDAIN);
        battleaxe("battleaxe_gundabad_uruk", GUNDABAD_URUK);
        battleaxe("battleaxe_dale", DALE);
        battleaxe("battleaxe_tauredain", TAUREDAIN);
        battleaxe("battleaxe_lossarnach", LOSSARNACH);
        battleaxe("battleaxe_rhun", RHUN);
        battleaxe("battleaxe_corsair", CORSAIR);

        polearm("poleaxe_near_harad", UMBAR);
        polearm("polearm_orc", MORDOR);
        polearm("polearm_high_elven", HIGH_ELVEN);
        polearm("polearm_elven", GALADHRIM);
        polearm("polearm_wood_elven", WOOD_ELVEN);
        polearm("polearm_angmar", ANGMAR);
        polearm("polearm_rhun", RHUN);
        polearm("polearm_rivendell", RIVENDELL);
        // tridents were polearms whose right click fished in water (not ported, see coverage)
        polearm("dunlending_trident", ToolMaterial.IRON);
        polearm("trident_pelargir", PELARGIR);

        longPolearm("pike_uruk", URUK);
        longPolearm("pike_half_troll", HALF_TROLL);
        longPolearm("pike_iron", ToolMaterial.IRON);
        longPolearm("pike_dwarven", DWARVEN);
        longPolearm("pike_blue_dwarven", BLUE_DWARVEN);
        longPolearm("pike_gundabad_uruk", GUNDABAD_URUK);
        longPolearm("pike_tauredain", TAUREDAIN);
        longPolearm("pike_dale", DALE);
        longPolearm("pike_dol_guldur", DOL_GULDUR);
        longPolearm("pike_near_harad", UMBAR);
        longPolearm("pike_gondor", GONDOR);
        longPolearm("pike_rhun", RHUN);
        longPolearm("pike_harad", NEAR_HARAD);
        longPolearm("longspear_elven", GALADHRIM);
        longPolearm("longspear_high_elven", HIGH_ELVEN);
        longPolearm("longspear_wood_elven", WOOD_ELVEN);
        longPolearm("longspear_dol_amroth", DOL_AMROTH);
        longPolearm("longspear_rivendell", RIVENDELL);
        longPolearm("halberd_mithril", MITHRIL);
        weapon("lance_dol_amroth", DOL_AMROTH, 3f, LONG, 3, 1);
        weapon("lance_gondor", GONDOR, 3f, LONG, 3, 1);
        weapon("lance_rohan", ROHAN, 3f, LONG, 3, 1);

        mattock("mattock_dwarven", DWARVEN);
        mattock("mattock_blue_dwarven", BLUE_DWARVEN);
        mattock("mattock_mithril", MITHRIL);

        // named items: old absolute lotrWeaponDamage D -> baseline D - 1 - material damage; durability overridden
        weapon("sauron_mace", mat(1500, 2.5f, 6f, 2, 7, tag("repairs_orc")), 4.5f, HAMMER, 0, 1);
        weapon("balrog_whip", mat(1000, 3.5f, 6f, 2, 12, tag("repairs_balrog_whip")), 2.5f, -2.4f, 1.5, 0);
        weapon("gandalf_staff_white", mat(1500, 3f, 8f, 2, 15, tag("repairs_high_elven")), 4f, -2.4f, 0, 0);
        weapon("gandalf_staff_grey", mat(1000, 0f, 2f, 0, 15, ItemTags.WOODEN_TOOL_MATERIALS), 3f, -2.4f, 0, 0);
        weapon("orc_skull_staff", mat(400, 2.5f, 6f, 2, 7, ItemTags.SKULLS), 3f, -2.4f, 0, 0);
    }

    public LOTRHeavyWeapons(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void hammer(String id, ToolMaterial m) {
        weapon(id, m, 5f, HAMMER, 0, 1);
    }

    private static void polearm(String id, ToolMaterial m) {
        weapon(id, m, 3f, POLEARM, 1.5, 0);
    }

    private static void longPolearm(String id, ToolMaterial m) {
        weapon(id, m, 3f, LONG, 3, 0);
    }

    private static void battleaxe(String id, ToolMaterial m) {
        ITEMS.registerSimpleItem(id, p -> p.axe(m, 5f, BATTLEAXE));
    }

    private static void mattock(String id, ToolMaterial m) { // vanilla pickaxe baseline, mines pickaxe + axe blocks
        ITEMS.registerSimpleItem(id, p -> p.tool(m, MINEABLE_MATTOCK, 1f, -2.8f, 0f));
    }

    /** Sword-like weapon; the attribute set is rebuilt to add extra reach (blocks) and attack knockback. */
    private static void weapon(String id, ToolMaterial m, float dmg, float speed, double reach, double knockback) {
        var b = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, dmg + m.attackDamageBonus(),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        if (reach > 0) {
            b.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(REACH, reach, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        if (knockback > 0) {
            b.add(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(KNOCKBACK, knockback, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        var attributes = b.build();
        ITEMS.registerSimpleItem(id, p -> p.sword(m, dmg, speed).attributes(attributes));
    }

    private static ToolMaterial mat(int uses, float dmg, float speed, int harvest, int ench, TagKey<Item> repair) {
        return new ToolMaterial(HARVEST.get(harvest), uses, speed, dmg, ench, repair);
    }

    private static float speed(float oldFactor) {
        return 1.6f * oldFactor - 4f;
    }

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, id(name));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LOTR.MODID, path);
    }
}
