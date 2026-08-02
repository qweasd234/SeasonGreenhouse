package com.qweasd.seasongreenhouse.content.block;

import net.minecraft.util.StringRepresentable;

public enum ClimateDeviceType implements StringRepresentable {
    FIREPLACE("fireplace"),
    HUMIDIFIER("humidifier"),
    DEHUMIDIFIER("dehumidifier"),
    COOLER("cooler");

    private final String name;

    ClimateDeviceType(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public static ClimateDeviceType byId(int id) {
        ClimateDeviceType[] values = values();
        return values[Math.floorMod(id, values.length)];
    }
}
