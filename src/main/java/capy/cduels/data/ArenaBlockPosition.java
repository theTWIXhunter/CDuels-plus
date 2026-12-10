package capy.cduels.data;

import java.util.UUID;
import org.bukkit.block.Block;

public record ArenaBlockPosition(UUID worldId, int x, int y, int z) {
    public static ArenaBlockPosition from(Block block) {
        return new ArenaBlockPosition(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }
}
