package edu.unitec.microc.cli;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AplicacionMicroCTest {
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

