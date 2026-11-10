package edu.unitec.microc.symbols;

import edu.unitec.microc.diagnostics.RangoFuente;
import edu.unitec.microc.types.TipoMicroC;

public sealed interface Simbolo permits SimboloVariable, SimboloFuncion {
    String nombre();
    TipoMicroC tipo();
    RangoFuente rango();
}
