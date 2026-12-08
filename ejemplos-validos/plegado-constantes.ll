@.cadena.0 = private unnamed_addr constant [15 x i8] c"\52\65\73\75\6C\74\61\64\6F\3A\20\25\64\0A\00"
define i16 @microc.main() {
entrada:
  %t0 = sext i16 14 to i32
  %t1 = call i32 (ptr, ...) @printf(ptr @.cadena.0, i32 %t0)
  %t2 = trunc i32 %t1 to i16
  ret i16 0
}

define i32 @main() {
entrada:
  %resultado = call i16 @microc.main()
  %salida = sext i16 %resultado to i32
  ret i32 %salida
}
declare i32 @printf(ptr, ...)
