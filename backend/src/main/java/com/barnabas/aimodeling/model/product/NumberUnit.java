package com.barnabas.aimodeling.model.product;

public enum NumberUnit {
    NONE("NONE"),
    PERCENTAGE("PERCENTAGE"),
    MILLIMETERS("MILLIMETERS"),
    METERS("METERS"),
    KILOMETERS("KILOMETERS"),
    SECONDS("SECONDS"),
    MINUTES("MINUTES"),
    HOURS("HOURS"),
    DAYS("DAYS"),
    KILOWATTS("KILOWATTS"),
    KILOWATT_HOURS("KILOWATT_HOURS"),
    KILOGRAMS("KILOGRAMS"),
    LITERS("LITERS"),
    VOLTS("VOLTS"),
    DEGREES_CELSIUS("DEGREES_CELSIUS"),
    PIECES("PIECES"),
    USER_DEFINED("USER_DEFINED");

    private final String apiValue;

    NumberUnit(String apiValue) {
        this.apiValue = apiValue;
    }

    public String apiValue() {
        return apiValue;
    }
}
