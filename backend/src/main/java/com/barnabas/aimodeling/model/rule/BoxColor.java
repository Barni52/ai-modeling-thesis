package com.barnabas.aimodeling.model.rule;

public enum BoxColor {
    RED("#FFCCCC"),
    GREEN("#E8F4D0"),
    BLUE("#E1F4FA"),
    YELLOW("#FFFCD3"),
    ORANGE("#FFEDC9");

    private final String hex;

    BoxColor(String hex) {
        this.hex = hex;
    }

    public String hex() {
        return hex;
    }

    public static BoxColor fromHex(String hex) {
        if (hex == null) {
            return null;
        }
        for (BoxColor color : values()) {
            if (color.hex.equalsIgnoreCase(hex)) {
                return color;
            }
        }
        return null;
    }
}
