grammar MicroC;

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

expression
    : equalityExpression (ASSIGN equalityExpression)?
    ;
equalityExpression
    : relationalExpression ((EQUAL | NOT_EQUAL) relationalExpression)?
    ;
relationalExpression
    : additiveExpression ((LESS | LESS_EQUAL | GREATER | GREATER_EQUAL) additiveExpression)?
    ;
additiveExpression
    : multiplicativeExpression ((PLUS | MINUS) multiplicativeExpression)*
    ;
multiplicativeExpression
    : factor ((STAR | SLASH) factor)*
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


