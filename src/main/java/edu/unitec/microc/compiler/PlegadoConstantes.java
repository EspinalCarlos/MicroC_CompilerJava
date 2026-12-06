package edu.unitec.microc.compiler;

import edu.unitec.microc.ast.ArbolSintactico.*;

final class PlegadoConstantes {
    private PlegadoConstantes() {}

    static short entero(LiteralEntero literal) {
        String texto = literal.texto();
        boolean hexadecimal = texto.startsWith("0x") || texto.startsWith("0X");
        return (short) Integer.parseInt(hexadecimal ? texto.substring(2) : texto, hexadecimal ? 16 : 10);
    }

    static Short evaluar(Expresion expresion) {
        return switch (expresion) {
            case LiteralEntero literal -> entero(literal);
            case Unaria unaria -> {
                Short valor = evaluar(unaria.operando());
                yield valor == null ? null : (short) (unaria.operador().equals("-") ? -valor : valor);
            }
            case Binaria binaria -> evaluarBinaria(binaria);
            default -> null;
        };
    }

    private static Short evaluarBinaria(Binaria binaria) {
        Short izquierda = evaluar(binaria.izquierda());
        if (izquierda == null) return null;
        Short derecha = evaluar(binaria.derecha());
        if (derecha == null) return null;
        int a = izquierda;
        int b = derecha;
        // se conserva la division original si el divisor es cero
        if (binaria.operador().equals("/") && b == 0) return null;
        return (short) switch (binaria.operador()) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "*" -> a * b;
            case "/" -> a / b;
            case "==" -> a == b ? 1 : 0;
            case "!=" -> a != b ? 1 : 0;
            case "<" -> a < b ? 1 : 0;
            case "<=" -> a <= b ? 1 : 0;
            case ">" -> a > b ? 1 : 0;
            case ">=" -> a >= b ? 1 : 0;
            default -> throw new IllegalArgumentException("operador desconocido: " + binaria.operador());
        };
    }
}
