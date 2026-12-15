package com.sourcevolt.anticheatvolt.common.timers;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.inventory.AbstractInventory.SourceAnticheatVoltInventory;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.api.inventory.VoltHolder;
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
            for (VoltPlayer np : VoltPlayer.getAllVoltPlayers()) {
                Player player = np.getPlayer();
                if (player != null) {
                    adapter.getScheduler().runEntity(player, () -> {
                        if (np.isFreeze && player.isOnline()) {
                            InventoryManager.open(SourceAnticheatVoltInventory.FREEZE, player);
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
        if (!(holder instanceof VoltHolder)) {
            return;
        }

        VoltHolder sourceanticheatvoltHolder = (VoltHolder) holder;
        if (sourceanticheatvoltHolder instanceof CheckMenuHolder) {
            InventoryManager.getInventory(SourceAnticheatVoltInventory.GLOBAL_PLAYER)
                    .ifPresent(inv -> inv.actualizeInventory(player, ((CheckMenuHolder) sourceanticheatvoltHolder).getCible()));
        } else if (sourceanticheatvoltHolder instanceof AlertHolder) {
            InventoryManager.getInventory(SourceAnticheatVoltInventory.ALERT)
                    .ifPresent(inv -> inv.actualizeInventory(player, ((AlertHolder) sourceanticheatvoltHolder).getCible()));
        } else if (sourceanticheatvoltHolder instanceof ActivedCheatHolder) {
            InventoryManager.getInventory(SourceAnticheatVoltInventory.ACTIVED_CHEAT)
                    .ifPresent(inv -> inv.actualizeInventory(player, ((ActivedCheatHolder) sourceanticheatvoltHolder).getCible()));
        }
    }
}
