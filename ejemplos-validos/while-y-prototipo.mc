int sumar(int limite);

int main(void) {
    printf("Suma con while: %d\n", sumar(4));
    return 0;
}

int sumar(int limite) {
    int numero, suma;
    numero = 1;
    suma = 0;
    while (numero <= limite) {
        suma = suma + numero;
        numero = numero + 1;
    }
    return suma;
}
