package lotr;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 1.7.10 swords, scimitars, daggers (plain + poisoned), spears and named blades that LOTRArmory/LOTRTools do not
 * register. Same numbers formula as LOTRArmory: material = 1.7.10 LOTRMaterial, sword 3/-2.4, dagger 0/-2
 * (old sword - 3), spear = LOTRProjectiles.spear (vanilla iron spear stab, old right-click throw). See porting/coverage/i2a_blades.tsv for what each one misses.
 */
@Mod(LOTR.MODID)
public class LOTRBlades {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        //                           uses dmg   speed harvest ench repair tag
        ToolMaterial orc = mat(       400, 2.5f, 6f, 2, 7,  lotr("repairs_orc"));
        ToolMaterial uruk = mat(      550, 3f,   6f, 2, 5,  lotr("repairs_uruk"));
        ToolMaterial blackUruk = mat( 550, 3f,   6f, 2, 6,  lotr("repairs_black_uruk"));
        ToolMaterial gondor = mat(    450, 2.5f, 6f, 2, 10, lotr("repairs_gondor"));
        ToolMaterial rohan = mat(     300, 2.5f, 6f, 2, 10, lotr("repairs_rohan"));
        ToolMaterial elven = mat(     600, 3f,   7f, 2, 15, lotr("repairs_elven"));
        ToolMaterial highElven = mat( 700, 3f,   8f, 2, 15, lotr("repairs_high_elven"));
        ToolMaterial rivendell = mat( 700, 3f,   8f, 2, 15, lotr("repairs_rivendell"));
        ToolMaterial woodElven = mat( 500, 3f,   9f, 2, 15, lotr("repairs_wood_elven"));
        ToolMaterial dwarven = mat(   700, 3f,   7f, 3, 10, lotr("repairs_dwarven"));
        ToolMaterial blueDwarven = mat(650, 3f,  7f, 3, 12, lotr("repairs_blue_dwarven"));
        ToolMaterial dolAmroth = mat( 500, 3f,   6f, 2, 10, lotr("repairs_dol_amroth"));
        ToolMaterial bronze = mat(    230, 1.5f, 5f, 2, 10, lotr("repairs_bronze")); // also MOREDAIN_BRONZE (same numbers)
        ToolMaterial morgul = mat(    450, 2.5f, 6f, 2, 10, lotr("repairs_morgul"));
        ToolMaterial angmar = mat(    350, 2.5f, 6f, 2, 8,  lotr("repairs_orc"));
        ToolMaterial umbar = mat(     450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial dolGuldur = mat( 350, 2.5f, 6f, 2, 10, lotr("repairs_orc"));
        ToolMaterial utumno = mat(    400, 3.5f, 6f, 2, 12, lotr("repairs_orc"));
        ToolMaterial halfTroll = mat( 300, 2.5f, 5f, 1, 5,  lotr("repairs_half_troll_tool"));
        ToolMaterial moredain = mat(  250, 2f,   6f, 2, 10, lotr("repairs_moredain_tool"));
        ToolMaterial moredainSpear = mat(250, 3f, 6f, 2, 10, lotr("repairs_moredain_spear_tool"));
        ToolMaterial tauredain = mat( 300, 2.5f, 8f, 3, 10, lotr("repairs_tauredain_tool"));
        ToolMaterial barrow = mat(    600, 3f,   8f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial dale = mat(      300, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial gundabadUruk = mat(500, 3f, 6f, 2, 5,  lotr("repairs_uruk"));
        ToolMaterial dorwinionElf = mat(500, 3f, 7f, 2, 15, lotr("repairs_elven"));
        ToolMaterial rhun = mat(      400, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial arnor = mat(     450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial corsair = mat(   300, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial nearHarad = mat( 300, 2.5f, 6f, 2, 10, lotr("repairs_bronze"));
        ToolMaterial gulfHarad = mat( 350, 2.5f, 6f, 2, 10, lotr("repairs_bronze"));
        ToolMaterial ancientHarad = mat(450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial blackNumenorean = mat(450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial pelargir = mat(  450, 2.5f, 6f, 2, 10, ItemTags.IRON_TOOL_MATERIALS);
        ToolMaterial bladorthin = mat(600, 3f,   7f, 2, 10, lotr("repairs_dwarven"));
        ToolMaterial gondolin = mat( 1500, 5f,   8f, 2, 15, lotr("repairs_elven"));
        ToolMaterial mallorn = mat(   200, 1.5f, 4f, 1, 15, lotr("repairs_mallorn_tool")); // no repair item in 1.7.10

        // S = sword_<n>, D = dagger_<n>, P = dagger_<n>_poisoned, T = spear_<n>; ids already in LOTRArmory are left out
        set("orc", orc, "P");
        set("uruk", uruk, "P");
        set("black_uruk", blackUruk, "P");
        set("gondor", gondor, "P");
        set("rohan", rohan, "P");
        set("elven", elven, "P");
        set("high_elven", highElven, "P");
        set("rivendell", rivendell, "P");
        set("wood_elven", woodElven, "P");
        set("dwarven", dwarven, "P");
        set("blue_dwarven", blueDwarven, "P");
        set("dol_amroth", dolAmroth, "P");
        set("bronze", bronze, "P");
        set("iron", ToolMaterial.IRON, "DP");
        set("mithril", LOTRTools.MITHRIL, "DPT");
        set("angmar", angmar, "SDPT");
        set("near_harad", umbar, "DPT");
        set("dol_guldur", dolGuldur, "SDPT");
        set("utumno", utumno, "SDPT");
        set("half_troll", halfTroll, "DP");
        set("moredain", moredain, "DP");
        set("tauredain", tauredain, "SDPT");
        set("barrow", barrow, "DP");
        set("dale", dale, "SDPT");
        set("gundabad_uruk", gundabadUruk, "SDPT");
        set("dorwinion_elf", dorwinionElf, "SDP");
        set("rhun", rhun, "SDPT");
        set("arnor", arnor, "SDPT");
        set("corsair", corsair, "SDPT");
        set("harad", nearHarad, "SDPT");
        set("gulf_harad", gulfHarad, "S");
        set("ancient_harad", ancientHarad, "D");
        set("black_numenorean", blackNumenorean, "SDPT");
        set("pelargir", pelargir, "S");
        set("bladorthin", bladorthin, "T");
        set("gondolin", gondolin, "S");
        set("mallorn", mallorn, "S");
        sword("moredain", bronze);
        spear("moredain", moredainSpear);
        sword("scimitar_orc", orc, 3f);
        sword("scimitar_uruk", uruk, 3f);
        sword("scimitar_uruk_berserker", uruk, 3f);
        sword("scimitar_black_uruk", blackUruk, 3f);
        sword("scimitar_near_harad", umbar, 3f);
        sword("scimitar_half_troll", halfTroll, 3f);
        sword("morgul_blade", morgul, 3f);
        sword("rolling_pin", ToolMaterial.WOOD, 3f);
        sword("glamdring", gondolin, 3f);
        sword("sting", highElven, 1f, -2f, 700); // dagger + 1
        sword("anduril", ToolMaterial.IRON, 6f, -2.4f, 1500); // old lotrWeaponDamage 9 = iron sword + 3
        sword("ringil", highElven, 5f, -2.4f, 1500); // old lotrWeaponDamage 9 = high elven sword + 2
        // old lotrWeaponDamage 1 (iron sword - 5), unbreakable
        ITEMS.registerSimpleItem("command_sword",
                p -> p.sword(ToolMaterial.IRON, -2f, -2.4f).component(DataComponents.UNBREAKABLE, Unit.INSTANCE));
    }

    public LOTRBlades(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static TagKey<Item> lotr(String tag) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(LOTR.MODID, tag));
    }

    private static ToolMaterial mat(int uses, float dmg, float speed, int harvest, int ench, TagKey<Item> repair) {
        var incorrect = harvest >= 3 ? BlockTags.INCORRECT_FOR_DIAMOND_TOOL
                : harvest == 2 ? BlockTags.INCORRECT_FOR_IRON_TOOL : BlockTags.INCORRECT_FOR_STONE_TOOL;
        return new ToolMaterial(incorrect, uses, speed, dmg, ench, repair);
    }

    private static void set(String n, ToolMaterial m, String kinds) {
        if (kinds.contains("S")) {
            sword(n, m);
        }
        if (kinds.contains("D")) {
            ITEMS.registerSimpleItem("dagger_" + n, p -> p.sword(m, 0f, -2f));
        }
        if (kinds.contains("P")) {
            ITEMS.registerItem("dagger_" + n + "_poisoned", PoisonedDagger::new, p -> p.sword(m, 0f, -2f));
        }
        if (kinds.contains("T")) {
            spear(n, m);
        }
    }

    private static void sword(String n, ToolMaterial m) {
        sword("sword_" + n, m, 3f);
    }

    private static void sword(String id, ToolMaterial m, float dmg) {
        ITEMS.registerSimpleItem(id, p -> p.sword(m, dmg, -2.4f));
    }

    private static void sword(String id, ToolMaterial m, float dmg, float speed, int uses) {
        ITEMS.registerSimpleItem(id, p -> p.sword(m, dmg, speed).durability(uses));
    }

    private static void spear(String n, ToolMaterial m) {
        LOTRProjectiles.spear(ITEMS, "spear_" + n, m);
    }

    /** 1.7.10 LOTRItemDagger.applyStandardPoison: Poison I for (d + rand(d)) seconds, d = 1 + 2 * difficulty id. */
    public static class PoisonedDagger extends Item {
        public PoisonedDagger(Item.Properties p) {
            super(p);
        }

        @Override
        public void hurtEnemy(ItemStack stack, LivingEntity mob, LivingEntity attacker) {
            applyStandardPoison(mob);
        }

        /** Also used by poisoned darts and crossbow bolts. */
        public static void applyStandardPoison(LivingEntity mob) {
            int d = 1 + 2 * mob.level().getDifficulty().getId();
            mob.addEffect(new MobEffectInstance(MobEffects.POISON, (d + mob.getRandom().nextInt(d)) * 20));
        }
    }
}
