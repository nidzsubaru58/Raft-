package com.niz.raftsurvival;

/** One wave function shared by every ship and the drawn sea, so that they move together. */
public final class Waves {
    private Waves() {}

    /** Signed height that ships ride on. */
    public static double height(double x, double z, double time, float storm) {
        double amplitude = 0.07 + 0.28 * storm;
        return amplitude * (Math.sin(x * 0.35 + time * 0.07)
                + 0.6 * Math.sin(z * 0.23 - time * 0.05)
                + 0.3 * Math.sin((x + z) * 0.6 + time * 0.13))
                + 0.25 * (swell(x, z, time, storm) - 0.3 * bigHeight(storm));
    }

    /** How tall the biggest waves get, in blocks. */
    static double bigHeight(float sea) { return 0.25 + 1.8 * sea; }

    /** The big waves: sharp crests with wide troughs, coming in uneven groups. */
    static double swell(double x, double z, double time, float sea) {
        double front = (Math.sin(x * 0.22 + z * 0.09 - time * 0.06 + Math.sin(z * 0.13) * 1.2) + 1) / 2;
        double group = 0.6 + 0.4 * Math.sin(x * 0.05 - z * 0.07 + time * 0.011);
        return bigHeight(sea) * group * front * front * front * front;
    }

    /** Height of the drawn sea above flat water, never below it: small ripples on top of the big waves. */
    static double surface(double x, double z, double time, float sea) {
        double ripple = (Math.sin(x * 0.9 + z * 0.35 + time * 0.12) + Math.sin(z * 1.1 - x * 0.4 + time * 0.15) + 2) / 4;
        return (0.12 + 0.2 * sea) * ripple + swell(x, z, time, sea);
    }
}
