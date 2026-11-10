package edu.unitec.microc.diagnostics;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

import java.util.Objects;

public final class EscuchaErrores extends BaseErrorListener {
    private final String nombreFuente;
    private final ClaseDiagnostico clase;

    public EscuchaErrores(String nombreFuente, ClaseDiagnostico clase) {
        this.nombreFuente = Objects.requireNonNull(nombreFuente, "sourceName");
        this.clase = Objects.requireNonNull(clase, "kind");
    }

    @Override
    public void syntaxError(
            Recognizer<?, ?> reconocedor,
            Object simboloOfensivo,
            int linea,
            int posicionEnLinea,
            String mensaje,
            RecognitionException excepcion) {
        int desplazamiento = simboloOfensivo instanceof Token token
                ? Math.max(0, token.getStartIndex()) : Math.max(0, reconocedor.getInputStream().index());
        PosicionFuente posicion = new PosicionFuente(linea, posicionEnLinea + 1, desplazamiento);
        Diagnostico diagnostico = new Diagnostico(
                clase,
                RangoFuente.point(nombreFuente, posicion),
                mensaje);
        throw new ExcepcionCompilacion(diagnostico);
    }
}

