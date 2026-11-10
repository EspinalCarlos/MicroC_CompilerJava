package edu.unitec.microc.antlr;

import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.EscuchaErrores;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnalizadorLexicoTest {
    @Test
    void recognizesKeywordsAndKeepsCaseSensitivity() {
        assertTypes(
                "int char void if else while return break continue Int",
                MicroCLexer.INT,
                MicroCLexer.CHAR,
                MicroCLexer.VOID,
                MicroCLexer.IF,
                MicroCLexer.ELSE,
                MicroCLexer.WHILE,
                MicroCLexer.RETURN,
                MicroCLexer.BREAK,
                MicroCLexer.CONTINUE,
                MicroCLexer.IDENTIFIER);
    }

    @Test
    void recognizesOperatorsAndSeparators() {
        assertTypes(
                "== != <= >= < > = + - * / ( ) { } , ; ...",
                MicroCLexer.EQUAL,
                MicroCLexer.NOT_EQUAL,
                MicroCLexer.LESS_EQUAL,
                MicroCLexer.GREATER_EQUAL,
                MicroCLexer.LESS,
                MicroCLexer.GREATER,
                MicroCLexer.ASSIGN,
                MicroCLexer.PLUS,
                MicroCLexer.MINUS,
                MicroCLexer.STAR,
                MicroCLexer.SLASH,
                MicroCLexer.LEFT_PAREN,
                MicroCLexer.RIGHT_PAREN,
                MicroCLexer.LEFT_BRACE,
                MicroCLexer.RIGHT_BRACE,
                MicroCLexer.COMMA,
                MicroCLexer.SEMICOLON,
                MicroCLexer.ELLIPSIS);
    }

    @Test
    void acceptsIdentifiersWithUpToTwelveCharacters() {
        assertTypes("_dato dato12345678", MicroCLexer.IDENTIFIER, MicroCLexer.IDENTIFIER);
    }

    @Test
    void rejectsIdentifiersLongerThanTwelveCharacters() {
        ExcepcionCompilacion excepcion = assertLexicalError("identificador13");

        assertEquals(1, excepcion.diagnostico().rango().inicio().linea());
        assertEquals(1, excepcion.diagnostico().rango().inicio().columna());
    }

    @Test
    void recognizesDecimalHexadecimalAndNegativeLimit() {
        assertTypes(
                "0 32767 -32768 0xFB 0Xffff",
                MicroCLexer.INTEGER_CONSTANT,
                MicroCLexer.INTEGER_CONSTANT,
                MicroCLexer.MINUS,
                MicroCLexer.INTEGER_CONSTANT,
                MicroCLexer.INTEGER_CONSTANT,
                MicroCLexer.INTEGER_CONSTANT);
    }

    @Test
    void rejectsNumbersOutsideTheSixteenBitMagnitude() {
        assertLexicalError("32769");
        assertLexicalError("0x10000");
    }

    @Test
    void rejectsNumbersJoinedToIdentifiers() {
        assertLexicalError("123abc");
        assertLexicalError("0xGG");
    }

    @Test
    void recognizesCharactersAndStringsWithAllowedEscapes() {
        String fuente = "'A' 'ñ' "
                + "\"hola\\n\" "
                + "\"\\\"\" "
                + "\"\\\\\" "
                + "\"/* esto sigue siendo un string */\"";

        assertTypes(
                fuente,
                MicroCLexer.CHAR_CONSTANT,
                MicroCLexer.CHAR_CONSTANT,
                MicroCLexer.STRING_CONSTANT,
                MicroCLexer.STRING_CONSTANT,
                MicroCLexer.STRING_CONSTANT,
                MicroCLexer.STRING_CONSTANT);
    }

    @Test
    void rejectsInvalidCharacterConstants() {
        assertLexicalError("''");
        assertLexicalError("'ab'");
        assertLexicalError("'€'");
        assertLexicalError("'A");
    }

    @Test
    void rejectsInvalidOrUnclosedStrings() {
        assertLexicalError("\"hola\\t\"");
        assertLexicalError("\"hola");
        assertLexicalError("\"hola\nresto\"");
    }

    @Test
    void ignoresCommentsAndStopsAtTheFirstClosingDelimiter() {
        List<Token> listaTokens = lex("/* comentario\n /* interno */ int");

        assertEquals(1, listaTokens.size());
        assertEquals(MicroCLexer.INT, listaTokens.getFirst().getType());
        assertEquals(2, listaTokens.getFirst().getLine());
    }

    @Test
    void rejectsUnclosedComments() {
        ExcepcionCompilacion excepcion = assertLexicalError("\n  /* comentario");

        assertEquals(2, excepcion.diagnostico().rango().inicio().linea());
        assertEquals(3, excepcion.diagnostico().rango().inicio().columna());
    }

    @Test
    void rejectsUnknownCharacters() {
        assertLexicalError("@");
        assertLexicalError("&");
    }

    private void assertTypes(String fuente, int... tiposEsperados) {
        List<Integer> actualTypes = lex(fuente).stream().map(Token::getType).toList();
        List<Integer> esperado = java.util.Arrays.stream(tiposEsperados).boxed().toList();
        assertEquals(esperado, actualTypes);
    }

    private ExcepcionCompilacion assertLexicalError(String fuente) {
        ExcepcionCompilacion excepcion = assertThrows(ExcepcionCompilacion.class, () -> lex(fuente));
        assertEquals(ClaseDiagnostico.LEXICAL, excepcion.diagnostico().clase());
        return excepcion;
    }

    private List<Token> lex(String fuente) {
        AnalizadorLexicoValidado analizadorLexico = new AnalizadorLexicoValidado(CharStreams.fromString(fuente, "prueba.mc"));
        analizadorLexico.removeErrorListeners();
        analizadorLexico.addErrorListener(new EscuchaErrores("prueba.mc", ClaseDiagnostico.LEXICAL));
        CommonTokenStream listaTokens = new CommonTokenStream(analizadorLexico);
        listaTokens.fill();
        return listaTokens.getTokens().stream().filter(token -> token.getType() != Token.EOF).toList();
    }
}

