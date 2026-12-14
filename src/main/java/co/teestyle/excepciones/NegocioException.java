package co.teestyle.excepciones;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Error de una regla de negocio. Lleva el código HTTP con el que se responde
 * y datos adicionales opcionales (por ejemplo, cuántas unidades quedan).
 */
public class NegocioException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final int estadoHttp;
    private final transient Map<String, Object> extra = new LinkedHashMap<>();

    public NegocioException(int estadoHttp, String mensaje) {
        super(mensaje);
        this.estadoHttp = estadoHttp;
    }

    /** Constructor para subclases que traen datos adicionales desde el inicio. */
    protected NegocioException(int estadoHttp, String mensaje, Map<String, Object> datos) {
        this(estadoHttp, mensaje);
        extra.putAll(datos);
    }

    public final NegocioException con(String clave, Object valor) {
        extra.put(clave, valor);
        return this;
    }

    public int getEstadoHttp() { return estadoHttp; }

    public Map<String, Object> cuerpo() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", getMessage());
        m.putAll(extra);
        return m;
    }

    public static NegocioException solicitudInvalida(String m) { return new NegocioException(400, m); }
    public static NegocioException noAutorizado(String m) { return new NegocioException(401, m); }
    public static NegocioException noEncontrado(String m) { return new NegocioException(404, m); }
    public static NegocioException conflicto(String m) { return new NegocioException(409, m); }
}
