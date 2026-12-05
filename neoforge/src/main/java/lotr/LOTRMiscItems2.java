package lotr;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 1.7.10 misc items not in LOTRMiscItems: rings, coins, gems, dyes, ancient parts, plus placeholders for items whose
 * entity/GUI/faction mechanic is not ported yet (see porting/coverage/i5_misc.tsv for what each one is missing).
 */
@Mod(LOTR.MODID)
public class LOTRMiscItems2 {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        for (String n : new String[] {
            "gold_ring", "silver_ring", "mithril_ring", "silver_coin", "silver_coin_10", "silver_coin_100", "pearl", "coral",
            "ancient_parts_sword_tip", "ancient_parts_sword_blade", "ancient_parts_sword_hilt", "ancient_parts_armor_plate",
            "spawn_egg", "structure_spawner", "balrog_fire", "chilling", "bounty_trophy", "mithril_book"
        }) {
            ITEMS.registerSimpleItem(n);
        }
        ITEMS.registerItem("mystery_web", p -> new LOTRProjectiles.ThrowItem(p, LOTRProjectiles.MYSTERY_WEB, 0.5F));
        ITEMS.registerItem("termite", LOTRAnimals2Entities.TermiteItem::new, p -> p.stacksTo(16));
        for (String n : new String[] {
            "banner_gondor", "banner_rohan", "banner_mordor", "banner_lothlorien", "banner_mirkwood", "banner_dunland",
            "banner_isengard", "banner_durin", "banner_angmar", "banner_near_harad", "banner_high_elf", "banner_blue_mountains",
            "banner_ranger", "banner_dol_guldur", "banner_gundabad", "banner_half_troll", "banner_dol_amroth", "banner_moredain",
            "banner_tauredain", "banner_dale", "banner_dorwinion", "banner_hobbit", "banner_anorien", "banner_ithilien",
            "banner_lossarnach", "banner_lebennin", "banner_pelargir", "banner_blackroot_vale", "banner_pinnath_gelin",
            "banner_minas_morgul", "banner_black_uruk", "banner_gondor_steward", "banner_nan_ungol", "banner_rhudaur",
            "banner_lamedon", "banner_rhun", "banner_rivendell", "banner_esgaroth", "banner_umbar", "banner_harad_nomad",
            "banner_harad_gulf", "banner_bree"
        }) {
            ITEMS.registerSimpleItem(n, p -> p.stacksTo(16));
        }
        for (String n : new String[] {
            "pouch_small", "pouch_medium", "pouch_large", "feather_dyed", "red_book", "conquest_horn", "npc_respawner", "mod_template",
            "command_horn", "command_horn_halt", "command_horn_ready", "command_horn_summon",
            "troll_statue_1", "troll_statue_2", "troll_statue_3", "boss_trophy_mtc", "boss_trophy_mallorn_ent",
            "ancient_sword", "ancient_dagger", "ancient_helmet", "ancient_body", "ancient_legs", "ancient_boots",
            "utumno_key_ice", "utumno_key_obsidian", "utumno_key_ice0", "utumno_key_ice1", "utumno_key_ice2",
            "utumno_key_obsidian0", "utumno_key_obsidian1", "utumno_key_obsidian2",
            "wargskin_rug_brown", "wargskin_rug_grey", "wargskin_rug_black", "wargskin_rug_white", "wargskin_rug_ice",
            "wargskin_rug_obsidian", "wargskin_rug_fire", "lion_rug_lion", "lion_rug_lioness",
            "bear_rug_light", "bear_rug_dark", "bear_rug_black", "giraffe_rug"
        }) {
            ITEMS.registerSimpleItem(n, p -> p.stacksTo(1));
        }
        ITEMS.registerSimpleItem("hobbit_pipe", p -> p.durability(300));
        // LOTRItemDye metas and the vanilla colour of their old ore-dictionary name
        dye("dye_elanor", DyeColor.YELLOW);
        dye("dye_niphredil", DyeColor.WHITE);
        dye("dye_bluebell", DyeColor.BLUE);
        dye("dye_green", DyeColor.GREEN);
        dye("dye_charcoal", DyeColor.BLACK);
        dye("dye_brown", DyeColor.BROWN);
        ITEMS.registerItem("sulfur_match", SulfurMatch::new);
        ITEMS.registerItem("mechanism", Mechanism::new);
    }

    public LOTRMiscItems2(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void dye(String name, DyeColor color) {
        ITEMS.registerItem(name, DyeItem::new, p -> p.component(DataComponents.DYE, color));
    }

    /** LOTRItemMatch: lights fire like flint and steel, but each use eats one match instead of durability. */
    static class SulfurMatch extends FlintAndSteelItem {
        SulfurMatch(Item.Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            InteractionResult result = super.useOn(context);
            if (result.consumesAction()) {
                context.getItemInHand().consume(1, context.getPlayer());
            }
            return result;
        }
    }

    /** LOTRItemMechanism: right-click a straight vanilla rail to turn it into a mechanised rail. */
    static class Mechanism extends Item {
        Mechanism(Item.Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            // by id: the rail lives in another class (LOTRUtilityBlocks); AIR when it is not registered
            Block rail = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(LOTR.MODID, "mechanised_rail_on"));
            if (!state.is(Blocks.RAIL) || rail == Blocks.AIR) {
                return InteractionResult.PASS;
            }
            RailShape shape = state.getValue(RailBlock.SHAPE);
            if (!PoweredRailBlock.SHAPE.getPossibleValues().contains(shape)) {
                return InteractionResult.PASS; // curved rails, like 1.7.10 metas 6-9
            }
            BlockState railState = rail.withPropertiesOf(state).trySetValue(PoweredRailBlock.SHAPE, shape);
            level.setBlock(pos, railState, Block.UPDATE_ALL);
            SoundType sound = railState.getSoundType();
            level.playSound(context.getPlayer(), pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
            context.getItemInHand().consume(1, context.getPlayer());
            return InteractionResult.SUCCESS;
        }
    }
}
