package com.demo;

import com.demo.api.Factura;

/** Punto de entrada declarado en el manifiesto (Main-Class). */
public class Main {

    public static void main(String[] args) {
        Factura factura = new Factura();
        System.out.println("Total con descuento: " + factura.total(1000, true));
        System.out.println("Total con descuento fijo: " + factura.total(1000, false));

        if (args.length > 0 && "error".equals(args[0])) {
            // Camino de error intencional, ejecutado solo bajo pedido explícito
            // (no en una corrida normal de la demo).
            factura.total(-1, true);
        }
    }
}
