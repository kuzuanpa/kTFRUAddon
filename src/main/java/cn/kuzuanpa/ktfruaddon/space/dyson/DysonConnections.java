package cn.kuzuanpa.ktfruaddon.space.dyson;

import zmaster587.advancedRocketry.api.stations.DysonSphere;
import zmaster587.advancedRocketry.api.stations.DysonSphereGeometry;

/** Resolves the same latitude rings and cross-ring links as the sky and blueprint. */
final class DysonConnections {
    private DysonConnections() {}

    static int next(DysonSphere sphere, int source, int columnStep, int rowStep) {
        if (sphere == null || sphere.size != DysonProjects.FIRST_SIZE || Math.abs(columnStep) + Math.abs(rowStep) != 1) return -1;
        int width = DysonConstruction.width(), row = source / width, column = source % width;
        if (!DysonConstruction.hasBlueprint(sphere, column, row)) return -1;

        DysonSphereGeometry geometry = DysonSphereGeometry.of(sphere.size);
        DysonSphereGeometry.Plan plan = geometry.plan(sphere);
        if (columnStep != 0) {
            for (DysonSphereGeometry.Ring ring : plan.rings) {
                if (ring.row != row || ring.nodes.length < 2) continue;
                for (int i = 0; i < ring.nodes.length; i++) {
                    if (geometry.columns[ring.nodes[i]] == column) {
                        int next = ring.nodes[Math.floorMod(i + columnStep, ring.nodes.length)];
                        return row * width + geometry.columns[next];
                    }
                }
            }
        } else {
            for (int[] edge : plan.edges) {
                int a = edge[rowStep > 0 ? 0 : 1], b = edge[rowStep > 0 ? 1 : 0];
                if (geometry.rows[a] == row && geometry.columns[a] == column) {
                    return geometry.rows[b] * width + geometry.columns[b];
                }
            }
        }
        return -1;
    }
}
