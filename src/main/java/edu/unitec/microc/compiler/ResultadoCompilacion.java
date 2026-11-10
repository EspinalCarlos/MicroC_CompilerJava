package edu.unitec.microc.compiler;

import java.util.Objects;
import edu.unitec.microc.ast.ArbolSintactico;
import edu.unitec.microc.symbols.TablaSimbolos;

public record ResultadoCompilacion(String nombreFuente, int cantidadTokens, ArbolSintactico.Programa ast, TablaSimbolos simbolos) {
    public ResultadoCompilacion {
        nombreFuente = Objects.requireNonNull(nombreFuente, "sourceName");
        ast = Objects.requireNonNull(ast, "ast");
        simbolos = Objects.requireNonNull(simbolos, "symbols");
        if (cantidadTokens < 0) {
            throw new IllegalArgumentException("La cantidad de tokens no puede ser negativa.");
        }
    }
}

