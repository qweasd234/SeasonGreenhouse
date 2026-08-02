package com.qweasd.seasongreenhouse.greenhouse;

import java.util.List;
import java.util.Locale;

public record GreenhouseSeasonProfile(
    String name,
    float minimumTemperature,
    float maximumTemperature,
    float minimumHumidity,
    float maximumHumidity
) {
    public static final int MAX_NAME_LENGTH = 48;

    public GreenhouseSeasonProfile {
        name = name.trim();
        float lowerTemperature = Math.min(minimumTemperature, maximumTemperature);
        float upperTemperature = Math.max(minimumTemperature, maximumTemperature);
        float lowerHumidity = Math.min(minimumHumidity, maximumHumidity);
        float upperHumidity = Math.max(minimumHumidity, maximumHumidity);
        minimumTemperature = lowerTemperature;
        maximumTemperature = upperTemperature;
        minimumHumidity = lowerHumidity;
        maximumHumidity = upperHumidity;
    }

    public boolean accepts(float temperature, float humidity) {
        return temperature >= minimumTemperature && temperature <= maximumTemperature
            && humidity >= minimumHumidity && humidity <= maximumHumidity;
    }

    public String normalizedName() {
        return name.toLowerCase(Locale.ROOT);
    }

    public float distanceFrom(float temperature, float humidity) {
        float temperatureCenter = (minimumTemperature + maximumTemperature) * 0.5F;
        float humidityCenter = (minimumHumidity + maximumHumidity) * 0.5F;
        return Math.abs(temperature - temperatureCenter) + Math.abs(humidity - humidityCenter) * 0.2F;
    }

    public static int closestIndex(List<GreenhouseSeasonProfile> profiles, float temperature, float humidity) {
        for (int index = 0; index < profiles.size(); index++) {
            if (profiles.get(index).accepts(temperature, humidity)) return index;
        }
        int closestIndex = 0;
        float closestDistance = Float.MAX_VALUE;
        for (int index = 0; index < profiles.size(); index++) {
            float distance = profiles.get(index).distanceFrom(temperature, humidity);
            if (distance < closestDistance) {
                closestIndex = index;
                closestDistance = distance;
            }
        }
        return closestIndex;
    }
}
