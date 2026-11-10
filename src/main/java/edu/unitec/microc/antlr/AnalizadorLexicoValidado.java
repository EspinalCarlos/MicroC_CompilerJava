package edu.unitec.microc.antlr;

import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.diagnostics.Diagnostico;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.PosicionFuente;
import edu.unitec.microc.diagnostics.RangoFuente;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.Token;

import java.math.BigInteger;

public final class AnalizadorLexicoValidado extends MicroCLexer {
    private static final BigInteger MAXIMA_MAGNITUD_DECIMAL = BigInteger.valueOf(32_768);
    private static final BigInteger MAXIMO_VALOR_HEXADECIMAL = BigInteger.valueOf(65_535);

    public AnalizadorLexicoValidado(CharStream entrada) {
        super(entrada);
    }

    @Override
    public Token emit() {
        switch (_type) {
            case IDENTIFIER -> validateIdentifier();
            case INTEGER_CONSTANT -> validateInteger();
            case CHAR_CONSTANT -> validateCharacter();
            case INVALID_NUMBER -> lexicalError("la constante numerica no esta bien escrita");
            case INVALID_CHAR_CONSTANT -> lexicalError("la constante de caracter debe tener un solo caracter");
            case UNCLOSED_CHAR_CONSTANT -> lexicalError("la constante de caracter no fue cerrada");
            case INVALID_STRING_ESCAPE -> lexicalError("el string contiene una secuencia de escape invalida");
            case UNCLOSED_STRING -> lexicalError("el string no fue cerrado antes de terminar la linea");
            case UNCLOSED_COMMENT -> lexicalError("el comentario no fue cerrado");
            case ERROR_CHARACTER -> lexicalError("caracter no reconocido: " + printable(getText()));
            default -> {
            }
        }
        return super.emit();
    }

    private void validateIdentifier() {
        if (getText().length() > 12) {
            lexicalError("el identificador no puede tener mas de 12 caracteres");
        }
    }

    private void validateInteger() {
        String texto = getText();
        boolean hexadecimal = texto.startsWith("0x") || texto.startsWith("0X");
        BigInteger valor = new BigInteger(hexadecimal ? texto.substring(2) : texto, hexadecimal ? 16 : 10);
        BigInteger limite = hexadecimal ? MAXIMO_VALOR_HEXADECIMAL : MAXIMA_MAGNITUD_DECIMAL;
        if (valor.compareTo(limite) > 0) {
            lexicalError("la constante numerica esta fuera del rango de 16 bits");
        }
    }

    private void validateCharacter() {
        int valor = getText().codePointAt(1);
        if (valor < 32 || valor > 255) {
            lexicalError("la constante de caracter debe usar un ASCII imprimible");
        }
    }

    private void lexicalError(String mensaje) {
        PosicionFuente posicion = new PosicionFuente(
                _tokenStartLine,
                _tokenStartCharPositionInLine + 1,
                Math.max(0, _tokenStartCharIndex));
        Diagnostico diagnostico = new Diagnostico(
                ClaseDiagnostico.LEXICAL,
                RangoFuente.point(getInputStream().getSourceName(), posicion),
                mensaje);
        throw new ExcepcionCompilacion(diagnostico);
    }

    private String printable(String texto) {
        return switch (texto) {
            case "\r" -> "\\r";
            case "\n" -> "\\n";
            case "\t" -> "\\t";
            default -> "'" + texto + "'";
        };
    }
}

