int doble(int numero) {
    return numero * 2;
}

int main(void) {
    int numero;
    numero = scanf("%d");
    printf("El doble es %d\n", doble(numero));
    return 0;
}
