package edu.unitec.microc.compiler;

import edu.unitec.microc.antlr.MicroCParser.*;
import static edu.unitec.microc.antlr.MicroCParser.*;
import org.antlr.v4.runtime.ParserRuleContext;

final class PlegadoConstantes {
    private PlegadoConstantes() {}

    static short entero(IntegerFactorContext literal) {
        String texto = literal.getText();
        boolean hexadecimal = texto.startsWith("0x") || texto.startsWith("0X");
        return (short) Integer.parseInt(hexadecimal ? texto.substring(2) : texto, hexadecimal ? 16 : 10);
    }

    static Short evaluar(ParserRuleContext expresion) {
        return switch (expresionReal(expresion)) {
            case IntegerFactorContext literal -> entero(literal);
            case UnaryFactorContext unaria -> {
                Short valor = evaluar(unaria.factor());
                yield valor == null ? null : (short) (operador(unaria).equals("-") ? -valor : valor);
            }
            case ParserRuleContext binaria when esBinaria(binaria) -> evaluarBinaria(binaria);
            default -> null;
        };
    }

    private static Short evaluarBinaria(ParserRuleContext binaria) {
        Short izquierda = evaluar(izquierda(binaria));
        if (izquierda == null) return null;
        Short derecha = evaluar(derecha(binaria));
        if (derecha == null) return null;
        int a = izquierda;
        int b = derecha;
        // se conserva la division original si el divisor es cero
        if (operador(binaria).equals("/") && b == 0) return null;
        return (short) switch (operador(binaria)) {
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
            default -> throw new IllegalArgumentException("operador desconocido: " + operador(binaria));
        };
    }
}
