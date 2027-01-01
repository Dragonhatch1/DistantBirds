package com.xyrth.distantbirds.flight;

/** The kind of terrain a flock follows. */
public enum Habitat {

    VALLEY(1, 14),
    SKYLINE(-1, 26),
    /** Circles around a summit, instead of following the ground. */
    PEAK(22),
    /** Circles over the sea or a beach. */
    SEA(16),
    /** Stays above one piece of open country. Needs the most room below. */
    FIELD(34),
    /** Low over wooded or open country. */
    WOODS(1, 14),
    /** Along ridges, lower than the skyline. */
    RIDGE(-1, 18),
    /** Low along rivers and over marshes. */
    WETLAND(1, 12);

    /** Whether routes are circles, rather than loops that follow the ground. */
    public final boolean circular;
    /** 1 to follow low ground, -1 to follow high ground. Circles ignore it. */
    final int sign;
    /** Blocks between the birds and the highest terrain near them. */
    final double clearance;

    Habitat(int sign, double clearance) {
        this.circular = false;
        this.sign = sign;
        this.clearance = clearance;
    }

    Habitat(double clearance) {
        this.circular = true;
        this.sign = 0;
        this.clearance = clearance;
    }
}
