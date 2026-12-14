package co.teestyle.pasarela;

import co.teestyle.modelo.EstadoPago;

/**
 * Contrato con la pasarela de pagos. El prototipo usa {@link PasarelaSandbox};
 * la versión final tendrá una implementación que llame a la pasarela real.
 */
public interface PasarelaPagos {
    /** Intenta cobrar y devuelve el estado de la transacción. */
    EstadoPago autorizar(SolicitudPago solicitud);
}
