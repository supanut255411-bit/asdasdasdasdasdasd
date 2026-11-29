package com.unstableorbitals.scheduler;

import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.core.Log;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Tiny server-tick scheduler: delayed tasks plus multi-tick {@link Job}s sharing one per-tick spawn
 * budget (config "maxEntitiesSpawnedPerTick"). Never blocks, never creates threads.
 */
public final class Scheduler {
    private record Task(long due, Runnable action) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> NEW_TASKS = new ArrayList<>();
    private static final List<Job> JOBS = new ArrayList<>();
    private static final List<Job> NEW_JOBS = new ArrayList<>();

    /** Number of END_SERVER_TICK events processed so far. */
    private static long now = 0L;
    private static int spawnBudget = 0;
    private static boolean inTick = false;
    private static boolean initialized = false;

    private Scheduler() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        ServerTickEvents.END_SERVER_TICK.register(Scheduler::onTick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> shutdown());
    }

    public static long now() {
        return now;
    }

    /** Runs {@code action} after {@code delayTicks} full server ticks (0 = end of the current tick). */
    public static void runLater(int delayTicks, Runnable action) {
        long base = inTick ? now : now + 1;
        NEW_TASKS.add(new Task(base + Math.max(0, delayTicks), action));
    }

    public static void addJob(Job job) {
        NEW_JOBS.add(job);
    }

    /** Claims up to {@code wanted} entity spawns from this tick's shared budget. */
    public static int claim(int wanted) {
        int granted = Math.max(0, Math.min(wanted, spawnBudget));
        spawnBudget -= granted;
        return granted;
    }

    public static void cancelOwnedBy(UUID owner) {
        cancelMatching(owner, true);
    }

    private static void cancelMatching(UUID owner, boolean onlyDisconnectable) {
        for (List<Job> list : List.of(JOBS, NEW_JOBS)) {
            Iterator<Job> it = list.iterator();
            while (it.hasNext()) {
                Job job = it.next();
                if (owner.equals(job.ownerId()) && (!onlyDisconnectable || job.cancelOnOwnerDisconnect())) {
                    safeCancel(job);
                    it.remove();
                }
            }
        }
    }

    private static void onTick(MinecraftServer server) {
        now++;
        spawnBudget = OrbitalConfig.get().maxEntitiesSpawnedPerTick;
        inTick = true;
        try {
            if (!NEW_TASKS.isEmpty()) {
                TASKS.addAll(NEW_TASKS);
                NEW_TASKS.clear();
            }
            if (!NEW_JOBS.isEmpty()) {
                JOBS.addAll(NEW_JOBS);
                NEW_JOBS.clear();
            }

            if (!TASKS.isEmpty()) {
                List<Task> due = new ArrayList<>();
                Iterator<Task> it = TASKS.iterator();
                while (it.hasNext()) {
                    Task task = it.next();
                    if (task.due() <= now) {
                        due.add(task);
                        it.remove();
                    }
                }
                for (Task task : due) {
                    try {
                        task.action().run();
                    } catch (Throwable t) {
                        Log.error("Scheduled task failed", t);
                    }
                }
            }

            int n = JOBS.size();
            if (n > 0) {
                // Rotate the starting job every tick so no job starves the shared spawn budget.
                int start = (int) (now % n);
                List<Job> finished = new ArrayList<>();
                for (int k = 0; k < n; k++) {
                    Job job = JOBS.get((start + k) % n);
                    boolean done;
                    try {
                        done = job.tick(now);
                    } catch (Throwable t) {
                        Log.error("Job " + job.getClass().getSimpleName() + " crashed and was cancelled", t);
                        safeCancel(job);
                        done = true;
                    }
                    if (done) {
                        finished.add(job);
                    }
                }
                JOBS.removeAll(finished);
            }
        } catch (Throwable t) {
            Log.error("Scheduler tick failed", t);
        } finally {
            inTick = false;
        }
    }

    private static void safeCancel(Job job) {
        try {
            job.cancel();
        } catch (Throwable t) {
            Log.error("Job cancel failed", t);
        }
    }

    /** Cancels everything (server stopping). */
    public static void shutdown() {
        for (Job job : new ArrayList<>(JOBS)) {
            safeCancel(job);
        }
        for (Job job : new ArrayList<>(NEW_JOBS)) {
            safeCancel(job);
        }
        JOBS.clear();
        NEW_JOBS.clear();
        TASKS.clear();
        NEW_TASKS.clear();
    }
}
