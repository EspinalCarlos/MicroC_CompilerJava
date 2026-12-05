package edu.unitec.microc.compiler;

import edu.unitec.microc.ast.ArbolSintactico.*;
import edu.unitec.microc.symbols.SimboloFuncion;
import edu.unitec.microc.types.TipoMicroC;

import java.util.ArrayList;

public final class GeneradorLlvm {
    public String generar(ResultadoCompilacion programa) {
        var modulo = new StringBuilder();
        for (Declaracion declaracion : programa.ast().declaraciones()) {
            if (declaracion instanceof Funcion funcion
                    && programa.simbolos().global().resolveLocal(funcion.nombre()) instanceof SimboloFuncion simbolo) {
                if (!funcion.isDefinition()) {
                    if (!simbolo.definida()) {
                        String firma = "declare " + tipo(simbolo.tipo()) + " @" + nombre(funcion.nombre())
                                + "(" + parametros(simbolo, false) + ")\n";
                        if (modulo.indexOf(firma) < 0) modulo.append(firma);
                    }
                } else {
                    modulo.append(new FuncionLlvm().generar(funcion, simbolo));
                }
            } else {
                throw new UnsupportedOperationException("la emision de variables globales esta pendiente");
            }
        }
        return modulo.toString();
    }

    private static String nombre(String nombre) {
        return "microc." + nombre;
    }

    private static String tipo(TipoMicroC tipo) {
        return switch (tipo) {
            case INT -> "i16";
            case CHAR -> "i8";
            case CHAR_POINTER -> "ptr";
            case VOID -> "void";
        };
    }

    private static String parametros(SimboloFuncion simbolo, boolean conNombres) {
        var parametros = new ArrayList<String>();
        for (int indice = 0; indice < simbolo.tiposParametros().size(); indice++) {
            parametros.add(tipo(simbolo.tiposParametros().get(indice)) + (conNombres ? " %arg" + indice : ""));
        }
        if (simbolo.variadica()) parametros.add("...");
        return String.join(", ", parametros);
    }

    private static final class FuncionLlvm {
        private final StringBuilder codigo = new StringBuilder();
        private int temporales;

        String generar(Funcion funcion, SimboloFuncion simbolo) {
            if (!funcion.cuerpo().declaraciones().isEmpty()) {
                throw new UnsupportedOperationException("la emision de variables locales esta pendiente");
            }
            codigo.append("define ").append(tipo(simbolo.tipo())).append(" @").append(nombre(funcion.nombre()))
                    .append("(").append(parametros(simbolo, true)).append(") {\nentrada:\n");
            boolean retorno = false;
            for (Sentencia sentencia : funcion.cuerpo().sentencias()) {
                if (sentencia instanceof Retorno devolver) {
                    if (devolver.valor() == null) instruccion("ret void");
                    else instruccion("ret " + tipo(simbolo.tipo()) + " " + expresion(devolver.valor()));
                    retorno = true;
                    break;
                }
                if (sentencia instanceof SentenciaExpresion simple) expresion(simple.expresion());
                else throw new UnsupportedOperationException("la emision de control de flujo esta pendiente");
            }
            if (!retorno) {
                if (simbolo.tipo() == TipoMicroC.VOID) instruccion("ret void");
                else if (funcion.nombre().equals("main")) instruccion("ret " + tipo(simbolo.tipo()) + " 0");
                else instruccion("unreachable");
            }
            return codigo.append("}\n\n").toString();
        }

        private String expresion(Expresion expresion) {
            return switch (expresion) {
                case LiteralEntero entero -> {
                    String texto = entero.texto();
                    boolean hexadecimal = texto.startsWith("0x") || texto.startsWith("0X");
                    yield Short.toString((short) Integer.parseInt(hexadecimal ? texto.substring(2) : texto,
                            hexadecimal ? 16 : 10));
                }
                case LiteralCaracter caracter -> Integer.toString(caracter.texto().codePointAt(1));
                case Unaria unaria -> {
                    String operando = expresion(unaria.operando());
                    yield unaria.operador().equals("+") ? operando : temporal("sub i16 0, " + operando);
                }
                case Binaria binaria -> binaria(binaria);
                default -> throw new UnsupportedOperationException("expresion LLVM pendiente: " + expresion.getClass().getSimpleName());
            };
        }

        private String binaria(Binaria binaria) {
            String valorIzquierdo = expresion(binaria.izquierda());
            String valorDerecho = expresion(binaria.derecha());
            String operandos = "i16 " + valorIzquierdo + ", " + valorDerecho;
            return switch (binaria.operador()) {
                case "+" -> temporal("add " + operandos);
                case "-" -> temporal("sub " + operandos);
                case "*" -> temporal("mul " + operandos);
                case "/" -> {
                    // se divide en 32 bits para que -32768 / -1 pueda truncarse a 16 bits
                    String izquierda = temporal("sext i16 " + valorIzquierdo + " to i32");
                    String derecha = temporal("sext i16 " + valorDerecho + " to i32");
                    yield temporal("trunc i32 " + temporal("sdiv i32 " + izquierda + ", " + derecha) + " to i16");
                }
                default -> {
                    String predicado = switch (binaria.operador()) {
                        case "==" -> "eq";
                        case "!=" -> "ne";
                        case "<" -> "slt";
                        case "<=" -> "sle";
                        case ">" -> "sgt";
                        case ">=" -> "sge";
                        default -> throw new IllegalArgumentException("operador desconocido: " + binaria.operador());
                    };
                    yield temporal("zext i1 " + temporal("icmp " + predicado + " " + operandos) + " to i16");
                }
            };
        }

        private void instruccion(String instruccion) {
            codigo.append("  ").append(instruccion).append('\n');
        }

        private String temporal(String instruccion) {
            String nombre = "%t" + temporales++;
            instruccion(nombre + " = " + instruccion);
            return nombre;
        }
    }
}
