package edu.unitec.microc.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class VentanaMicroCTest {
    @TempDir
    Path directorio;

    @Test
    void ejecutaLlvmRealDesdeLaVentanaCuandoEstaConfigurado() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        String rutaLli = System.getenv("MICROC_LLI");
        String path = System.getenv("PATH");
        assumeTrue((rutaLli != null && !rutaLli.isBlank())
                        || Files.isRegularFile(Path.of(".idea", "microc-lli", "lli.exe"))
                        || (path != null && Arrays.stream(path.split(Pattern.quote(File.pathSeparator)))
                                .anyMatch(ruta -> Files.isExecutable(Path.of(ruta, "lli"))
                                        || Files.isExecutable(Path.of(ruta, "lli.exe"))))
                        || (Files.isRegularFile(Path.of(".idea", "microc-llvm", "ejecutar.py"))
                                && Files.isRegularFile(Path.of(".idea", "microc-llvm", "python.txt"))),
                "se necesita un ejecutor LLVM para la prueba de integración");
        var ventana = enEdt(() -> {
            VentanaMicroC.instalarNimbus();
            return new VentanaMicroC();
        });
        try {
            Path fuente = directorio.resolve("entrada.mc");
            Files.writeString(fuente, """
                    int main(void) {
                        int numero;
                        numero = scanf("%d");
                        repeat { numero = numero + 1; } until (numero == 8);
                        printf("%d", numero + (2 + 3 * 4));
                        return 0;
                    }
                    """);
            JButton ejecutar = enEdt(() -> {
                ventana.cargar(fuente);
                componentes(ventana, JTextArea.class).stream()
                        .filter(area -> "entradaEstandar".equals(area.getName()))
                        .findFirst().orElseThrow().setText("7\n");
                JButton boton = componentes(ventana, JButton.class).stream()
                        .filter(componente -> componente.getText() != null && componente.getText().contains("Ejecutar"))
                        .findFirst().orElseThrow();
                boton.doClick();
                return boton;
            });
            esperar(ejecutar);
            String salida = enEdt(() -> texto(componentes(ventana, JTabbedPane.class).getFirst(), 0));
            assertTrue(salida.startsWith("22\n"), salida);
            assertTrue(salida.contains("Código de salida: 0"), salida);
            assertEquals(enEdt(() -> texto(componentes(ventana, JTabbedPane.class).getFirst(), 1)),
                    Files.readString(directorio.resolve("entrada.ll")));
        } finally {
            enEdt(() -> { ventana.dispose(); return null; });
        }
    }

    @Test
    void compilaPresentaLasVistasYEjecutaLaVersionVigente() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        Path fuente = directorio.resolve("programa.mc");
        Path archivoLlvm = directorio.resolve("programa.ll");
        Files.writeString(fuente, "int doble(int numero) { return numero * 2; } "
                + "int main(void) { int total; total = 2 + 3 * 4; printf(\"%d\", total); return 0; }");
        var ejecuciones = new AtomicInteger();
        VentanaMicroC ventana = enEdt(() -> {
            VentanaMicroC.instalarNimbus();
            var marco = new VentanaMicroC((llvm, entrada) -> {
                assertFalse(SwingUtilities.isEventDispatchThread());
                assertTrue(llvm.contains("@printf"));
                int intento = ejecuciones.incrementAndGet();
                int esperado = intento == 1 ? 14 : 17;
                assertTrue(llvm.contains("store i16 " + esperado + ","));
                assertEquals(intento == 1 ? "" : "7\n", entrada);
                return esperado + "\nCódigo de salida: 0\n";
            });
            marco.cargar(fuente);
            marco.addNotify();
            marco.validate();
            return marco;
        });
        try {
            JButton ejecutar = enEdt(() -> componentes(ventana, JButton.class).stream()
                    .filter(boton -> boton.getText() != null && boton.getText().contains("Ejecutar"))
                    .findFirst().orElseThrow());
            JButton compilar = enEdt(() -> componentes(ventana, JButton.class).stream()
                    .filter(boton -> "Compilar".equals(boton.getText()))
                    .findFirst().orElseThrow());
            enEdt(() -> { compilar.doClick(); return null; });
            esperar(compilar);
            assertEquals(enEdt(() -> texto(componentes(ventana, JTabbedPane.class).getFirst(), 1)),
                    Files.readString(archivoLlvm));
            enEdt(() -> {
                assertEquals("Nimbus", UIManager.getLookAndFeel().getName());
                var vistas = componentes(ventana, JTabbedPane.class).getFirst();
                assertEquals(4, vistas.getTabCount());
                assertEquals(0, ejecuciones.get());
                assertEquals(1, vistas.getSelectedIndex());
                assertTrue(texto(vistas, 0).contains("Compilación exitosa"));
                assertTrue(texto(vistas, 1).contains("define i32 @main"));
                assertTrue(texto(vistas, 1).contains("store i16 14,"));
                assertTrue(componentes(ventana, JCheckBox.class).isEmpty());
                assertTrue(texto(vistas, 2).contains("multiplicativeExpression"));
                assertTrue(texto(vistas, 2).contains("├── "));
                assertTrue(texto(vistas, 2).contains("└── "));
                assertEquals("Tabla de símbolos", vistas.getTitleAt(3));
                var tabla = componentes(vistas.getComponentAt(3), JTable.class).getFirst();
                assertEquals(4, tabla.getRowCount());
                assertEquals("(int) → int", tabla.getModel().getValueAt(0, 4));
                assertEquals("doble", tabla.getModel().getValueAt(2, 0));
                assertEquals("Parámetro", tabla.getModel().getValueAt(2, 2));
                assertEquals("total", tabla.getModel().getValueAt(3, 1));
                assertFalse(tabla.isCellEditable(0, 0));
                var editor = componentes(ventana, JTextArea.class).stream()
                        .filter(area -> area.getText().startsWith("int doble")).findFirst().orElseThrow();
                assertEquals(SwingUtilities.convertPoint(editor, 0, 0, ventana).x,
                        SwingUtilities.convertPoint(componentes(vistas.getComponentAt(0), JTextArea.class).getFirst(),
                                0, 0, ventana).x, 8);
                ejecutar.doClick();
                assertFalse(compilar.isEnabled());
                return null;
            });
            esperar(ejecutar);
            enEdt(() -> {
                var vistas = componentes(ventana, JTabbedPane.class).getFirst();
                assertEquals(1, ejecuciones.get());
                assertEquals(0, vistas.getSelectedIndex());
                assertTrue(texto(vistas, 0).startsWith("14"), texto(vistas, 0));
                var editor = componentes(ventana, JTextArea.class).stream()
                        .filter(area -> area.getText().startsWith("int doble")).findFirst().orElseThrow();
                editor.setText(editor.getText().replace("2 + 3 * 4", "2 + 3 * 5"));
                componentes(ventana, JTextArea.class).stream()
                        .filter(area -> "entradaEstandar".equals(area.getName()))
                        .findFirst().orElseThrow().setText("7\n");
                ejecutar.doClick();
                return null;
            });
            esperar(ejecutar);
            String llvmActualizado = Files.readString(archivoLlvm);
            assertTrue(llvmActualizado.contains("store i16 17,"));
            enEdt(() -> {
                var vistas = componentes(ventana, JTabbedPane.class).getFirst();
                assertEquals(2, ejecuciones.get());
                assertTrue(texto(vistas, 0).startsWith("17"), texto(vistas, 0));
                assertEquals(llvmActualizado, texto(vistas, 1));
                componentes(ventana, JTextArea.class).stream()
                        .filter(area -> area.getText().startsWith("int doble"))
                        .findFirst().orElseThrow().setText("int main(void) { return 'x'; }");
                ejecutar.doClick();
                return null;
            });
            esperar(ejecutar);
            assertEquals(llvmActualizado, Files.readString(archivoLlvm));
            enEdt(() -> {
                var vistas = componentes(ventana, JTabbedPane.class).getFirst();
                assertEquals(2, ejecuciones.get());
                assertTrue(texto(vistas, 0).startsWith("programa.mc:1:"));
                assertTrue(texto(vistas, 0).contains("error[semántico]"));
                assertTrue(texto(vistas, 1).isEmpty());
                assertEquals(0, componentes(vistas.getComponentAt(3), JTable.class).getFirst().getRowCount());
                return null;
            });
        } finally {
            enEdt(() -> { ventana.dispose(); return null; });
        }
    }

    private static void esperar(JButton boton) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!enEdt(boton::isEnabled) && System.nanoTime() < limite) Thread.sleep(20);
        assertTrue(enEdt(boton::isEnabled), "el trabajador no terminó");
    }

    private static String texto(JTabbedPane vistas, int indice) {
        return componentes(vistas.getComponentAt(indice), JTextArea.class).getFirst().getText();
    }

    private static <T extends Component> List<T> componentes(Component raiz, Class<T> tipo) {
        var resultado = new ArrayList<T>();
        if (tipo.isInstance(raiz)) resultado.add(tipo.cast(raiz));
        if (raiz instanceof Container contenedor) {
            for (Component hijo : contenedor.getComponents()) resultado.addAll(componentes(hijo, tipo));
        }
        return resultado;
    }

    private static <T> T enEdt(java.util.concurrent.Callable<T> accion) throws Exception {
        var tarea = new FutureTask<>(accion);
        SwingUtilities.invokeAndWait(tarea);
        return tarea.get();
    }
}
