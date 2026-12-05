package edu.unitec.microc.compiler;

import edu.unitec.microc.ast.ArbolSintactico.*;
import edu.unitec.microc.symbols.SimboloFuncion;
import edu.unitec.microc.symbols.Simbolo;
import edu.unitec.microc.symbols.TablaSimbolos;
import edu.unitec.microc.types.TipoMicroC;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.HashSet;

public final class GeneradorLlvm {
    public String generar(ResultadoCompilacion programa) {
        var modulo = new StringBuilder();
        var cadenas = new StringBuilder();
        var declaradas = new HashSet<String>();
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
                    modulo.append(new FuncionLlvm(tabla, cadenas).generar(funcion, simbolo));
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
        private final StringBuilder cadenas;
        private final TablaSimbolos tabla;
        private final IdentityHashMap<Simbolo, String> locales = new IdentityHashMap<>();
        private int temporales;

        FuncionLlvm(TablaSimbolos tabla, StringBuilder cadenas) {
            this.tabla = tabla;
            this.cadenas = cadenas;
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
            boolean retorno = false;
            for (Sentencia sentencia : funcion.cuerpo().sentencias()) {
                if (sentencia instanceof Retorno devolver) {
                    if (devolver.valor() == null) instruccion("ret void");
                    else instruccion("ret " + tipo(simbolo.tipo()) + " " + expresion(devolver.valor()));
                    retorno = true;
                    break;
                }
                if (sentencia instanceof SentenciaExpresion simple) expresion(simple.expresion());
                else throw new UnsupportedOperationException("la emision de control de flujo esta pendiente");
            }
            if (!retorno) {
                if (simbolo.tipo() == TipoMicroC.VOID) instruccion("ret void");
                else if (funcion.nombre().equals("main")) instruccion("ret " + tipo(simbolo.tipo()) + " 0");
                else instruccion("unreachable");
            }
            return codigo.append("}\n\n").toString();
        }

        private String expresion(Expresion expresion) {
            return switch (expresion) {
                case LiteralEntero entero -> {
                    String texto = entero.texto();
                    boolean hexadecimal = texto.startsWith("0x") || texto.startsWith("0X");
                    yield Short.toString((short) Integer.parseInt(hexadecimal ? texto.substring(2) : texto,
                            hexadecimal ? 16 : 10));
                }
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
                throw new UnsupportedOperationException("la biblioteca de " + funcion.nombre() + " queda para la etapa de entrada y salida");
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

        private TipoMicroC tipoExpresion(Expresion expresion) {
            return switch (expresion) {
                case LiteralCaracter caracter -> TipoMicroC.CHAR;
                case LiteralCadena cadena -> TipoMicroC.CHAR_POINTER;
                case Nombre variable -> tabla.bindingOf(variable).tipo();
                case Llamada llamada -> tabla.bindingOf(llamada).tipo();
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
