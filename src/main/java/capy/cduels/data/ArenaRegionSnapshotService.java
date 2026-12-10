package capy.cduels.data;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class ArenaRegionSnapshotService {
    private static final int MAGIC = 0x43445545;
    private static final int FORMAT_VERSION = 1;
    private static final String SNAPSHOT_SUFFIX = ".snapshot.gz";

    private final JavaPlugin plugin;
    private final File directory;

    public ArenaRegionSnapshotService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.directory = new File(plugin.getDataFolder(), "arena-region-snapshots");
    }

    public void recoverPendingSnapshots() {
        if (!this.directory.exists()) {
            return;
        }
        File[] snapshots = this.directory.listFiles((dir, name) -> name.endsWith(SNAPSHOT_SUFFIX));
        if (snapshots == null) {
            this.plugin.getLogger().severe("Could not list pending arena region snapshots in " + this.directory);
            return;
        }
        Arrays.sort(snapshots);
        for (File snapshot : snapshots) {
            this.restoreSnapshot(snapshot);
        }
    }

    public Set<ArenaBlockPosition> capture(Arena arena) {
        if (arena == null) {
            return Set.of();
        }
        File snapshotFile = this.snapshotFile(arena.getName());
        if (snapshotFile.exists()) {
            this.plugin.getLogger().severe("Cannot start a duel in arena '" + arena.getName() + "': an earlier region snapshot is still pending restoration.");
            return null;
        }
        if (!arena.hasRegion()) {
            return Set.of();
        }
        boolean saveRegion = arena.isRegionRestoreEnabled();

        Location first = arena.getRegionCornerOne();
        Location second = arena.getRegionCornerTwo();
        World world = first.getWorld();
        int minX = Math.min(first.getBlockX(), second.getBlockX());
        int minY = Math.min(first.getBlockY(), second.getBlockY());
        int minZ = Math.min(first.getBlockZ(), second.getBlockZ());
        int maxX = Math.max(first.getBlockX(), second.getBlockX());
        int maxY = Math.max(first.getBlockY(), second.getBlockY());
        int maxZ = Math.max(first.getBlockZ(), second.getBlockZ());
        if (minY < world.getMinHeight() || maxY >= world.getMaxHeight()) {
            this.plugin.getLogger().severe("Cannot capture arena '" + arena.getName() + "': region Y bounds are outside world '" + world.getName() + "'.");
            return null;
        }

        File temporaryFile = new File(this.directory, snapshotFile.getName() + ".tmp");
        Set<ArenaBlockPosition> originalBlocks = new HashSet<>();
        try {
            long blockCount = regionVolume(minX, minY, minZ, maxX, maxY, maxZ);
            if (saveRegion && !this.directory.exists() && !this.directory.mkdirs()) {
                throw new IOException("Could not create " + this.directory);
            }
            try (DataOutputStream output = saveRegion
                ? new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(temporaryFile.toPath())))
                : null) {
                if (output != null) {
                    output.writeInt(MAGIC);
                    output.writeInt(FORMAT_VERSION);
                    output.writeUTF(arena.getName());
                    output.writeUTF(world.getName());
                    output.writeUTF(world.getUID().toString());
                    output.writeInt(minX);
                    output.writeInt(minY);
                    output.writeInt(minZ);
                    output.writeInt(maxX);
                    output.writeInt(maxY);
                    output.writeInt(maxZ);
                    output.writeLong(blockCount);
                }
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            Block block = world.getBlockAt(x, y, z);
                            if (!block.getType().isAir()) {
                                originalBlocks.add(ArenaBlockPosition.from(block));
                            }
                            if (output != null) {
                                output.writeUTF(block.getBlockData().getAsString());
                                this.writeInventory(output, block);
                            }
                        }
                    }
                }
            }
            if (saveRegion) {
                this.moveIntoPlace(temporaryFile, snapshotFile);
                this.plugin.getLogger().info("Saved pre-duel region snapshot for arena '" + arena.getName() + "'.");
            }
            return Set.copyOf(originalBlocks);
        } catch (IOException | RuntimeException exception) {
            this.plugin.getLogger().severe("Failed to capture arena '" + arena.getName() + "': " + exception.getMessage());
            try {
                Files.deleteIfExists(temporaryFile.toPath());
            } catch (IOException cleanupException) {
                this.plugin.getLogger().warning("Could not remove incomplete arena snapshot " + temporaryFile + ": " + cleanupException.getMessage());
            }
            return null;
        }
    }

    public void restore(Arena arena) {
        if (arena != null) {
            this.restoreSnapshot(this.snapshotFile(arena.getName()));
        }
    }

    private void writeInventory(DataOutputStream output, Block block) throws IOException {
        BlockState state = block.getState();
        if (!(state instanceof InventoryHolder inventoryHolder)) {
            output.writeBoolean(false);
            return;
        }
        output.writeBoolean(true);
        YamlConfiguration serialized = new YamlConfiguration();
        serialized.set("contents", Arrays.asList(inventoryHolder.getInventory().getContents()));
        byte[] bytes = serialized.saveToString().getBytes(StandardCharsets.UTF_8);
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private void restoreSnapshot(File snapshotFile) {
        if (!snapshotFile.isFile()) {
            return;
        }
        String arenaName;
        try (DataInputStream input = new DataInputStream(new GZIPInputStream(Files.newInputStream(snapshotFile.toPath())))) {
            if (input.readInt() != MAGIC) {
                throw new IOException("Unrecognized snapshot format");
            }
            if (input.readInt() != FORMAT_VERSION) {
                throw new IOException("Unsupported snapshot version");
            }
            arenaName = input.readUTF();
            String worldName = input.readUTF();
            UUID worldId = UUID.fromString(input.readUTF());
            int minX = input.readInt();
            int minY = input.readInt();
            int minZ = input.readInt();
            int maxX = input.readInt();
            int maxY = input.readInt();
            int maxZ = input.readInt();
            long blockCount = input.readLong();
            if (blockCount != regionVolume(minX, minY, minZ, maxX, maxY, maxZ)) {
                throw new IOException("Snapshot region size does not match its block count");
            }
            World world = Bukkit.getWorld(worldId);
            if (world == null) {
                world = Bukkit.getWorld(worldName);
            }
            if (world == null) {
                throw new IOException("World '" + worldName + "' is not loaded");
            }
            if (minY < world.getMinHeight() || maxY >= world.getMaxHeight()) {
                throw new IOException("Snapshot Y bounds are outside world '" + world.getName() + "'");
            }

            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        Block block = world.getBlockAt(x, y, z);
                        block.setBlockData(Bukkit.createBlockData(input.readUTF()), false);
                        if (input.readBoolean()) {
                            this.restoreInventory(input, block);
                        }
                    }
                }
            }
            if (input.read() != -1) {
                throw new IOException("Unexpected trailing data in snapshot");
            }
            world.save();
        } catch (IOException | RuntimeException exception) {
            this.plugin.getLogger().severe("Failed to restore arena region snapshot " + snapshotFile + ": " + exception.getMessage());
            return;
        }
        try {
            Files.delete(snapshotFile.toPath());
            this.plugin.getLogger().info("Restored and removed region snapshot for arena '" + arenaName + "'.");
        } catch (IOException exception) {
            this.plugin.getLogger().severe("Restored arena '" + arenaName + "' but could not remove its snapshot " + snapshotFile + ": " + exception.getMessage());
        }
    }

    private void restoreInventory(DataInputStream input, Block block) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > 128 * 1024 * 1024) {
            throw new IOException("Invalid serialized inventory size: " + length);
        }
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        YamlConfiguration serialized = YamlConfiguration.loadConfiguration(
            new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)
        );
        List<?> contents = serialized.getList("contents");
        BlockState state = block.getState();
        if (contents == null || !(state instanceof InventoryHolder inventoryHolder)) {
            throw new IOException("Snapshot inventory does not match block at " + block.getLocation());
        }
        List<ItemStack> items = new ArrayList<>(contents.size());
        for (Object item : contents) {
            if (item != null && !(item instanceof ItemStack)) {
                throw new IOException("Invalid item in inventory snapshot at " + block.getLocation());
            }
            items.add((ItemStack)item);
        }
        inventoryHolder.getInventory().setContents(items.toArray(ItemStack[]::new));
    }

    private File snapshotFile(String arenaName) {
        String encodedName = Base64.getUrlEncoder().withoutPadding().encodeToString(arenaName.getBytes(StandardCharsets.UTF_8));
        return new File(this.directory, encodedName + SNAPSHOT_SUFFIX);
    }

    private void moveIntoPlace(File source, File target) throws IOException {
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source.toPath(), target.toPath());
        }
    }

    private static long regionVolume(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) throws IOException {
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IOException("Invalid region bounds");
        }
        try {
            long xSize = (long)maxX - minX + 1;
            long ySize = (long)maxY - minY + 1;
            long zSize = (long)maxZ - minZ + 1;
            return Math.multiplyExact(Math.multiplyExact(xSize, ySize), zSize);
        } catch (ArithmeticException exception) {
            throw new IOException("Region is too large to snapshot", exception);
        }
    }
}
