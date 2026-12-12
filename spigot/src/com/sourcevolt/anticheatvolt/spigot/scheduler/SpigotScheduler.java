package com.sourcevolt.anticheatvolt.spigot.scheduler;

import java.time.Duration;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.Scheduler;

public class SpigotScheduler implements Scheduler {
	
	private Plugin plugin;
	
	public SpigotScheduler(Plugin plugin) {
		this.plugin = plugin;
	}
	
	@Override
	public void run(Runnable task) {
		if(Bukkit.isPrimaryThread())
			task.run();
		else
			Bukkit.getScheduler().runTask(plugin, task);
	}
	
	@Override
	public void runEntity(Entity entity, Runnable task) {
		runEntity(entity, task, null);
	}

	@Override
	public void runEntity(Entity entity, Runnable task, @Nullable Runnable retired) {
		if (entity == null) {
			if (retired != null) {
				retired.run();
			}
			return;
		}
		// Preserve synchronous behavior when already on Paper's main thread.
		if (Bukkit.isPrimaryThread()) {
			task.run();
			return;
		}
		Object handle = entity.getDefault();
		if (handle == null) {
			if (retired != null) {
				retired.run();
			}
			return;
		}
		if (!(handle instanceof org.bukkit.entity.Entity)) {
			run(task);
			return;
		}
		// Paper's entity scheduler guarantees that entity-bound Bukkit access
		// runs on the owning thread and invokes retired if the entity is removed.
		((org.bukkit.entity.Entity) handle).getScheduler().run(plugin, ignored -> task.run(), retired);
	}

	@Override
	public void runRepeating(Consumer<ScheduledTask> task, int delayTicks, int intervalTicks) {
		new BukkitRunnable() {
			private final ScheduledTask wrapper = new BukkitRunnableWrapper(this);
			@Override
			public void run() {
				task.accept(this.wrapper);
			}
		}.runTaskTimer(this.plugin, delayTicks, intervalTicks);
	}
	
	@Override
	public ScheduledTask runRepeating(Runnable task, int delayTicks, int intervalTicks) {
		return new TaskWrapper(Bukkit.getScheduler().runTaskTimer(this.plugin, task, delayTicks, intervalTicks));
	}
	
	@Override
	public ScheduledTask runRepeating(Runnable task, int intervalTicks, @Nullable String name) {
		return new TaskWrapper(Bukkit.getScheduler().runTaskTimer(this.plugin, task, 0, intervalTicks));
	}
	
	@Override
	public ScheduledTask runDelayed(Runnable task, int delayTicks) {
		return new TaskWrapper(Bukkit.getScheduler().runTaskLater(this.plugin, task, delayTicks));
	}
	
	@Override
	public ScheduledTask runRepeatingAsync(Runnable task, Duration delay, Duration interval, @Nullable String name) {
		long delayTicks = (delay.toMillis() * 20) / 1000;
		long intervalTicks = (interval.toMillis() * 20) / 1000;
		return new TaskWrapper(Bukkit.getScheduler().runTaskTimerAsynchronously(this.plugin, task, delayTicks, intervalTicks));
	}
	
	private static class TaskWrapper implements ScheduledTask {
		
		private final BukkitTask task;
		
		private TaskWrapper(BukkitTask task) {
			this.task = task;
		}
		
		@Override
		public void cancel() {
			this.task.cancel();
		}
	}
	
	private static class BukkitRunnableWrapper implements ScheduledTask {
		
		private final BukkitRunnable task;
		
		private BukkitRunnableWrapper(BukkitRunnable task) {
			this.task = task;
		}
		
		@Override
		public void cancel() {
			this.task.cancel();
		}
	}
}
