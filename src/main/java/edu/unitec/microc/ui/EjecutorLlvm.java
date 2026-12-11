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
        Path configuracionLocal = Path.of(".idea").toAbsolutePath();
        var proceso = new ProcessBuilder().redirectInput(entrada.toFile())
                .redirectOutput(salida.toFile()).redirectError(errores.toFile());
        boolean rutaConfigurada = interprete != null && !interprete.isBlank();
        String ejecutable = rutaConfigurada ? interprete : "lli";
        try {
            return proceso.command(List.of(ejecutable, llvm.toString())).start();
        } catch (IOException excepcion) {
            if (rutaConfigurada) {
                throw new IOException("No se pudo iniciar lli con la ruta definida en MICROC_LLI.", excepcion);
            }
            Path lliLocal = configuracionLocal.resolve("microc-lli").resolve("lli.exe");
            if (Files.isRegularFile(lliLocal)) {
                try {
                    return proceso.command(lliLocal.toString(), llvm.toString()).start();
                } catch (IOException errorLocal) {
                    excepcion.addSuppressed(errorLocal);
                }
            }
            Path respaldo = configuracionLocal.resolve("microc-llvm");
            Path script = respaldo.resolve("ejecutar.py");
            Path configuracion = respaldo.resolve("python.txt");
            if (Files.isRegularFile(script) && Files.isRegularFile(configuracion)) {
                try {
                    String python = Files.readString(configuracion).strip();
                    return proceso.command(List.of(python, script.toString(), llvm.toString())).start();
                } catch (IOException errorRespaldo) {
                    errorRespaldo.addSuppressed(excepcion);
                    throw new IOException("No se pudo iniciar lli ni el respaldo local de LLVM.", errorRespaldo);
                }
            }
            throw new IOException("No se pudo iniciar LLVM. Agrega lli al PATH o define MICROC_LLI con su ruta.", excepcion);
        }
    }
}
