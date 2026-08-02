package com.qweasd.seasongreenhouse.greenhouse;

public final class GreenhouseAdjustment {
    public static final int HEAT = 1;
    public static final int COOL = 2;
    public static final int HUMIDIFY = 4;
    public static final int DEHUMIDIFY = 8;

    private GreenhouseAdjustment() {
    }

    public static int requiredFor(GreenhouseSeasonProfile target, float temperature, float humidity) {
        int result = 0;
        if (temperature < target.minimumTemperature()) result |= HEAT;
        if (temperature > target.maximumTemperature()) result |= COOL;
        if (humidity < target.minimumHumidity()) result |= HUMIDIFY;
        if (humidity > target.maximumHumidity()) result |= DEHUMIDIFY;
        return result;
    }
}
