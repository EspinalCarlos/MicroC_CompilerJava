package edu.unitec.microc.ui;

import edu.unitec.microc.compiler.CompiladorMicroC;
import edu.unitec.microc.compiler.GeneradorLlvm;
import edu.unitec.microc.diagnostics.ExcepcionCompilacion;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;

public final class VentanaMicroC extends JFrame {
    private final DefaultListModel<Path> archivosRecientes = new DefaultListModel<>();
    private final JList<Path> recientes = new JList<>(archivosRecientes);
    private final JTextArea editor = area(true);
    private final JTextArea entrada = area(true);
    private final JTextArea salida = area(false);
    private final JTextArea llvm = area(false);
    private final JTextArea ast = area(false);
    private final JTree arbol = new JTree(new DefaultMutableTreeNode("Programa"));
    private final JTabbedPane vistas = new JTabbedPane();
    private final JButton ejecutar = new JButton("▶ Ejecutar");
    private final JCheckBox plegar = new JCheckBox("Plegar constantes", true);
    private final JLabel archivo = new JLabel("Sin archivo");
    private final JMenuItem abrir = new JMenuItem("Abrir archivo…");
    private final JMenuItem exportar = new JMenuItem("Exportar LLVM…");
    private final Ejecucion ejecucion;
    private Path rutaFuente;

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
        ejecutar.addActionListener(evento -> ejecutarActionPerformed());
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
        vistas.addTab("AST en texto", new JScrollPane(ast));
        vistas.addTab("AST en árbol", new JScrollPane(arbol));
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
        var selector = new JFileChooser();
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

    private record VistasCompiladas(String llvm, DefaultMutableTreeNode arbol) {}

    private void ejecutarActionPerformed() {
        String fuente = editor.getText();
        String nombre = rutaFuente == null ? "editor.mc" : rutaFuente.toString();
        String datos = entrada.getText();
        boolean optimizar = plegar.isSelected();
        ejecutar.setEnabled(false);
        abrir.setEnabled(false);
        recientes.setEnabled(false);
        exportar.setEnabled(false);
        llvm.setText("");
        ast.setText("");
        arbol.setModel(new DefaultTreeModel(new DefaultMutableTreeNode("Programa")));
        vistas.setSelectedIndex(0);
        salida.setText("Compilando…\n");
        new SwingWorker<String, VistasCompiladas>() {
            @Override protected String doInBackground() throws Exception {
                var programa = new CompiladorMicroC().compile(fuente, nombre);
                String modulo = new GeneradorLlvm().generar(programa, optimizar);
                publish(new VistasCompiladas(modulo, VistaAst.arbol(programa.ast())));
                return ejecucion.ejecutar(modulo, datos);
            }

            @Override protected void process(List<VistasCompiladas> resultados) {
                if (isCancelled()) return;
                var resultado = resultados.getLast();
                llvm.setText(resultado.llvm());
                llvm.setCaretPosition(0);
                ast.setText(VistaAst.texto(resultado.arbol()));
                ast.setCaretPosition(0);
                arbol.setModel(new DefaultTreeModel(resultado.arbol()));
                exportar.setEnabled(true);
            }

            @Override protected void done() {
                try {
                    salida.setText(get());
                } catch (InterruptedException excepcion) {
                    Thread.currentThread().interrupt();
                    salida.setText("Ejecución interrumpida.");
                } catch (ExecutionException excepcion) {
                    Throwable causa = excepcion.getCause();
                    salida.setText(causa instanceof ExcepcionCompilacion ? causa.getMessage()
                            : "Error de ejecución: " + causa.getMessage());
                } finally {
                    salida.setCaretPosition(0);
                    ejecutar.setEnabled(true);
                    abrir.setEnabled(true);
                    recientes.setEnabled(true);
                }
            }
        }.execute();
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
