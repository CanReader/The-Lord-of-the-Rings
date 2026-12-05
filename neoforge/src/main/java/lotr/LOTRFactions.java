package lotr;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * Factions and player alignment: LOTRFaction (+ LOTRFactionRank, LOTRFactionRelations defaults), the faction part of
 * LOTRPlayerData and LOTRCommandAlignment. Alignment is a player data attachment: saved with the player, kept on death
 * (the old data was stored per UUID) and synced to its owner for the HUD bar in LOTRFactionsClient.
 * Not here yet: alignment gain/loss sources (NPC kills, trading, hiring, quests, war crimes, pledging, alignment drain),
 * control zones, achievements and titles; they come with the systems that cause them.
 */
@Mod(LOTR.MODID)
public class LOTRFactions {
    public static final float MAX_ALIGNMENT = 10000f;
    /** LOTRAlignmentValues.Levels.USE_TABLE */
    public static final float USE_TABLE = 1f;

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, LOTR.MODID);
    public static final Supplier<AttachmentType<AlignmentData>> ALIGNMENT = ATTACHMENT_TYPES.register("alignment",
            () -> AttachmentType.builder(() -> AlignmentData.DEFAULT).serialize(AlignmentData.CODEC).copyOnDeath()
                    .sync((holder, to) -> holder == to, AlignmentData.STREAM_CODEC).build());

    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    // shortcut: off by default because alignment cannot be earned yet (no NPCs/quests); default to true once NPC alignment gain is ported
    public static final ModConfigSpec.BooleanValue TABLES_NEED_ALIGNMENT = CONFIG
            .comment("Faction crafting tables only open with at least +1 alignment towards their faction, as in 1.7.10")
            .define("factionTablesNeedAlignment", false);
    private static final ModConfigSpec CONFIG_SPEC = CONFIG.build();

    private static final DynamicCommandExceptionType NO_FACTION = new DynamicCommandExceptionType(name -> Component.translatable("commands.lotr.alignment.noFaction", name));
    private static final DynamicCommandExceptionType TOO_LOW = new DynamicCommandExceptionType(limit -> Component.translatable("commands.lotr.alignment.tooLow", limit));
    private static final DynamicCommandExceptionType TOO_HIGH = new DynamicCommandExceptionType(limit -> Component.translatable("commands.lotr.alignment.tooHigh", limit));

    public LOTRFactions(IEventBus modBus, ModContainer container) {
        ATTACHMENT_TYPES.register(modBus);
        // 26.3 FML calls the both-sides "common" config LOCAL; own file name so it cannot clash with a later lotr-local.toml
        container.registerConfig(ModConfig.Type.LOCAL, CONFIG_SPEC, "lotr-factions.toml");
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar("1").playToServer(ViewFaction.TYPE, ViewFaction.STREAM_CODEC, ViewFaction::handle));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> registerAlignmentCommand(e.getDispatcher()));
    }

    public static AlignmentData data(Player player) {
        return player.getData(ALIGNMENT);
    }

    public static float getAlignment(Player player, Faction faction) {
        return data(player).alignment(faction);
    }

    /** LOTRPlayerData.setAlignment: only playable factions keep a value; setData syncs it to the owner. */
    public static void setAlignment(Player player, Faction faction, float alignment) {
        player.setData(ALIGNMENT, data(player).withAlignment(faction, alignment));
    }

    /** LOTRAlignmentValues.notifyAlignmentNotHighEnough */
    public static void notifyAlignmentNotHighEnough(Player player, float required, Faction faction) {
        player.sendSystemMessage(Component.translatable("chat.lotr.insufficientAlignment",
                Component.literal(formatAlign(required)).withStyle(ChatFormatting.YELLOW), faction.displayName()));
    }

    /** LOTRAlignmentValues.formatAlignForDisplay: one decimal, grouped, explicit sign. */
    public static String formatAlign(float alignment) {
        // shortcut: separators fixed to the en_us lotr.alignment.decimal/group_separator_char values; read them from the language once other locales are ported
        String s = new DecimalFormat(",##0.0", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(alignment);
        return s.startsWith("-") ? s : "+" + s;
    }

    /** LOTRCommandAlignment: /alignment <set|add> <faction|all> <amount> [player], permission level 2. */
    private static void registerAlignmentCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("alignment").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(alignmentMode("set", FloatArgumentType.floatArg(-MAX_ALIGNMENT, MAX_ALIGNMENT), true))
                .then(alignmentMode("add", FloatArgumentType.floatArg(), false)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> alignmentMode(String mode, FloatArgumentType amount, boolean set) {
        return Commands.literal(mode).then(Commands.argument("faction", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Faction.playable().stream().map(Faction::name), Stream.of("all")), b))
                .then(Commands.argument("amount", amount)
                        .executes(c -> alignment(c, set, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> alignment(c, set, EntityArgument.getPlayer(c, "player"))))));
    }

    private static int alignment(CommandContext<CommandSourceStack> c, boolean set, ServerPlayer player) throws CommandSyntaxException {
        String name = StringArgumentType.getString(c, "faction");
        List<Faction> factions;
        if ("all".equalsIgnoreCase(name)) {
            factions = Faction.playable();
        } else {
            Faction faction = Faction.forName(name);
            if (faction == null) {
                throw NO_FACTION.create(name);
            }
            factions = List.of(faction);
        }
        float amount = FloatArgumentType.getFloat(c, "amount");
        if (!set) {
            for (Faction f : factions) {
                float result = getAlignment(player, f) + amount;
                if (result < -MAX_ALIGNMENT) {
                    throw TOO_LOW.create(-MAX_ALIGNMENT);
                }
                if (result > MAX_ALIGNMENT) {
                    throw TOO_HIGH.create(MAX_ALIGNMENT);
                }
            }
        }
        for (Faction f : factions) {
            setAlignment(player, f, set ? amount : getAlignment(player, f) + amount);
            c.getSource().sendSuccess(() -> set
                    ? Component.translatable("commands.lotr.alignment.set", player.getName(), f.displayName(), amount)
                    : Component.translatable("commands.lotr.alignment.add", amount, player.getName(), f.displayName()), true);
        }
        return factions.size();
    }

    /** LOTRDimension.DimensionRegion: the groups the alignment bar cycles through. */
    public enum Region {
        WEST, EAST, SOUTH, UTUMNO;

        /** LOTRDimension.MIDDLE_EARTH.dimensionRegions */
        public static final List<Region> MIDDLE_EARTH = List.of(WEST, EAST, SOUTH);
        static final Codec<Region> CODEC = Codec.stringResolver(Region::name, name -> Arrays.stream(values()).filter(r -> r.name().equals(name)).findFirst().orElse(null));
        static final StreamCodec<FriendlyByteBuf, Region> STREAM_CODEC = NeoForgeStreamCodecs.enumCodec(Region.class);

        /** DimensionRegion.factionList, in faction order */
        public List<Faction> factions() {
            return Arrays.stream(Faction.values()).filter(f -> f.region == this).toList();
        }
    }

    public enum FactionType {
        FREE, ELF, MAN, DWARF, ORC, TROLL, TREE
    }

    public enum Relation {
        ALLY, FRIEND, NEUTRAL, ENEMY, MORTAL_ENEMY
    }

    /** LOTRFaction: same constants, order (ordinal), colours, regions, types, ranks and default relations. */
    public enum Faction {
        HOBBIT(5885518, Region.WEST, FactionType.FREE, FactionType.MAN),
        BREE(11373426, Region.WEST, FactionType.FREE, FactionType.MAN),
        RANGER_NORTH(3823170, Region.WEST, FactionType.FREE, FactionType.MAN),
        BLUE_MOUNTAINS(6132172, Region.WEST, FactionType.FREE, FactionType.DWARF),
        HIGH_ELF(13035007, Region.WEST, FactionType.FREE, FactionType.ELF),
        GUNDABAD(9858132, Region.WEST, FactionType.ORC),
        ANGMAR(7836023, Region.WEST, FactionType.ORC, FactionType.TROLL),
        WOOD_ELF(3774030, Region.WEST, FactionType.FREE, FactionType.ELF),
        DOL_GULDUR(3488580, Region.WEST, FactionType.ORC),
        DALE(13535071, Region.WEST, FactionType.FREE, FactionType.MAN),
        DURINS_FOLK(4940162, Region.WEST, FactionType.FREE, FactionType.DWARF),
        LOTHLORIEN(15716696, Region.WEST, FactionType.FREE, FactionType.ELF),
        DUNLAND(11048079, Region.WEST, FactionType.MAN),
        ISENGARD(3356723, Region.WEST, FactionType.ORC),
        FANGORN(4831058, Region.WEST, FactionType.FREE, FactionType.TREE),
        ROHAN(3508007, Region.WEST, FactionType.FREE, FactionType.MAN),
        GONDOR(16382457, Region.WEST, FactionType.FREE, FactionType.MAN),
        MORDOR(3481375, Region.WEST, FactionType.ORC),
        DORWINION(7155816, Region.EAST, FactionType.FREE, FactionType.MAN, FactionType.ELF),
        RHUDEL(12882471, Region.EAST, FactionType.MAN),
        NEAR_HARAD(11868955, Region.SOUTH, FactionType.MAN),
        MORWAITH(14266458, Region.SOUTH, FactionType.MAN),
        TAURETHRIM(3040066, Region.SOUTH, FactionType.FREE, FactionType.MAN),
        HALF_TROLL(10388339, Region.SOUTH, FactionType.MAN, FactionType.TROLL),
        DARK_HUORN(0, null, true, -1),
        RUFFIAN(0, null, true, 0),
        UTUMNO(3343616, Region.UTUMNO, true, -66666, FactionType.ORC),
        HOSTILE(0, null, false, -1),
        UNALIGNED(0, null, false, 0);

        static final Codec<Faction> CODEC = Codec.stringResolver(Faction::name, Faction::forName);
        static final StreamCodec<FriendlyByteBuf, Faction> STREAM_CODEC = NeoForgeStreamCodecs.enumCodec(Faction.class);
        private static final Relation[][] RELATIONS = new Relation[values().length][values().length];

        public final int color;
        public final @Nullable Region region;
        public final boolean allowPlayer;
        public final boolean hasFixedAlignment;
        public final int fixedAlignment;
        public final Set<FactionType> types;
        public boolean approvesWarCrimes = true;
        /** ranksSortedDescending */
        public final List<Rank> ranks = new ArrayList<>();
        public @Nullable Rank pledgeRank;
        private final List<String> legacyAliases = new ArrayList<>();

        Faction(int color, Region region, FactionType... types) {
            this(color, region, true, Integer.MIN_VALUE, types);
        }

        Faction(int color, @Nullable Region region, boolean allowPlayer, int fixedAlignment, FactionType... types) {
            this.color = color;
            this.region = region;
            this.allowPlayer = allowPlayer;
            this.hasFixedAlignment = fixedAlignment != Integer.MIN_VALUE;
            this.fixedAlignment = fixedAlignment;
            this.types = Set.of(types);
        }

        // LOTRFaction.initAllProperties, minus control zones, achievement categories and the map (not ported yet)
        static {
            setRelation(HOBBIT, BREE, Relation.ALLY);
            setRelation(HOBBIT, RANGER_NORTH, Relation.ALLY);
            setRelation(HOBBIT, BLUE_MOUNTAINS, Relation.ALLY);
            setRelation(HOBBIT, HIGH_ELF, Relation.FRIEND);
            setRelation(HOBBIT, WOOD_ELF, Relation.FRIEND);
            setRelation(HOBBIT, DALE, Relation.ALLY);
            setRelation(HOBBIT, DURINS_FOLK, Relation.ALLY);
            setRelation(HOBBIT, LOTHLORIEN, Relation.FRIEND);
            setRelation(HOBBIT, ROHAN, Relation.FRIEND);
            setRelation(HOBBIT, GONDOR, Relation.FRIEND);
            setRelation(BREE, RANGER_NORTH, Relation.FRIEND);
            setRelation(BREE, BLUE_MOUNTAINS, Relation.FRIEND);
            setRelation(BREE, HIGH_ELF, Relation.FRIEND);
            setRelation(BREE, WOOD_ELF, Relation.FRIEND);
            setRelation(BREE, DALE, Relation.FRIEND);
            setRelation(BREE, DURINS_FOLK, Relation.FRIEND);
            setRelation(BREE, LOTHLORIEN, Relation.FRIEND);
            setRelation(RANGER_NORTH, HIGH_ELF, Relation.ALLY);
            setRelation(RANGER_NORTH, WOOD_ELF, Relation.FRIEND);
            setRelation(RANGER_NORTH, LOTHLORIEN, Relation.ALLY);
            setRelation(RANGER_NORTH, ROHAN, Relation.FRIEND);
            setRelation(RANGER_NORTH, GONDOR, Relation.ALLY);
            setRelation(BLUE_MOUNTAINS, DURINS_FOLK, Relation.ALLY);
            setRelation(HIGH_ELF, WOOD_ELF, Relation.FRIEND);
            setRelation(HIGH_ELF, LOTHLORIEN, Relation.ALLY);
            setRelation(HIGH_ELF, FANGORN, Relation.ALLY);
            setRelation(HIGH_ELF, GONDOR, Relation.FRIEND);
            setRelation(GUNDABAD, ANGMAR, Relation.FRIEND);
            setRelation(GUNDABAD, DOL_GULDUR, Relation.FRIEND);
            setRelation(GUNDABAD, MORDOR, Relation.FRIEND);
            setRelation(ANGMAR, DOL_GULDUR, Relation.ALLY);
            setRelation(ANGMAR, MORDOR, Relation.ALLY);
            setRelation(WOOD_ELF, LOTHLORIEN, Relation.ALLY);
            setRelation(WOOD_ELF, FANGORN, Relation.ALLY);
            setRelation(WOOD_ELF, DORWINION, Relation.ALLY);
            setRelation(DOL_GULDUR, MORDOR, Relation.ALLY);
            setRelation(DALE, DURINS_FOLK, Relation.ALLY);
            setRelation(DALE, ROHAN, Relation.FRIEND);
            setRelation(DALE, GONDOR, Relation.FRIEND);
            setRelation(DURINS_FOLK, DUNLAND, Relation.FRIEND);
            setRelation(LOTHLORIEN, FANGORN, Relation.ALLY);
            setRelation(DUNLAND, ISENGARD, Relation.FRIEND);
            setRelation(ISENGARD, HALF_TROLL, Relation.FRIEND);
            setRelation(FANGORN, TAURETHRIM, Relation.ALLY);
            setRelation(ROHAN, GONDOR, Relation.ALLY);
            setRelation(MORDOR, RHUDEL, Relation.FRIEND);
            setRelation(MORDOR, NEAR_HARAD, Relation.FRIEND);
            setRelation(MORDOR, MORWAITH, Relation.FRIEND);
            setRelation(MORDOR, HALF_TROLL, Relation.ALLY);
            setRelation(NEAR_HARAD, MORWAITH, Relation.FRIEND);
            setRelation(NEAR_HARAD, HALF_TROLL, Relation.FRIEND);
            setRelation(HOBBIT, GUNDABAD, Relation.MORTAL_ENEMY);
            setRelation(HOBBIT, ANGMAR, Relation.MORTAL_ENEMY);
            setRelation(HOBBIT, DOL_GULDUR, Relation.MORTAL_ENEMY);
            setRelation(HOBBIT, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(HOBBIT, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(HOBBIT, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(HOBBIT, DARK_HUORN, Relation.MORTAL_ENEMY);
            setRelation(BREE, GUNDABAD, Relation.MORTAL_ENEMY);
            setRelation(BREE, ANGMAR, Relation.MORTAL_ENEMY);
            setRelation(BREE, DOL_GULDUR, Relation.MORTAL_ENEMY);
            setRelation(BREE, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(BREE, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(BREE, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(BREE, DARK_HUORN, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, GUNDABAD, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, ANGMAR, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, DOL_GULDUR, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, DUNLAND, Relation.ENEMY);
            setRelation(RANGER_NORTH, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, RHUDEL, Relation.ENEMY);
            setRelation(RANGER_NORTH, NEAR_HARAD, Relation.ENEMY);
            setRelation(RANGER_NORTH, MORWAITH, Relation.ENEMY);
            setRelation(RANGER_NORTH, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(RANGER_NORTH, DARK_HUORN, Relation.MORTAL_ENEMY);
            setRelation(BLUE_MOUNTAINS, GUNDABAD, Relation.MORTAL_ENEMY);
            setRelation(BLUE_MOUNTAINS, ANGMAR, Relation.MORTAL_ENEMY);
            setRelation(BLUE_MOUNTAINS, DOL_GULDUR, Relation.MORTAL_ENEMY);
            setRelation(BLUE_MOUNTAINS, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(BLUE_MOUNTAINS, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(BLUE_MOUNTAINS, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(HIGH_ELF, GUNDABAD, Relation.MORTAL_ENEMY);
            setRelation(HIGH_ELF, ANGMAR, Relation.MORTAL_ENEMY);
            setRelation(HIGH_ELF, DOL_GULDUR, Relation.MORTAL_ENEMY);
            setRelation(HIGH_ELF, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(HIGH_ELF, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(HIGH_ELF, RHUDEL, Relation.ENEMY);
            setRelation(HIGH_ELF, NEAR_HARAD, Relation.ENEMY);
            setRelation(HIGH_ELF, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, WOOD_ELF, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, DALE, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, DURINS_FOLK, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, LOTHLORIEN, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, FANGORN, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, ROHAN, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, GONDOR, Relation.MORTAL_ENEMY);
            setRelation(GUNDABAD, DORWINION, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, WOOD_ELF, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, DALE, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, DURINS_FOLK, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, LOTHLORIEN, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, FANGORN, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, ROHAN, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, GONDOR, Relation.MORTAL_ENEMY);
            setRelation(ANGMAR, DORWINION, Relation.MORTAL_ENEMY);
            setRelation(WOOD_ELF, DOL_GULDUR, Relation.MORTAL_ENEMY);
            setRelation(WOOD_ELF, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(WOOD_ELF, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(WOOD_ELF, RHUDEL, Relation.ENEMY);
            setRelation(WOOD_ELF, NEAR_HARAD, Relation.ENEMY);
            setRelation(WOOD_ELF, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, DALE, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, DURINS_FOLK, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, LOTHLORIEN, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, FANGORN, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, ROHAN, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, GONDOR, Relation.MORTAL_ENEMY);
            setRelation(DOL_GULDUR, DORWINION, Relation.MORTAL_ENEMY);
            setRelation(DALE, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(DALE, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(DALE, RHUDEL, Relation.ENEMY);
            setRelation(DALE, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(DURINS_FOLK, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(DURINS_FOLK, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(DURINS_FOLK, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(LOTHLORIEN, ISENGARD, Relation.MORTAL_ENEMY);
            setRelation(LOTHLORIEN, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(LOTHLORIEN, RHUDEL, Relation.ENEMY);
            setRelation(LOTHLORIEN, NEAR_HARAD, Relation.ENEMY);
            setRelation(LOTHLORIEN, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(DUNLAND, ROHAN, Relation.MORTAL_ENEMY);
            setRelation(DUNLAND, GONDOR, Relation.ENEMY);
            setRelation(ISENGARD, FANGORN, Relation.MORTAL_ENEMY);
            setRelation(ISENGARD, ROHAN, Relation.MORTAL_ENEMY);
            setRelation(ISENGARD, GONDOR, Relation.MORTAL_ENEMY);
            setRelation(ISENGARD, DORWINION, Relation.MORTAL_ENEMY);
            setRelation(FANGORN, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(FANGORN, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(ROHAN, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(ROHAN, RHUDEL, Relation.MORTAL_ENEMY);
            setRelation(ROHAN, NEAR_HARAD, Relation.ENEMY);
            setRelation(ROHAN, MORWAITH, Relation.ENEMY);
            setRelation(ROHAN, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(GONDOR, MORDOR, Relation.MORTAL_ENEMY);
            setRelation(GONDOR, RHUDEL, Relation.MORTAL_ENEMY);
            setRelation(GONDOR, NEAR_HARAD, Relation.MORTAL_ENEMY);
            setRelation(GONDOR, MORWAITH, Relation.ENEMY);
            setRelation(GONDOR, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(MORDOR, DORWINION, Relation.MORTAL_ENEMY);
            setRelation(MORDOR, TAURETHRIM, Relation.MORTAL_ENEMY);
            setRelation(DORWINION, HALF_TROLL, Relation.MORTAL_ENEMY);
            setRelation(NEAR_HARAD, TAURETHRIM, Relation.ENEMY);
            setRelation(MORWAITH, TAURETHRIM, Relation.MORTAL_ENEMY);
            setRelation(TAURETHRIM, HALF_TROLL, Relation.MORTAL_ENEMY);
            HOBBIT.approvesWarCrimes = false;
            BREE.approvesWarCrimes = false;
            RANGER_NORTH.approvesWarCrimes = false;
            BLUE_MOUNTAINS.approvesWarCrimes = false;
            HIGH_ELF.approvesWarCrimes = false;
            WOOD_ELF.approvesWarCrimes = false;
            DALE.approvesWarCrimes = false;
            DURINS_FOLK.approvesWarCrimes = false;
            LOTHLORIEN.approvesWarCrimes = false;
            FANGORN.approvesWarCrimes = false;
            ROHAN.approvesWarCrimes = false;
            GONDOR.approvesWarCrimes = false;
            DORWINION.approvesWarCrimes = false;
            RHUDEL.approvesWarCrimes = false;
            NEAR_HARAD.approvesWarCrimes = false;
            HOBBIT.rank(10, "guest");
            HOBBIT.pledgeRank = HOBBIT.rank(100, "friend");
            HOBBIT.rank(250, "hayward");
            HOBBIT.rank(500, "bounder");
            HOBBIT.rank(1000, "shirriff");
            HOBBIT.rank(2000, "chief");
            HOBBIT.rank(3000, "thain");
            BREE.rank(10, "guest");
            BREE.rank(50, "friend");
            BREE.pledgeRank = BREE.rank(100, "townsman");
            BREE.rank(200, "trustee");
            BREE.rank(500, "champion");
            BREE.rank(1000, "captain");
            BREE.rank(2000, "master");
            RANGER_NORTH.rank(10, "friend");
            RANGER_NORTH.rank(50, "warden");
            RANGER_NORTH.pledgeRank = RANGER_NORTH.rank(100, "ranger");
            RANGER_NORTH.rank(200, "ohtar");
            RANGER_NORTH.rank(500, "roquen");
            RANGER_NORTH.rank(1000, "champion");
            RANGER_NORTH.rank(2000, "captain");
            BLUE_MOUNTAINS.rank(10, "guest");
            BLUE_MOUNTAINS.rank(50, "friend");
            BLUE_MOUNTAINS.pledgeRank = BLUE_MOUNTAINS.rank(100, "warden");
            BLUE_MOUNTAINS.rank(200, "axebearer");
            BLUE_MOUNTAINS.rank(500, "champion");
            BLUE_MOUNTAINS.rank(1000, "captain");
            BLUE_MOUNTAINS.rank(1500, "noble");
            BLUE_MOUNTAINS.rank(3000, "lord", true);
            HIGH_ELF.rank(10, "guest");
            HIGH_ELF.rank(50, "friend");
            HIGH_ELF.pledgeRank = HIGH_ELF.rank(100, "warrior");
            HIGH_ELF.rank(200, "herald");
            HIGH_ELF.rank(500, "captain");
            HIGH_ELF.rank(1000, "noble");
            HIGH_ELF.rank(2000, "commander");
            HIGH_ELF.rank(3000, "lord", true);
            GUNDABAD.rank(10, "thrall");
            GUNDABAD.rank(50, "snaga");
            GUNDABAD.pledgeRank = GUNDABAD.rank(100, "raider");
            GUNDABAD.rank(200, "ravager");
            GUNDABAD.rank(500, "scourge");
            GUNDABAD.rank(1000, "warlord");
            GUNDABAD.rank(2000, "chieftain");
            ANGMAR.rank(10, "thrall");
            ANGMAR.rank(50, "servant");
            ANGMAR.pledgeRank = ANGMAR.rank(100, "kinsman");
            ANGMAR.rank(200, "warrior");
            ANGMAR.rank(500, "champion");
            ANGMAR.rank(1000, "warlord");
            ANGMAR.rank(2000, "chieftain");
            WOOD_ELF.rank(50, "guest");
            WOOD_ELF.pledgeRank = WOOD_ELF.rank(100, "friend");
            WOOD_ELF.rank(200, "guard");
            WOOD_ELF.rank(500, "herald");
            WOOD_ELF.rank(1000, "captain");
            WOOD_ELF.rank(2000, "noble");
            WOOD_ELF.rank(3000, "lord", true);
            DOL_GULDUR.rank(10, "thrall");
            DOL_GULDUR.rank(50, "servant");
            DOL_GULDUR.pledgeRank = DOL_GULDUR.rank(100, "brigand");
            DOL_GULDUR.rank(200, "torchbearer");
            DOL_GULDUR.rank(500, "despoiler");
            DOL_GULDUR.rank(1000, "captain");
            DOL_GULDUR.rank(2000, "lieutenant");
            DALE.rank(10, "guest");
            DALE.rank(50, "friend");
            DALE.pledgeRank = DALE.rank(100, "soldier");
            DALE.rank(200, "herald");
            DALE.rank(500, "captain");
            DALE.rank(1000, "marshal");
            DALE.rank(2000, "lord", true);
            DURINS_FOLK.rank(10, "guest");
            DURINS_FOLK.rank(50, "friend");
            DURINS_FOLK.pledgeRank = DURINS_FOLK.rank(100, "oathfriend");
            DURINS_FOLK.rank(200, "axebearer");
            DURINS_FOLK.rank(500, "champion");
            DURINS_FOLK.rank(1000, "commander");
            DURINS_FOLK.rank(1500, "lord", true);
            DURINS_FOLK.rank(3000, "uzbad", true);
            LOTHLORIEN.rank(10, "guest");
            LOTHLORIEN.rank(50, "friend");
            LOTHLORIEN.pledgeRank = LOTHLORIEN.rank(100, "warden");
            LOTHLORIEN.rank(200, "warrior");
            LOTHLORIEN.rank(500, "herald", true);
            LOTHLORIEN.rank(1000, "captain");
            LOTHLORIEN.rank(2000, "noble");
            LOTHLORIEN.rank(3000, "lord", true);
            DUNLAND.rank(10, "guest");
            DUNLAND.rank(50, "kinsman");
            DUNLAND.pledgeRank = DUNLAND.rank(100, "warrior");
            DUNLAND.rank(200, "bearer");
            DUNLAND.rank(500, "avenger");
            DUNLAND.rank(1000, "warlord");
            DUNLAND.rank(2000, "chieftain");
            ISENGARD.rank(10, "thrall");
            ISENGARD.rank(50, "snaga");
            ISENGARD.pledgeRank = ISENGARD.rank(100, "soldier");
            ISENGARD.rank(200, "treefeller");
            ISENGARD.rank(500, "berserker");
            ISENGARD.rank(1000, "corporal");
            ISENGARD.rank(1500, "hand");
            ISENGARD.rank(3000, "captain");
            FANGORN.rank(10, "newcomer");
            FANGORN.rank(50, "friend");
            FANGORN.pledgeRank = FANGORN.rank(100, "treeherd");
            FANGORN.rank(250, "master");
            FANGORN.rank(500, "elder");
            ROHAN.rank(10, "guest");
            ROHAN.rank(50, "footman");
            ROHAN.pledgeRank = ROHAN.rank(100, "atarms");
            ROHAN.rank(250, "rider");
            ROHAN.rank(500, "esquire");
            ROHAN.rank(1000, "captain");
            ROHAN.rank(2000, "marshal");
            GONDOR.rank(10, "guest");
            GONDOR.rank(50, "friend");
            GONDOR.pledgeRank = GONDOR.rank(100, "atarms");
            GONDOR.rank(200, "soldier");
            GONDOR.rank(500, "knight");
            GONDOR.rank(1000, "champion");
            GONDOR.rank(1500, "captain");
            GONDOR.rank(3000, "lord", true);
            MORDOR.rank(10, "thrall");
            MORDOR.rank(50, "snaga");
            MORDOR.pledgeRank = MORDOR.rank(100, "brigand");
            MORDOR.rank(200, "slavedriver");
            MORDOR.rank(500, "despoiler");
            MORDOR.rank(1000, "captain");
            MORDOR.rank(1500, "lieutenant");
            MORDOR.rank(3000, "commander");
            DORWINION.rank(10, "guest");
            DORWINION.rank(50, "vinehand");
            DORWINION.pledgeRank = DORWINION.rank(100, "merchant");
            DORWINION.rank(200, "guard");
            DORWINION.rank(500, "captain");
            DORWINION.rank(1000, "master");
            DORWINION.rank(1500, "chief");
            DORWINION.rank(3000, "lord", true);
            RHUDEL.rank(10, "bondsman");
            RHUDEL.rank(50, "levyman");
            RHUDEL.pledgeRank = RHUDEL.rank(100, "clansman");
            RHUDEL.rank(200, "warrior");
            RHUDEL.rank(500, "champion");
            RHUDEL.rank(1000, "golden");
            RHUDEL.rank(1500, "warlord");
            RHUDEL.rank(3000, "chieftain");
            NEAR_HARAD.rank(10, "guest");
            NEAR_HARAD.rank(50, "friend");
            NEAR_HARAD.pledgeRank = NEAR_HARAD.rank(100, "kinsman");
            NEAR_HARAD.rank(200, "warrior");
            NEAR_HARAD.rank(500, "champion");
            NEAR_HARAD.rank(1000, "serpentguard");
            NEAR_HARAD.rank(1500, "warlord");
            NEAR_HARAD.rank(3000, "prince", true);
            MORWAITH.rank(10, "guest");
            MORWAITH.rank(50, "friend");
            MORWAITH.pledgeRank = MORWAITH.rank(100, "kinsman");
            MORWAITH.rank(250, "hunter");
            MORWAITH.rank(500, "warrior");
            MORWAITH.rank(1000, "chief");
            MORWAITH.rank(3000, "greatchief");
            TAURETHRIM.rank(10, "guest");
            TAURETHRIM.rank(50, "friend");
            TAURETHRIM.pledgeRank = TAURETHRIM.rank(100, "forestman");
            TAURETHRIM.rank(200, "warrior");
            TAURETHRIM.rank(500, "champion");
            TAURETHRIM.rank(1000, "warlord");
            TAURETHRIM.rank(3000, "splendour");
            HALF_TROLL.rank(10, "guest");
            HALF_TROLL.rank(50, "scavenger");
            HALF_TROLL.pledgeRank = HALF_TROLL.rank(100, "kin");
            HALF_TROLL.rank(200, "warrior");
            HALF_TROLL.rank(500, "raider");
            HALF_TROLL.rank(1000, "warlord");
            HALF_TROLL.rank(2000, "chieftain");
            DURINS_FOLK.legacyAliases.add("DWARF");
            LOTHLORIEN.legacyAliases.add("GALADHRIM");
            ISENGARD.legacyAliases.add("URUK_HAI");
            RHUDEL.legacyAliases.add("RHUN");
            MORWAITH.legacyAliases.add("MOREDAIN");
            TAURETHRIM.legacyAliases.add("TAUREDAIN");
            for (Faction f : values()) {
                if (f.allowPlayer && f != UTUMNO) {
                    setRelation(f, UTUMNO, Relation.MORTAL_ENEMY);
                }
            }
        }

        private static void setRelation(Faction a, Faction b, Relation relation) {
            RELATIONS[a.ordinal()][b.ordinal()] = relation;
            RELATIONS[b.ordinal()][a.ordinal()] = relation;
        }

        private Rank rank(float alignment, String name) {
            return rank(alignment, name, false);
        }

        private Rank rank(float alignment, String name, boolean gendered) {
            if (ranks.stream().anyMatch(r -> r.alignment() == alignment)) {
                throw new IllegalArgumentException("Two ranks cannot have the same alignment value!");
            }
            Rank rank = new Rank(this, alignment, name, gendered);
            ranks.add(rank);
            ranks.sort((a, b) -> Float.compare(b.alignment(), a.alignment()));
            return rank;
        }

        /** Code name or legacy alias, e.g. DWARF for DURINS_FOLK. */
        public static @Nullable Faction forName(String name) {
            for (Faction f : values()) {
                if (f.name().equals(name) || f.legacyAliases.contains(name)) {
                    return f;
                }
            }
            return null;
        }

        public static List<Faction> playable() {
            return Arrays.stream(values()).filter(Faction::isPlayableAlignmentFaction).toList();
        }

        public Component displayName() {
            return Component.translatable("lotr.faction." + name() + ".name");
        }

        public boolean isPlayableAlignmentFaction() {
            return allowPlayer && !hasFixedAlignment;
        }

        // shortcut: default relations only; the /factionRelations world overrides (faction_relations.dat) come with that command
        public Relation relation(Faction other) {
            if (this == UNALIGNED || other == UNALIGNED) {
                return Relation.NEUTRAL;
            }
            if (this == HOSTILE || other == HOSTILE) {
                return Relation.MORTAL_ENEMY;
            }
            if (this == other) {
                return Relation.ALLY;
            }
            Relation relation = RELATIONS[ordinal()][other.ordinal()];
            return relation == null ? Relation.NEUTRAL : relation;
        }

        public Rank getRank(float alignment) {
            for (Rank rank : ranks) {
                if (alignment >= rank.alignment()) {
                    return rank;
                }
            }
            return alignment >= 0 ? Rank.NEUTRAL : Rank.ENEMY;
        }

        public Rank firstRank() {
            return ranks.isEmpty() ? Rank.NEUTRAL : ranks.getLast();
        }

        /** getRankAbove: the next rank up; the top rank stays itself. */
        public Rank rankAbove(Rank rank) {
            int index = rank.isDummy() ? ranks.size() : ranks.indexOf(rank);
            if (ranks.isEmpty() || index < 0) {
                return Rank.NEUTRAL;
            }
            return ranks.get(Math.max(index - 1, 0));
        }
    }

    /** LOTRFactionRank; NEUTRAL and ENEMY are the dummy ranks below a faction's first rank. */
    public record Rank(@Nullable Faction faction, float alignment, String name, boolean gendered) {
        public static final Rank NEUTRAL = new Rank(null, 0, "lotr.faction.rank.neutral", false);
        public static final Rank ENEMY = new Rank(null, 0, "lotr.faction.rank.enemy", false);

        public boolean isDummy() {
            return faction == null;
        }

        // shortcut: always the masculine name; the "_fm" names need the feminine-rank option and titles of the faction GUI
        public Component displayName() {
            return Component.translatable(faction == null ? name : "lotr.faction." + faction.name() + ".rank." + name);
        }
    }

    /** The faction part of LOTRPlayerData: alignments, viewed faction and the last viewed faction of each region. */
    public record AlignmentData(Map<Faction, Float> alignments, Faction viewing, Map<Region, Faction> lastViewed) {
        public static final AlignmentData DEFAULT = new AlignmentData(Map.of(), Faction.HOBBIT, Map.of());
        static final MapCodec<AlignmentData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.unboundedMap(Faction.CODEC, Codec.FLOAT).optionalFieldOf("alignments", Map.of()).forGetter(AlignmentData::alignments),
                Faction.CODEC.optionalFieldOf("viewing", Faction.HOBBIT).forGetter(AlignmentData::viewing),
                Codec.unboundedMap(Region.CODEC, Faction.CODEC).optionalFieldOf("last_viewed", Map.of()).forGetter(AlignmentData::lastViewed)
        ).apply(i, AlignmentData::new));
        static final StreamCodec<RegistryFriendlyByteBuf, AlignmentData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, Faction.STREAM_CODEC, ByteBufCodecs.FLOAT), AlignmentData::alignments,
                Faction.STREAM_CODEC, AlignmentData::viewing,
                ByteBufCodecs.map(HashMap::new, Region.STREAM_CODEC, Faction.STREAM_CODEC), AlignmentData::lastViewed,
                AlignmentData::new);

        public float alignment(Faction faction) {
            return faction.hasFixedAlignment ? faction.fixedAlignment : alignments.getOrDefault(faction, 0f);
        }

        /** getRegionLastViewedFaction: defaults to the region's first faction. */
        public Faction lastViewed(Region region) {
            return lastViewed.getOrDefault(region, region.factions().getFirst());
        }

        AlignmentData withAlignment(Faction faction, float alignment) {
            if (!faction.isPlayableAlignmentFaction()) {
                return this;
            }
            Map<Faction, Float> map = new EnumMap<>(Faction.class);
            map.putAll(alignments);
            map.put(faction, alignment);
            return new AlignmentData(map, viewing, lastViewed);
        }
    }

    /** The viewing-faction part of LOTRPacketClientInfo, sent by the alignment cycle keys. */
    public record ViewFaction(Faction viewing, Map<Region, Faction> lastViewed) implements CustomPacketPayload {
        public static final Type<ViewFaction> TYPE = new Type<>(Identifier.fromNamespaceAndPath(LOTR.MODID, "view_faction"));
        static final StreamCodec<RegistryFriendlyByteBuf, ViewFaction> STREAM_CODEC = StreamCodec.composite(
                Faction.STREAM_CODEC, ViewFaction::viewing,
                ByteBufCodecs.map(HashMap::new, Region.STREAM_CODEC, Faction.STREAM_CODEC, Region.values().length), ViewFaction::lastViewed,
                ViewFaction::new);

        @Override
        public Type<ViewFaction> type() {
            return TYPE;
        }

        private static void handle(ViewFaction message, IPayloadContext context) {
            Player player = context.player();
            AlignmentData data = data(player);
            Map<Region, Faction> lastViewed = new EnumMap<>(Region.class);
            lastViewed.putAll(data.lastViewed());
            // setRegionLastViewedFaction only keeps a faction of that region; only region factions can be viewed
            message.lastViewed().forEach((region, faction) -> {
                if (faction.region == region) {
                    lastViewed.put(region, faction);
                }
            });
            Faction viewing = message.viewing().region != null ? message.viewing() : data.viewing();
            player.setData(ALIGNMENT, new AlignmentData(data.alignments(), viewing, lastViewed));
        }
    }
}
