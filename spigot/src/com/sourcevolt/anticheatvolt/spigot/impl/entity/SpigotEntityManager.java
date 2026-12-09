package com.sourcevolt.anticheatvolt.spigot.impl.entity;

import org.bukkit.entity.Arrow;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.commands.CommandSender;
import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.api.entity.EntityType;

public class SpigotEntityManager {

	public static com.sourcevolt.anticheatvolt.api.entity.@Nullable Player getPlayer(@Nullable Player p){
		return p == null ? null : NegativityPlayer.getPlayer(p.getUniqueId(), () -> new SpigotPlayer(p));
	}
	
	public static @Nullable Entity getEntity(org.bukkit.entity.@Nullable Entity bukkitEntity) {
		if(bukkitEntity == null)
			return null;
		switch (bukkitEntity.getType()) {
		case PLAYER:
			return getPlayer((Player) bukkitEntity);
		case IRON_GOLEM:
			return new SpigotIronGolem((IronGolem) bukkitEntity);
		case SPLASH_POTION:
			return new SpigotSplashPotion((ThrownPotion) bukkitEntity);
		case ARROW:
			return new SpigotArrow((Arrow) bukkitEntity);
		default:
			return new SpigotEntity<>(bukkitEntity);
		}
	}
	
	public static @Nullable Entity getProjectile(org.bukkit.projectiles.@Nullable ProjectileSource bukkitEntity) {
		if(bukkitEntity == null)
			return null;
		if(bukkitEntity instanceof Player)
			return getPlayer((Player) bukkitEntity);
		else if(bukkitEntity instanceof org.bukkit.entity.Entity)
			return new SpigotEntity<>((org.bukkit.entity.Entity) bukkitEntity);
		return null;
	}

	public static @Nullable CommandSender getExecutor(org.bukkit.command.@Nullable CommandSender sender) {
		if(sender == null)
			return null;
		if(sender instanceof Player)
			return getPlayer((Player) sender);
		return new SpigotCommandSender(sender);
	}
	
	public static EntityType getEntityType(org.bukkit.entity.Entity entity) {
		return EntityType.get(entity.getType().name());
	}
}
