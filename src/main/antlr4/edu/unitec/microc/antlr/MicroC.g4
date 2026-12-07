grammar MicroC;

@lexer::header {
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.Diagnostico;
import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.diagnostics.PosicionFuente;
import edu.unitec.microc.diagnostics.RangoFuente;
import java.math.BigInteger;
}

@lexer::members {
    private static final BigInteger MAXIMA_MAGNITUD_DECIMAL = BigInteger.valueOf(32_768);
    private static final BigInteger MAXIMO_VALOR_HEXADECIMAL = BigInteger.valueOf(65_535);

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

@parser::header {
import edu.unitec.microc.diagnostics.PosicionFuente;
import edu.unitec.microc.diagnostics.RangoFuente;
}

@parser::members {
    public static RangoFuente rango(ParserRuleContext nodo) {
        Token inicio = nodo.getStart(), fin = nodo.getStop();
        int longitud = fin.getType() == Token.EOF ? 0 : fin.getText().codePointCount(0, fin.getText().length());
        return new RangoFuente(inicio.getInputStream().getSourceName(),
                new PosicionFuente(inicio.getLine(), inicio.getCharPositionInLine() + 1, inicio.getStartIndex()),
                new PosicionFuente(fin.getLine(), fin.getCharPositionInLine() + longitud + 1, fin.getStopIndex() + 1));
    }

    public static ParserRuleContext expresionReal(ParserRuleContext nodo) {
        while (true) {
            ParserRuleContext hijo = switch (nodo) {
                case ExpressionContext x when x.derecha == null -> x.izquierda;
                case EqualityExpressionContext x when x.relationalExpression().size() == 1 -> x.relationalExpression(0);
                case RelationalExpressionContext x when x.additiveExpression().size() == 1 -> x.additiveExpression(0);
                case BaseSumaContext x -> x.multiplicativeExpression();
                case BaseProductoContext x -> x.factor();
                case GroupedFactorContext x -> x.expression();
                default -> null;
            };
            if (hijo == null) return nodo;
            nodo = hijo;
        }
    }

    public static ParserRuleContext izquierda(ParserRuleContext nodo) {
        return switch (nodo) {
            case SumaContext x -> x.izquierda;
            case ProductoContext x -> x.izquierda;
            case EqualityExpressionContext x -> x.relationalExpression(0);
            case RelationalExpressionContext x -> x.additiveExpression(0);
            default -> throw new IllegalArgumentException("se esperaba una operacion binaria");
        };
    }

    public static ParserRuleContext derecha(ParserRuleContext nodo) {
        return switch (nodo) {
            case SumaContext x -> x.derecha;
            case ProductoContext x -> x.derecha;
            case EqualityExpressionContext x -> x.relationalExpression(1);
            case RelationalExpressionContext x -> x.additiveExpression(1);
            default -> throw new IllegalArgumentException("se esperaba una operacion binaria");
        };
    }

    public static List<ExpressionContext> argumentos(CallFactorContext llamada) {
        return llamada.arguments() == null ? List.of() : llamada.arguments().expression();
    }

    public static String nombre(ExternalDeclarationContext nodo) {
        return nodo instanceof FunctionDefinitionContext x ? x.IDENTIFIER().getText()
                : ((FunctionPrototypeContext) nodo).functionHeader().IDENTIFIER().getText();
    }

    public static String retorno(ExternalDeclarationContext nodo) {
        return nodo instanceof FunctionDefinitionContext x ? x.returnType().getText()
                : ((FunctionPrototypeContext) nodo).functionHeader().returnType().getText();
    }

    public static List<? extends ParserRuleContext> parametros(ExternalDeclarationContext nodo) {
        return nodo instanceof FunctionDefinitionContext x ? x.definitionParameters().scalarParameter()
                : ((FunctionPrototypeContext) nodo).functionHeader().parameters().parameter();
    }

    public static String nombreParametro(ParserRuleContext nodo) {
        if (nodo instanceof ScalarParameterContext x) return x.IDENTIFIER().getText();
        var parametro = (ParameterContext) nodo;
        return parametro.scalarParameter() == null ? parametro.IDENTIFIER().getText()
                : nombreParametro(parametro.scalarParameter());
    }

    public static String tipoParametro(ParserRuleContext nodo) {
        if (nodo instanceof ScalarParameterContext x) return x.type().getText();
        var parametro = (ParameterContext) nodo;
        return parametro.scalarParameter() == null ? "char*" : tipoParametro(parametro.scalarParameter());
    }

    public static boolean variadica(ExternalDeclarationContext nodo) {
        return nodo instanceof FunctionPrototypeContext x && x.functionHeader().parameters().ELLIPSIS() != null;
    }

    public static String operador(ParserRuleContext nodo) {
        return nodo.getChild(nodo instanceof UnaryFactorContext ? 0 : 1).getText();
    }

    public static boolean esBinaria(ParserRuleContext nodo) {
        return nodo instanceof SumaContext || nodo instanceof ProductoContext
                || nodo instanceof EqualityExpressionContext || nodo instanceof RelationalExpressionContext;
    }
}

compilationUnit
    : externalDeclaration+ EOF
    ;

externalDeclaration
    : returnType IDENTIFIER LEFT_PAREN definitionParameters RIGHT_PAREN functionBody # functionDefinition
    | functionHeader SEMICOLON              # functionPrototype
    | variableDeclaration                   # globalVariable
    ;

functionHeader
    : returnType IDENTIFIER LEFT_PAREN parameters RIGHT_PAREN
    ;

returnType : type | VOID;
type : INT | CHAR;
parameters : VOID | parameter (COMMA parameter)* (COMMA ELLIPSIS)?;
parameter : scalarParameter | CHAR STAR IDENTIFIER;
definitionParameters : VOID | scalarParameter (COMMA scalarParameter)*;
scalarParameter : type IDENTIFIER;

functionBody : LEFT_BRACE variableDeclaration* statement+ RIGHT_BRACE;
variableDeclaration : type IDENTIFIER (COMMA IDENTIFIER)* SEMICOLON;

statement
    : expression SEMICOLON                                      # expressionStatement
    | RETURN expression? SEMICOLON                              # returnStatement
    | WHILE LEFT_PAREN expression RIGHT_PAREN statement          # whileStatement
    | REPEAT statement UNTIL LEFT_PAREN expression RIGHT_PAREN SEMICOLON # repeatStatement
    | IF LEFT_PAREN expression RIGHT_PAREN statement (ELSE statement)? # ifStatement
    | LEFT_BRACE statement+ RIGHT_BRACE                          # blockStatement
    | BREAK SEMICOLON                                            # breakStatement
    | CONTINUE SEMICOLON                                         # continueStatement
    ;

expression : izquierda=equalityExpression (ASSIGN derecha=equalityExpression)?;
equalityExpression
    : relationalExpression ((EQUAL | NOT_EQUAL) relationalExpression)?
    ;
relationalExpression
    : additiveExpression ((LESS | LESS_EQUAL | GREATER | GREATER_EQUAL) additiveExpression)?
    ;
additiveExpression
    : izquierda=additiveExpression operador=(PLUS | MINUS) derecha=multiplicativeExpression # suma
    | multiplicativeExpression # baseSuma
    ;
multiplicativeExpression
    : izquierda=multiplicativeExpression operador=(STAR | SLASH) derecha=factor # producto
    | factor # baseProducto
    ;
factor
    : (PLUS | MINUS) factor                         # unaryFactor
    | LEFT_PAREN expression RIGHT_PAREN             # groupedFactor
    | IDENTIFIER LEFT_PAREN arguments? RIGHT_PAREN  # callFactor
    | IDENTIFIER                                  # nameFactor
    | INTEGER_CONSTANT                            # integerFactor
    | CHAR_CONSTANT                               # characterFactor
    | STRING_CONSTANT                             # stringFactor
    ;
arguments : expression (COMMA expression)*;

INT      : 'int';
CHAR     : 'char';
VOID     : 'void';
IF       : 'if';
ELSE     : 'else';
WHILE    : 'while';
REPEAT   : 'repeat';
UNTIL    : 'until';
RETURN   : 'return';
BREAK    : 'break';
CONTINUE : 'continue';

EQUAL          : '==';
NOT_EQUAL      : '!=';
LESS_EQUAL     : '<=';
GREATER_EQUAL  : '>=';
ELLIPSIS       : '...';
LESS           : '<';
GREATER        : '>';
ASSIGN         : '=';
PLUS           : '+';
MINUS          : '-';
STAR           : '*';
SLASH          : '/';
LEFT_PAREN     : '(';
RIGHT_PAREN    : ')';
LEFT_BRACE     : '{';
RIGHT_BRACE    : '}';
COMMA          : ',';
SEMICOLON      : ';';

INTEGER_CONSTANT
    : '0' [xX] HEX_DIGIT+
    | DIGIT+
    ;

INVALID_NUMBER
    : DIGIT+ [a-zA-Z_] [a-zA-Z_0-9]*
    ;

CHAR_CONSTANT
    : '\'' ~['\r\n] '\''
    ;

INVALID_CHAR_CONSTANT
    : '\'' ~['\r\n]* '\''
    ;

UNCLOSED_CHAR_CONSTANT
    : '\'' ~['\r\n]* ('\r'? '\n' | EOF)
    ;

STRING_CONSTANT
    : '"' STRING_CHARACTER* '"'
    ;

INVALID_STRING_ESCAPE
    : '"' STRING_CHARACTER* '\\' ~["n\\\r\n]
    ;

UNCLOSED_STRING
    : '"' STRING_CHARACTER* '\\'? ('\r'? '\n' | EOF)
    ;

IDENTIFIER
    : [a-zA-Z_] [a-zA-Z_0-9]*
    ;

COMMENT
    : '/*' .*? '*/' -> skip
    ;

UNCLOSED_COMMENT
    : '/*' (~[*] | '*' ~[/])* '*'? EOF
    ;

WHITESPACE
    : [ \t\r\n]+ -> skip
    ;

ERROR_CHARACTER
    : .
    ;

fragment STRING_CHARACTER
    : '\\' ["n\\]
    | ~["\\\r\n]
    ;

fragment DIGIT
    : [0-9]
    ;

fragment HEX_DIGIT
    : [0-9a-fA-F]
    ;


