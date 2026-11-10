package edu.unitec.microc.diagnostics;

import java.util.Objects;

public record SourceSpan(String sourceName, SourcePosition start, SourcePosition end) {
    public SourceSpan {
        sourceName = Objects.requireNonNull(sourceName, "sourceName");
        start = Objects.requireNonNull(start, "start");
        end = Objects.requireNonNull(end, "end");
        if (end.offset() < start.offset()) {
            throw new IllegalArgumentException("El final del rango no puede preceder al inicio.");
        }
    }

    public static SourceSpan point(String sourceName, SourcePosition position) {
        return new SourceSpan(sourceName, position, position);
    }
}

