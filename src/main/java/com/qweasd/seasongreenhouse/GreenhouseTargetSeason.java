package com.qweasd.seasongreenhouse;

public enum GreenhouseTargetSeason {
    SPRING(0, GreenhouseCropRules.SPRING, 10.0F, 24.0F, 45.0F, 90.0F, "spring"),
    SUMMER(1, GreenhouseCropRules.SUMMER, 22.0F, 45.0F, 30.0F, 85.0F, "summer"),
    AUTUMN(2, GreenhouseCropRules.AUTUMN, 8.0F, 25.0F, 30.0F, 75.0F, "autumn"),
    WINTER(3, GreenhouseCropRules.WINTER, -10.0F, 12.0F, 20.0F, 80.0F, "winter");

    private static final GreenhouseTargetSeason[] VALUES = values();
    private final int id;
    private final int mask;
    private final float minimumTemperature;
    private final float maximumTemperature;
    private final float minimumHumidity;
    private final float maximumHumidity;
    private final String translationSuffix;

    GreenhouseTargetSeason(
        int id,
        int mask,
        float minimumTemperature,
        float maximumTemperature,
        float minimumHumidity,
        float maximumHumidity,
        String translationSuffix
    ) {
        this.id = id;
        this.mask = mask;
        this.minimumTemperature = minimumTemperature;
        this.maximumTemperature = maximumTemperature;
        this.minimumHumidity = minimumHumidity;
        this.maximumHumidity = maximumHumidity;
        this.translationSuffix = translationSuffix;
    }

    public int id() { return id; }
    public int mask() { return mask; }
    public float minimumTemperature() { return minimumTemperature; }
    public float maximumTemperature() { return maximumTemperature; }
    public float minimumHumidity() { return minimumHumidity; }
    public float maximumHumidity() { return maximumHumidity; }
    public String translationSuffix() { return translationSuffix; }

    public boolean accepts(float temperature, float humidity) {
        return temperature >= minimumTemperature && temperature <= maximumTemperature
            && humidity >= minimumHumidity && humidity <= maximumHumidity;
    }

    public static GreenhouseTargetSeason byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    public static GreenhouseTargetSeason closestFor(float temperature, float humidity) {
        for (GreenhouseTargetSeason season : VALUES) {
            if (season.accepts(temperature, humidity)) return season;
        }
        GreenhouseTargetSeason closest = SPRING;
        float closestDistance = Float.MAX_VALUE;
        for (GreenhouseTargetSeason season : VALUES) {
            float temperatureCenter = (season.minimumTemperature + season.maximumTemperature) * 0.5F;
            float humidityCenter = (season.minimumHumidity + season.maximumHumidity) * 0.5F;
            float distance = Math.abs(temperature - temperatureCenter)
                + Math.abs(humidity - humidityCenter) * 0.2F;
            if (distance < closestDistance) {
                closest = season;
                closestDistance = distance;
            }
        }
        return closest;
    }
}
