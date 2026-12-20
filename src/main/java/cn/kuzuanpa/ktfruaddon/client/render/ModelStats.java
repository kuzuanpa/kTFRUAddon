package cn.kuzuanpa.ktfruaddon.client.render;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.atomic.AtomicLong;

/** Counters belong to the loaded group, never to a world or a machine instance. */
final class ModelStats {
    static final Logger LOG = LogManager.getLogger("ktfru.render");
    static final boolean ENABLED = Boolean.getBoolean("ktfru.render.stats");
    private final String label;
    private final AtomicLong bakes = new AtomicLong();
    long uploads;
    private long staticBytes, dynamicBytes, tessDraws, vboDraws, submitNanos;

    ModelStats(String source, String group) {label = source + "/" + group;}

    static void uploaded(ModelMesh.Group group, long bytes) {
        if (!ENABLED) return;
        group.stats.uploads++;
        group.stats.staticBytes += bytes;
    }

    static void streamed(ModelMesh.Group group, long bytes) {
        if (ENABLED) group.stats.dynamicBytes += bytes;
    }

    void drawn(boolean vbo, long start) {
        submitNanos += System.nanoTime() - start;
        if (vbo) vboDraws++;
        else tessDraws++;
    }

    void baked() {bakes.incrementAndGet();}

    long submissions() {return tessDraws + vboDraws;}

    void report() {
        long count = bakes.get();
        if (submissions() + uploads + count != 0)
            LOG.info("{} draws(tess={}, vbo={}), static={} uploads/{} B, streamed={} B, terrain={}, submit={} us",
                    label, tessDraws, vboDraws, uploads, staticBytes, dynamicBytes, count, submitNanos / 1000);
    }
}
