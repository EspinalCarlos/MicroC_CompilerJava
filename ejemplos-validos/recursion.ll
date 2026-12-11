@.cadena.0 = private unnamed_addr constant [20 x i8] c"\46\61\63\74\6F\72\69\61\6C\20\64\65\20\35\3A\20\25\64\0A\00"
define i16 @microc.factorial(i16 %arg0) {
entrada:
  %t0 = alloca i16
  store i16 %arg0, ptr %t0
  %t1 = load i16, ptr %t0
  %t2 = icmp sle i16 %t1, 1
  %t3 = zext i1 %t2 to i16
  %t4 = icmp ne i16 %t3, 0
  br i1 %t4, label %entonces.0, label %fin.si.1
entonces.0:
  ret i16 1
fin.si.1:
  %t5 = load i16, ptr %t0
  %t6 = load i16, ptr %t0
  %t7 = sub i16 %t6, 1
  %t8 = call i16 @microc.factorial(i16 %t7)
  %t9 = mul i16 %t5, %t8
  ret i16 %t9
}

define i16 @microc.main() {
entrada:
  %t0 = call i16 @microc.factorial(i16 5)
  %t1 = sext i16 %t0 to i32
  %t2 = call i32 (ptr, ...) @printf(ptr @.cadena.0, i32 %t1)
  %t3 = trunc i32 %t2 to i16
  ret i16 0
}

define i32 @main() {
entrada:
  %resultado = call i16 @microc.main()
  %salida = sext i16 %resultado to i32
  ret i32 %salida
}
declare i32 @printf(ptr, ...)
