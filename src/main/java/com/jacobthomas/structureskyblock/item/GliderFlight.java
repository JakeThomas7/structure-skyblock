package com.jacobthomas.structureskyblock.item;

/**
 * How a glider flies. Lift scales boosts (0 means wings, which fly like an elytra). Speed scales
 * {@link GliderItem#DRIFT_SPEED}. Descent is blocks per tick downward while drifting; negative rises.
 * Lift and descent are separate: a heavy glider can sink hard and still take boosts poorly.
 *
 * <p>Default descent lives here as a literal so these constants never read {@link GliderItem} during
 * class init (that circular load was zeroing descent and making every glider float upward).
 */
public record GliderFlight(int seconds, double lift, double speed, double descent) {
    /** Blocks per tick downward for an ordinary glider. Kept as a plain literal on purpose. */
    public static final double DEFAULT_DESCENT = 0.1;

    /**
     * Heavier starter: it drops faster and takes boosts a bit weaker. Still covers one
     * hop horizontally; you lose more height doing it. Lift is tuned so an Ember Puff climbs a couple of blocks instead
     * of only slowing the fall (ember fight: {@code -descent + 0.3 * lift}).
     */
    public static final GliderFlight WOOD = of(10, 0.9).descent(0.2);
    public static final GliderFlight STRAW = of(7, 3);
    /** Fast but short-lived, with weak boost lift. */
    public static final GliderFlight SILK = of(7, 0.6).speed(2.25);
    /** Copper-framed silk trades a little speed for a much longer flight. */
    public static final GliderFlight REINFORCED_SILK = of(25, 0.6).speed(2);
    public static final GliderFlight WOOL = of(30, 2);
    /** The fast one. */
    public static final GliderFlight LEATHER = of(40, 1).speed(1.5);
    public static final GliderFlight REINFORCED = of(150, 1);
    /** Rides warm air: a little faster and slowly rising for its short life. */
    public static final GliderFlight FEATHER = of(12, 1).speed(1.25).descent(-0.05);
    /** Unboosted elytra flight averages about 20 blocks a second. */
    public static final GliderFlight PHANTOM = of(21, 0);

    static {
        if (WOOD.descent() <= 0 || STRAW.descent() <= 0 || SILK.descent() <= 0 || REINFORCED_SILK.descent() <= 0
            || WOOL.descent() <= 0 || LEATHER.descent() <= 0
            || REINFORCED.descent() <= 0) {
            throw new ExceptionInInitializerError("ordinary gliders must descend, got " + WOOD + " / " + STRAW);
        }
        if (FEATHER.descent() >= 0) {
            throw new ExceptionInInitializerError("feather must rise, got " + FEATHER);
        }
    }

    public static GliderFlight of(int seconds, double lift) {
        return new GliderFlight(seconds, lift, 1, DEFAULT_DESCENT);
    }

    public GliderFlight speed(double speed) {
        return new GliderFlight(this.seconds, this.lift, speed, this.descent);
    }

    public GliderFlight descent(double descent) {
        return new GliderFlight(this.seconds, this.lift, this.speed, descent);
    }
}
