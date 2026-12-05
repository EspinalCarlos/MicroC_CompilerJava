package edu.unitec.microc.compiler;

import edu.unitec.microc.ast.ArbolSintactico.*;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.Diagnostico;
import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.symbols.SimboloFuncion;
import edu.unitec.microc.symbols.TablaSimbolos;
import edu.unitec.microc.types.TipoMicroC;

import java.util.List;

public final class AnalizadorSemantico {
    private final TablaSimbolos simbolos;

    public AnalizadorSemantico(TablaSimbolos simbolos) {
        this.simbolos = simbolos;
    }

    public void analizar(Programa programa) {
        boolean tieneMain = false;
        for (Declaracion declaracion : programa.declaraciones()) {
            revisarLimiteResolucion(declaracion);
            if (!(declaracion instanceof Funcion funcion) || !funcion.isDefinition()) continue;
            SimboloFuncion simbolo = (SimboloFuncion) simbolos.global().resolveLocal(funcion.nombre());
            if (funcion.nombre().equals("main")) {
                if (!funcion.parametros().isEmpty() || funcion.variadica()) {
                    throw error(funcion, "main debe estar definida sin parametros");
                }
                tieneMain = true;
            }
            for (Sentencia sentencia : funcion.cuerpo().sentencias()) {
                revisarSentencia(sentencia, simbolo.tipo(), false, false);
            }
        }
        if (simbolos.errorResolucion() != null) throw simbolos.errorResolucion();
        if (!tieneMain) throw error(programa, "el programa debe definir main sin parametros");
    }

    private void revisarSentencia(Sentencia sentencia, TipoMicroC retornoEsperado,
                                   boolean enCiclo, boolean enBloqueDeCiclo) {
        revisarLimiteResolucion(sentencia);
        switch (sentencia) {
            case Bloque bloque -> {
                for (Sentencia hija : bloque.sentencias()) revisarSentencia(hija, retornoEsperado, enCiclo, enCiclo);
            }
            case SentenciaExpresion instruccion -> tipo(instruccion.expresion());
            case Retorno retorno -> {
                if (retorno.valor() == null) exigirTipo(retorno, retornoEsperado, TipoMicroC.VOID, "return sin valor");
                else if (retornoEsperado == TipoMicroC.VOID) throw error(retorno, "una funcion void no puede retornar un valor");
                else exigirTipo(retorno.valor(), tipo(retorno.valor()), retornoEsperado, "valor de return");
            }
            case Mientras ciclo -> {
                revisarCondicion(ciclo.condicion());
                revisarSentencia(ciclo.cuerpo(), retornoEsperado, true, enBloqueDeCiclo);
            }
            case RepetirHasta ciclo -> {
                revisarSentencia(ciclo.cuerpo(), retornoEsperado, true, enBloqueDeCiclo);
                revisarCondicion(ciclo.condicion());
            }
            case Condicional condicional -> {
                revisarCondicion(condicional.condicion());
                revisarSentencia(condicional.ramaEntonces(), retornoEsperado, enCiclo, enBloqueDeCiclo);
                if (condicional.ramaSino() != null) {
                    revisarSentencia(condicional.ramaSino(), retornoEsperado, enCiclo, enBloqueDeCiclo);
                }
            }
            case Interrupcion interrupcion -> {
                if (!enBloqueDeCiclo) throw error(interrupcion, "break solo se permite dentro de un bloque de ciclo");
            }
            case Continuacion continuacion -> {
                if (!enBloqueDeCiclo) throw error(continuacion, "continue solo se permite dentro de un bloque de ciclo");
            }
        }
    }

    private void revisarCondicion(Expresion condicion) {
        if (!tipo(condicion).isValueType()) {
            throw error(condicion, "la condicion debe tener un valor");
        }
    }

    private TipoMicroC tipo(Expresion expresion) {
        revisarLimiteResolucion(expresion);
        return switch (expresion) {
            case LiteralEntero literal -> {
                if (esMagnitudMinima(literal)) throw error(literal, "la constante decimal positiva supera 32767");
                yield TipoMicroC.INT;
            }
            case LiteralCaracter literal -> TipoMicroC.CHAR;
            case LiteralCadena literal -> TipoMicroC.CHAR_POINTER;
            case Nombre nombre -> simbolos.bindingOf(nombre).tipo();
            case Unaria unaria -> {
                if (!(unaria.operador().equals("-") && unaria.operando() instanceof LiteralEntero literal
                        && esMagnitudMinima(literal))) {
                    exigirTipo(unaria.operando(), tipo(unaria.operando()), TipoMicroC.INT, "operando de " + unaria.operador());
                }
                yield TipoMicroC.INT;
            }
            case Binaria binaria -> {
                String uso = "operando de " + binaria.operador();
                exigirTipo(binaria.izquierda(), tipo(binaria.izquierda()), TipoMicroC.INT, uso);
                exigirTipo(binaria.derecha(), tipo(binaria.derecha()), TipoMicroC.INT, uso);
                yield TipoMicroC.INT;
            }
            case Asignacion asignacion -> {
                if (!(asignacion.destino() instanceof Nombre)) {
                    throw error(asignacion.destino(), "el destino de la asignacion debe ser una variable");
                }
                TipoMicroC destino = tipo(asignacion.destino());
                exigirTipo(asignacion.valor(), tipo(asignacion.valor()), destino, "valor de la asignacion");
                yield destino;
            }
            case Llamada llamada -> revisarLlamada(llamada);
        };
    }

    private void revisarLimiteResolucion(Nodo nodo) {
        // se revisa la parte del arbol que precede al primer error de nombres
        var error = simbolos.errorResolucion();
        if (error != null && nodo.rango().inicio().desplazamiento()
                >= error.diagnostico().rango().inicio().desplazamiento()) {
            throw error;
        }
    }

    private TipoMicroC revisarLlamada(Llamada llamada) {
        SimboloFuncion funcion = (SimboloFuncion) simbolos.bindingOf(llamada);
        List<Expresion> argumentos = llamada.argumentos();
        if (!funcion.definida() && TablaSimbolos.esFuncionRuntime(funcion.nombre())) {
            return revisarRuntime(llamada);
        }
        List<TipoMicroC> parametros = funcion.tiposParametros();
        if (argumentos.size() < parametros.size() || (!funcion.variadica() && argumentos.size() != parametros.size())) {
            throw error(llamada, "cantidad incorrecta de argumentos para " + llamada.nombre());
        }
        for (int indice = 0; indice < argumentos.size(); indice++) {
            Expresion argumento = argumentos.get(indice);
            TipoMicroC recibido = tipo(argumento);
            if (indice < parametros.size()) {
                exigirTipo(argumento, recibido, parametros.get(indice), "argumento " + (indice + 1) + " de " + llamada.nombre());
            } else if (recibido == TipoMicroC.VOID) {
                throw error(argumento, "un argumento variadico debe tener un valor");
            }
        }
        return funcion.tipo();
    }

    private TipoMicroC revisarRuntime(Llamada llamada) {
        List<Expresion> argumentos = llamada.argumentos();
        boolean lectura = llamada.nombre().equals("scanf");
        if (argumentos.isEmpty() || argumentos.size() > (lectura ? 1 : 2)) {
            throw error(llamada, "cantidad incorrecta de argumentos para " + llamada.nombre());
        }
        if (!(argumentos.getFirst() instanceof LiteralCadena literal)) {
            throw error(argumentos.getFirst(), "el formato de " + llamada.nombre() + " debe ser una cadena constante");
        }
        String formato = literal.texto().substring(1, literal.texto().length() - 1);
        if (lectura) {
            return switch (formato) {
                case "%d" -> TipoMicroC.INT;
                case "%c" -> TipoMicroC.CHAR;
                default -> throw error(literal, "scanf solo acepta los formatos %d y %c");
            };
        }

        TipoMicroC conversion = null;
        for (int indice = 0; indice < formato.length(); indice++) {
            if (formato.charAt(indice) != '%') continue;
            if (++indice == formato.length()) throw error(literal, "formato de printf incompleto");
            char marca = formato.charAt(indice);
            if (marca == '%') continue;
            if (conversion != null) throw error(literal, "printf solo permite una conversion");
            conversion = switch (marca) {
                case 'd' -> TipoMicroC.INT;
                case 'c' -> TipoMicroC.CHAR;
                default -> throw error(literal, "conversion de printf no soportada: %" + marca);
            };
        }
        if (argumentos.size() != (conversion == null ? 1 : 2)) {
            throw error(llamada, "el formato de printf no coincide con la cantidad de argumentos");
        }
        if (conversion != null) {
            Expresion argumento = argumentos.get(1);
            exigirTipo(argumento, tipo(argumento), conversion, "argumento de printf");
        }
        return TipoMicroC.INT;
    }

    private static boolean esMagnitudMinima(LiteralEntero literal) {
        // el lexer ya limita la magnitud, aqui solo queda revisar el signo
        return literal.texto().matches("0*32768");
    }

    private static void exigirTipo(Nodo nodo, TipoMicroC recibido, TipoMicroC esperado, String uso) {
        if (recibido != esperado) {
            throw error(nodo, uso + ": se esperaba " + esperado.nombreVisible() + " pero se recibio " + recibido.nombreVisible());
        }
    }

    private static ExcepcionCompilacion error(Nodo nodo, String mensaje) {
        return new ExcepcionCompilacion(new Diagnostico(ClaseDiagnostico.SEMANTIC, nodo.rango(), mensaje));
    }
}
