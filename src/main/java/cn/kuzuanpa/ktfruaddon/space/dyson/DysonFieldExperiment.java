package cn.kuzuanpa.ktfruaddon.space.dyson;

import cn.kuzuanpa.ktfruaddon.api.research.ResearchProject;
import cn.kuzuanpa.ktfruaddon.api.research.task.EnergyTask;
import cn.kuzuanpa.ktfruaddon.api.research.task.IResearchTask;
import gregapi.code.TagData;
import gregapi.data.TD;

/** Packet accounting shared by simulation and the existing powered research desk. */
public final class DysonFieldExperiment {
    private long tick = -1, used;

    public long offer(ResearchProject project, long now, TagData type, long size, long amount, double heatRoom, boolean commit) {
        if (project == null || project.printItemMeta != DysonResearch.FIELD_RESEARCH || !project.isUnlocked || project.isCompleted
                || type != TD.Energy.EU || size < 1 || size > 8192 || amount < 1 || !Double.isFinite(heatRoom) || heatRoom <= 0) return 0;
        EnergyTask task = null;
        for (IResearchTask candidate : project.tasks) if (candidate instanceof EnergyTask && !candidate.isCompleted()) {
            task = (EnergyTask) candidate; break;
        }
        if (task == null || size < task.minVoltage || task.type != type) return 0;
        long room = Math.min(8192 - (tick == now ? used : 0), task.getRequiredProgress() - task.getProgress());
        long packets = Math.min(amount, (long) Math.min(room, heatRoom) / size);
        if (commit && packets > 0) {
            EnergyTask.EnergyCompound input = new EnergyTask.EnergyCompound();
            input.type = type; input.voltage = size; input.ampere = packets;
            if (project.tryPromoteResearchProgress(EnergyTask.class, input, false) <= 0) return 0;
            if (tick != now) {tick = now; used = 0;}
            used += packets * size;
        }
        return packets;
    }
}
