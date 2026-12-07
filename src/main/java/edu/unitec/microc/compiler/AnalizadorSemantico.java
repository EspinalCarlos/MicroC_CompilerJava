package edu.unitec.microc.compiler;

import edu.unitec.microc.antlr.MicroCParser.*;
import static edu.unitec.microc.antlr.MicroCParser.*;
import org.antlr.v4.runtime.ParserRuleContext;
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

    public void analizar(CompilationUnitContext programa) {
        boolean tieneMain = false;
        for (ExternalDeclarationContext declaracion : programa.externalDeclaration()) {
            revisarLimiteResolucion(declaracion);
            if (!(declaracion instanceof FunctionDefinitionContext funcion)) continue;
            SimboloFuncion simbolo = (SimboloFuncion) simbolos.global().resolveLocal(nombre(funcion));
            if (nombre(funcion).equals("main")) {
                if (!parametros(funcion).isEmpty()) {
                    throw error(funcion, "main debe estar definida sin parametros");
                }
                tieneMain = true;
            }
            for (StatementContext sentencia : funcion.functionBody().statement()) {
                revisarSentencia(sentencia, simbolo.tipo(), false, false);
            }
        }
        if (simbolos.errorResolucion() != null) throw simbolos.errorResolucion();
        if (!tieneMain) throw error(programa, "el programa debe definir main sin parametros");
    }

    private void revisarSentencia(StatementContext sentencia, TipoMicroC retornoEsperado,
                                   boolean enCiclo, boolean enBloqueDeCiclo) {
        revisarLimiteResolucion(sentencia);
        switch (sentencia) {
            case BlockStatementContext bloque -> {
                for (StatementContext hija : bloque.statement()) revisarSentencia(hija, retornoEsperado, enCiclo, enCiclo);
            }
            case ExpressionStatementContext instruccion -> tipo(instruccion.expression());
            case ReturnStatementContext retorno -> {
                if (retorno.expression() == null) exigirTipo(retorno, retornoEsperado, TipoMicroC.VOID, "return sin valor");
                else if (retornoEsperado == TipoMicroC.VOID) throw error(retorno, "una funcion void no puede retornar un valor");
                else exigirTipo(retorno.expression(), tipo(retorno.expression()), retornoEsperado, "valor de return");
            }
            case WhileStatementContext ciclo -> {
                revisarCondicion(ciclo.expression());
                revisarSentencia(ciclo.statement(), retornoEsperado, true, enBloqueDeCiclo);
            }
            case RepeatStatementContext ciclo -> {
                revisarSentencia(ciclo.statement(), retornoEsperado, true, enBloqueDeCiclo);
                revisarCondicion(ciclo.expression());
            }
            case IfStatementContext condicional -> {
                revisarCondicion(condicional.expression());
                revisarSentencia(condicional.statement(0), retornoEsperado, enCiclo, enBloqueDeCiclo);
                if (condicional.statement(1) != null) {
                    revisarSentencia(condicional.statement(1), retornoEsperado, enCiclo, enBloqueDeCiclo);
                }
            }
            case BreakStatementContext interrupcion -> {
                if (!enBloqueDeCiclo) throw error(interrupcion, "break solo se permite dentro de un bloque de ciclo");
            }
            case ContinueStatementContext continuacion -> {
                if (!enBloqueDeCiclo) throw error(continuacion, "continue solo se permite dentro de un bloque de ciclo");
            }
            default -> throw new IllegalStateException("sentencia inesperada: " + sentencia.getText());
        }
    }

    private void revisarCondicion(ParserRuleContext condicion) {
        if (!tipo(condicion).isValueType()) {
            throw error(condicion, "la condicion debe tener un valor");
        }
    }

    private TipoMicroC tipo(ParserRuleContext expresion) {
        revisarLimiteResolucion(expresion);
        return switch (expresionReal(expresion)) {
            case IntegerFactorContext literal -> {
                if (esMagnitudMinima(literal)) throw error(literal, "la constante decimal positiva supera 32767");
                yield TipoMicroC.INT;
            }
            case CharacterFactorContext literal -> TipoMicroC.CHAR;
            case StringFactorContext literal -> TipoMicroC.CHAR_POINTER;
            case NameFactorContext nombre -> simbolos.bindingOf(nombre).tipo();
            case UnaryFactorContext unaria -> {
                if (!(operador(unaria).equals("-") && expresionReal(unaria.factor()) instanceof IntegerFactorContext literal
                        && esMagnitudMinima(literal))) {
                    exigirTipo(unaria.factor(), tipo(unaria.factor()), TipoMicroC.INT, "operando de " + operador(unaria));
                }
                yield TipoMicroC.INT;
            }
            case ParserRuleContext binaria when esBinaria(binaria) -> {
                String uso = "operando de " + operador(binaria);
                exigirTipo(izquierda(binaria), tipo(izquierda(binaria)), TipoMicroC.INT, uso);
                exigirTipo(derecha(binaria), tipo(derecha(binaria)), TipoMicroC.INT, uso);
                yield TipoMicroC.INT;
            }
            case ExpressionContext asignacion -> {
                if (!(expresionReal(asignacion.izquierda) instanceof NameFactorContext)) {
                    throw error(expresionReal(asignacion.izquierda), "el destino de la asignacion debe ser una variable");
                }
                TipoMicroC destino = tipo(expresionReal(asignacion.izquierda));
                exigirTipo(asignacion.derecha, tipo(asignacion.derecha), destino, "valor de la asignacion");
                yield destino;
            }
            case CallFactorContext llamada -> revisarLlamada(llamada);
            default -> throw new IllegalStateException("expresion inesperada: " + expresion.getText());
        };
    }

    private void revisarLimiteResolucion(ParserRuleContext nodo) {
        // se revisa la parte del arbol que precede al primer error de nombres
        var error = simbolos.errorResolucion();
        if (error != null && rango(nodo).inicio().desplazamiento()
                >= error.diagnostico().rango().inicio().desplazamiento()) {
            throw error;
        }
    }

    private TipoMicroC revisarLlamada(CallFactorContext llamada) {
        SimboloFuncion funcion = (SimboloFuncion) simbolos.bindingOf(llamada);
        var argumentos = argumentos(llamada);
        if (!funcion.definida() && TablaSimbolos.esFuncionRuntime(funcion.nombre())) {
            return revisarRuntime(llamada);
        }
        List<TipoMicroC> parametros = funcion.tiposParametros();
        if (argumentos.size() < parametros.size() || (!funcion.variadica() && argumentos.size() != parametros.size())) {
            throw error(llamada, "cantidad incorrecta de argumentos para " + llamada.IDENTIFIER().getText());
        }
        for (int indice = 0; indice < argumentos.size(); indice++) {
            ParserRuleContext argumento = argumentos.get(indice);
            TipoMicroC recibido = tipo(argumento);
            if (indice < parametros.size()) {
                exigirTipo(argumento, recibido, parametros.get(indice), "argumento " + (indice + 1) + " de " + llamada.IDENTIFIER().getText());
            } else if (recibido == TipoMicroC.VOID) {
                throw error(argumento, "un argumento variadico debe tener un valor");
            }
        }
        return funcion.tipo();
    }

    private TipoMicroC revisarRuntime(CallFactorContext llamada) {
        var argumentos = argumentos(llamada);
        boolean lectura = llamada.IDENTIFIER().getText().equals("scanf");
        if (argumentos.isEmpty() || argumentos.size() > (lectura ? 1 : 2)) {
            throw error(llamada, "cantidad incorrecta de argumentos para " + llamada.IDENTIFIER().getText());
        }
        if (!(expresionReal(argumentos.getFirst()) instanceof StringFactorContext literal)) {
            throw error(argumentos.getFirst(), "el formato de " + llamada.IDENTIFIER().getText() + " debe ser una cadena constante");
        }
        String formato = literal.getText().substring(1, literal.getText().length() - 1);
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
            ParserRuleContext argumento = argumentos.get(1);
            exigirTipo(argumento, tipo(argumento), conversion, "argumento de printf");
        }
        return TipoMicroC.INT;
    }

    private static boolean esMagnitudMinima(IntegerFactorContext literal) {
        // el lexer ya limita la magnitud, aqui solo queda revisar el signo
        return literal.getText().matches("0*32768");
    }

    private static void exigirTipo(ParserRuleContext nodo, TipoMicroC recibido, TipoMicroC esperado, String uso) {
        if (recibido != esperado) {
            throw error(nodo, uso + ": se esperaba " + esperado.nombreVisible() + " pero se recibio " + recibido.nombreVisible());
        }
    }

    private static ExcepcionCompilacion error(ParserRuleContext nodo, String mensaje) {
        return new ExcepcionCompilacion(new Diagnostico(ClaseDiagnostico.SEMANTIC, rango(nodo), mensaje));
    }
}
