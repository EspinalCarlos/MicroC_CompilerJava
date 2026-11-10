package edu.unitec.microc.symbols;

import edu.unitec.microc.diagnostics.RangoFuente;
import edu.unitec.microc.types.TipoMicroC;
import java.util.List;

public final class SimboloFuncion implements Simbolo {
    private final String nombre;
    private final TipoMicroC tipo;
    private final List<TipoMicroC> tiposParametros;
    private final boolean variadica;
    private final RangoFuente rango;
    private boolean definida;

    public SimboloFuncion(String nombre, TipoMicroC tipo, List<TipoMicroC> tiposParametros,
                          boolean variadica, RangoFuente rango) {
        this.nombre = nombre;
        this.tipo = tipo;
        this.tiposParametros = List.copyOf(tiposParametros);
        this.variadica = variadica;
        this.rango = rango;
    }

    public String nombre() { return nombre; }
    public TipoMicroC tipo() { return tipo; }
    public List<TipoMicroC> tiposParametros() { return tiposParametros; }
    public boolean variadica() { return variadica; }
    public RangoFuente rango() { return rango; }
    public boolean definida() { return definida; }
    void markDefined() { definida = true; }
}
