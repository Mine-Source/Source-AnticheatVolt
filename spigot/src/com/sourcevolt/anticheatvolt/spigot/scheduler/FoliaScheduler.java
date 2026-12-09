package com.sourcevolt.anticheatvolt.spigot.scheduler;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.checkerframework.checker.nullness.qual.Nullable;

import com.sourcevolt.anticheatvolt.api.entity.Entity;
import com.sourcevolt.anticheatvolt.universal.ScheduledTask;
import com.sourcevolt.anticheatvolt.universal.Scheduler;

import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;

public final class FoliaScheduler implements Scheduler {

    private final Plugin plugin;
    private final GlobalRegionScheduler globalScheduler;
    private final AsyncScheduler asyncScheduler;

    public FoliaScheduler(Plugin plugin) {
        this.plugin = plugin;
        this.globalScheduler = Bukkit.getGlobalRegionScheduler();
        this.asyncScheduler = Bukkit.getAsyncScheduler();
    }

    @Override
    public void run(Runnable task) {
        globalScheduler.run(plugin, ignored -> task.run());
    }

    @Override
    public void runEntity(Entity entity, Runnable task) {
        runEntity(entity, task, null);
    }

    @Override
    public void runEntity(Entity entity, Runnable task, Runnable retired) {
        getEntityScheduler(entity).run(plugin, ignored -> task.run(), retired);
    }

    @Override
    public void runRepeating(Consumer<ScheduledTask> task, int delayTicks, int intervalTicks) {
        globalScheduler.runAtFixedRate(plugin,
                scheduledTask -> task.accept(new TaskWrapper(scheduledTask)),
                delayTicks, intervalTicks);
    }

    @Override
    public ScheduledTask runRepeating(Runnable task, int delayTicks, int intervalTicks) {
        return wrap(globalScheduler.runAtFixedRate(plugin, ignored -> task.run(), delayTicks, intervalTicks));
    }

    @Override
    public ScheduledTask runRepeating(Runnable task, int intervalTicks, @Nullable String name) {
        return runRepeating(task, 1, intervalTicks);
    }

    @Override
    public ScheduledTask runDelayed(Runnable task, int delayTicks) {
        return wrap(globalScheduler.runDelayed(plugin, ignored -> task.run(), delayTicks));
    }

    @Override
    public ScheduledTask runEntityRepeating(Entity entity, Runnable task, int delayTicks, int intervalTicks) {
        return wrap(getEntityScheduler(entity).runAtFixedRate(plugin,
                ignored -> task.run(), null, delayTicks, intervalTicks));
    }

    @Override
    public ScheduledTask runEntityDelayed(Entity entity, Runnable task, int delayTicks) {
        return wrap(getEntityScheduler(entity).runDelayed(plugin,
                ignored -> task.run(), null, delayTicks));
    }

    @Override
    public ScheduledTask runRepeatingAsync(Runnable task, Duration delay, Duration interval, @Nullable String name) {
        return wrap(asyncScheduler.runAtFixedRate(plugin, ignored -> task.run(),
                delay.toMillis(), interval.toMillis(), TimeUnit.MILLISECONDS));
    }

    private EntityScheduler getEntityScheduler(Entity entity) {
        return ((org.bukkit.entity.Entity) entity.getDefault()).getScheduler();
    }

    private static ScheduledTask wrap(io.papermc.paper.threadedregions.scheduler.ScheduledTask task) {
        return task == null ? null : new TaskWrapper(task);
    }

    private static final class TaskWrapper implements ScheduledTask {

        private final io.papermc.paper.threadedregions.scheduler.ScheduledTask task;

        private TaskWrapper(io.papermc.paper.threadedregions.scheduler.ScheduledTask task) {
            this.task = task;
        }

        @Override
        public void cancel() {
            task.cancel();
        }
    }
}
