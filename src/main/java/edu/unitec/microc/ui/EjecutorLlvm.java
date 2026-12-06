package edu.unitec.microc.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class EjecutorLlvm {
    private EjecutorLlvm() {}

    static String ejecutar(String modulo, String datos) throws IOException, InterruptedException {
        Path directorio = Files.createTempDirectory("microc-");
        Path llvm = directorio.resolve("programa.ll");
        Path entrada = directorio.resolve("entrada.txt");
        Path salida = directorio.resolve("salida.txt");
        Path errores = directorio.resolve("errores.txt");
        try {
            Files.writeString(llvm, modulo);
            Files.writeString(entrada, datos);
            Process proceso = iniciar(llvm, entrada, salida, errores);
            try {
                if (!proceso.waitFor(15, TimeUnit.SECONDS)) {
                    return leerSalida(salida)
                            + "\nLa ejecución superó 15 segundos.";
                }
                String texto = leerSalida(salida);
                String diagnostico = leerSalida(errores);
                if (!diagnostico.isBlank()) texto += (texto.isEmpty() || texto.endsWith("\n") ? "" : "\n") + diagnostico;
                return texto + (texto.isEmpty() || texto.endsWith("\n") ? "" : "\n")
                        + "Código de salida: " + proceso.exitValue() + "\n";
            } finally {
                if (proceso.isAlive()) {
                    proceso.destroyForcibly();
                    proceso.waitFor(2, TimeUnit.SECONDS);
                }
            }
        } finally {
            for (Path archivo : List.of(errores, salida, entrada, llvm, directorio)) Files.deleteIfExists(archivo);
        }
    }

    private static String leerSalida(Path archivo) throws IOException {
        return new String(Files.readAllBytes(archivo), StandardCharsets.UTF_8);
    }

    private static Process iniciar(Path llvm, Path entrada, Path salida, Path errores) throws IOException {
        String interprete = System.getenv("MICROC_LLI");
        List<String> comando;
        if (interprete != null && !interprete.isBlank()) {
            comando = List.of(interprete, llvm.toString());
        } else {
            Path local = Path.of(".idea", "microc-llvm").toAbsolutePath();
            Path script = local.resolve("ejecutar.py");
            Path configuracion = local.resolve("python.txt");
            comando = Files.isRegularFile(script) && Files.isRegularFile(configuracion)
                    ? List.of(Files.readString(configuracion).strip(), script.toString(), llvm.toString())
                    : List.of("lli", llvm.toString());
        }
        try {
            return new ProcessBuilder(comando).redirectInput(entrada.toFile())
                    .redirectOutput(salida.toFile()).redirectError(errores.toFile()).start();
        } catch (IOException excepcion) {
            throw new IOException("No se pudo iniciar LLVM. Agrega lli al PATH o define MICROC_LLI con su ruta.", excepcion);
        }
    }
}
