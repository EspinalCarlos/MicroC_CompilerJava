package edu.unitec.microc.cli;

import edu.unitec.microc.compiler.CompiladorMicroC;
import edu.unitec.microc.diagnostics.ExcepcionCompilacion;
import edu.unitec.microc.diagnostics.Diagnostico;
import edu.unitec.microc.diagnostics.FormateadorDiagnostico;
import edu.unitec.microc.diagnostics.ClaseDiagnostico;
import edu.unitec.microc.diagnostics.PosicionFuente;
import edu.unitec.microc.diagnostics.RangoFuente;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AplicacionMicroC {
    private static final String USO = "Uso: microc <archivo-fuente>";

    private AplicacionMicroC() {
    }

    public static void main(String[] argumentos) {
        int codigoSalida = run(argumentos, System.out, System.err);
        if (codigoSalida != 0) {
            System.exit(codigoSalida);
        }
    }

    public static int run(String[] argumentos, PrintStream salida, PrintStream errores) {
        if (argumentos.length == 1 && ("--help".equals(argumentos[0]) || "-h".equals(argumentos[0]))) {
            salida.println(USO);
            return 0;
        }
        if (argumentos.length != 1) {
            errores.println(USO);
            return 2;
        }

        Path rutaFuente = Path.of(argumentos[0]);
        try {
            String fuente = Files.readString(rutaFuente, StandardCharsets.UTF_8);
            new CompiladorMicroC().compile(fuente, rutaFuente.toString());
            salida.printf("Compilación exitosa: %s%n", rutaFuente);
            return 0;
        } catch (ExcepcionCompilacion excepcion) {
            errores.println(excepcion.getMessage());
            return 1;
        } catch (IOException excepcion) {
            Diagnostico diagnostico = new Diagnostico(
                    ClaseDiagnostico.IO,
                    RangoFuente.point(rutaFuente.toString(), PosicionFuente.inicio()),
                    "No se pudo leer el archivo: " + excepcion.getMessage());
            errores.println(FormateadorDiagnostico.format(diagnostico));
            return 1;
        }
    }
}

