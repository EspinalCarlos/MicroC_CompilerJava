package edu.unitec.microc.antlr;

import edu.unitec.microc.diagnostics.CompilationException;
import edu.unitec.microc.diagnostics.DiagnosticKind;
import edu.unitec.microc.diagnostics.ThrowingErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MicroCLexerTest {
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
        CompilationException exception = assertLexicalError("identificador13");

        assertEquals(1, exception.diagnostic().span().start().line());
        assertEquals(1, exception.diagnostic().span().start().column());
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
        String source = "'A' 'ñ' "
                + "\"hola\\n\" "
                + "\"\\\"\" "
                + "\"\\\\\" "
                + "\"/* esto sigue siendo un string */\"";

        assertTypes(
                source,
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
        List<Token> tokens = lex("/* comentario\n /* interno */ int");

        assertEquals(1, tokens.size());
        assertEquals(MicroCLexer.INT, tokens.getFirst().getType());
        assertEquals(2, tokens.getFirst().getLine());
    }

    @Test
    void rejectsUnclosedComments() {
        CompilationException exception = assertLexicalError("\n  /* comentario");

        assertEquals(2, exception.diagnostic().span().start().line());
        assertEquals(3, exception.diagnostic().span().start().column());
    }

    @Test
    void rejectsUnknownCharacters() {
        assertLexicalError("@");
        assertLexicalError("&");
    }

    private void assertTypes(String source, int... expectedTypes) {
        List<Integer> actualTypes = lex(source).stream().map(Token::getType).toList();
        List<Integer> expected = java.util.Arrays.stream(expectedTypes).boxed().toList();
        assertEquals(expected, actualTypes);
    }

    private CompilationException assertLexicalError(String source) {
        CompilationException exception = assertThrows(CompilationException.class, () -> lex(source));
        assertEquals(DiagnosticKind.LEXICAL, exception.diagnostic().kind());
        return exception;
    }

    private List<Token> lex(String source) {
        ValidatingMicroCLexer lexer = new ValidatingMicroCLexer(CharStreams.fromString(source, "prueba.mc"));
        lexer.removeErrorListeners();
        lexer.addErrorListener(new ThrowingErrorListener("prueba.mc", DiagnosticKind.LEXICAL));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        tokens.fill();
        return tokens.getTokens().stream().filter(token -> token.getType() != Token.EOF).toList();
    }
}

