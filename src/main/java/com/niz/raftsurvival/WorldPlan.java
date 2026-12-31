package com.niz.raftsurvival;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything in the Raft World ocean lies, worked out from the seed alone:
 * the depth of the sea, the islands, the ships and the wrecks.
 */
public final class WorldPlan {
    static final int ISLAND_CELL = 480, SHIP_CELL = 448, WRECK_CELL = 384;
    static final int VARIANTS = 60, SHIP_VARIANTS = 25;
    static final int ROUND = 0, LONG = 1, CRESCENT = 2, TWIN = 3;
    static final int TROPICAL = 0, FOREST = 1, JUNGLE = 2, ROCKY = 3, DESERT = 4;

    private WorldPlan() {}

    /** One of 60 kinds: 5 themes, 4 shapes, a third of them lived in. The radius is before the rough coast. */
    record Island(int x, int z, int radius, int variant, double angle, int peak) {
        int theme() { return variant / 12; }
        int shape() { return variant % 4; }
        boolean inhabited() { return variant % 3 == 0; }
        /** Furthest any of it reaches, underwater slope included. */
        int reach() { return (int) (radius * 1.15 * 1.6) + 2; }
    }

    record Ship(int x, int z, int variant, boolean wreck, boolean alongX) {
        int length() { return 15 + variant % 5 * 4; }
        int half() { return 2 + Math.min(2, variant % 5 / 2); }
        int masts() { return 1 + variant % 5 / 2; }
        int wood() { return variant / 5; }
        boolean pillagers() { return variant % 2 == 1; }
    }

    static long hash(long seed, long x, long z, long salt) {
        long h = seed + salt * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + z * 0x8CB92BA72F3D8DD7L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    /** 0 up to 1. */
    static double chance(long seed, long x, long z, long salt) {
        return (hash(seed, x, z, salt) >>> 11) * 0x1.0p-53;
    }

    /** Smooth noise, 0 to 1. */
    static double noise(long seed, double x, double z, long salt) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = x - ix, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = chance(seed, ix, iz, salt), b = chance(seed, ix + 1, iz, salt);
        double c = chance(seed, ix, iz + 1, salt), d = chance(seed, ix + 1, iz + 1, salt);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    /** How many blocks of water: about 50 around spawn, deepening to over 100 far out. */
    static int depth(long seed, int x, int z) {
        double out = Math.min(60, Math.max(0, Math.hypot(x, z) - 300) / 30);
        double bumps = (noise(seed, x / 40.0, z / 40.0, 1) - 0.5) * 8 + (noise(seed, x / 11.0, z / 11.0, 2) - 0.5) * 3;
        return (int) Math.round(50 + out + bumps);
    }

    /** The top block of the sea bed. */
    static int floor(long seed, int x, int z) {
        return 62 - depth(seed, x, z);
    }

    static Island island(long seed, int cellX, int cellZ) {
        if (chance(seed, cellX, cellZ, 10) > 0.65) return null;
        int radius = 58 + (int) (chance(seed, cellX, cellZ, 11) * 70);
        int room = ISLAND_CELL - 2 * (radius + 30);
        int x = cellX * ISLAND_CELL + radius + 30 + (int) (chance(seed, cellX, cellZ, 12) * room);
        int z = cellZ * ISLAND_CELL + radius + 30 + (int) (chance(seed, cellX, cellZ, 13) * room);
        if (Math.hypot(x, z) < radius * 1.9 + 120) return null;   // open sea around spawn
        int variant = (int) Math.floorMod(hash(seed, cellX, cellZ, 14), (long) VARIANTS);
        int peak = variant / 12 == ROCKY ? 16 + (int) (chance(seed, cellX, cellZ, 15) * 12)
                : 5 + (int) (chance(seed, cellX, cellZ, 15) * 9);
        return new Island(x, z, radius, variant, chance(seed, cellX, cellZ, 16) * Math.PI * 2, peak);
    }

    /** Every island that can touch the square around a point. */
    static List<Island> islandsNear(long seed, int x, int z, int margin) {
        List<Island> found = new ArrayList<>();
        int cx = Math.floorDiv(x, ISLAND_CELL), cz = Math.floorDiv(z, ISLAND_CELL);
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                Island island = island(seed, cx + i, cz + k);
                if (island != null && Math.abs(island.x - x) <= island.reach() + margin
                        && Math.abs(island.z - z) <= island.reach() + margin) found.add(island);
            }
        }
        return found;
    }

    /** Below 1 is dry land; 1 is the shore. */
    static double shore(long seed, Island island, int x, int z) {
        double dx = x - island.x, dz = z - island.z, r = island.radius;
        double cos = Math.cos(island.angle), sin = Math.sin(island.angle);
        double u = dx * cos + dz * sin, v = -dx * sin + dz * cos;
        double d = switch (island.shape()) {
            case LONG -> Math.hypot(u, v / 0.55) / r;
            case CRESCENT -> {
                double round = Math.hypot(u, v) / r, bite = Math.hypot(u - 0.75 * r, v) / (0.6 * r);
                yield bite < 1 ? Math.max(round, 1 + (1 - bite) * 0.8) : round;
            }
            case TWIN -> Math.min(Math.hypot(u - 0.35 * r, v) / (0.65 * r), Math.hypot(u + 0.45 * r, v) / (0.55 * r));
            default -> Math.hypot(u, v) / r;
        };
        return d / (1 + 0.15 * (noise(seed, x / 23.0, z / 23.0, 3) * 2 - 1));
    }

    /** The highest solid block of an island at this column, or the sea bed. */
    static int top(long seed, List<Island> islands, int x, int z) {
        int floor = floor(seed, x, z), top = floor;
        for (Island island : islands) {
            double d = shore(seed, island, x, z);
            if (d < 1) {
                double t = Math.min(1, (1 - d) / 0.8);
                t = t * t * (3 - 2 * t);
                double rough = (noise(seed, x / 13.0, z / 13.0, 4) - 0.4) * 4 * t;
                top = Math.max(top, 63 + (int) Math.round(Math.pow(t, 1.5) * island.peak + rough));
            } else if (d < 1.6) {
                double t = (d - 1) / 0.6;
                t = t * t * (3 - 2 * t);
                top = Math.max(top, (int) Math.round(62 + (floor - 62) * t));
            }
        }
        return top;
    }

    private static boolean clearOfIslands(long seed, int x, int z) {
        for (Island island : islandsNear(seed, x, z, 40)) {
            if (Math.hypot(x - island.x, z - island.z) < island.reach() + 25) return false;
        }
        return true;
    }

    static Ship ship(long seed, int cellX, int cellZ, boolean wreck) {
        int cell = wreck ? WRECK_CELL : SHIP_CELL;
        long salt = wreck ? 40 : 20;
        if (chance(seed, cellX, cellZ, salt) > (wreck ? 0.5 : 0.45)) return null;
        int x = cellX * cell + 40 + (int) (chance(seed, cellX, cellZ, salt + 1) * (cell - 80));
        int z = cellZ * cell + 40 + (int) (chance(seed, cellX, cellZ, salt + 2) * (cell - 80));
        if (Math.hypot(x, z) < (wreck ? 90 : 120) || !clearOfIslands(seed, x, z)) return null;
        int variant = (int) Math.floorMod(hash(seed, cellX, cellZ, salt + 3), (long) SHIP_VARIANTS);
        return new Ship(x, z, variant, wreck, chance(seed, cellX, cellZ, salt + 4) < 0.5);
    }

    static Island nearestIsland(long seed, int x, int z) {
        Island best = null;
        int cx = Math.floorDiv(x, ISLAND_CELL), cz = Math.floorDiv(z, ISLAND_CELL);
        for (int i = -5; i <= 5; i++) {
            for (int k = -5; k <= 5; k++) {
                Island island = island(seed, cx + i, cz + k);
                if (island != null && (best == null
                        || Math.hypot(island.x - x, island.z - z) < Math.hypot(best.x - x, best.z - z))) best = island;
            }
        }
        return best;
    }

    static Ship nearestShip(long seed, int x, int z, boolean wreck) {
        Ship best = null;
        int cell = wreck ? WRECK_CELL : SHIP_CELL;
        int cx = Math.floorDiv(x, cell), cz = Math.floorDiv(z, cell);
        for (int i = -5; i <= 5; i++) {
            for (int k = -5; k <= 5; k++) {
                Ship ship = ship(seed, cx + i, cz + k, wreck);
                if (ship != null && (best == null
                        || Math.hypot(ship.x - x, ship.z - z) < Math.hypot(best.x - x, best.z - z))) best = ship;
            }
        }
        return best;
    }
}
