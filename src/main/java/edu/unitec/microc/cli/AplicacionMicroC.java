package edu.unitec.microc.cli;

import edu.unitec.microc.compiler.CompiladorMicroC;
import edu.unitec.microc.compiler.ExcepcionGeneracionLlvm;
import edu.unitec.microc.compiler.GeneradorLlvm;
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
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

public final class AplicacionMicroC {
    private static final String USO = "Uso: microc <archivo-fuente> [archivo-salida.ll]";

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
        if (argumentos.length < 1 || argumentos.length > 2) {
            errores.println(USO);
            return 2;
        }

        try {
            Path rutaFuente = Path.of(argumentos[0]);
            String fuente = Files.readString(rutaFuente, StandardCharsets.UTF_8);
            var resultado = new CompiladorMicroC().compile(fuente, rutaFuente.toString());
            String nombreFuente = rutaFuente.getFileName().toString();
            int punto = nombreFuente.lastIndexOf('.');
            String base = punto > 0 ? nombreFuente.substring(0, punto) : nombreFuente;
            Path rutaLlvm = argumentos.length == 2 ? Path.of(argumentos[1]) : rutaFuente.resolveSibling(base + ".ll");
            if (rutaLlvm.toAbsolutePath().normalize().equals(rutaFuente.toAbsolutePath().normalize())
                    || (Files.exists(rutaLlvm) && Files.isSameFile(rutaFuente, rutaLlvm))) {
                throw new IOException("la salida LLVM debe ser distinta al archivo fuente");
            }
            String llvm = new GeneradorLlvm().generar(resultado);
            Files.writeString(rutaLlvm, llvm, StandardCharsets.UTF_8);
            salida.printf("Compilación exitosa: %s%n", rutaFuente);
            salida.printf("LLVM generado: %s%n", rutaLlvm);
            return 0;
        } catch (ExcepcionCompilacion excepcion) {
            errores.println(excepcion.getMessage());
            return 1;
        } catch (ExcepcionGeneracionLlvm excepcion) {
            errores.println(FormateadorDiagnostico.format(
                    new Diagnostico(ClaseDiagnostico.LLVM, excepcion.rango(), excepcion.getMessage())));
            return 1;
        } catch (InvalidPathException excepcion) {
            errores.println("Ruta invalida: " + excepcion.getInput());
            return 2;
        } catch (IOException excepcion) {
            Diagnostico diagnostico = new Diagnostico(
                    ClaseDiagnostico.IO,
                    RangoFuente.point(argumentos[0], PosicionFuente.inicio()),
                    "No se pudo completar la lectura o escritura: " + excepcion.getMessage());
            errores.println(FormateadorDiagnostico.format(diagnostico));
            return 1;
        }
    }
}

