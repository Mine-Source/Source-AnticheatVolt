package com.sourcevolt.anticheatvolt.spigot.listeners;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventPriority;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.CauldronLevelChangeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.FluidLevelChangeEvent;
import org.bukkit.event.block.MoistureChangeEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.data.type.RedstoneWire;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.block.SpongeAbsorbEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;

import io.papermc.paper.event.block.BlockBreakBlockEvent;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;

import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.movement.BlockPlacementHistory;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.block.BlockPlaceEvent;
import com.sourcevolt.anticheatvolt.spigot.impl.block.SpigotBlock;
import com.sourcevolt.anticheatvolt.spigot.impl.entity.SpigotEntityManager;

public class BlockListeners implements Listener {
    private final Map<BlockKey, PendingPistonRetraction> trackedPistons = new HashMap<>();
    private static final int MAX_BLOCK_CHANGES_PER_EVENT = 512;

    @EventHandler
    public void onBlockBreak(org.bukkit.event.block.BlockBreakEvent e) {
        Player p = SpigotEntityManager.getPlayer(e.getPlayer());
        com.sourcevolt.anticheatvolt.api.events.block.BlockBreakEvent event =
                new com.sourcevolt.anticheatvolt.api.events.block.BlockBreakEvent(p, new SpigotBlock(e.getBlock()));
        EventManager.callEvent(event);
        if (event.isCancelled()) e.setCancelled(true);
    }

    @EventHandler
    public void onBlockPlace(org.bukkit.event.block.BlockPlaceEvent e) {
        Player p = SpigotEntityManager.getPlayer(e.getPlayer());
        Block b = e.getBlock();
        BlockPlaceEvent event = new BlockPlaceEvent(p, new SpigotBlock(b), new SpigotBlock(e.getBlockAgainst()));
        EventManager.callEvent(event);
        if (event.isCancelled()) e.setCancelled(true);
    }

    /** Record committed changes with one server timestamp per event batch. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockBreak(org.bukkit.event.block.BlockBreakEvent e) {
        recordNearbyBlockChange(e.getBlock(), e.getBlock().getType().name(), "AIR",
                e.getBlock().getBlockData().getAsString(), "minecraft:air");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockPlace(org.bukkit.event.block.BlockPlaceEvent e) {
        org.bukkit.entity.Player player = e.getPlayer();
        VoltPlayer state = VoltPlayer.getCached(player.getUniqueId());
        if (state != null) {
            org.bukkit.Location location = player.getLocation();
            Block placed = e.getBlockPlaced();
            if (location.getWorld() != null
                    && Double.isFinite(location.getX()) && Double.isFinite(location.getY())
                    && Double.isFinite(location.getZ()) && Float.isFinite(location.getYaw())
                    && Float.isFinite(location.getPitch())) {
                state.blockPlacementHistory.add(new BlockPlacementHistory.Frame(System.nanoTime(),
                        location.getWorld().getName(), placed.getType().name(),
                        placed.getX(), placed.getY(), placed.getZ(),
                        location.getX(), location.getY(), location.getZ(),
                        location.getYaw(), location.getPitch(), player.isOnGround()));
            }
        }
        if (e instanceof BlockMultiPlaceEvent multi) {
            Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
            for (BlockState replaced : multi.getReplacedBlockStates()) {
                Block placed = replaced.getBlock();
                mergeChange(changes, placed, replaced.getType().name(), placed.getType().name(),
                        replaced.getBlockData().getAsString(), placed.getBlockData().getAsString());
            }
            recordNearbyBlockChanges(changes.values());
        } else {
            recordNearbyBlockChange(e.getBlockPlaced(),
                    e.getBlockReplacedState().getType().name(), e.getBlockPlaced().getType().name(),
                    e.getBlockReplacedState().getBlockData().getAsString(),
                    e.getBlockPlaced().getBlockData().getAsString());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockExplosion(BlockExplodeEvent e) {
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        for (Block block : e.blockList()) {
            mergeChange(changes, block, block.getType().name(), "AIR",
                    block.getBlockData().getAsString(), "minecraft:air");
        }
        recordNearbyBlockChanges(changes.values());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordEntityExplosion(EntityExplodeEvent e) {
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        for (Block block : e.blockList()) {
            mergeChange(changes, block, block.getType().name(), "AIR",
                    block.getBlockData().getAsString(), "minecraft:air");
        }
        recordNearbyBlockChanges(changes.values());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockBurn(BlockBurnEvent e) {
        Block block = e.getBlock();
        recordNearbyBlockChange(block, block.getType().name(), "AIR",
                block.getBlockData().getAsString(), "minecraft:air");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockFade(BlockFadeEvent e) {
        recordBlockTransition(e.getBlock(), e.getNewState());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockGrow(BlockGrowEvent e) {
        recordBlockTransition(e.getBlock(), e.getNewState());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockForm(BlockFormEvent e) {
        recordBlockTransition(e.getBlock(), e.getNewState());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockSpread(BlockSpreadEvent e) {
        recordBlockTransition(e.getBlock(), e.getNewState());
    }

    /** Covers block transformations initiated by entities (e.g. Endermen and falling blocks). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordEntityBlockChange(EntityChangeBlockEvent e) {
        Block block = e.getBlock();
        org.bukkit.block.data.BlockData next = e.getBlockData();
        recordNearbyBlockChange(block, block.getType().name(), e.getTo().name(),
                block.getBlockData().getAsString(), next.getAsString());
    }

    /** Paper reports blocks destroyed by piston or liquid interactions separately. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockBreakByBlock(BlockBreakBlockEvent e) {
        Block block = e.getBlock();
        recordNearbyBlockChange(block, block.getType().name(), "AIR",
                block.getBlockData().getAsString(), "minecraft:air");
    }

    /** Covers direct destroy operations initiated by physics, pistons, entities or commands. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockDestroy(BlockDestroyEvent e) {
        Block block = e.getBlock();
        recordNearbyBlockChange(block, block.getType().name(), e.getNewState().getMaterial().name(),
                block.getBlockData().getAsString(), e.getNewState().getAsString());
    }

    /**
     * Player interaction and ignition events occur before the final block state
     * is committed. Compare the pre-event snapshot with the state one tick later.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordPlayerBlockInteraction(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Block block = e.getClickedBlock();
        boolean boneMealInteraction = e.getItem() != null
                && e.getItem().getType() == org.bukkit.Material.BONE_MEAL;
        // Some Paper interaction paths expose a null event item even though
        // the hand inventory still contains the item used for the interaction.
        // Check both hands so bonemeal growth always gets its bounded pre-state
        // capture before the fertilization event mutates the crop.
        if (!boneMealInteraction) {
            org.bukkit.inventory.ItemStack mainHand = e.getPlayer().getInventory().getItemInMainHand();
            org.bukkit.inventory.ItemStack offHand = e.getPlayer().getInventory().getItemInOffHand();
            boneMealInteraction = (mainHand != null
                    && mainHand.getType() == org.bukkit.Material.BONE_MEAL)
                    || (offHand != null && offHand.getType() == org.bukkit.Material.BONE_MEAL);
        }
        if (boneMealInteraction) recordBonemealAreaAfterOneTick(block);
        org.bukkit.block.data.BlockData data = block.getBlockData();
        if (!(data instanceof org.bukkit.block.data.Openable)
                && !(data instanceof Powerable)
                && !(data instanceof org.bukkit.block.data.Lightable)) return;
        recordBlockAfterOneTick(block);
    }

    /**
     * Some server implementations commit bonemeal growth without exposing a
     * reliable pre-growth BlockFertilizeEvent snapshot. Capture a small,
     * bounded neighborhood before interaction and journal only actual changes
     * after the tick, preserving the exact BlockData transition.
     */
    private void recordBonemealAreaAfterOneTick(Block center) {
        if (center == null || center.getWorld() == null) return;
        org.bukkit.World world = center.getWorld();
        int centerX = center.getX(), centerY = center.getY(), centerZ = center.getZ();
        List<BlockSnapshot> before = new ArrayList<>(75);
        for (int x = centerX - 2; x <= centerX + 2; x++) {
            for (int y = centerY - 1; y <= centerY + 1; y++) {
                for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                    Block block = world.getBlockAt(x, y, z);
                    before.add(new BlockSnapshot(x, y, z, block.getBlockData().clone()));
                }
            }
        }
        com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
        if (adapter == null || adapter.getScheduler() == null) return;
        adapter.getScheduler().runDelayed(() -> {
            Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
            for (BlockSnapshot snapshot : before) {
                if (!world.isChunkLoaded(snapshot.x >> 4, snapshot.z >> 4)) continue;
                Block afterBlock = world.getBlockAt(snapshot.x, snapshot.y, snapshot.z);
                org.bukkit.block.data.BlockData after = afterBlock.getBlockData();
                String beforeState = snapshot.data.getAsString();
                String afterState = after.getAsString();
                if (beforeState.equals(afterState)) continue;
                mergeChange(changes, afterBlock, snapshot.data.getMaterial().name(),
                        after.getMaterial().name(), beforeState, afterState);
            }
            recordNearbyBlockChanges(changes.values());
        }, 1);
    }

    /** Fire ignition may be initiated by players, lightning, lava or dispensers. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockIgnite(BlockIgniteEvent e) {
        recordBlockAfterOneTick(e.getBlock());
    }

    private void recordBlockAfterOneTick(Block block) {
        if (block == null || block.getWorld() == null) return;
        org.bukkit.World world = block.getWorld();
        int x = block.getX(), y = block.getY(), z = block.getZ();
        org.bukkit.block.data.BlockData before = block.getBlockData().clone();
        com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
        if (adapter == null || adapter.getScheduler() == null) return;
        adapter.getScheduler().runDelayed(() -> {
            if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
            Block afterBlock = world.getBlockAt(x, y, z);
            org.bukkit.block.data.BlockData after = afterBlock.getBlockData();
            String beforeState = before.getAsString();
            String afterState = after.getAsString();
            if (beforeState.equals(afterState)) return;
            recordNearbyBlockChange(afterBlock, before.getMaterial().name(), after.getMaterial().name(),
                    beforeState, afterState);
        }, 1);
    }

    /** Cauldron type and level are both collision/query-relevant BlockData. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordCauldronLevelChange(CauldronLevelChangeEvent e) {
        recordBlockTransition(e.getBlock(), e.getNewState());
    }

    /** Bonemeal can mutate many blocks outside the normal grow event path. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBlockFertilize(BlockFertilizeEvent e) {
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        for (BlockState next : e.getBlocks()) {
            Block block = next.getBlock();
            mergeChange(changes, block, block.getType().name(), next.getType().name(),
                    block.getBlockData().getAsString(), next.getBlockData().getAsString());
        }
        recordNearbyBlockChanges(changes.values());
    }

    /** Fluid level changes alter collision and ray-trace state without changing material. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordFluidLevelChange(FluidLevelChangeEvent e) {
        Block block = e.getBlock();
        recordNearbyBlockChange(block, block.getType().name(), e.getNewData().getMaterial().name(),
                block.getBlockData().getAsString(), e.getNewData().getAsString());
    }

    /** Farmland moisture is part of BlockData and must survive historical rewinds. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordMoistureChange(MoistureChangeEvent e) {
        recordBlockTransition(e.getBlock(), e.getNewState());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBucketEmpty(PlayerBucketEmptyEvent e) {
        org.bukkit.Material placedMaterial;
        if (e.getBucket() == org.bukkit.Material.WATER_BUCKET) {
            placedMaterial = org.bukkit.Material.WATER;
        } else if (e.getBucket() == org.bukkit.Material.LAVA_BUCKET) {
            placedMaterial = org.bukkit.Material.LAVA;
        } else if (e.getBucket() == org.bukkit.Material.POWDER_SNOW_BUCKET) {
            placedMaterial = org.bukkit.Material.POWDER_SNOW;
        } else {
            return;
        }
        Block target = e.getBlockClicked().getRelative(e.getBlockFace());
        org.bukkit.block.data.BlockData before = target.getBlockData();
        org.bukkit.block.data.BlockData after = Bukkit.createBlockData(placedMaterial);
        recordNearbyBlockChange(target, before.getMaterial().name(), placedMaterial.name(),
                before.getAsString(), after.getAsString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordBucketFill(PlayerBucketFillEvent e) {
        // Paper's modern event exposes the source block separately from the
        // support block that was clicked. getBlockClicked() may be stone.
        Block target = e.getBlock();
        org.bukkit.Material current = target.getType();
        if (current != org.bukkit.Material.WATER && current != org.bukkit.Material.LAVA
                && current != org.bukkit.Material.POWDER_SNOW) {
            return;
        }
        org.bukkit.block.data.BlockData before = target.getBlockData();
        recordNearbyBlockChange(target, current.name(), "AIR", before.getAsString(), "minecraft:air");
    }

    /** Redstone power is a BlockData property on powerable blocks and wires. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordRedstonePowerChange(BlockRedstoneEvent e) {
        Block block = e.getBlock();
        org.bukkit.block.data.BlockData before = block.getBlockData();
        org.bukkit.block.data.BlockData after = before.clone();
        if (after instanceof RedstoneWire wire) {
            wire.setPower(Math.max(0, Math.min(15, e.getNewCurrent())));
        } else if (after instanceof Powerable powerable) {
            powerable.setPowered(e.getNewCurrent() > 0);
        } else {
            return;
        }
        recordNearbyBlockChange(block, block.getType().name(), block.getType().name(),
                before.getAsString(), after.getAsString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordLeavesDecay(LeavesDecayEvent e) {
        Block block = e.getBlock();
        recordNearbyBlockChange(block, block.getType().name(), "AIR",
                block.getBlockData().getAsString(), "minecraft:air");
    }

    /** Sponge absorption changes several blocks as one event; keep it bounded as a batch. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordSpongeAbsorb(SpongeAbsorbEvent e) {
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        Block sponge = e.getBlock();
        // Paper fires SpongeAbsorbEvent after the absorbed blocks have already
        // been cleared, so the supplied BlockState objects may expose AIR.
        // Reconstruct the event's known pre-state instead of treating that
        // committed state as the before-state.
        org.bukkit.block.data.BlockData spongeBefore =
                Bukkit.createBlockData(org.bukkit.Material.SPONGE);
        org.bukkit.block.data.BlockData spongeAfter =
                Bukkit.createBlockData(org.bukkit.Material.WET_SPONGE);
        mergeChange(changes, sponge, org.bukkit.Material.SPONGE.name(),
                org.bukkit.Material.WET_SPONGE.name(),
                spongeBefore.getAsString(), spongeAfter.getAsString());
        org.bukkit.block.data.BlockData absorbedWater =
                Bukkit.createBlockData(org.bukkit.Material.WATER);
        for (BlockState absorbed : e.getBlocks()) {
            Block block = absorbed.getBlock();
            mergeChange(changes, block, org.bukkit.Material.WATER.name(), "AIR",
                    absorbedWater.getAsString(), "minecraft:air");
        }
        recordNearbyBlockChanges(changes.values());
    }


    /**
     * A chunk packet is a fresh client-side baseline. Since this journal does
     * not retain full chunk snapshots, older block rewind data is no longer
     * provable after a chunk is sent again or removed from the client's view.
     * Invalidate conservatively rather than replaying stale per-block deltas.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChunkLoad(PlayerChunkLoadEvent e) {
        recordChunkBoundary(e.getPlayer(), e.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChunkUnload(PlayerChunkUnloadEvent e) {
        recordChunkUnload(e.getPlayer(), e.getChunk());
    }

    private static void recordChunkBoundary(org.bukkit.entity.Player player, org.bukkit.Chunk chunk) {
        if (player == null || chunk == null || player.hasMetadata("NPC")) return;
        com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(player);
        if (wrapped == null || wrapped.getWorld() == null) return;
        wrapped.getWorld().getReplicationHistory().recordChunkBoundary(
                chunk.getWorld().getName(), chunk.getX(), chunk.getZ(), System.nanoTime());
    }

    private static void recordChunkUnload(org.bukkit.entity.Player player, org.bukkit.Chunk chunk) {
        if (player == null || chunk == null || player.hasMetadata("NPC")) return;
        com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(player);
        if (wrapped == null || wrapped.getWorld() == null) return;
        wrapped.getWorld().getReplicationHistory().recordChunkUnload(
                chunk.getWorld().getName(), chunk.getX(), chunk.getZ(), System.nanoTime());
    }

    private void recordBlockTransition(Block block, BlockState next) {
        recordNearbyBlockChange(block, block.getType().name(), next.getType().name(),
                block.getBlockData().getAsString(), next.getBlockData().getAsString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordPistonExtend(BlockPistonExtendEvent e) {
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        Block piston = e.getBlock();
        org.bukkit.block.data.BlockData pistonBefore = piston.getBlockData();
        org.bukkit.block.data.BlockData pistonAfter = pistonBefore.clone();
        if (pistonAfter instanceof org.bukkit.block.data.type.Piston pistonData) {
            pistonData.setExtended(true);
            mergeChange(changes, piston, piston.getType().name(), piston.getType().name(),
                    pistonBefore.getAsString(), pistonAfter.getAsString());
        }
        List<Block> moved = new ArrayList<>(e.getBlocks());
        moved.sort(Comparator.<Block>comparingDouble(
                block -> block.getLocation().distanceSquared(e.getBlock().getLocation())).reversed());
        for (Block block : moved) {
            Block destination = block.getRelative(e.getDirection());
            String movedData = block.getBlockData().getAsString();
            mergeChange(changes, block, block.getType().name(), "AIR",
                    movedData, "minecraft:air");
            mergeChange(changes, destination, destination.getType().name(), block.getType().name(),
                    destination.getBlockData().getAsString(), movedData);
        }
        // The first moved block's source becomes the piston head, not air.
        Block head = piston.getRelative(e.getDirection());
        org.bukkit.block.data.BlockData headAfter = Bukkit.createBlockData(org.bukkit.Material.PISTON_HEAD);
        if (headAfter instanceof org.bukkit.block.data.type.PistonHead pistonHead
                && piston.getType() == org.bukkit.Material.STICKY_PISTON) {
            pistonHead.setType(org.bukkit.block.data.type.PistonHead.Type.STICKY);
        }
        if (headAfter instanceof org.bukkit.block.data.Directional directional) {
            directional.setFacing(e.getDirection());
        }
        mergeChange(changes, head, head.getType().name(), org.bukkit.Material.PISTON_HEAD.name(),
                head.getBlockData().getAsString(), headAfter.getAsString());
        recordNearbyBlockChanges(changes.values());
        trackPistonRetraction(piston, e.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordPistonRetract(BlockPistonRetractEvent e) {
        Block piston = e.getBlock();
        BlockKey pistonKey = new BlockKey(piston.getWorld().getName(),
                piston.getX(), piston.getY(), piston.getZ());
        // A tracked extension has a complete post-extension baseline for the
        // whole push line. Let its bounded poll record the atomic retraction.
        if (trackedPistons.containsKey(pistonKey)) return;
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        String pistonBeforeState = null;
        org.bukkit.block.data.BlockData pistonAfter = piston.getBlockData().clone();
        if (pistonAfter instanceof org.bukkit.block.data.type.Piston pistonAfterData) {
            // The event proves this piston was extended before retraction.
            // Capture that state explicitly, then reconcile the committed state
            // one tick later because Paper may expose the old or new BlockData
            // at MONITOR depending on the implementation's event timing.
            org.bukkit.block.data.BlockData pistonBefore = pistonAfter.clone();
            org.bukkit.block.data.type.Piston pistonBeforeData =
                    (org.bukkit.block.data.type.Piston) pistonBefore;
            pistonBeforeData.setExtended(true);
            pistonAfterData.setExtended(false);
            pistonBeforeState = pistonBefore.getAsString();
            mergeChange(changes, piston, piston.getType().name(), piston.getType().name(),
                    pistonBeforeState, pistonAfterData.getAsString());
        }
        Block head = piston.getRelative(e.getDirection());
        mergeChange(changes, head, head.getType().name(), "AIR",
                head.getBlockData().getAsString(), "minecraft:air");

        List<Block> moved = new ArrayList<>(e.getBlocks());
        moved.sort(Comparator.<Block>comparingDouble(
                block -> block.getLocation().distanceSquared(e.getBlock().getLocation())));
        for (Block block : moved) {
            Block destination = block.getRelative(e.getDirection().getOppositeFace());
            String movedData = block.getBlockData().getAsString();
            mergeChange(changes, block, block.getType().name(), "AIR",
                    movedData, "minecraft:air");
            mergeChange(changes, destination, destination.getType().name(), block.getType().name(),
                    destination.getBlockData().getAsString(), movedData);
        }
        recordNearbyBlockChanges(changes.values());
        if (pistonBeforeState != null) {
            recordPistonBaseAfterOneTick(piston, pistonBeforeState);
        }
    }

    private void recordPistonBaseAfterOneTick(Block piston, String beforeState) {
        if (piston == null || piston.getWorld() == null) return;
        org.bukkit.World world = piston.getWorld();
        int x = piston.getX(), y = piston.getY(), z = piston.getZ();
        com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
        if (adapter == null || adapter.getScheduler() == null) return;
        adapter.getScheduler().runDelayed(() -> {
            if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
            Block committed = world.getBlockAt(x, y, z);
            org.bukkit.block.data.BlockData after = committed.getBlockData();
            if (!(after instanceof org.bukkit.block.data.type.Piston pistonData)
                    || pistonData.isExtended()) return;
            String afterState = after.getAsString();
            if (beforeState.equals(afterState)) return;
            recordNearbyBlockChange(committed, committed.getType().name(), committed.getType().name(),
                    beforeState, afterState);
        }, 1);
    }

    /**
     * Track recently extended pistons independently of Bukkit's retract event.
     * Some server-side physics paths update the world without delivering the
     * expected retract callback. A bounded poll catches the committed change
     * and records the base, head and moved blocks as one journal batch.
     */
    private void trackPistonRetraction(Block piston, org.bukkit.block.BlockFace facing) {
        if (piston == null || piston.getWorld() == null) return;
        org.bukkit.World world = piston.getWorld();
        int x = piston.getX(), y = piston.getY(), z = piston.getZ();
        BlockKey key = new BlockKey(world.getName(), x, y, z);
        com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
        if (adapter == null || adapter.getScheduler() == null) return;
        adapter.getScheduler().runDelayed(
                () -> capturePistonRetractionBaseline(key, world, x, y, z, facing, 20), 1);
    }

    private void capturePistonRetractionBaseline(BlockKey key, org.bukkit.World world,
            int x, int y, int z, org.bukkit.block.BlockFace facing, int retriesRemaining) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
        Block committedBase = world.getBlockAt(x, y, z);
        org.bukkit.block.data.BlockData baseData = committedBase.getBlockData();
        if (!(baseData instanceof org.bukkit.block.data.type.Piston pistonData)
                || !pistonData.isExtended()) {
            // Extend events can fire before Paper commits the new BlockData.
            // Retry briefly rather than silently losing the retraction watch.
            com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                    com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
            if (retriesRemaining > 0 && adapter != null && adapter.getScheduler() != null) {
                adapter.getScheduler().runDelayed(
                        () -> capturePistonRetractionBaseline(
                                key, world, x, y, z, facing, retriesRemaining - 1), 1);
            }
            return;
        }
        List<BlockSnapshot> baseline = new ArrayList<>(13);
        boolean movementInProgress = false;
        for (int distance = 0; distance <= 12; distance++) {
            Block block = committedBase.getRelative(facing, distance);
            if (block.getType() == org.bukkit.Material.MOVING_PISTON) {
                movementInProgress = true;
                break;
            }
            baseline.add(new BlockSnapshot(block.getX(), block.getY(), block.getZ(),
                    block.getBlockData().clone()));
        }
        if (movementInProgress) {
            com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                    com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
            if (retriesRemaining > 0 && adapter != null && adapter.getScheduler() != null) {
                adapter.getScheduler().runDelayed(
                        () -> capturePistonRetractionBaseline(
                                key, world, x, y, z, facing, retriesRemaining - 1), 1);
            }
            return;
        }
        PendingPistonRetraction tracked = new PendingPistonRetraction(
                world, x, y, z, baseline);
        trackedPistons.put(key, tracked);
        schedulePistonRetractionPoll(key, tracked, 240);
    }

    private void schedulePistonRetractionPoll(BlockKey key,
            PendingPistonRetraction tracked, int remainingChecks) {
        com.sourcevolt.anticheatvolt.universal.Adapter adapter =
                com.sourcevolt.anticheatvolt.universal.Adapter.getAdapter();
        if (adapter == null || adapter.getScheduler() == null) {
            trackedPistons.remove(key);
            return;
        }
        // Five ticks per poll bounds the fallback to four lightweight checks
        // per second per active piston, with a one-minute tracking window.
        adapter.getScheduler().runDelayed(() -> {
            if (trackedPistons.get(key) != tracked) return;
            if (!tracked.world.isChunkLoaded(tracked.x >> 4, tracked.z >> 4)) {
                trackedPistons.remove(key);
                return;
            }
            Block base = tracked.world.getBlockAt(tracked.x, tracked.y, tracked.z);
            org.bukkit.block.data.BlockData currentBase = base.getBlockData();
            boolean retracted = currentBase instanceof org.bukkit.block.data.type.Piston pistonData
                    && !pistonData.isExtended();
            if (retracted) {
                Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
                boolean movementInProgress = false;
                for (BlockSnapshot snapshot : tracked.baseline) {
                    if (!tracked.world.isChunkLoaded(snapshot.x >> 4, snapshot.z >> 4)) continue;
                    Block current = tracked.world.getBlockAt(snapshot.x, snapshot.y, snapshot.z);
                    if (current.getType() == org.bukkit.Material.MOVING_PISTON) {
                        movementInProgress = true;
                        break;
                    }
                    org.bukkit.block.data.BlockData after = current.getBlockData();
                    mergeChange(changes, current, snapshot.data.getMaterial().name(),
                            after.getMaterial().name(), snapshot.data.getAsString(), after.getAsString());
                }
                if (!movementInProgress) {
                    recordNearbyBlockChanges(changes.values());
                    trackedPistons.remove(key);
                    return;
                }
            }
            if (remainingChecks > 1) {
                schedulePistonRetractionPoll(key, tracked, remainingChecks - 1);
            } else {
                trackedPistons.remove(key);
            }
        }, 5);
    }

    private record BlockSnapshot(int x, int y, int z, org.bukkit.block.data.BlockData data) {}

    private static final class PendingPistonRetraction {
        private final org.bukkit.World world;
        private final int x;
        private final int y;
        private final int z;
        private final List<BlockSnapshot> baseline;

        private PendingPistonRetraction(org.bukkit.World world, int x, int y, int z,
                List<BlockSnapshot> baseline) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.baseline = baseline;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void recordFluidFlow(BlockFromToEvent e) {
        Block source = e.getBlock();
        Block destination = e.getToBlock();
        if (source.getType().isAir()) return;
        // BlockFromToEvent fires before the destination commits the fluid.
        // The source's BlockData is not the destination's final level/state.
        // Capture the destination again after the server tick has applied flow.
        recordBlockAfterOneTick(destination);
    }

    private void recordNearbyBlockChange(Block block, String before, String after,
            String beforeState, String afterState) {
        Map<BlockKey, PendingBlockChange> changes = new LinkedHashMap<>();
        mergeChange(changes, block, before, after, beforeState, afterState);
        recordNearbyBlockChanges(changes.values());
    }

    private void recordNearbyBlockChanges(Iterable<PendingBlockChange> changes) {
        List<PendingBlockChange> batch = new ArrayList<>();
        for (PendingBlockChange change : changes) batch.add(change);
        if (batch.isEmpty()) return;
        org.bukkit.World world = batch.get(0).block.getWorld();
        // Reaching the per-event cap means additional block changes may have
        // been omitted. Invalidate the pre-event baseline for each affected
        // viewer so historical checks never interpret a partial batch as
        // complete world replication.
        boolean possiblyTruncated = batch.size() >= MAX_BLOCK_CHANGES_PER_EVENT;
        long timestamp = System.nanoTime();
        for (org.bukkit.entity.Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.hasMetadata("NPC") || viewer.getWorld() != world) continue;
            org.bukkit.Location location = viewer.getLocation();
            com.sourcevolt.anticheatvolt.api.entity.Player wrapped = SpigotEntityManager.getPlayer(viewer);
            if (wrapped == null || wrapped.getWorld() == null) continue;
            com.sourcevolt.anticheatvolt.api.impl.server.WorldReplicationHistory history =
                    wrapped.getWorld().getReplicationHistory();
            if (possiblyTruncated) history.invalidateBlockHistory();
            for (PendingBlockChange change : batch) {
                Block block = change.block;
                if (block.getWorld() != world) {
                    history.invalidateBlockHistory();
                    continue;
                }
                // Only journal a block if its chunk was actually sent to this client.
                if (!viewer.isChunkSent(block.getChunk())) continue;
                double dx = location.getX() - (block.getX() + 0.5D);
                double dy = location.getY() - (block.getY() + 0.5D);
                double dz = location.getZ() - (block.getZ() + 0.5D);
                if (dx * dx + dy * dy + dz * dz <= 1024.0D) {
                    history.recordBlock(world.getName(), block.getX(), block.getY(), block.getZ(),
                            change.before, change.after, change.beforeState, change.afterState, timestamp);
                }
            }
        }
    }

    private static void mergeChange(Map<BlockKey, PendingBlockChange> changes,
            Block block, String before, String after, String beforeState, String afterState) {
        if (before.equals(after) && beforeState.equals(afterState)) return;
        BlockKey key = new BlockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        PendingBlockChange existing = changes.get(key);
        if (existing == null && changes.size() >= MAX_BLOCK_CHANGES_PER_EVENT) return;
        if (existing == null) changes.put(key, new PendingBlockChange(
                block, before, after, beforeState, afterState));
        else {
            existing.after = after;
            existing.afterState = afterState;
        }
    }

    private record BlockKey(String world, int x, int y, int z) {}

    private static final class PendingBlockChange {
        private final Block block;
        private final String before;
        private String after;
        private final String beforeState;
        private String afterState;

        private PendingBlockChange(Block block, String before, String after,
                String beforeState, String afterState) {
            this.block = block;
            this.before = before;
            this.after = after;
            this.beforeState = beforeState;
            this.afterState = afterState;
        }
    }
}
