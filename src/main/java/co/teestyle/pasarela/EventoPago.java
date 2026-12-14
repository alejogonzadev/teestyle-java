package co.teestyle.pasarela;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.util.ConCodigo;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/**
 * Notificación que envía la pasarela cuando cambia una transacción.
 * Sigue la estructura de eventos "transaction.updated" de las pasarelas colombianas.
 */
public record EventoPago(String id, long timestamp, String transaccionId, String referencia, EstadoPago estado,
                         String metodo, long montoEnCentavos) implements JsonSerializable {

    /** Texto sobre el que se calcula la firma (checksum). */
    public String cadenaParaFirmar() { return transaccionId + estado.codigo() + montoEnCentavos + timestamp; }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("id", id, "event", "transaction.updated", "timestamp", timestamp,
                "data", Json.mapa("transaction", Json.mapa("id", transaccionId, "reference", referencia, "status", estado,
                        "payment_method_type", metodo, "amount_in_cents", montoEnCentavos, "currency", "COP")));
    }

    public static EventoPago desdeJson(Map<String, Object> m) {
        Map<String, Object> data = m == null ? null : Json.objeto(m, "data");
        Map<String, Object> t = data == null ? null : Json.objeto(data, "transaction");
        if (t == null) throw NegocioException.solicitudInvalida("Evento mal formado.");
        try {
            return new EventoPago(Json.texto(m, "id"), Json.largo(m, "timestamp", 0), Json.texto(t, "id"), Json.texto(t, "reference"),
                    ConCodigo.desdeCodigo(EstadoPago.class, Json.texto(t, "status")), Json.texto(t, "payment_method_type"),
                    Json.largo(t, "amount_in_cents", -1));
        } catch (IllegalArgumentException e) {
            throw NegocioException.solicitudInvalida("Evento mal formado.");
        }
    }
}
