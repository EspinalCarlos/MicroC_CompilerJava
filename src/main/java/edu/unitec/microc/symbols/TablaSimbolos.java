package edu.unitec.microc.symbols;

import edu.unitec.microc.antlr.MicroCParser.*;
import static edu.unitec.microc.antlr.MicroCParser.*;
import org.antlr.v4.runtime.ParserRuleContext;
import edu.unitec.microc.diagnostics.*;
import edu.unitec.microc.types.TipoMicroC;
import java.util.*;

public final class TablaSimbolos {
    private final Ambito global = new Ambito(null);
    private final Map<ParserRuleContext, Ambito> ambitos = new IdentityHashMap<>();
    private final Map<ParserRuleContext, Simbolo> referencias = new IdentityHashMap<>();
    private final Map<String, SimboloFuncion> funcionesRuntime = new HashMap<>();
    private final ExcepcionCompilacion errorResolucion;

    public TablaSimbolos(CompilationUnitContext programa) {
        Objects.requireNonNull(programa, "programa");
        ambitos.put(programa, global);
        ExcepcionCompilacion error = null;
        try {
            for (ExternalDeclarationContext declaracion : programa.externalDeclaration()) {
                if (declaracion instanceof GlobalVariableContext variables) variables(variables.variableDeclaration(), global);
                else funcion(declaracion);
            }
        } catch (ExcepcionCompilacion excepcion) {
            error = excepcion;
        }
        errorResolucion = error;
    }

    public ExcepcionCompilacion errorResolucion() { return errorResolucion; }

    public Ambito global() { return global; }
    public Ambito scopeOf(ParserRuleContext nodo) { return ambitos.get(nodo); }
    public Simbolo bindingOf(ParserRuleContext expresion) { return referencias.get(expresionReal(expresion)); }

    public static boolean esFuncionRuntime(String nombre) {
        return nombre.equals("printf") || nombre.equals("scanf");
    }

    private TipoMicroC tipo(String texto) {
        return Arrays.stream(TipoMicroC.values()).filter(t -> t.nombreVisible().equals(texto)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("tipo no soportado: " + texto));
    }

    private void variables(VariableDeclarationContext declaracion, Ambito ambito) {
        ambitos.put(declaracion, ambito);
        for (var identificador : declaracion.IDENTIFIER()) {
            String nombre = identificador.getText();
            ambito.define(new SimboloVariable(nombre, tipo(declaracion.type().getText()), ambito == global
                    ? SimboloVariable.Clase.GLOBAL : SimboloVariable.Clase.LOCAL, rango(declaracion)));
        }
    }

    private void funcion(ExternalDeclarationContext declaracion) {
        List<TipoMicroC> tipos = parametros(declaracion).stream().map(p -> tipo(tipoParametro(p))).toList();
        Simbolo anterior = global.resolveLocal(nombre(declaracion));
        SimboloFuncion funcion;
        if (anterior == null) {
            funcion = new SimboloFuncion(nombre(declaracion), tipo(retorno(declaracion)), tipos,
                    variadica(declaracion), rango(declaracion));
            global.define(funcion);
        } else if (anterior instanceof SimboloFuncion existente && existente.tipo() == tipo(retorno(declaracion))
                && existente.tiposParametros().equals(tipos) && existente.variadica() == variadica(declaracion)) {
            funcion = existente;
        } else {
            fail(declaracion, "declaracion incompatible para: " + nombre(declaracion));
            return;
        }
        Ambito local = new Ambito(global);
        ambitos.put(declaracion, local);
        for (ParserRuleContext parametro : parametros(declaracion)) {
            ambitos.put(parametro, local);
            local.define(new SimboloVariable(nombreParametro(parametro), tipo(tipoParametro(parametro)),
                    SimboloVariable.Clase.PARAMETER, rango(parametro)));
        }
        if (declaracion instanceof FunctionDefinitionContext definicion) {
            if (funcion.definida()) fail(declaracion, "la funcion ya tiene una definicion: " + nombre(declaracion));
            funcion.markDefined();
            ambitos.put(definicion.functionBody(), local);
            for (VariableDeclarationContext variables : definicion.functionBody().variableDeclaration()) variables(variables, local);
            for (StatementContext sentencia : definicion.functionBody().statement()) sentencia(sentencia, local);
        }
    }

    private void sentencia(StatementContext sentencia, Ambito ambito) {
        recorrer(sentencia, ambito);
    }

    private void recorrer(ParserRuleContext nodo, Ambito ambito) {
        if (nodo instanceof BlockStatementContext) ambito = new Ambito(ambito);
        ambitos.put(nodo, ambito);
        if (nodo instanceof NameFactorContext variable) bind(variable, variable.getText(), false, ambito);
        if (nodo instanceof CallFactorContext llamada) bind(llamada, llamada.IDENTIFIER().getText(), true, ambito);
        for (int indice = 0; indice < nodo.getChildCount(); indice++) {
            if (nodo.getChild(indice) instanceof ParserRuleContext hijo) recorrer(hijo, ambito);
        }
    }

    private void bind(ParserRuleContext nodo, String nombre, boolean llamada, Ambito ambito) {
        Simbolo simbolo = ambito.resolve(nombre);
        if (simbolo == null && llamada && esFuncionRuntime(nombre)) {
            simbolo = funcionesRuntime.computeIfAbsent(nombre, clave -> new SimboloFuncion(
                    clave, TipoMicroC.INT, List.of(TipoMicroC.CHAR_POINTER), clave.equals("printf"), rango(nodo)));
        }
        if (simbolo == null) fail(nodo, "el identificador no fue declarado: " + nombre);
        if (llamada && !(simbolo instanceof SimboloFuncion)) fail(nodo, "el identificador no es una funcion: " + nombre);
        if (!llamada && !(simbolo instanceof SimboloVariable)) fail(nodo, "la funcion no se puede usar como variable: " + nombre);
        referencias.put(nodo, simbolo);
    }

    private void fail(ParserRuleContext nodo, String mensaje) {
        throw new ExcepcionCompilacion(new Diagnostico(ClaseDiagnostico.SEMANTIC, rango(nodo), mensaje));
    }
}
