package lotr;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Tints fallen vanilla-tree leaves the way vanilla BlockColors tints the leaves themselves. */
@Mod(value = LOTR.MODID, dist = Dist.CLIENT)
public class LOTRWood2Client {
    public LOTRWood2Client(IEventBus modBus) {
        modBus.addListener(RegisterColorHandlersEvent.BlockTintSources.class, e -> {
            var fallen = LOTRWood2.FALLEN_VANILLA;
            e.register(List.of(BlockTintSources.constant(-10380959)), fallen.get("spruce").get());
            e.register(List.of(BlockTintSources.constant(-8345771)), fallen.get("birch").get());
            e.register(List.of(BlockTintSources.foliage()),
                    Stream.of("oak", "jungle", "acacia", "dark_oak").map(n -> fallen.get(n).get()).toArray(Block[]::new));
        });
    }
}
