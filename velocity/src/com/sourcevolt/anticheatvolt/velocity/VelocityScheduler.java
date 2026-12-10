package com.sourcevolt.anticheatvolt.velocity;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.Scheduler;

public class VelocityScheduler implements Scheduler {

	private final VelocityNegativity plugin;
	private final com.velocitypowered.api.scheduler.Scheduler scheduler;

	public VelocityScheduler(VelocityNegativity plugin) {
		this.plugin = plugin;
		this.scheduler = plugin.getServer().getScheduler();
	}
	
	@Override
	public void run(Runnable task) {
		scheduler.buildTask(plugin, task).schedule();
	}

	@Override
	public void runRepeating(Consumer<ScheduledTask> task, int delayTicks, int intervalTicks) {
		if (task == null) {
			throw new IllegalArgumentException("Repeating task cannot be null");
		}
		validateRepeating(delayTicks, intervalTicks);
		VelocityConsumerTask wrapper = new VelocityConsumerTask();
		com.velocitypowered.api.scheduler.ScheduledTask scheduled = scheduler.buildTask(plugin,
				() -> {
					if (!wrapper.isCancelled()) {
						task.accept(wrapper);
					}
				})
				.delay(toMs(delayTicks), TimeUnit.MILLISECONDS)
				.repeat(toMs(intervalTicks), TimeUnit.MILLISECONDS)
				.schedule();
		wrapper.setTask(scheduled);
	}

	@Override
	public ScheduledTask runRepeating(Runnable task, int delayTicks, int intervalTicks) {
		validateRepeating(delayTicks, intervalTicks);
		return new VelocityRunnableWrapper(
				scheduler.buildTask(plugin, task).delay(toMs(delayTicks), TimeUnit.MILLISECONDS)
						.repeat(toMs(intervalTicks), TimeUnit.MILLISECONDS).schedule());
	}

	@Override
	public ScheduledTask runRepeating(Runnable task, int intervalTicks, @Nullable String name) {
		validateRepeating(0, intervalTicks);
		return new VelocityRunnableWrapper(
				scheduler.buildTask(plugin, task).repeat(toMs(intervalTicks), TimeUnit.MILLISECONDS).schedule());
	}

	@Override
	public ScheduledTask runDelayed(Runnable task, int delayTicks) {
		if (delayTicks < 0) {
			throw new IllegalArgumentException("Delay must be non-negative");
		}
		return new VelocityRunnableWrapper(
				scheduler.buildTask(plugin, task).delay(toMs(delayTicks), TimeUnit.MILLISECONDS).schedule());
	}

	@Override
	public ScheduledTask runRepeatingAsync(Runnable task, Duration delay, Duration interval, @Nullable String name) {
		if (delay == null || interval == null || delay.isNegative() || interval.isZero()
				|| interval.isNegative() || interval.toMillis() <= 0) {
			throw new IllegalArgumentException("Delay must be non-negative and interval must be at least one millisecond");
		}
		return new VelocityRunnableWrapper(
				scheduler.buildTask(plugin, task)
						.delay(delay.toMillis(), TimeUnit.MILLISECONDS)
						.repeat(interval.toMillis(), TimeUnit.MILLISECONDS)
						.schedule());
	}
	
	private void validateRepeating(int delayTicks, int intervalTicks) {
		if (delayTicks < 0 || intervalTicks <= 0) {
			throw new IllegalArgumentException("Delay must be non-negative and interval must be positive");
		}
	}

	private long toMs(int ticks) {
		return Math.multiplyExact((long) ticks, 50L);
	}

	private static class VelocityConsumerTask implements ScheduledTask {

		private final AtomicBoolean cancelled = new AtomicBoolean();
		private volatile com.velocitypowered.api.scheduler.ScheduledTask task;

		private void setTask(com.velocitypowered.api.scheduler.ScheduledTask task) {
			this.task = task;
			if (cancelled.get()) {
				task.cancel();
			}
		}

		private boolean isCancelled() {
			return cancelled.get();
		}

		@Override
		public void cancel() {
			if (cancelled.compareAndSet(false, true)) {
				com.velocitypowered.api.scheduler.ScheduledTask current = task;
				if (current != null) {
					current.cancel();
				}
			}
		}
	}

	private static class VelocityRunnableWrapper implements ScheduledTask {

		private final com.velocitypowered.api.scheduler.ScheduledTask task;

		private VelocityRunnableWrapper(com.velocitypowered.api.scheduler.ScheduledTask task) {
			this.task = task;
		}

		@Override
		public void cancel() {
			this.task.cancel();
		}
	}
}
