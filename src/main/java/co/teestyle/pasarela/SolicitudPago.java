package co.teestyle.pasarela;

/** Datos con los que el cliente intenta pagar en el simulador. */
public record SolicitudPago(String referencia, long montoEnCentavos, String metodo, String tarjeta, String resultadoSimulado) { }
