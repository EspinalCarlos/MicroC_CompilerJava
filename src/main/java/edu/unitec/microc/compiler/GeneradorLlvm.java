package edu.unitec.microc.compiler;

import edu.unitec.microc.ast.ArbolSintactico.*;
import edu.unitec.microc.symbols.SimboloFuncion;
import edu.unitec.microc.symbols.Simbolo;
import edu.unitec.microc.symbols.TablaSimbolos;
import edu.unitec.microc.types.TipoMicroC;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.ArrayDeque;
import java.util.List;

public final class GeneradorLlvm {
    public String generar(ResultadoCompilacion programa) {
        return generar(programa, true);
    }

    public String generar(ResultadoCompilacion programa, boolean plegarConstantes) {
        var modulo = new StringBuilder();
        var cadenas = new StringBuilder();
        var declaradas = new HashSet<String>();
        var runtime = new HashSet<String>();
        var tabla = programa.simbolos();
        for (Declaracion declaracion : programa.ast().declaraciones()) {
            if (declaracion instanceof Funcion funcion) {
                var simbolo = (SimboloFuncion) tabla.global().resolveLocal(funcion.nombre());
                if (!funcion.isDefinition()) {
                    if (!simbolo.definida() && declaradas.add(funcion.nombre())
                            && !TablaSimbolos.esFuncionRuntime(funcion.nombre())) {
                        String firma = "declare " + tipo(simbolo.tipo()) + " @" + nombre(funcion.nombre())
                                + "(" + parametros(simbolo, false) + ")\n";
                        modulo.append(firma);
                    }
                } else {
                    modulo.append(new FuncionLlvm(tabla, cadenas, runtime, plegarConstantes).generar(funcion, simbolo));
                }
            } else {
                for (String variable : ((Variables) declaracion).nombres()) {
                    var simbolo = tabla.global().resolveLocal(variable);
                    modulo.append('@').append(nombre(variable)).append(" = global ")
                            .append(tipo(simbolo.tipo())).append(" 0\n");
                }
            }
        }
        emitirEntrada(modulo, (SimboloFuncion) tabla.global().resolveLocal("main"));
        if (runtime.contains("printf")) modulo.append("declare i32 @printf(ptr, ...)\n");
        if (runtime.contains("scanf")) modulo.append("declare i32 @scanf(ptr, ...)\n");
        return cadenas.append(modulo).toString();
    }

    private static void emitirEntrada(StringBuilder modulo, SimboloFuncion principal) {
        modulo.append("define i32 @main() {\nentrada:\n");
        if (principal.tipo() == TipoMicroC.VOID) {
            modulo.append("  call void @microc.main()\n  ret i32 0\n");
        } else {
            modulo.append("  %resultado = call ").append(tipo(principal.tipo())).append(" @microc.main()\n")
                    .append("  %salida = sext ").append(tipo(principal.tipo())).append(" %resultado to i32\n")
                    .append("  ret i32 %salida\n");
        }
        modulo.append("}\n");
    }

    private static String nombre(String nombre) {
        return "microc." + nombre;
    }

    private static String tipo(TipoMicroC tipo) {
        return switch (tipo) {
            case INT -> "i16";
            case CHAR -> "i8";
            case CHAR_POINTER -> "ptr";
            case VOID -> "void";
        };
    }

    private static String parametros(SimboloFuncion simbolo, boolean conNombres) {
        var parametros = new ArrayList<String>();
        for (int indice = 0; indice < simbolo.tiposParametros().size(); indice++) {
            parametros.add(tipo(simbolo.tiposParametros().get(indice)) + (conNombres ? " %arg" + indice : ""));
        }
        if (simbolo.variadica()) parametros.add("...");
        return String.join(", ", parametros);
    }

    private static final class FuncionLlvm {
        private final StringBuilder codigo = new StringBuilder();
        private final StringBuilder reservas = new StringBuilder();
        private final StringBuilder cadenas;
        private final TablaSimbolos tabla;
        private final java.util.Set<String> runtime;
        private final boolean plegarConstantes;
        private final IdentityHashMap<Simbolo, String> locales = new IdentityHashMap<>();
        private final ArrayDeque<DestinosCiclo> ciclos = new ArrayDeque<>();
        private int temporales;
        private int etiquetas;
        private boolean terminado;
        private TipoMicroC retorno;

        private record DestinosCiclo(String condicion, String salida) {}

        FuncionLlvm(TablaSimbolos tabla, StringBuilder cadenas, java.util.Set<String> runtime, boolean plegarConstantes) {
            this.tabla = tabla;
            this.cadenas = cadenas;
            this.plegarConstantes = plegarConstantes;
            this.runtime = runtime;
        }

        String generar(Funcion funcion, SimboloFuncion simbolo) {
            codigo.append("define ").append(tipo(simbolo.tipo())).append(" @").append(nombre(funcion.nombre()))
                    .append("(").append(parametros(simbolo, true)).append(") {\nentrada:\n");
            var ambito = tabla.scopeOf(funcion.cuerpo());
            for (int indice = 0; indice < funcion.parametros().size(); indice++) {
                var parametro = ambito.resolveLocal(funcion.parametros().get(indice).nombre());
                String direccion = reservar(parametro);
                instruccion("store " + tipo(parametro.tipo()) + " %arg" + indice + ", ptr " + direccion);
            }
            for (Variables declaracion : funcion.cuerpo().declaraciones()) {
                for (String variable : declaracion.nombres()) reservar(ambito.resolveLocal(variable));
            }
            int inicioCuerpo = codigo.length();
            retorno = simbolo.tipo();
            sentencias(funcion.cuerpo().sentencias());
            if (!terminado) {
                if (simbolo.tipo() == TipoMicroC.VOID) instruccion("ret void");
                else if (funcion.nombre().equals("main")) instruccion("ret " + tipo(simbolo.tipo()) + " 0");
                else instruccion("unreachable");
            }
            return codigo.insert(inicioCuerpo, reservas).append("}\n\n").toString();
        }

        private void sentencias(List<Sentencia> sentencias) {
            for (Sentencia sentencia : sentencias) {
                if (terminado) break;
                emitir(sentencia);
            }
        }

        private void emitir(Sentencia sentencia) {
            switch (sentencia) {
                case Bloque bloque -> sentencias(bloque.sentencias());
                case SentenciaExpresion simple -> expresion(simple.expresion());
                case Retorno devolver -> {
                    if (devolver.valor() == null) cerrar("ret void");
                    else cerrar("ret " + tipo(retorno) + " " + expresion(devolver.valor()));
                }
                case Condicional condicional -> condicional(condicional);
                case Mientras ciclo -> ciclo(ciclo.cuerpo(), ciclo.condicion(), false);
                case RepetirHasta ciclo -> ciclo(ciclo.cuerpo(), ciclo.condicion(), true);
                case Interrupcion salto -> saltar(ciclos.getFirst().salida());
                case Continuacion salto -> saltar(ciclos.getFirst().condicion());
            }
        }

        private void condicional(Condicional condicional) {
            String entonces = etiqueta("entonces");
            String fin = etiqueta("fin.si");
            String alternativa = condicional.ramaSino() == null ? fin : etiqueta("sino");
            bifurcar(condicional.condicion(), entonces, alternativa);
            abrir(entonces);
            emitir(condicional.ramaEntonces());
            boolean sigueEntonces = !terminado;
            if (sigueEntonces) saltar(fin);
            if (condicional.ramaSino() == null) {
                abrir(fin);
                return;
            }
            abrir(alternativa);
            emitir(condicional.ramaSino());
            boolean sigueSino = !terminado;
            if (sigueSino) saltar(fin);
            if (sigueEntonces || sigueSino) abrir(fin);
        }

        private void ciclo(Sentencia cuerpo, Expresion condicion, boolean repetir) {
            String prueba = etiqueta("prueba");
            String inicio = etiqueta("cuerpo");
            String salida = etiqueta("fin.ciclo");
            saltar(repetir ? inicio : prueba);
            abrir(prueba);
            bifurcar(condicion, repetir ? salida : inicio, repetir ? inicio : salida);
            abrir(inicio);
            ciclos.push(new DestinosCiclo(prueba, salida));
            emitir(cuerpo);
            ciclos.pop();
            if (!terminado) saltar(prueba);
            abrir(salida);
        }

        private void bifurcar(Expresion condicion, String verdadera, String falsa) {
            TipoMicroC tipoCondicion = tipoExpresion(condicion);
            String valor = expresion(condicion);
            String cero = tipoCondicion == TipoMicroC.CHAR_POINTER ? "null" : "0";
            String prueba = temporal("icmp ne " + tipo(tipoCondicion) + " " + valor + ", " + cero);
            cerrar("br i1 " + prueba + ", label %" + verdadera + ", label %" + falsa);
        }

        private String etiqueta(String prefijo) {
            return prefijo + "." + etiquetas++;
        }

        private void abrir(String etiqueta) {
            codigo.append(etiqueta).append(":\n");
            terminado = false;
        }

        private void saltar(String destino) {
            cerrar("br label %" + destino);
        }

        private void cerrar(String instruccion) {
            instruccion(instruccion);
            terminado = true;
        }

        private String expresion(Expresion expresion) {
            if (plegarConstantes && (expresion instanceof Binaria || expresion instanceof Unaria)) {
                Short constante = PlegadoConstantes.evaluar(expresion);
                if (constante != null) return constante.toString();
            }
            return switch (expresion) {
                case LiteralEntero entero -> Short.toString(PlegadoConstantes.entero(entero));
                case LiteralCaracter caracter -> Integer.toString(caracter.texto().codePointAt(1));
                case LiteralCadena cadena -> cadena(cadena);
                case Nombre variable -> {
                    Simbolo simbolo = tabla.bindingOf(variable);
                    yield temporal("load " + tipo(simbolo.tipo()) + ", ptr " + direccion(simbolo));
                }
                case Asignacion asignacion -> {
                    Simbolo simbolo = tabla.bindingOf(asignacion.destino());
                    String valor = expresion(asignacion.valor());
                    instruccion("store " + tipo(simbolo.tipo()) + " " + valor + ", ptr " + direccion(simbolo));
                    yield valor;
                }
                case Llamada llamada -> llamada(llamada);
                case Unaria unaria -> {
                    String operando = expresion(unaria.operando());
                    yield unaria.operador().equals("+") ? operando : temporal("sub i16 0, " + operando);
                }
                case Binaria binaria -> binaria(binaria);
            };
        }

        private String reservar(Simbolo simbolo) {
            String direccion = temporal("alloca " + tipo(simbolo.tipo()));
            locales.put(simbolo, direccion);
            return direccion;
        }

        private String direccion(Simbolo simbolo) {
            return locales.getOrDefault(simbolo, "@" + nombre(simbolo.nombre()));
        }

        private String llamada(Llamada llamada) {
            var funcion = (SimboloFuncion) tabla.bindingOf(llamada);
            if (!funcion.definida() && TablaSimbolos.esFuncionRuntime(funcion.nombre())) {
                return llamadaRuntime(llamada);
            }
            var argumentos = new ArrayList<String>();
            for (int indice = 0; indice < llamada.argumentos().size(); indice++) {
                Expresion argumento = llamada.argumentos().get(indice);
                argumentos.add(tipo(tipoExpresion(argumento)) + " " + expresion(argumento));
            }
            String firma = funcion.variadica() ? " (" + parametros(funcion, false) + ")" : "";
            String instruccion = "call " + tipo(funcion.tipo()) + firma + " @" + nombre(funcion.nombre())
                    + "(" + String.join(", ", argumentos) + ")";
            if (funcion.tipo() != TipoMicroC.VOID) return temporal(instruccion);
            instruccion(instruccion);
            return "";
        }

        private String llamadaRuntime(Llamada llamada) {
            runtime.add(llamada.nombre());
            String formato = expresion(llamada.argumentos().getFirst());
            if (llamada.nombre().equals("scanf")) {
                boolean caracter = ((LiteralCadena) llamada.argumentos().getFirst()).texto().equals("\"%c\"");
                // %d de C recibe un puntero a i32; luego se reduce al int de Micro-C
                String tipoLectura = caracter ? "i8" : "i32";
                String direccion = "%lectura" + temporales++;
                reservas.append("  ").append(direccion).append(" = alloca ").append(tipoLectura).append('\n');
                instruccion("store " + tipoLectura + " 0, ptr " + direccion);
                instruccion("call i32 (ptr, ...) @scanf(ptr " + formato + ", ptr " + direccion + ")");
                String valor = temporal("load " + tipoLectura + ", ptr " + direccion);
                return caracter ? valor : temporal("trunc i32 " + valor + " to i16");
            }
            String argumentos = "ptr " + formato;
            if (llamada.argumentos().size() == 2) {
                Expresion argumento = llamada.argumentos().get(1);
                TipoMicroC tipoArgumento = tipoExpresion(argumento);
                String promocion = tipoArgumento == TipoMicroC.CHAR ? "zext" : "sext";
                argumentos += ", i32 " + temporal(promocion + " " + tipo(tipoArgumento) + " "
                        + expresion(argumento) + " to i32");
            }
            return temporal("trunc i32 " + temporal("call i32 (ptr, ...) @printf(" + argumentos + ")") + " to i16");
        }

        private TipoMicroC tipoExpresion(Expresion expresion) {
            return switch (expresion) {
                case LiteralCaracter caracter -> TipoMicroC.CHAR;
                case LiteralCadena cadena -> TipoMicroC.CHAR_POINTER;
                case Nombre variable -> tabla.bindingOf(variable).tipo();
                case Llamada llamada -> {
                    var funcion = (SimboloFuncion) tabla.bindingOf(llamada);
                    if (!funcion.definida() && funcion.nombre().equals("scanf")) {
                        yield ((LiteralCadena) llamada.argumentos().getFirst()).texto().equals("\"%c\"")
                                ? TipoMicroC.CHAR : TipoMicroC.INT;
                    }
                    if (!funcion.definida() && funcion.nombre().equals("printf")) yield TipoMicroC.INT;
                    yield funcion.tipo();
                }
                case Asignacion asignacion -> tabla.bindingOf(asignacion.destino()).tipo();
                default -> TipoMicroC.INT;
            };
        }

        private String cadena(LiteralCadena literal) {
            String texto = literal.texto();
            var contenido = new StringBuilder();
            for (int indice = 1; indice < texto.length() - 1; indice++) {
                char letra = texto.charAt(indice);
                if (letra == '\\') {
                    letra = texto.charAt(++indice);
                    if (letra == 'n') letra = '\n';
                }
                contenido.append(letra);
            }
            byte[] bytes = contenido.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            String direccion = "@.cadena." + cadenas.length();
            cadenas.append(direccion).append(" = private unnamed_addr constant [")
                    .append(bytes.length + 1).append(" x i8] c\"");
            for (byte valor : bytes) cadenas.append("\\%02X".formatted(valor & 0xff));
            cadenas.append("\\00\"\n");
            return direccion;
        }

        private String binaria(Binaria binaria) {
            String valorIzquierdo = expresion(binaria.izquierda());
            String valorDerecho = expresion(binaria.derecha());
            String operandos = "i16 " + valorIzquierdo + ", " + valorDerecho;
            return switch (binaria.operador()) {
                case "+" -> temporal("add " + operandos);
                case "-" -> temporal("sub " + operandos);
                case "*" -> temporal("mul " + operandos);
                case "/" -> {
                    // se divide en 32 bits para que -32768 / -1 pueda truncarse a 16 bits
                    String izquierda = temporal("sext i16 " + valorIzquierdo + " to i32");
                    String derecha = temporal("sext i16 " + valorDerecho + " to i32");
                    yield temporal("trunc i32 " + temporal("sdiv i32 " + izquierda + ", " + derecha) + " to i16");
                }
                default -> {
                    String predicado = switch (binaria.operador()) {
                        case "==" -> "eq";
                        case "!=" -> "ne";
                        case "<" -> "slt";
                        case "<=" -> "sle";
                        case ">" -> "sgt";
                        case ">=" -> "sge";
                        default -> throw new IllegalArgumentException("operador desconocido: " + binaria.operador());
                    };
                    yield temporal("zext i1 " + temporal("icmp " + predicado + " " + operandos) + " to i16");
                }
            };
        }

        private void instruccion(String instruccion) {
            codigo.append("  ").append(instruccion).append('\n');
        }

        private String temporal(String instruccion) {
            String nombre = "%t" + temporales++;
            instruccion(nombre + " = " + instruccion);
            return nombre;
        }
    }
}
