package edu.unitec.microc.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AplicacionMicroCTest {
    @TempDir
    Path directorio;

    @Test
    void generaLlvmJuntoAlArchivoFuente() throws Exception {
        Path fuente = directorio.resolve("ciclo.mc");
        Files.writeString(fuente, "int main(void) { int n; n = 0; repeat { n = n + 1; } until (n == 3); return n; }");
        var resultado = run(fuente.toString());
        assertEquals(0, resultado.codigoSalida(), resultado.erroresEstandar());
        String llvm = Files.readString(directorio.resolve("ciclo.ll"));
        assertTrue(llvm.contains("define i32 @main()"));
        assertTrue(llvm.contains("br label %cuerpo."));
    }

    @Test
    void conservaSalidaAnteriorCuandoHayError() throws Exception {
        Path fuente = directorio.resolve("error.mc");
        Path salida = directorio.resolve("salida.ll");
        Files.writeString(fuente, "int main(void) { return 'x'; }");
        Files.writeString(salida, "modulo previo");
        assertEquals(1, run(fuente.toString(), salida.toString()).codigoSalida());
        assertEquals("modulo previo", Files.readString(salida));
    }

    @Test
    void reportaRuntimePendienteSinCrearArchivo() throws Exception {
        Path fuente = directorio.resolve("runtime.mc");
        Files.writeString(fuente, "int main(void) { printf(\"hola\"); return 0; }");
        var resultado = run(fuente.toString());
        assertEquals(1, resultado.codigoSalida());
        assertTrue(resultado.erroresEstandar().contains("error[LLVM]"));
        assertFalse(Files.exists(directorio.resolve("runtime.ll")));
    }

    @Test
    void protegeElArchivoFuenteDeUnaSalidaConLaMismaRuta() throws Exception {
        Path fuente = directorio.resolve("programa.mc");
        String programa = "int main(void) { return 0; }";
        Files.writeString(fuente, programa);
        assertEquals(1, run(fuente.toString(), fuente.toString()).codigoSalida());
        assertEquals(programa, Files.readString(fuente));
    }

    @Test
    void helpReturnsSuccess() {
        SalidaCapturada salidaCapturada = run("--help");

        assertEquals(0, salidaCapturada.codigoSalida());
        assertTrue(salidaCapturada.salidaEstandar().contains("Uso: microc"));
    }

    @Test
    void missingArgumentReturnsUsageError() {
        SalidaCapturada salidaCapturada = run();

        assertEquals(2, salidaCapturada.codigoSalida());
        assertTrue(salidaCapturada.erroresEstandar().contains("Uso: microc"));
    }

    @Test
    void missingFileReportsIoDiagnosticWithPosition() {
        SalidaCapturada salidaCapturada = run("archivo-que-no-existe.mc");

        assertEquals(1, salidaCapturada.codigoSalida());
        assertTrue(salidaCapturada.erroresEstandar().contains("archivo-que-no-existe.mc:1:1"));
        assertTrue(salidaCapturada.erroresEstandar().contains("error[entrada/salida]"));
    }

    private SalidaCapturada run(String... argumentos) {
        ByteArrayOutputStream bytesSalida = new ByteArrayOutputStream();
        ByteArrayOutputStream bytesErrores = new ByteArrayOutputStream();
        try (PrintStream salidaEstandar = new PrintStream(bytesSalida, true, StandardCharsets.UTF_8);
             PrintStream erroresEstandar = new PrintStream(bytesErrores, true, StandardCharsets.UTF_8)) {
            int codigoSalida = AplicacionMicroC.run(argumentos, salidaEstandar, erroresEstandar);
            return new SalidaCapturada(
                    codigoSalida,
                    bytesSalida.toString(StandardCharsets.UTF_8),
                    bytesErrores.toString(StandardCharsets.UTF_8));
        }
    }

    private record SalidaCapturada(int codigoSalida, String salidaEstandar, String erroresEstandar) {
    }
}

