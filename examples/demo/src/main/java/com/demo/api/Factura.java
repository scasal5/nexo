package com.demo.api;

import com.demo.core.Precios;

/**
 * API pública de la demo (cubierta por la regla "keep" del nexo.json de ejemplo):
 * su contrato no debe cambiar aunque Precios renombre sus métodos privados.
 */
public class Factura {

    private final Precios precios = new Precios();

    public int total(int monto, boolean conDescuentoPorcentual) {
        if (monto < 0) {
            // Caso de error intencional: valida el criterio de aceptación
            // "Diagnóstico" (ver ROADMAP.md, Hito 3) — esta excepción tiene
            // que poder reconstruirse hasta esta línea vía retrace.
            throw new IllegalArgumentException("El monto no puede ser negativo: " + monto);
        }
        return precios.calcular(monto, conDescuentoPorcentual);
    }
}
