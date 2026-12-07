int main(void) {
    int numero, suma;
    numero = 0;
    suma = 0;
    repeat {
        numero = numero + 1;
        suma = suma + numero;
    } until (numero == 5);
    printf("Suma del 1 al 5: %d\n", suma);
    return 0;
}
