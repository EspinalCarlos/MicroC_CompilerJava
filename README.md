# Compilador Micro-C

Proyecto de Compiladores II de UNITEC. Compila programas Micro-C a **LLVM IR** y permite ejecutarlos con el intérprete `lli` de LLVM. Incluye una interfaz gráfica en Java Swing y una interfaz de línea de comandos para generar archivos `.ll`.

## Requisitos

| Herramienta | Para qué se usa |
| --- | --- |
| JDK 21 o posterior | Compilar y ejecutar la aplicación Java. |
| Apache Maven | Resolver dependencias, generar las clases de ANTLR, compilar y correr las pruebas. |
| LLVM con `lli` | Ejecutar los programas Micro-C generados. La compilación a `.ll` y las vistas del compilador funcionan con Java y Maven. |

Verifica la instalación desde una terminal:

```text
java -version
mvn -v
lli --version
```

`mvn -v` debe mostrar que Maven está usando un JDK 21 o posterior. Para usar **Ejecutar**, agrega el directorio que contiene `lli` al `PATH` o indica la ruta del ejecutable con `MICROC_LLI`. Por ejemplo, en PowerShell, ajusta la ruta a tu instalación y arranca la aplicación desde esa misma terminal:

```powershell
$env:MICROC_LLI = "C:\ruta\a\LLVM\bin\lli.exe"
```

El ejecutable de LLVM se instala por separado. En Windows, una distribución que lo incluye es [LLVM Tools de MSYS2 UCRT64](https://packages.msys2.org/packages/mingw-w64-ucrt-x86_64-llvm-tools).

## Arranque rápido

```text
git clone https://github.com/EspinalCarlos/ProyectoFinal_Compiladores2.git
cd ProyectoFinal_Compiladores2
mvn compile exec:java@swing
```

1. En **Archivo → Abrir archivo**, selecciona [`ejemplos-validos/entrada-entero.mc`](ejemplos-validos/entrada-entero.mc).
2. Presiona **Compilar**. La aplicación genera `entrada-entero.ll` junto al fuente y actualiza las pestañas **LLVM**, **Árbol ANTLR** y **Tabla de símbolos**.
3. Escribe `7` en **Entrada estándar** y presiona **Ejecutar**. En **Output** aparece:

   ```text
   El doble es 14
   Código de salida: 0
   ```

**Compilar** trabaja con el contenido actual del editor y actualiza el `.ll` de un archivo abierto cuando la compilación es exitosa. Ante un error de compilación, **Output** muestra el diagnóstico y se conserva el último `.ll` guardado. Para guardar el LLVM generado a partir de código pegado en el editor, usa **Archivo → Exportar LLVM**.

**Ejecutar** reutiliza el LLVM de la última compilación o recompila si cambió el código o el archivo. Luego envía la entrada estándar a `lli` y recoge la salida del programa.

### Desde IntelliJ IDEA

1. Abre la raíz del repositorio e importa [`pom.xml`](pom.xml) como proyecto Maven.
2. Selecciona JDK 21 o superior como SDK del proyecto y deja que Maven sincronice las dependencias.
3. Ejecuta el método `main` de [`VentanaMicroC.java`](src/main/java/edu/unitec/microc/ui/VentanaMicroC.java) con **Run**. Usa la raíz del repositorio como directorio de trabajo.
4. Si usas una ruta de LLVM fuera del `PATH`, agrega `MICROC_LLI` en **Run → Edit Configurations → Environment variables**.

El plugin **ANTLR v4** del IDE es opcional para trabajar con la gramática. Maven genera el lexer, el parser y sus clases auxiliares durante la compilación. Si IntelliJ marca `MicroCLexer` o `MicroCParser` como clases sin resolver, ejecuta `mvn compile` y recarga el proyecto Maven.

### Desde la terminal

La interfaz de terminal recibe la ruta del fuente y, opcionalmente, la ruta de salida. Con un solo argumento, guarda el `.ll` en la misma carpeta del `.mc`.

```sh
mvn compile exec:java "-Dexec.args=ejemplos-validos/entrada-entero.mc target/entrada-entero.ll"
lli target/entrada-entero.ll
```

Después de iniciar `lli`, escribe `7` y presiona **Enter**. El programa imprime `El doble es 14`. Si configuraste `MICROC_LLI` en PowerShell y `lli` está fuera del `PATH`, ejecuta `& $env:MICROC_LLI target/entrada-entero.ll`.

## Cómo funciona el compilador

1. **Análisis léxico y sintáctico.** El lexer de ANTLR reconoce los tokens. El parser aplica las reglas de [`MicroC.g4`](src/main/antlr4/edu/unitec/microc/antlr/MicroC.g4) y genera el árbol de análisis sintáctico. Las siguientes etapas recorren ese mismo árbol.
2. **Tabla de símbolos.** Registra variables, parámetros y funciones por ámbito. Vincula cada uso de un nombre con su declaración y guarda las firmas de las funciones para validar sus llamadas.
3. **Análisis semántico.** Revisa declaraciones previas, nombres duplicados, tipos, asignaciones, argumentos, retornos y el uso de `break` y `continue`. El programa debe definir `main` sin parámetros. Los diagnósticos de código fuente muestran el primer error detectado, con línea, columna y descripción.
4. **Plegado y generación de LLVM IR.** El generador emite instrucciones LLVM a partir del árbol validado. El plegado de constantes siempre está activo. Por ejemplo, `2 + 3 * 4` se calcula durante la compilación y aparece como `14` en el `.ll`. El tipo `int` de Micro-C se representa como `i16` y `char` como `i8`.
5. **Ejecución.** `lli` carga el LLVM IR y ejecuta el programa en memoria. Las llamadas a `scanf` y `printf` del código generado se resuelven con la biblioteca de C. Desde Swing, la aplicación redirige la entrada y captura la salida y el código de salida.

### Lenguaje y entrada/salida

El lenguaje implementa variables globales y locales, funciones y prototipos, recursión, asignaciones, operaciones aritméticas y relacionales, bloques, `if`/`else`, `while`, `return`, `break` y `continue`. Su extensión es **`repeat-until`**, que ejecuta el cuerpo antes de evaluar la condición y termina cuando esta se cumple. Los arreglos, los `structs` y el ciclo `for` quedan fuera del subconjunto implementado.

- `scanf("%d")` devuelve un entero y `scanf("%c")` devuelve un carácter. Cada llamada avanza en la misma entrada estándar. Dos llamadas a `scanf("%d")` pueden leer `7 5` desde el mismo cuadro de entrada.
- `printf` admite una cadena constante y, si contiene una conversión `%d` o `%c`, un argumento del tipo correspondiente. Usa `%%` para imprimir un signo de porcentaje.

## Ejemplos y pruebas

| Ejemplo | Qué permite comprobar | Entrada | Salida esperada |
| --- | --- | --- | --- |
| [`entrada-entero.mc`](ejemplos-validos/entrada-entero.mc) | Lectura de un entero y llamada a una función | `7` | `El doble es 14` |
| [`entrada-caracter.mc`](ejemplos-validos/entrada-caracter.mc) | Lectura e impresión de un carácter | `Z` | `Letra: Z` |
| [`plegado-constantes.mc`](ejemplos-validos/plegado-constantes.mc) | Evaluación de una expresión constante al compilar | N/A | `Resultado: 14` |
| [`repeat-until.mc`](ejemplos-validos/repeat-until.mc) | Ciclo con condición al final | N/A | `Suma del 1 al 5: 15` |
| [`recursion.mc`](ejemplos-validos/recursion.mc) | Llamada recursiva | N/A | `Factorial de 5: 120` |

La carpeta [`ejemplos-errores/`](ejemplos-errores/) contiene casos léxicos, sintácticos y semánticos. Por ejemplo, [`semantico-no-declarado.mc`](ejemplos-errores/semantico-no-declarado.mc) usa la variable `total` sin declararla y produce un diagnóstico al compilar.

Para regenerar el código de ANTLR y ejecutar la suite de JUnit desde cero:

```sh
mvn clean test
```

Las pruebas cubren el lexer, el compilador, la semántica, la tabla de símbolos, la generación de LLVM y las interfaces. Las pruebas de Swing requieren un entorno gráfico. La prueba de ejecución real también necesita `lli` disponible o configurado.

## Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| [`src/main/antlr4/`](src/main/antlr4/) | Gramática de Micro-C y validaciones léxicas. |
| [`compiler/`](src/main/java/edu/unitec/microc/compiler/) | Coordinación del análisis, chequeos semánticos, plegado y generación de LLVM. |
| [`symbols/`](src/main/java/edu/unitec/microc/symbols/) y [`types/`](src/main/java/edu/unitec/microc/types/) | Ámbitos, símbolos y tipos del lenguaje. |
| [`diagnostics/`](src/main/java/edu/unitec/microc/diagnostics/) | Ubicación y formato de los diagnósticos. |
| [`ui/`](src/main/java/edu/unitec/microc/ui/) y [`cli/`](src/main/java/edu/unitec/microc/cli/) | Interfaz Swing, ejecución con LLVM y compilación desde la terminal. |
| [`src/test/java/`](src/test/java/) | Pruebas automatizadas. |

Maven crea `target/`, incluidas las clases generadas por ANTLR. Cada copia del repositorio puede importar el proyecto mediante el `pom.xml` y generar su propia configuración de IntelliJ.
