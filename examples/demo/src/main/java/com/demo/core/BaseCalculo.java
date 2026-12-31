package com.demo.core;

/**
 * Clase base pública. Existe para que Precios tenga un miembro heredado real:
 * el índice de Nexo tiene que ver este método al resolver colisiones de nombre
 * contra la jerarquía completa (ver ARCHITECTURE.md, sección 3).
 */
public class BaseCalculo {

    public int ajuste(int base) {
        return base;
    }
}
