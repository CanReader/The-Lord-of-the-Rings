package lotr;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Tools, bows, crossbows and ranged ammo (1.7.10 LOTRMaterial numbers).
 * Tools: ToolMaterial(uses, speed, damage, ench), harvest 1/2/3 -> stone/iron/diamond incorrect-tag, vanilla iron offsets
 * (same convention as LOTRTools/LOTRArmory). Bows: durability uses*1.5, enchantability 1+ench/5, old draw time and
 * launch-speed factor. Crossbows: durability uses*1.25, speed factor 1+max(0,(damage-2)*0.1), fire bolts only.
 */
@Mod(LOTR.MODID)
public class LOTRRangedTools {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    // old poisoned arrow hit = Poison I for 5-9 s on normal difficulty; 7 s fixed here
    private static final PotionContents POISON = new PotionContents(Optional.empty(), Optional.empty(),
            List.of(new MobEffectInstance(MobEffects.POISON, 140)), Optional.empty());

    // bolts fire the vanilla arrow entity (no own bolt entity/renderer yet)
    public static final DeferredItem<ArrowItem> CROSSBOW_BOLT = ITEMS.registerItem("crossbow_bolt", ArrowItem::new);
    public static final DeferredItem<ArrowItem> CROSSBOW_BOLT_POISONED = ITEMS.registerItem("crossbow_bolt_poisoned",
            ArrowItem::new, p -> p.component(DataComponents.POTION_CONTENTS, POISON));
    private static final Predicate<ItemStack> BOLTS = s -> s.is(CROSSBOW_BOLT) || s.is(CROSSBOW_BOLT_POISONED);

    static {
        //     material        uses speed dmg  ench harvest repair tag
        tools("bronze",        230, 5f, 1.5f, 10, 2, "bronze");
        tools("mallorn",       200, 4f, 1.5f, 15, 1, "mallorn");
        tools("elven",         600, 7f, 3f,   15, 2, "elven");
        tools("dwarven",       700, 7f, 3f,   10, 3, "dwarven");
        tools("orc",           400, 6f, 2.5f, 7,  2, "orc");
        tools("uruk",          550, 6f, 3f,   5,  2, "uruk");
        tools("wood_elven",    500, 9f, 3f,   15, 2, "wood_elven");
        tools("angmar",        350, 6f, 2.5f, 8,  2, "orc");
        tools("high_elven",    700, 8f, 3f,   15, 2, "high_elven");
        tools("blue_dwarven",  650, 7f, 3f,   12, 3, "blue_dwarven");
        tools("dol_guldur",    350, 6f, 2.5f, 10, 2, "orc");
        tools("tauredain",     300, 8f, 2.5f, 10, 3, "tauredain");
        tools("rivendell",     700, 8f, 3f,   15, 2, "rivendell");
        // old setMaxDamage(80) on the UTUMNO material
        ToolMaterial utumno = material(80, 6f, 3.5f, 12, 2, "orc");
        ITEMS.registerSimpleItem("utumno_pickaxe", p -> p.pickaxe(utumno, 1f, -2.8f));

        //   id                   uses ench speed  draw ticks
        bow("mallorn_bow",        200, 15, 1f,     20);
        bow("elven_bow",          600, 15, 1.25f,  16);
        bow("orc_bow",            400, 7,  1.125f, 20);
        bow("mirkwood_bow",       500, 15, 1f,     14);
        bow("near_harad_bow",     300, 10, 1.1f,   25);
        bow("black_uruk_bow",     550, 6,  1.25f,  30);
        bow("utumno_bow",         400, 12, 1.25f,  20);
        bow("rohan_bow",          300, 10, 1f,     20);
        bow("gondor_bow",         450, 10, 1.125f, 20);
        bow("high_elven_bow",     700, 15, 1.25f,  16);
        bow("dale_bow",           300, 10, 1.25f,  30);
        bow("gundabad_uruk_bow",  500, 5,  1.2f,   30);
        bow("blackroot_bow",      400, 10, 1f,     16);
        bow("ranger_bow",         350, 12, 1f,     20);
        bow("rhun_bow",           400, 10, 1f,     16);
        bow("dorwinion_elf_bow",  500, 15, 1.2f,   20);
        bow("rivendell_bow",      700, 15, 1.25f,  16);

        crossbow("uruk_crossbow", 550, 5, 3f, repairs("uruk"));
        crossbow("iron_crossbow", ToolMaterial.IRON.durability(), ToolMaterial.IRON.enchantmentValue(),
                ToolMaterial.IRON.attackDamageBonus(), ToolMaterial.IRON.repairItems());
        crossbow("mithril_crossbow", 2400, 8, 5f, repairs("mithril_tool"));
        crossbow("bronze_crossbow", 230, 10, 1.5f, repairs("bronze"));

        ITEMS.registerItem("arrow_poisoned", ArrowItem::new, p -> p.component(DataComponents.POTION_CONTENTS, POISON));

        // placeholders: the throw/shoot/use mechanics need projectile entities or block mechanics not ported yet
        ITEMS.registerSimpleItem("throwing_axe_dwarven", p -> p.durability(700));
        ITEMS.registerSimpleItem("throwing_axe_blue_dwarven", p -> p.durability(650));
        ITEMS.registerSimpleItem("throwing_axe_bronze", p -> p.durability(230));
        ITEMS.registerSimpleItem("throwing_axe_iron", p -> p.durability(250));
        ITEMS.registerSimpleItem("throwing_axe_lossarnach", p -> p.durability(300));
        ITEMS.registerSimpleItem("tauredain_blowgun", p -> p.durability(300));
        ITEMS.registerSimpleItem("tauredain_dart");
        ITEMS.registerSimpleItem("tauredain_dart_poisoned");
        ITEMS.registerSimpleItem("sling", p -> p.durability(250));
        ITEMS.registerSimpleItem("pebble");
        ITEMS.registerSimpleItem("rhun_fire_pot", p -> p.stacksTo(4));
        ITEMS.registerSimpleItem("chisel", p -> p.durability(100));
        ITEMS.registerSimpleItem("chisel_ithildin", p -> p.durability(100));
        ITEMS.registerSimpleItem("branding_iron", p -> p.durability(100));
    }

    public LOTRRangedTools(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static TagKey<Item> repairs(String n) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(LOTR.MODID, "repairs_" + n));
    }

    private static ToolMaterial material(int uses, float speed, float dmg, int ench, int harvest, String repair) {
        var tag = harvest >= 3 ? BlockTags.INCORRECT_FOR_DIAMOND_TOOL
                : harvest == 2 ? BlockTags.INCORRECT_FOR_IRON_TOOL : BlockTags.INCORRECT_FOR_STONE_TOOL;
        return new ToolMaterial(tag, uses, speed, dmg, ench, repairs(repair));
    }

    private static void tools(String n, int uses, float speed, float dmg, int ench, int harvest, String repair) {
        ToolMaterial m = material(uses, speed, dmg, ench, harvest, repair);
        ITEMS.registerSimpleItem("shovel_" + n, p -> p.shovel(m, 1.5f, -3f));
        ITEMS.registerSimpleItem("pickaxe_" + n, p -> p.pickaxe(m, 1f, -2.8f));
        ITEMS.registerSimpleItem("axe_" + n, p -> p.axe(m, 6f, -3.1f));
        ITEMS.registerSimpleItem("hoe_" + n, p -> p.hoe(m, -2f, -1f));
    }

    // shortcut: bows repair with string only (old also accepted the material ingot), add per-material tags if wanted
    private static void bow(String id, int uses, int ench, float speed, int drawTime) {
        ITEMS.registerItem(id, p -> new Bow(p, speed, drawTime),
                p -> p.durability((int) (uses * 1.5f)).enchantable(1 + ench / 5).repairable(Items.STRING));
    }

    private static void crossbow(String id, int uses, int ench, float dmg, TagKey<Item> repair) {
        float speed = 1f + Math.max(0f, (dmg - 2f) * 0.1f);
        ITEMS.registerItem(id, p -> new Crossbow(p, speed), p -> p.durability((int) (uses * 1.25f))
                .enchantable(1 + ench / 5).repairable(repair)
                .component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY));
    }

    static class Bow extends BowItem {
        private final float speed;
        private final int drawTime;

        Bow(Item.Properties p, float speed, int drawTime) {
            super(p);
            this.speed = speed;
            this.drawTime = drawTime;
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
            int max = getUseDuration(stack, entity);
            // vanilla reaches full power after 20 ticks; rescale so a full draw takes drawTime ticks
            return super.releaseUsing(stack, level, entity, max - (max - remainingTime) * MAX_DRAW_DURATION / drawTime);
        }

        @Override
        protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power,
                float uncertainty, float angle, @Nullable LivingEntity target) {
            super.shootProjectile(shooter, projectile, index, power * speed, uncertainty, angle, target);
        }
    }

    static class Crossbow extends CrossbowItem {
        private final float speed;

        Crossbow(Item.Properties p, float speed) {
            super(p);
            this.speed = speed;
        }

        @Override
        public Predicate<ItemStack> getAllSupportedProjectiles() {
            return BOLTS;
        }

        @Override
        public Predicate<ItemStack> getSupportedHeldProjectiles() {
            return BOLTS;
        }

        @Override
        public ItemStack getDefaultCreativeAmmo(@Nullable Player player, ItemStack weapon) {
            return CROSSBOW_BOLT.toStack();
        }

        @Override
        protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float power,
                float uncertainty, float angle, @Nullable LivingEntity target) {
            super.shootProjectile(shooter, projectile, index, power * speed, uncertainty, angle, target);
        }
    }
}
