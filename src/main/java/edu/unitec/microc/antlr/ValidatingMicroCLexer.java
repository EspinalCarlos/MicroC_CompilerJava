package edu.unitec.microc.antlr;

import edu.unitec.microc.diagnostics.CompilationException;
import edu.unitec.microc.diagnostics.Diagnostic;
import edu.unitec.microc.diagnostics.DiagnosticKind;
import edu.unitec.microc.diagnostics.SourcePosition;
import edu.unitec.microc.diagnostics.SourceSpan;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.Token;

import java.math.BigInteger;

public final class ValidatingMicroCLexer extends MicroCLexer {
    private static final BigInteger MAX_DECIMAL_MAGNITUDE = BigInteger.valueOf(32_768);
    private static final BigInteger MAX_HEXADECIMAL_VALUE = BigInteger.valueOf(65_535);

    public ValidatingMicroCLexer(CharStream input) {
        super(input);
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
        String text = getText();
        boolean hexadecimal = text.startsWith("0x") || text.startsWith("0X");
        BigInteger value = new BigInteger(hexadecimal ? text.substring(2) : text, hexadecimal ? 16 : 10);
        BigInteger limit = hexadecimal ? MAX_HEXADECIMAL_VALUE : MAX_DECIMAL_MAGNITUDE;
        if (value.compareTo(limit) > 0) {
            lexicalError("la constante numerica esta fuera del rango de 16 bits");
        }
    }

    private void validateCharacter() {
        int value = getText().codePointAt(1);
        if (value < 32 || value > 255) {
            lexicalError("la constante de caracter debe usar un ASCII imprimible");
        }
    }

    private void lexicalError(String message) {
        SourcePosition position = new SourcePosition(
                _tokenStartLine,
                _tokenStartCharPositionInLine + 1,
                Math.max(0, _tokenStartCharIndex));
        Diagnostic diagnostic = new Diagnostic(
                DiagnosticKind.LEXICAL,
                SourceSpan.point(getInputStream().getSourceName(), position),
                message);
        throw new CompilationException(diagnostic);
    }

    private String printable(String text) {
        return switch (text) {
            case "\r" -> "\\r";
            case "\n" -> "\\n";
            case "\t" -> "\\t";
            default -> "'" + text + "'";
        };
    }
}

