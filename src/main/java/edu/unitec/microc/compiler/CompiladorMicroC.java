package edu.unitec.microc.compiler;

import edu.unitec.microc.antlr.MicroCParser;
import edu.unitec.microc.antlr.AnalizadorLexicoValidado;
import edu.unitec.microc.ast.ConstructorAst;
import edu.unitec.microc.symbols.TablaSimbolos;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.EscuchaErrores;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.util.Objects;

public final class CompiladorMicroC {
    public ResultadoCompilacion compile(String fuente, String nombreFuente) {
        Objects.requireNonNull(fuente, "source");
        Objects.requireNonNull(nombreFuente, "sourceName");

        AnalizadorLexicoValidado analizadorLexico = new AnalizadorLexicoValidado(CharStreams.fromString(fuente, nombreFuente));
        analizadorLexico.removeErrorListeners();
        analizadorLexico.addErrorListener(new EscuchaErrores(nombreFuente, ClaseDiagnostico.LEXICAL));

        CommonTokenStream listaTokens = new CommonTokenStream(analizadorLexico);
        MicroCParser analizadorSintactico = new MicroCParser(listaTokens);
        analizadorSintactico.removeErrorListeners();
        analizadorSintactico.addErrorListener(new EscuchaErrores(nombreFuente, ClaseDiagnostico.SYNTACTIC));
        var arbol = analizadorSintactico.compilationUnit();

        listaTokens.fill();
        int cantidadTokensSinFin = Math.max(0, listaTokens.size() - 1);
        var ast = new ConstructorAst(nombreFuente).visitCompilationUnit(arbol);
        var simbolos = new TablaSimbolos(ast);
        new AnalizadorSemantico(simbolos).analizar(ast);
        return new ResultadoCompilacion(nombreFuente, cantidadTokensSinFin, ast, simbolos);
    }
}

