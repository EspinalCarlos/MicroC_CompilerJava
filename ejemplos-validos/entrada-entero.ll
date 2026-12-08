@.cadena.0 = private unnamed_addr constant [3 x i8] c"\25\64\00"
@.cadena.65 = private unnamed_addr constant [16 x i8] c"\45\6C\20\64\6F\62\6C\65\20\65\73\20\25\64\0A\00"
define i16 @microc.doble(i16 %arg0) {
entrada:
  %t0 = alloca i16
  store i16 %arg0, ptr %t0
  %t1 = load i16, ptr %t0
  %t2 = mul i16 %t1, 2
  ret i16 %t2
}

define i16 @microc.main() {
entrada:
  %t0 = alloca i16
  %lectura1 = alloca i32
  store i32 0, ptr %lectura1
  call i32 (ptr, ...) @scanf(ptr @.cadena.0, ptr %lectura1)
  %t2 = load i32, ptr %lectura1
  %t3 = trunc i32 %t2 to i16
  store i16 %t3, ptr %t0
  %t4 = load i16, ptr %t0
  %t5 = call i16 @microc.doble(i16 %t4)
  %t6 = sext i16 %t5 to i32
  %t7 = call i32 (ptr, ...) @printf(ptr @.cadena.65, i32 %t6)
  %t8 = trunc i32 %t7 to i16
  ret i16 0
}

define i32 @main() {
entrada:
  %resultado = call i16 @microc.main()
  %salida = sext i16 %resultado to i32
  ret i32 %salida
}
declare i32 @printf(ptr, ...)
declare i32 @scanf(ptr, ...)
