package edu.unitec.microc.symbols;

import edu.unitec.microc.ast.ArbolSintactico;
import edu.unitec.microc.diagnostics.*;
import edu.unitec.microc.types.TipoMicroC;
import java.util.*;

public final class TablaSimbolos {
    private final Ambito global = new Ambito(null);
    private final Map<ArbolSintactico.Nodo, Ambito> ambitos = new IdentityHashMap<>();
    private final Map<ArbolSintactico.Expresion, Simbolo> referencias = new IdentityHashMap<>();
    private final Map<String, SimboloFuncion> funcionesRuntime = new HashMap<>();
    private final ExcepcionCompilacion errorResolucion;

    public TablaSimbolos(ArbolSintactico.Programa programa) {
        Objects.requireNonNull(programa, "programa");
        ambitos.put(programa, global);
        ExcepcionCompilacion error = null;
        try {
            for (ArbolSintactico.Declaracion declaracion : programa.declaraciones()) {
                if (declaracion instanceof ArbolSintactico.Variables variables) variables(variables, global);
                else funcion((ArbolSintactico.Funcion) declaracion);
            }
        } catch (ExcepcionCompilacion excepcion) {
            error = excepcion;
        }
        errorResolucion = error;
    }

    public ExcepcionCompilacion errorResolucion() { return errorResolucion; }

    public Ambito global() { return global; }
    public Ambito scopeOf(ArbolSintactico.Nodo nodo) { return ambitos.get(nodo); }
    public Simbolo bindingOf(ArbolSintactico.Expresion expresion) { return referencias.get(expresion); }

    public static boolean esFuncionRuntime(String nombre) {
        return nombre.equals("printf") || nombre.equals("scanf");
    }

    private TipoMicroC tipo(String texto) {
        return Arrays.stream(TipoMicroC.values()).filter(t -> t.nombreVisible().equals(texto)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("tipo no soportado: " + texto));
    }

    private void variables(ArbolSintactico.Variables declaracion, Ambito ambito) {
        ambitos.put(declaracion, ambito);
        for (String nombre : declaracion.nombres()) {
            ambito.define(new SimboloVariable(nombre, tipo(declaracion.tipo()), ambito == global
                    ? SimboloVariable.Clase.GLOBAL : SimboloVariable.Clase.LOCAL, declaracion.rango()));
        }
    }

    private void funcion(ArbolSintactico.Funcion declaracion) {
        List<TipoMicroC> tipos = declaracion.parametros().stream().map(p -> tipo(p.tipo())).toList();
        Simbolo anterior = global.resolveLocal(declaracion.nombre());
        SimboloFuncion funcion;
        if (anterior == null) {
            funcion = new SimboloFuncion(declaracion.nombre(), tipo(declaracion.tipoRetorno()), tipos,
                    declaracion.variadica(), declaracion.rango());
            global.define(funcion);
        } else if (anterior instanceof SimboloFuncion existente && existente.tipo() == tipo(declaracion.tipoRetorno())
                && existente.tiposParametros().equals(tipos) && existente.variadica() == declaracion.variadica()) {
            funcion = existente;
        } else {
            fail(declaracion, "declaracion incompatible para: " + declaracion.nombre());
            return;
        }
        Ambito local = new Ambito(global);
        ambitos.put(declaracion, local);
        for (ArbolSintactico.Parametro parametro : declaracion.parametros()) {
            ambitos.put(parametro, local);
            local.define(new SimboloVariable(parametro.nombre(), tipo(parametro.tipo()),
                    SimboloVariable.Clase.PARAMETER, parametro.rango()));
        }
        if (declaracion.isDefinition()) {
            if (funcion.definida()) fail(declaracion, "la funcion ya tiene una definicion: " + declaracion.nombre());
            funcion.markDefined();
            ambitos.put(declaracion.cuerpo(), local);
            for (ArbolSintactico.Variables variables : declaracion.cuerpo().declaraciones()) variables(variables, local);
            for (ArbolSintactico.Sentencia sentencia : declaracion.cuerpo().sentencias()) sentencia(sentencia, local);
        }
    }

    private void sentencia(ArbolSintactico.Sentencia sentencia, Ambito ambito) {
        ambitos.put(sentencia, ambito);
        if (sentencia instanceof ArbolSintactico.Bloque bloque) {
            Ambito anidado = new Ambito(ambito);
            ambitos.put(bloque, anidado);
            for (ArbolSintactico.Sentencia hijo : bloque.sentencias()) sentencia(hijo, anidado);
        } else if (sentencia instanceof ArbolSintactico.SentenciaExpresion expresionActual) expresion(expresionActual.expresion(), ambito);
        else if (sentencia instanceof ArbolSintactico.Retorno retorno) {
            if (retorno.valor() != null) expresion(retorno.valor(), ambito);
        } else if (sentencia instanceof ArbolSintactico.Mientras ciclo) {
            expresion(ciclo.condicion(), ambito);
            sentencia(ciclo.cuerpo(), ambito);
        } else if (sentencia instanceof ArbolSintactico.RepetirHasta ciclo) {
            sentencia(ciclo.cuerpo(), ambito);
            expresion(ciclo.condicion(), ambito);
        } else if (sentencia instanceof ArbolSintactico.Condicional condicional) {
            expresion(condicional.condicion(), ambito);
            sentencia(condicional.ramaEntonces(), ambito);
            if (condicional.ramaSino() != null) sentencia(condicional.ramaSino(), ambito);
        }
    }

    private void expresion(ArbolSintactico.Expresion expresion, Ambito ambito) {
        ambitos.put(expresion, ambito);
        if (expresion instanceof ArbolSintactico.Nombre nombre) bind(nombre, nombre.valor(), false, ambito);
        else if (expresion instanceof ArbolSintactico.Llamada llamada) {
            bind(llamada, llamada.nombre(), true, ambito);
            for (ArbolSintactico.Expresion argumento : llamada.argumentos()) expresion(argumento, ambito);
        } else if (expresion instanceof ArbolSintactico.Unaria unaria) expresion(unaria.operando(), ambito);
        else if (expresion instanceof ArbolSintactico.Binaria binaria) {
            expresion(binaria.izquierda(), ambito);
            expresion(binaria.derecha(), ambito);
        } else if (expresion instanceof ArbolSintactico.Asignacion asignacion) {
            expresion(asignacion.destino(), ambito);
            expresion(asignacion.valor(), ambito);
        }
    }

    private void bind(ArbolSintactico.Expresion nodo, String nombre, boolean llamada, Ambito ambito) {
        Simbolo simbolo = ambito.resolve(nombre);
        if (simbolo == null && llamada && esFuncionRuntime(nombre)) {
            simbolo = funcionesRuntime.computeIfAbsent(nombre, clave -> new SimboloFuncion(
                    clave, TipoMicroC.INT, List.of(TipoMicroC.CHAR_POINTER), clave.equals("printf"), nodo.rango()));
        }
        if (simbolo == null) fail(nodo, "el identificador no fue declarado: " + nombre);
        if (llamada && !(simbolo instanceof SimboloFuncion)) fail(nodo, "el identificador no es una funcion: " + nombre);
        if (!llamada && !(simbolo instanceof SimboloVariable)) fail(nodo, "la funcion no se puede usar como variable: " + nombre);
        referencias.put(nodo, simbolo);
    }

    private void fail(ArbolSintactico.Nodo nodo, String mensaje) {
        throw new ExcepcionCompilacion(new Diagnostico(ClaseDiagnostico.SEMANTIC, nodo.rango(), mensaje));
    }
}
