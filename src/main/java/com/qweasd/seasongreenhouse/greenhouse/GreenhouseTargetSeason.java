package com.qweasd.seasongreenhouse.greenhouse;

import com.qweasd.seasongreenhouse.config.Config;
public enum GreenhouseTargetSeason {
    SPRING(0, GreenhouseCropRules.SPRING, "spring"),
    SUMMER(1, GreenhouseCropRules.SUMMER, "summer"),
    AUTUMN(2, GreenhouseCropRules.AUTUMN, "autumn"),
    WINTER(3, GreenhouseCropRules.WINTER, "winter");

    private static final GreenhouseTargetSeason[] VALUES = values();
    private final int id;
    private final int mask;
    private final String translationSuffix;

    GreenhouseTargetSeason(int id, int mask, String translationSuffix) {
        this.id = id;
        this.mask = mask;
        this.translationSuffix = translationSuffix;
    }

    public int id() { return id; }
    public int mask() { return mask; }
    public String translationSuffix() { return translationSuffix; }

    public boolean accepts(float temperature, float humidity) {
        for (GreenhouseSeasonProfile profile : Config.customSeasons()) {
            if (profile.name().equalsIgnoreCase(translationSuffix)) {
                return profile.accepts(temperature, humidity);
            }
        }
        return false;
    }

    public static GreenhouseTargetSeason byId(int id) { return VALUES[Math.floorMod(id, VALUES.length)]; }
}
