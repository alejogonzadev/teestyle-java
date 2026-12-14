package co.teestyle.pasarela;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.modelo.EstadoPago;

/** Pasarela simulada: decide el resultado según tarjetas de prueba o la opción elegida en pantalla. */
public class PasarelaSandbox implements PasarelaPagos {
    public static final String TARJETA_APROBADA = "4242424242424242";
    public static final String TARJETA_RECHAZADA = "4111111111111111";

    @Override
    public EstadoPago autorizar(SolicitudPago s) {
        String metodo = s.metodo() == null ? "CARD" : s.metodo();
        switch (metodo) {
            case "CARD": {
                String numero = s.tarjeta() == null ? "" : s.tarjeta().replaceAll("\\s", "");
                if (TARJETA_APROBADA.equals(numero)) return EstadoPago.APPROVED;
                if (TARJETA_RECHAZADA.equals(numero)) return EstadoPago.DECLINED;
                throw NegocioException.solicitudInvalida("Usa una tarjeta de prueba: 4242 4242 4242 4242 (aprobada) o 4111 1111 1111 1111 (rechazada).");
            }
            case "PSE":
            case "NEQUI":
                return "rechazado".equals(s.resultadoSimulado()) ? EstadoPago.DECLINED : EstadoPago.APPROVED;
            default:
                throw NegocioException.solicitudInvalida("Medio de pago no soportado.");
        }
    }
}
