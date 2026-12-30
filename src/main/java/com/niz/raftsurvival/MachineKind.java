package com.niz.raftsurvival;

import java.util.Locale;

public enum MachineKind {
    FISHING_NET, RAIN_COLLECTOR, WATER_PURIFIER, DRYING_RACK, CARGO_CRATE, GENERATOR, GRILL;

    public String id() { return name().toLowerCase(Locale.ROOT); }
}
