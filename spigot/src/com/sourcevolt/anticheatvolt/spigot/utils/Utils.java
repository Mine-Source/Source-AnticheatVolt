package com.sourcevolt.anticheatvolt.spigot.utils;

import java.util.List;
import java.util.Locale;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.item.ItemRegistrar;
import com.sourcevolt.anticheatvolt.api.item.Materials;
import com.sourcevolt.anticheatvolt.spigot.SpigotNegativity;
import com.sourcevolt.anticheatvolt.spigot.impl.item.SpigotMaterial;
import com.sourcevolt.anticheatvolt.spigot.nms.SpigotVersionAdapter;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.utils.UniversalUtils;
import com.google.common.base.Preconditions;

@SuppressWarnings("deprecation")
public class Utils {
	
	public static String getInternalVersion() {
		String[] parts = Bukkit.getServer().getClass().getPackage().getName().replace(".", ",").split(",");
		return parts.length > 3 ? parts[3] : "";
	}

	public static List<Player> getOnlinePlayers() {
		return SpigotVersionAdapter.getVersionAdapter().getOnlinePlayers();
	}

	@Nullable
	public static Player getFirstOnlinePlayer() {
		List<Player> onlinePlayers = getOnlinePlayers();
		return onlinePlayers.isEmpty() ? null : onlinePlayers.iterator().next();
	}
	
	public static ItemStack getItemFromString(String s) {
		Preconditions.checkNotNull(s, "Error while creating item. The material is null.");
		try {
			String[] splitted = s.toUpperCase(Locale.ROOT).split(":");
			String key = splitted[0];
			Material temp = null;
			try {
				temp = Material.valueOf(key);
			} catch (IllegalArgumentException e) {}
			if(temp == null && UniversalUtils.isInteger(key)) {
				try {
					temp = (Material) Material.class.getDeclaredMethod("getMaterial", int.class).invoke(null, Integer.parseInt(key));
				} catch (Exception e) {
					// method not found because of too recent version
				}
			}
			byte b = splitted.length > 1 ? Byte.parseByte(s.split(":")[1]) : -1;
			if(temp == null) {
				com.sourcevolt.anticheatvolt.api.item.Material ownMaterial = ItemRegistrar.getInstance().get(s);
				if(ownMaterial != null) {
					temp = (Material) ownMaterial.getDefault();
					b = ((SpigotMaterial) ownMaterial).getDamage();
				}
			}
			
			if(temp == null) {
				SpigotNegativity.getInstance().getLogger().warning("Error while creating item. Cannot find item for " + s + ".");
				return null;
			}
			return b != -1 ? new ItemStack(temp, 1, b) : new ItemStack(temp);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}
	
	public static org.bukkit.inventory.ItemStack createSkullOldVersion(OfflinePlayer owner) { // method used by old versions
		org.bukkit.inventory.ItemStack itemStack = new org.bukkit.inventory.ItemStack((org.bukkit.Material) Materials.PLAYER_HEAD.getDefault(), 1, (byte) 3);
    	SkullMeta skullmeta = (SkullMeta) (itemStack.hasItemMeta() ? itemStack.getItemMeta() : Bukkit.getItemFactory().getItemMeta(itemStack.getType()));
		skullmeta.setOwner(owner.getName());
		return itemStack;
	}
	
	public static String getBukkitServerName() {
		try {
			return (String) Bukkit.class.getDeclaredMethod(Version.getVersion().isNewerOrEquals(Version.V1_16) ? "getName" : "getServerName").invoke(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
