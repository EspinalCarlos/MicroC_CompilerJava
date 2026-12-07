package edu.unitec.microc.ui;

import edu.unitec.microc.compiler.CompiladorMicroC;
import edu.unitec.microc.compiler.GeneradorLlvm;
import edu.unitec.microc.compiler.ResultadoCompilacion;
import edu.unitec.microc.antlr.MicroCParser.GlobalVariableContext;
import edu.unitec.microc.antlr.MicroCParser.FunctionDefinitionContext;
import static edu.unitec.microc.antlr.MicroCParser.nombre;
import edu.unitec.microc.symbols.Ambito;
import edu.unitec.microc.symbols.SimboloFuncion;
import edu.unitec.microc.symbols.SimboloVariable;
import edu.unitec.microc.types.TipoMicroC;
import edu.unitec.microc.diagnostics.ExcepcionCompilacion;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

public final class VentanaMicroC extends JFrame {
    private final DefaultListModel<Path> archivosRecientes = new DefaultListModel<>();
    private final JList<Path> recientes = new JList<>(archivosRecientes);
    private final JTextArea editor = area(true);
    private final JTextArea entrada = area(true);
    private final JTextArea salida = area(false);
    private final JTextArea llvm = area(false);
    private final JTextArea ast = area(false);
    private final JTabbedPane vistas = new JTabbedPane();
    private final DefaultTableModel modeloSimbolos = new DefaultTableModel(
            new String[]{"Ámbito", "Nombre", "Clase", "Tipo", "Firma"}, 0) {
        @Override public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };
    private final JButton compilar = new JButton("Compilar");
    private final JButton ejecutar = new JButton("▶ Ejecutar");
    private final JCheckBox plegar = new JCheckBox("Plegar constantes", true);
    private final JLabel archivo = new JLabel("Sin archivo");
    private final JMenuItem abrir = new JMenuItem("Abrir archivo…");
    private final JMenuItem exportar = new JMenuItem("Exportar LLVM…");
    private final Ejecucion ejecucion;
    private Path rutaFuente;
    private VistasCompiladas ultimaCompilacion;

    @FunctionalInterface
    interface Ejecucion {
        String ejecutar(String modulo, String entrada) throws IOException, InterruptedException;
    }

    public VentanaMicroC() {
        this(EjecutorLlvm::ejecutar);
    }

    VentanaMicroC(Ejecucion ejecucion) {
        this.ejecucion = ejecucion;
        initComponents();
    }

    private void initComponents() {
        setTitle("Compilador Micro-C");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        var menu = new JMenu("Archivo");
        menu.add(abrir);
        menu.add(exportar);
        exportar.setEnabled(false);
        var barra = new JMenuBar();
        barra.add(menu);
        setJMenuBar(barra);
        abrir.addActionListener(evento -> abrirActionPerformed());
        exportar.addActionListener(evento -> exportarActionPerformed());
        compilar.addActionListener(evento -> compilarActionPerformed(false));
        ejecutar.addActionListener(evento -> compilarActionPerformed(true));
        recientes.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent evento) {
                if (evento.getClickCount() == 2 && recientes.getSelectedValue() != null) cargar(recientes.getSelectedValue());
            }
        });
        recientes.setCellRenderer((lista, ruta, indice, seleccionado, foco) -> {
            JLabel etiqueta = (JLabel) new DefaultListCellRenderer().getListCellRendererComponent(
                    lista, ruta.getFileName(), indice, seleccionado, foco);
            etiqueta.setToolTipText(ruta.toString());
            return etiqueta;
        });
        var lateral = new JScrollPane(recientes);
        lateral.setPreferredSize(new Dimension(160, 0));
        lateral.setBorder(BorderFactory.createTitledBorder("Archivos recientes"));

        var codigo = new JScrollPane(editor);
        var controles = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        controles.add(plegar);
        controles.add(compilar);
        controles.add(ejecutar);
        var cabecera = new JPanel(new BorderLayout(10, 0));
        cabecera.add(archivo, BorderLayout.CENTER);
        cabecera.add(controles, BorderLayout.EAST);
        entrada.setRows(2);
        entrada.setName("entradaEstandar");
        var datos = new JScrollPane(entrada);
        datos.setBorder(BorderFactory.createTitledBorder("Entrada estándar"));

        var superior = new JPanel();
        var distribucion = new GroupLayout(superior);
        superior.setLayout(distribucion);
        distribucion.setAutoCreateGaps(true);
        distribucion.setHorizontalGroup(distribucion.createParallelGroup()
                .addComponent(cabecera).addComponent(codigo, 0, 620, Short.MAX_VALUE).addComponent(datos));
        distribucion.setVerticalGroup(distribucion.createSequentialGroup()
                .addComponent(cabecera, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE)
                .addComponent(codigo, 100, 320, Short.MAX_VALUE)
                .addComponent(datos, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE, GroupLayout.PREFERRED_SIZE));

        vistas.addTab("Output", new JScrollPane(salida));
        vistas.addTab("LLVM", new JScrollPane(llvm));
        vistas.addTab("Árbol ANTLR", new JScrollPane(ast));
        var tablaSimbolos = new JTable(modeloSimbolos);
        tablaSimbolos.setAutoCreateRowSorter(true);
        tablaSimbolos.setFillsViewportHeight(true);
        vistas.addTab("Tabla de símbolos", new JScrollPane(tablaSimbolos));
        var division = new JSplitPane(JSplitPane.VERTICAL_SPLIT, superior, vistas);
        division.setResizeWeight(0.63);
        var contenido = new JPanel(new BorderLayout(10, 0));
        contenido.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        contenido.add(lateral, BorderLayout.WEST);
        contenido.add(division);
        setContentPane(contenido);
        setMinimumSize(new Dimension(680, 490));
        setSize(940, 680);
        setLocationRelativeTo(null);
    }

    private static JTextArea area(boolean editable) {
        var area = new JTextArea();
        area.setEditable(editable);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        area.setTabSize(4);
        return area;
    }

    private void abrirActionPerformed() {
        var selector = new JFileChooser(Path.of("").toAbsolutePath().normalize().toFile());
        selector.setFileFilter(new FileNameExtensionFilter("Micro-C (*.mc)", "mc"));
        if (selector.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) cargar(selector.getSelectedFile().toPath());
    }

    void cargar(Path ruta) {
        try {
            editor.setText(Files.readString(ruta));
            editor.setCaretPosition(0);
            rutaFuente = ruta.toAbsolutePath().normalize();
            archivo.setText(rutaFuente.getFileName().toString());
            archivo.setToolTipText(rutaFuente.toString());
            archivosRecientes.removeElement(rutaFuente);
            archivosRecientes.add(0, rutaFuente);
            if (archivosRecientes.size() > 12) archivosRecientes.remove(12);
        } catch (IOException excepcion) {
            salida.setText(excepcion.getMessage());
            vistas.setSelectedIndex(0);
        }
    }

    private void exportarActionPerformed() {
        var selector = new JFileChooser();
        selector.setSelectedFile(new java.io.File("programa.ll"));
        if (selector.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destino = selector.getSelectedFile().toPath();
        try {
            if (Files.exists(destino)) {
                if (rutaFuente != null && Files.isSameFile(rutaFuente, destino)) {
                    throw new IOException("Selecciona una ruta distinta al archivo fuente.");
                }
                if (JOptionPane.showConfirmDialog(this, "¿Reemplazar el archivo seleccionado?",
                        "Exportar LLVM", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            }
            Files.writeString(destino, llvm.getText());
        } catch (IOException excepcion) {
            JOptionPane.showMessageDialog(this, excepcion.getMessage(), "Error de escritura", JOptionPane.ERROR_MESSAGE);
        }
    }

    private record Fuente(String codigo, Path ruta, boolean optimizar) {
        String nombre() {
            return ruta == null ? "editor.mc" : ruta.getFileName().toString();
        }

        Path destinoLlvm() {
            if (ruta == null) return null;
            String nombre = nombre();
            int punto = nombre.lastIndexOf('.');
            String base = punto > 0 ? nombre.substring(0, punto) : nombre;
            return ruta.resolveSibling(base + ".ll");
        }
    }

    private record VistasCompiladas(Fuente fuente, String llvm, String arbol, ResultadoCompilacion programa,
                                    String errorGuardado) {}

    private static String guardarLlvmJuntoALaFuente(Fuente fuente, String modulo) {
        Path destino = fuente.destinoLlvm();
        if (destino == null) return null;
        try {
            if (destino.equals(fuente.ruta())
                    || (Files.exists(destino) && Files.isSameFile(fuente.ruta(), destino))) {
                throw new IOException("la salida LLVM debe ser distinta al archivo fuente");
            }
            Files.writeString(destino, modulo);
            return null;
        } catch (IOException excepcion) {
            return "No se pudo guardar " + destino.getFileName() + ". Puedes usar Archivo → Exportar LLVM.\n";
        }
    }

    private void mostrarSimbolos(ResultadoCompilacion programa) {
        agregarSimbolos("Global", programa.simbolos().global());
        for (var declaracion : programa.arbol().externalDeclaration()) {
            if (!(declaracion instanceof GlobalVariableContext)) {
                String ambito = nombre(declaracion) + (declaracion instanceof FunctionDefinitionContext ? "" : " (prototipo)");
                agregarSimbolos(ambito, programa.simbolos().scopeOf(declaracion));
            }
        }
    }

    private void agregarSimbolos(String nombreAmbito, Ambito ambito) {
        for (var simbolo : ambito.simbolos().values()) {
            String firma = "";
            String clase;
            if (simbolo instanceof SimboloFuncion funcion) {
                clase = funcion.definida() ? "Función" : "Prototipo";
                var parametros = new java.util.StringJoiner(", ", "(", ") → " + funcion.tipo().nombreVisible());
                for (TipoMicroC tipo : funcion.tiposParametros()) parametros.add(tipo.nombreVisible());
                if (funcion.variadica()) parametros.add("...");
                firma = parametros.toString();
            } else {
                clase = switch (((SimboloVariable) simbolo).clase()) {
                    case GLOBAL -> "Variable global";
                    case LOCAL -> "Variable local";
                    case PARAMETER -> "Parámetro";
                };
            }
            modeloSimbolos.addRow(new String[]{nombreAmbito, simbolo.nombre(), clase,
                    simbolo.tipo().nombreVisible(), firma});
        }
    }

    private void compilarActionPerformed(boolean ejecutarDespues) {
        var fuente = new Fuente(editor.getText(), rutaFuente, plegar.isSelected());
        String datos = entrada.getText();
        habilitarAcciones(false);
        vistas.setSelectedIndex(0);
        if (ejecutarDespues && ultimaCompilacion != null && ultimaCompilacion.errorGuardado() == null
                && ultimaCompilacion.fuente().equals(fuente)) {
            ejecutarLlvm(ultimaCompilacion, datos);
            return;
        }
        ultimaCompilacion = null;
        exportar.setEnabled(false);
        llvm.setText("");
        ast.setText("");
        modeloSimbolos.setRowCount(0);
        salida.setText("Compilando…\n");
        new SwingWorker<VistasCompiladas, Void>() {
            @Override protected VistasCompiladas doInBackground() {
                var programa = new CompiladorMicroC().compile(fuente.codigo(), fuente.nombre());
                String modulo = new GeneradorLlvm().generar(programa, fuente.optimizar());
                String arbol = VistaAst.texto(VistaAst.arbol(programa.arbol()));
                String errorGuardado = guardarLlvmJuntoALaFuente(fuente, modulo);
                return new VistasCompiladas(fuente, modulo, arbol, programa, errorGuardado);
            }

            @Override protected void done() {
                try {
                    ultimaCompilacion = get();
                    llvm.setText(ultimaCompilacion.llvm());
                    llvm.setCaretPosition(0);
                    ast.setText(ultimaCompilacion.arbol());
                    ast.setCaretPosition(0);
                    mostrarSimbolos(ultimaCompilacion.programa());
                    exportar.setEnabled(true);
                    if (ejecutarDespues) {
                        ejecutarLlvm(ultimaCompilacion, datos);
                        return;
                    }
                    salida.setText("Compilación exitosa.\n");
                    if (ultimaCompilacion.errorGuardado() == null) {
                        if (fuente.destinoLlvm() != null) {
                            salida.append("LLVM guardado en " + fuente.destinoLlvm().getFileName() + ".\n");
                        }
                        vistas.setSelectedIndex(1);
                    } else {
                        salida.append(ultimaCompilacion.errorGuardado());
                    }
                } catch (InterruptedException excepcion) {
                    Thread.currentThread().interrupt();
                    salida.setText("Compilación interrumpida.");
                } catch (ExecutionException excepcion) {
                    Throwable causa = excepcion.getCause();
                    salida.setText(causa instanceof ExcepcionCompilacion ? causa.getMessage()
                            : "Error de compilación: " + causa.getMessage());
                }
                salida.setCaretPosition(0);
                habilitarAcciones(true);
            }
        }.execute();
    }

    private void ejecutarLlvm(VistasCompiladas compilacion, String datos) {
        salida.setText("Ejecutando…\n");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                return ejecucion.ejecutar(compilacion.llvm(), datos);
            }

            @Override protected void done() {
                try {
                    salida.setText(get());
                } catch (InterruptedException excepcion) {
                    Thread.currentThread().interrupt();
                    salida.setText("Ejecución interrumpida.");
                } catch (ExecutionException excepcion) {
                    salida.setText("Error de ejecución: " + excepcion.getCause().getMessage());
                } finally {
                    if (compilacion.errorGuardado() != null) {
                        salida.append("\n" + compilacion.errorGuardado());
                    }
                    salida.setCaretPosition(0);
                    habilitarAcciones(true);
                }
            }
        }.execute();
    }

    private void habilitarAcciones(boolean habilitadas) {
        compilar.setEnabled(habilitadas);
        ejecutar.setEnabled(habilitadas);
        abrir.setEnabled(habilitadas);
        recientes.setEnabled(habilitadas);
    }

    public static void main(String[] argumentos) {
        EventQueue.invokeLater(() -> {
            instalarNimbus();
            var ventana = new VentanaMicroC();
            if (argumentos.length == 1) ventana.cargar(Path.of(argumentos[0]));
            ventana.setVisible(true);
        });
    }

    static void instalarNimbus() {
        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException excepcion) {
            throw new IllegalStateException("No se pudo activar Nimbus", excepcion);
        }
    }
}
