package edu.unitec.microc.compiler;

import edu.unitec.microc.antlr.MicroCParser.*;
import static edu.unitec.microc.antlr.MicroCParser.*;
import org.antlr.v4.runtime.ParserRuleContext;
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
        for (ExternalDeclarationContext declaracion : programa.arbol().externalDeclaration()) {
            if (!(declaracion instanceof GlobalVariableContext)) {
                var simbolo = (SimboloFuncion) tabla.global().resolveLocal(edu.unitec.microc.antlr.MicroCParser.nombre(declaracion));
                if (!(declaracion instanceof FunctionDefinitionContext funcion)) {
                    if (!simbolo.definida() && declaradas.add(simbolo.nombre())
                            && !TablaSimbolos.esFuncionRuntime(simbolo.nombre())) {
                        String firma = "declare " + tipo(simbolo.tipo()) + " @" + nombre(simbolo.nombre())
                                + "(" + parametros(simbolo, false) + ")\n";
                        modulo.append(firma);
                    }
                } else {
                    modulo.append(new FuncionLlvm(tabla, cadenas, runtime, plegarConstantes).generar(funcion, simbolo));
                }
            } else {
                for (var identificador : ((GlobalVariableContext) declaracion).variableDeclaration().IDENTIFIER()) {
                    String variable = identificador.getText();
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

        String generar(FunctionDefinitionContext funcion, SimboloFuncion simbolo) {
            codigo.append("define ").append(tipo(simbolo.tipo())).append(" @").append(nombre(simbolo.nombre()))
                    .append("(").append(parametros(simbolo, true)).append(") {\nentrada:\n");
            var ambito = tabla.scopeOf(funcion.functionBody());
            var parametros = funcion.definitionParameters().scalarParameter();
            for (int indice = 0; indice < parametros.size(); indice++) {
                var parametro = ambito.resolveLocal(nombreParametro(parametros.get(indice)));
                String direccion = reservar(parametro);
                instruccion("store " + tipo(parametro.tipo()) + " %arg" + indice + ", ptr " + direccion);
            }
            for (VariableDeclarationContext declaracion : funcion.functionBody().variableDeclaration()) {
                for (var identificador : declaracion.IDENTIFIER()) reservar(ambito.resolveLocal(identificador.getText()));
            }
            int inicioCuerpo = codigo.length();
            retorno = simbolo.tipo();
            sentencias(funcion.functionBody().statement());
            if (!terminado) {
                if (simbolo.tipo() == TipoMicroC.VOID) instruccion("ret void");
                else if (simbolo.nombre().equals("main")) instruccion("ret " + tipo(simbolo.tipo()) + " 0");
                else instruccion("unreachable");
            }
            return codigo.insert(inicioCuerpo, reservas).append("}\n\n").toString();
        }

        private void sentencias(List<StatementContext> sentencias) {
            for (StatementContext sentencia : sentencias) {
                if (terminado) break;
                emitir(sentencia);
            }
        }

        private void emitir(StatementContext sentencia) {
            switch (sentencia) {
                case BlockStatementContext bloque -> sentencias(bloque.statement());
                case ExpressionStatementContext simple -> expresion(simple.expression());
                case ReturnStatementContext devolver -> {
                    if (devolver.expression() == null) cerrar("ret void");
                    else cerrar("ret " + tipo(retorno) + " " + expresion(devolver.expression()));
                }
                case IfStatementContext condicional -> condicional(condicional);
                case WhileStatementContext ciclo -> ciclo(ciclo.statement(), ciclo.expression(), false);
                case RepeatStatementContext ciclo -> ciclo(ciclo.statement(), ciclo.expression(), true);
                case BreakStatementContext salto -> saltar(ciclos.getFirst().salida());
                case ContinueStatementContext salto -> saltar(ciclos.getFirst().condicion());
                default -> throw new IllegalStateException("sentencia inesperada: " + sentencia.getText());
            }
        }

        private void condicional(IfStatementContext condicional) {
            String entonces = etiqueta("entonces");
            String fin = etiqueta("fin.si");
            String alternativa = condicional.statement(1) == null ? fin : etiqueta("sino");
            bifurcar(condicional.expression(), entonces, alternativa);
            abrir(entonces);
            emitir(condicional.statement(0));
            boolean sigueEntonces = !terminado;
            if (sigueEntonces) saltar(fin);
            if (condicional.statement(1) == null) {
                abrir(fin);
                return;
            }
            abrir(alternativa);
            emitir(condicional.statement(1));
            boolean sigueSino = !terminado;
            if (sigueSino) saltar(fin);
            if (sigueEntonces || sigueSino) abrir(fin);
        }

        private void ciclo(StatementContext cuerpo, ParserRuleContext condicion, boolean repetir) {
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

        private void bifurcar(ParserRuleContext condicion, String verdadera, String falsa) {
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

        private String expresion(ParserRuleContext expresion) {
            expresion = expresionReal(expresion);
            if (plegarConstantes && (esBinaria(expresion) || expresion instanceof UnaryFactorContext)) {
                Short constante = PlegadoConstantes.evaluar(expresion);
                if (constante != null) return constante.toString();
            }
            return switch (expresion) {
                case IntegerFactorContext entero -> Short.toString(PlegadoConstantes.entero(entero));
                case CharacterFactorContext caracter -> Integer.toString(caracter.getText().codePointAt(1));
                case StringFactorContext cadena -> cadena(cadena);
                case NameFactorContext variable -> {
                    Simbolo simbolo = tabla.bindingOf(variable);
                    yield temporal("load " + tipo(simbolo.tipo()) + ", ptr " + direccion(simbolo));
                }
                case ExpressionContext asignacion -> {
                    Simbolo simbolo = tabla.bindingOf(expresionReal(asignacion.izquierda));
                    String valor = expresion(asignacion.derecha);
                    instruccion("store " + tipo(simbolo.tipo()) + " " + valor + ", ptr " + direccion(simbolo));
                    yield valor;
                }
                case CallFactorContext llamada -> llamada(llamada);
                case UnaryFactorContext unaria -> {
                    String operando = expresion(unaria.factor());
                    yield operador(unaria).equals("+") ? operando : temporal("sub i16 0, " + operando);
                }
                case ParserRuleContext binaria when esBinaria(binaria) -> binaria(binaria);
                default -> throw new IllegalStateException("expresion inesperada: " + expresion.getText());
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

        private String llamada(CallFactorContext llamada) {
            var funcion = (SimboloFuncion) tabla.bindingOf(llamada);
            if (!funcion.definida() && TablaSimbolos.esFuncionRuntime(funcion.nombre())) {
                return llamadaRuntime(llamada);
            }
            var argumentos = new ArrayList<String>();
            for (int indice = 0; indice < argumentos(llamada).size(); indice++) {
                ParserRuleContext argumento = argumentos(llamada).get(indice);
                argumentos.add(tipo(tipoExpresion(argumento)) + " " + expresion(argumento));
            }
            String firma = funcion.variadica() ? " (" + parametros(funcion, false) + ")" : "";
            String instruccion = "call " + tipo(funcion.tipo()) + firma + " @" + nombre(funcion.nombre())
                    + "(" + String.join(", ", argumentos) + ")";
            if (funcion.tipo() != TipoMicroC.VOID) return temporal(instruccion);
            instruccion(instruccion);
            return "";
        }

        private String llamadaRuntime(CallFactorContext llamada) {
            runtime.add(llamada.IDENTIFIER().getText());
            String formato = expresion(argumentos(llamada).getFirst());
            if (llamada.IDENTIFIER().getText().equals("scanf")) {
                boolean caracter = expresionReal(argumentos(llamada).getFirst()).getText().equals("\"%c\"");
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
            if (argumentos(llamada).size() == 2) {
                ParserRuleContext argumento = argumentos(llamada).get(1);
                TipoMicroC tipoArgumento = tipoExpresion(argumento);
                String promocion = tipoArgumento == TipoMicroC.CHAR ? "zext" : "sext";
                argumentos += ", i32 " + temporal(promocion + " " + tipo(tipoArgumento) + " "
                        + expresion(argumento) + " to i32");
            }
            return temporal("trunc i32 " + temporal("call i32 (ptr, ...) @printf(" + argumentos + ")") + " to i16");
        }

        private TipoMicroC tipoExpresion(ParserRuleContext expresion) {
            return switch (expresionReal(expresion)) {
                case CharacterFactorContext caracter -> TipoMicroC.CHAR;
                case StringFactorContext cadena -> TipoMicroC.CHAR_POINTER;
                case NameFactorContext variable -> tabla.bindingOf(variable).tipo();
                case CallFactorContext llamada -> {
                    var funcion = (SimboloFuncion) tabla.bindingOf(llamada);
                    if (!funcion.definida() && funcion.nombre().equals("scanf")) {
                        yield expresionReal(argumentos(llamada).getFirst()).getText().equals("\"%c\"")
                                ? TipoMicroC.CHAR : TipoMicroC.INT;
                    }
                    if (!funcion.definida() && funcion.nombre().equals("printf")) yield TipoMicroC.INT;
                    yield funcion.tipo();
                }
                case ExpressionContext asignacion -> tabla.bindingOf(expresionReal(asignacion.izquierda)).tipo();
                default -> TipoMicroC.INT;
            };
        }

        private String cadena(StringFactorContext literal) {
            String texto = literal.getText();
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

        private String binaria(ParserRuleContext binaria) {
            String valorIzquierdo = expresion(izquierda(binaria));
            String valorDerecho = expresion(derecha(binaria));
            String operandos = "i16 " + valorIzquierdo + ", " + valorDerecho;
            return switch (operador(binaria)) {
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
                    String predicado = switch (operador(binaria)) {
                        case "==" -> "eq";
                        case "!=" -> "ne";
                        case "<" -> "slt";
                        case "<=" -> "sle";
                        case ">" -> "sgt";
                        case ">=" -> "sge";
                        default -> throw new IllegalArgumentException("operador desconocido: " + operador(binaria));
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
