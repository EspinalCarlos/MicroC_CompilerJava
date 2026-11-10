package edu.unitec.microc.types;

public enum MicroCType {
    INT("int", true),
    CHAR("char", true),
    VOID("void", false),
    CHAR_POINTER("char*", true);

    private final String displayName;
    private final boolean valueType;

    MicroCType(String displayName, boolean valueType) {
        this.displayName = displayName;
        this.valueType = valueType;
    }

    public String displayName() {
        return displayName;
    }

    public boolean isValueType() {
        return valueType;
    }
}

