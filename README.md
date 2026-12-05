# Compilador Micro-C

Base del proyecto de Compiladores II para implementar Micro-C con Java 21, Maven y ANTLR 4.

## Estado actual

Los pasos de infraestructura, análisis léxico, parser y AST están completos:

- proyecto Maven importable en IntelliJ IDEA;
- generación de fuentes ANTLR configurada;
- interfaz de línea de comandos;
- posiciones y rangos de código fuente;
- diagnósticos léxicos, sintácticos, semánticos y de entrada/salida;
- detención en el primer error;
- tipos base de Micro-C;
- lexer de Micro-C implementado con ANTLR;
- validación de identificadores, enteros, caracteres, strings y comentarios;
- parser de declaraciones, funciones, statements y expresiones de Micro-C;
- AST con posiciones de fuente para las siguientes fases;
- pruebas automatizadas con JUnit 5.

La tabla de símbolos ya registra declaraciones y resuelve referencias con ámbitos enlazados.
El análisis semántico revisa los tipos, las llamadas, los retornos, la definición de `main`, el contexto de los saltos y el rango decimal con signo. También valida los formatos de `printf` y `scanf`.
La extensión del lenguaje, la generación de LLVM y la optimización siguen pendientes.
Las decisiones y los chequeos de esta etapa están en [docs/tabla-simbolos.md](docs/tabla-simbolos.md).

La comparación con el material de clase está en [docs/revision-clase.md](docs/revision-clase.md).

## Abrir en IntelliJ IDEA

1. Abrir la carpeta del repositorio.
2. Seleccionar `pom.xml` cuando IntelliJ pregunte si debe importarlo como proyecto Maven.
3. Usar un JDK 21 o posterior. El proyecto compila con compatibilidad de Java 21.
4. Esperar a que Maven descargue ANTLR y JUnit.
5. Ejecutar la tarea Maven `test`.

## Comandos

```text
mvn clean test
mvn exec:java -Dexec.args="ruta/al/programa.mc"
```

El formato de los errores es:

```text
archivo.mc:linea:columna: error[categoria]: descripcion
```

## Convenciones

- El código de producción está en `src/main/java`.
- La gramática está en `src/main/antlr4`.
- Las pruebas están en `src/test/java`.
- Las fuentes generadas por ANTLR se escriben en `target/generated-sources/antlr4` y no se versionan.
- Las columnas que recibe ANTLR son de base cero; los mensajes del compilador las convierten a base uno.

