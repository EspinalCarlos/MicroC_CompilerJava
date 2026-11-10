package edu.unitec.microc.types;

public enum TipoMicroC {
    INT("int", true),
    CHAR("char", true),
    VOID("void", false),
    CHAR_POINTER("char*", true);

    private final String nombreVisible;
    private final boolean tipoConValor;

    TipoMicroC(String nombreVisible, boolean tipoConValor) {
        this.nombreVisible = nombreVisible;
        this.tipoConValor = tipoConValor;
    }

    public String nombreVisible() {
        return nombreVisible;
    }

    public boolean isValueType() {
        return tipoConValor;
    }
}

