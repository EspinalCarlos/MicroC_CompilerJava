package edu.unitec.microc.symbols;

import edu.unitec.microc.diagnostics.RangoFuente;
import edu.unitec.microc.types.TipoMicroC;

public record SimboloVariable(String nombre, TipoMicroC tipo, Clase clase, RangoFuente rango) implements Simbolo {
    public enum Clase { GLOBAL, LOCAL, PARAMETER }
}
