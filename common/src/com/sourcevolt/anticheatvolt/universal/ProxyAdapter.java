package com.sourcevolt.anticheatvolt.universal;

import java.util.UUID;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.OfflinePlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.impl.proxy.item.ProxyItemRegistrar;
import com.sourcevolt.anticheatvolt.api.inventory.Inventory;
import com.sourcevolt.anticheatvolt.api.inventory.NegativityHolder;
import com.sourcevolt.anticheatvolt.api.item.ItemBuilder;
import com.sourcevolt.anticheatvolt.api.item.ItemRegistrar;
import com.sourcevolt.anticheatvolt.api.item.ItemStack;
import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.World;
import com.sourcevolt.anticheatvolt.api.packets.nms.VersionAdapter;

public abstract class ProxyAdapter extends Adapter {

	@Override
	public Version getServerVersion() {
		return Version.HIGHER;
	}

	@Override
	public ItemRegistrar getItemRegistrar() {
		return ProxyItemRegistrar.getInstance();
	}

	@Override
	public ItemBuilder createItemBuilder(Material type) {
		throw new UnsupportedOperationException("ItemBuilder is unsupported on proxies");
	}

	@Override
	public ItemBuilder createItemBuilder(ItemStack item) {
		throw new UnsupportedOperationException("ItemBuilder is unsupported on proxies");
	}

	@Override
	public ItemBuilder createItemBuilder(String type) {
		throw new UnsupportedOperationException("ItemBuilder is unsupported on proxies");
	}

	@Override
	public ItemBuilder createSkullItemBuilder(Player owner) {
		throw new UnsupportedOperationException("ItemBuilder is unsupported on proxies");
	}
	
	@Override
	public ItemBuilder createSkullItemBuilder(OfflinePlayer owner) {
		throw new UnsupportedOperationException("ItemBuilder is unsupported on proxies");
	}
	
	@Override
	public Inventory createInventory(String inventoryName, int size, NegativityHolder holder) {
		throw new UnsupportedOperationException("Inventory is unsupported on proxies");
	}
	
	@Override
	public double[] getTPS() {
		throw new UnsupportedOperationException("Proxies don't have TPS");
	}
	
	@Override
	public double getLastTPS() {
		throw new UnsupportedOperationException("Proxies don't have TPS");
	}
	
	@Override
	public @Nullable UUID getUUID(String name) {
		Player p = getPlayer(name);
		return p == null ? null : p.getUniqueId();
	}
	
	@Override
	public @Nullable OfflinePlayer getOfflinePlayer(String name) {
		throw new UnsupportedOperationException("OfflinePlayer is unsupported on proxies");
	}
	
	@Override
	public @Nullable OfflinePlayer getOfflinePlayer(UUID uuid) {
		throw new UnsupportedOperationException("OfflinePlayer is unsupported on proxies");
	}

	@Override
	public VersionAdapter<?> getVersionAdapter() {
		throw new UnsupportedOperationException("VersionAdapter is unsupported on proxies");
	}
	
	@Override
	public World getServerWorld(Player p) {
		throw new UnsupportedOperationException("ServerWorld is unsupported on proxies");
	}
}
