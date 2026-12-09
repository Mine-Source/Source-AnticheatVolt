package com.sourcevolt.anticheatvolt.common.timers;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory.NegativityInventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.api.inventory.PlatformHolder;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.ActivedCheatHolder;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.AlertHolder;
import com.sourcevolt.anticheatvolt.common.inventories.holders.players.CheckMenuHolder;
import com.sourcevolt.anticheatvolt.universal.Adapter;

public class ActualizeInvTimer implements Runnable {

    private static final boolean INV_FREEZE_ACTIVE = Adapter.getAdapter().getConfig().getBoolean("inventory.inv_freeze_active");

    @Override
    public void run() {
        Adapter adapter = Adapter.getAdapter();
        for (Player player : adapter.getOnlinePlayers()) {
            adapter.getScheduler().runEntity(player, () -> actualizePlayerInventory(player));
        }

        if (INV_FREEZE_ACTIVE) {
            for (NegativityPlayer np : NegativityPlayer.getAllNegativityPlayers()) {
                Player player = np.getPlayer();
                if (player != null) {
                    adapter.getScheduler().runEntity(player, () -> {
                        if (np.isFreeze && player.isOnline()) {
                            InventoryManager.open(NegativityInventory.FREEZE, player);
                        }
                    });
                }
            }
        }
    }

    private void actualizePlayerInventory(Player player) {
        if (!player.isOnline() || !player.hasOpenInventory()) {
            return;
        }

        PlatformHolder holder = player.getOpenInventory().getHolder();
        if (!(holder instanceof NegativityHolder)) {
            return;
        }

        NegativityHolder negativityHolder = (NegativityHolder) holder;
        if (negativityHolder instanceof CheckMenuHolder) {
            InventoryManager.getInventory(NegativityInventory.GLOBAL_PLAYER)
                    .ifPresent(inv -> inv.actualizeInventory(player, ((CheckMenuHolder) negativityHolder).getCible()));
        } else if (negativityHolder instanceof AlertHolder) {
            InventoryManager.getInventory(NegativityInventory.ALERT)
                    .ifPresent(inv -> inv.actualizeInventory(player, ((AlertHolder) negativityHolder).getCible()));
        } else if (negativityHolder instanceof ActivedCheatHolder) {
            InventoryManager.getInventory(NegativityInventory.ACTIVED_CHEAT)
                    .ifPresent(inv -> inv.actualizeInventory(player, ((ActivedCheatHolder) negativityHolder).getCible()));
        }
    }
}
