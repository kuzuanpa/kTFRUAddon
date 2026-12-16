package cn.kuzuanpa.ktfruaddon.client.render;

/** Local animation clock only. No part of the process or inventory depends on these cycles. */
final class ScannerMotion {
    private ScannerMotion() {}

    static float travel(float t, float start, float duration) {
        float p = Math.max(0, Math.min(1, (t - start) / duration));
        return p * p * (3 - 2 * p);
    }

    // Four ticks of acceleration, sixteen at exposure speed, four of braking.
    static float scan(float t) {
        if (t <= 0) return 0;
        if (t < 4) return t * t / 160;
        if (t <= 20) return (t - 2) / 20;
        return t < 24 ? 1 - (24 - t) * (24 - t) / 160 : 1;
    }

    static float sweep(float t) {return scan(t - 40) - scan(t - 68);}
    static boolean lit(float t) {return t >= 44 && t < 60 || t >= 72 && t < 88;}
    static float exchange(float t) {return travel(t, 22, 12);}
    static float separation(float t) {return .70f * (travel(t, 16, 6) - travel(t, 34, 6));}
    static float waferX(float t) {
        return 1.5f + 2 * exchange(t) + .15f * (travel(t, 34, 6) - travel(t, 92, 6)) - .30f * sweep(t)
                + .58f * (travel(t, 98, 9) - travel(t, 109, 11));
    }
    static float waferZ(float t) {
        return 1.5f - separation(t) - .10f * travel(t, 34, 6) + .20f * travel(t, 64, 4)
                - .10f * travel(t, 92, 6) - .69f * (travel(t, 98, 9) - travel(t, 109, 11));
    }

    static float gate(float t) {return .5f * (travel(t, 0, 4) - travel(t, 12, 4));}
    static float fork(float t) {return .50f * (1 - travel(t, 4, 4) + travel(t, 8, 4));}
    static boolean inner(float t, boolean upper) {return upper ? t >= 24 && t < 28 : t >= 68 && t < 72;}
    static int pressure(float t, boolean upper) {
        if (upper) return t >= 28 ? 3 : Math.max(0, Math.min(3, (int)Math.ceil((24 - t) / 3)));
        return t < 68 ? 3 : Math.max(0, Math.min(3, (int)((t - 71) / 3)));
    }
    static int pulse(float phase) {return phase < 0 ? 0 : phase < 2 ? 1 : phase >= 5 && phase < 9 ? 3 : 0;}
}
