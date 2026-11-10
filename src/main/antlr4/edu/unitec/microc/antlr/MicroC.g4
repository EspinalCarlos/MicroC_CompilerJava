grammar MicroC;

// el parser sigue pendiente, por ahora solo dejamos la entrada vacia
compilationUnit
    : EOF
    ;

INT      : 'int';
CHAR     : 'char';
VOID     : 'void';
IF       : 'if';
ELSE     : 'else';
WHILE    : 'while';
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


