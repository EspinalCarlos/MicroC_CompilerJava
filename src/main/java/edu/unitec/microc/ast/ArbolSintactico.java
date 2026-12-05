package edu.unitec.microc.ast;

import edu.unitec.microc.diagnostics.RangoFuente;

import java.util.List;

public final class ArbolSintactico {
    private ArbolSintactico() {
    }

    public interface Nodo {
        RangoFuente rango();
    }

    public record Programa(List<Declaracion> declaraciones, RangoFuente rango) implements Nodo {
        public Programa { declaraciones = List.copyOf(declaraciones); }
    }

    public sealed interface Declaracion extends Nodo permits Variables, Funcion {}

    public record Variables(String tipo, List<String> nombres, RangoFuente rango) implements Declaracion {
        public Variables { nombres = List.copyOf(nombres); }
    }

    public record Parametro(String tipo, String nombre, RangoFuente rango) implements Nodo {}

    public record Funcion(String tipoRetorno, String nombre, List<Parametro> parametros,
                           boolean variadica, Cuerpo cuerpo, RangoFuente rango) implements Declaracion {
        public Funcion { parametros = List.copyOf(parametros); }
        public boolean isDefinition() { return cuerpo != null; }
    }

    public record Cuerpo(List<Variables> declaraciones, List<Sentencia> sentencias,
                       RangoFuente rango) implements Nodo {
        public Cuerpo {
            declaraciones = List.copyOf(declaraciones);
            sentencias = List.copyOf(sentencias);
        }
    }

    public sealed interface Sentencia extends Nodo
            permits SentenciaExpresion, Retorno, Mientras, RepetirHasta, Condicional, Bloque, Interrupcion, Continuacion {}

    public record SentenciaExpresion(Expresion expresion, RangoFuente rango) implements Sentencia {}
    public record Retorno(Expresion valor, RangoFuente rango) implements Sentencia {}
    public record Mientras(Expresion condicion, Sentencia cuerpo, RangoFuente rango) implements Sentencia {}
    public record RepetirHasta(Sentencia cuerpo, Expresion condicion, RangoFuente rango) implements Sentencia {}
    public record Condicional(Expresion condicion, Sentencia ramaEntonces, Sentencia ramaSino,
                     RangoFuente rango) implements Sentencia {}
    public record Bloque(List<Sentencia> sentencias, RangoFuente rango) implements Sentencia {
        public Bloque { sentencias = List.copyOf(sentencias); }
    }
    public record Interrupcion(RangoFuente rango) implements Sentencia {}
    public record Continuacion(RangoFuente rango) implements Sentencia {}

    public sealed interface Expresion extends Nodo
            permits Nombre, LiteralEntero, LiteralCaracter, LiteralCadena, Unaria, Binaria, Asignacion, Llamada {}

    public record Nombre(String valor, RangoFuente rango) implements Expresion {}
    public record LiteralEntero(String texto, RangoFuente rango) implements Expresion {}
    public record LiteralCaracter(String texto, RangoFuente rango) implements Expresion {}
    public record LiteralCadena(String texto, RangoFuente rango) implements Expresion {}
    public record Unaria(String operador, Expresion operando, RangoFuente rango) implements Expresion {}
    public record Binaria(String operador, Expresion izquierda, Expresion derecha,
                         RangoFuente rango) implements Expresion {}
    public record Asignacion(Expresion destino, Expresion valor, RangoFuente rango) implements Expresion {}
    public record Llamada(String nombre, List<Expresion> argumentos, RangoFuente rango) implements Expresion {
        public Llamada { argumentos = List.copyOf(argumentos); }
    }
}
