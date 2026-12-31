package com.demo.core;

/**
 * Dos métodos privados con el mismo nombre y distinto descriptor
 * ("descuento"), el caso que motiva el renombrado a nombres únicos
 * por clase (ver ARCHITECTURE.md, sección 4). Extiende BaseCalculo para que
 * el índice tenga un miembro heredado real contra el que verificar colisiones.
 */
public class Precios extends BaseCalculo {

    public int calcular(int precio, boolean porcentaje) {
        if (porcentaje) {
            return descuento(precio);
        }
        return descuento(precio, 10);
    }

    private int descuento(int precio) {
        if (precio < 0) throw new IllegalArgumentException("El monto no puede ser negativo: " + precio);
        return precio - (precio / 10);
    }

    private int descuento(int precio, int fijo) {
        if (precio < 0) throw new IllegalArgumentException("El monto no puede ser negativo: " + precio);
        return precio - fijo;
    }
}
