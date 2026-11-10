package edu.unitec.microc.cli;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MicroCTest {
    @Test
    void helpReturnsSuccess() {
        CapturedOutput output = run("--help");

        assertEquals(0, output.exitCode());
        assertTrue(output.stdout().contains("Uso: microc"));
    }

    @Test
    void missingArgumentReturnsUsageError() {
        CapturedOutput output = run();

        assertEquals(2, output.exitCode());
        assertTrue(output.stderr().contains("Uso: microc"));
    }

    @Test
    void missingFileReportsIoDiagnosticWithPosition() {
        CapturedOutput output = run("archivo-que-no-existe.mc");

        assertEquals(1, output.exitCode());
        assertTrue(output.stderr().contains("archivo-que-no-existe.mc:1:1"));
        assertTrue(output.stderr().contains("error[entrada/salida]"));
    }

    private CapturedOutput run(String... args) {
        ByteArrayOutputStream stdoutBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream stderrBytes = new ByteArrayOutputStream();
        try (PrintStream stdout = new PrintStream(stdoutBytes, true, StandardCharsets.UTF_8);
             PrintStream stderr = new PrintStream(stderrBytes, true, StandardCharsets.UTF_8)) {
            int exitCode = MicroC.run(args, stdout, stderr);
            return new CapturedOutput(
                    exitCode,
                    stdoutBytes.toString(StandardCharsets.UTF_8),
                    stderrBytes.toString(StandardCharsets.UTF_8));
        }
    }

    private record CapturedOutput(int exitCode, String stdout, String stderr) {
    }
}

