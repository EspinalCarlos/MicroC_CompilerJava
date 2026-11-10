package edu.unitec.microc.symbols;

import edu.unitec.microc.diagnostics.*;
import java.util.*;

public final class Ambito {
    private final Ambito padre;
    private final Map<String, Simbolo> simbolos = new LinkedHashMap<>();

    public Ambito(Ambito padre) { this.padre = padre; }
    public Ambito padre() { return padre; }
    public Map<String, Simbolo> simbolos() { return Collections.unmodifiableMap(simbolos); }
    public Simbolo resolveLocal(String nombre) { return simbolos.get(nombre); }

    public Simbolo resolve(String nombre) {
        for (Ambito ambito = this; ambito != null; ambito = ambito.padre) {
            Simbolo simbolo = ambito.resolveLocal(nombre);
            if (simbolo != null) return simbolo;
        }
        return null;
    }

    public void define(Simbolo simbolo) {
        if (simbolos.containsKey(simbolo.nombre())) {
            throw new ExcepcionCompilacion(new Diagnostico(ClaseDiagnostico.SEMANTIC, simbolo.rango(),
                    "el identificador ya fue declarado en este ambito: " + simbolo.nombre()));
        }
        simbolos.put(simbolo.nombre(), simbolo);
    }
}
