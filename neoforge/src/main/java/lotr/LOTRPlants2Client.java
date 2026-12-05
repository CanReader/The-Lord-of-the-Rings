package lotr;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Biome grass tint for plants that used the grass colour multiplier in 1.7.10 (clover, LOTRBlockTallGrass variants). */
@EventBusSubscriber(modid = LOTR.MODID, value = Dist.CLIENT)
public class LOTRPlants2Client {
    @SubscribeEvent
    static void onBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(BlockTintSources.grass()), Stream.of("clover", "four_leaf_clover",
                        "short_grass", "flowery_grass", "wheatgrass", "thistle", "nettles", "jungle_sprout")
                .map(n -> BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(LOTR.MODID, n)))
                .toArray(Block[]::new));
    }
}
