package edu.unitec.microc.compiler;

import java.util.Objects;
import edu.unitec.microc.antlr.MicroCParser.CompilationUnitContext;
import edu.unitec.microc.symbols.TablaSimbolos;

public record ResultadoCompilacion(String nombreFuente, int cantidadTokens, CompilationUnitContext arbol, TablaSimbolos simbolos) {
    public ResultadoCompilacion {
        nombreFuente = Objects.requireNonNull(nombreFuente, "sourceName");
        arbol = Objects.requireNonNull(arbol, "arbol");
        simbolos = Objects.requireNonNull(simbolos, "symbols");
        if (cantidadTokens < 0) {
            throw new IllegalArgumentException("La cantidad de tokens no puede ser negativa.");
        }
    }
}

