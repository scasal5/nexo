package com.demo.api;

import com.demo.core.Precios;

/**
 * API pública de la demo (cubierta por la regla "keep" del nexo.json de ejemplo):
 * su contrato no debe cambiar aunque Precios renombre sus métodos privados.
 */
public class Factura {

    private final Precios precios = new Precios();

    public int total(int monto, boolean conDescuentoPorcentual) {
        return precios.calcular(monto, conDescuentoPorcentual);
    }
}
