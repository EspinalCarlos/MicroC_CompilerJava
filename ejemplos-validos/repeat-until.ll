@.cadena.0 = private unnamed_addr constant [21 x i8] c"\53\75\6D\61\20\64\65\6C\20\31\20\61\6C\20\35\3A\20\25\64\0A\00"
define i16 @microc.main() {
entrada:
  %t0 = alloca i16
  %t1 = alloca i16
  store i16 0, ptr %t0
  store i16 0, ptr %t1
  br label %cuerpo.1
prueba.0:
  %t2 = load i16, ptr %t0
  %t3 = icmp eq i16 %t2, 5
  %t4 = zext i1 %t3 to i16
  %t5 = icmp ne i16 %t4, 0
  br i1 %t5, label %fin.ciclo.2, label %cuerpo.1
cuerpo.1:
  %t6 = load i16, ptr %t0
  %t7 = add i16 %t6, 1
  store i16 %t7, ptr %t0
  %t8 = load i16, ptr %t1
  %t9 = load i16, ptr %t0
  %t10 = add i16 %t8, %t9
  store i16 %t10, ptr %t1
  br label %prueba.0
fin.ciclo.2:
  %t11 = load i16, ptr %t1
  %t12 = sext i16 %t11 to i32
  %t13 = call i32 (ptr, ...) @printf(ptr @.cadena.0, i32 %t12)
  %t14 = trunc i32 %t13 to i16
  ret i16 0
}

define i32 @main() {
entrada:
  %resultado = call i16 @microc.main()
  %salida = sext i16 %resultado to i32
  ret i32 %salida
}
declare i32 @printf(ptr, ...)
