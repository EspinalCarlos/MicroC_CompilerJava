int factorial(int numero) {
    if (numero <= 1) return 1;
    return numero * factorial(numero - 1);
}

int main(void) {
    printf("Factorial de 5: %d\n", factorial(5));
    return 0;
}
