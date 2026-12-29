package com.niz.raftsurvival;

/** One wave function shared by every ship, so neighbours bob together. */
public final class Waves {
    private Waves() {}

    public static double height(double x, double z, double time, float storm) {
        double amplitude = 0.05 + 0.22 * storm;
        return amplitude * (Math.sin(x * 0.35 + time * 0.07)
                + 0.6 * Math.sin(z * 0.23 - time * 0.05)
                + 0.3 * Math.sin((x + z) * 0.6 + time * 0.13));
    }
}
