package com.qweasd.seasongreenhouse;

/** Immutable environmental values exposed to crop-growth hooks and the GUI. */
public record GreenhouseEnvironment(
    int lightPercent,
    float temperature,
    float humidity
) {
}
