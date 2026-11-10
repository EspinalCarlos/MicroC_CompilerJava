package edu.unitec.microc.cli;

import edu.unitec.microc.compiler.MicroCCompiler;
import edu.unitec.microc.diagnostics.CompilationException;
import edu.unitec.microc.diagnostics.Diagnostic;
import edu.unitec.microc.diagnostics.DiagnosticFormatter;
import edu.unitec.microc.diagnostics.DiagnosticKind;
import edu.unitec.microc.diagnostics.SourcePosition;
import edu.unitec.microc.diagnostics.SourceSpan;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MicroC {
    private static final String USAGE = "Uso: microc <archivo-fuente>";

    private MicroC() {
    }

    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 1 && ("--help".equals(args[0]) || "-h".equals(args[0]))) {
            out.println(USAGE);
            return 0;
        }
        if (args.length != 1) {
            err.println(USAGE);
            return 2;
        }

        Path sourcePath = Path.of(args[0]);
        try {
            String source = Files.readString(sourcePath, StandardCharsets.UTF_8);
            new MicroCCompiler().compile(source, sourcePath.toString());
            out.printf("Compilación exitosa: %s%n", sourcePath);
            return 0;
        } catch (CompilationException exception) {
            err.println(exception.getMessage());
            return 1;
        } catch (IOException exception) {
            Diagnostic diagnostic = new Diagnostic(
                    DiagnosticKind.IO,
                    SourceSpan.point(sourcePath.toString(), SourcePosition.start()),
                    "No se pudo leer el archivo: " + exception.getMessage());
            err.println(DiagnosticFormatter.format(diagnostic));
            return 1;
        }
    }
}

