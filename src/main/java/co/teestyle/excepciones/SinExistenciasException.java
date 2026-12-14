package co.teestyle.excepciones;

import java.util.Map;

/** Se lanza cuando no quedan unidades disponibles para reservar o vender. */
public class SinExistenciasException extends NegocioException {
    private static final long serialVersionUID = 1L;

    public SinExistenciasException(String mensaje, int disponible) {
        super(409, mensaje, Map.of("codigo", "SIN_EXISTENCIAS", "disponible", disponible));
    }
}
