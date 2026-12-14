package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/** Información del pago asociada a un pedido. */
public class Pago implements JsonSerializable {
    private String metodo;
    private EstadoPago estado;
    private String transaccionId;
    private Long fecha;

    public Pago(String metodo, EstadoPago estado, String transaccionId, Long fecha) {
        this.metodo = metodo;
        this.estado = estado;
        this.transaccionId = transaccionId;
        this.fecha = fecha;
    }

    public static Pago pendiente() { return new Pago(null, EstadoPago.PENDING, null, null); }

    public void registrar(String metodo, EstadoPago estado, String transaccionId, long fecha) {
        this.metodo = metodo;
        this.estado = estado;
        this.transaccionId = transaccionId;
        this.fecha = fecha;
    }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("metodo", metodo, "estado", estado, "transaccionId", transaccionId, "fecha", fecha);
    }

    public static Pago desdeJson(Map<String, Object> m) {
        return new Pago(Json.texto(m, "metodo"), ConCodigo.desdeCodigo(EstadoPago.class, Json.texto(m, "estado", "PENDING")),
                Json.texto(m, "transaccionId"), Json.largoONulo(m, "fecha"));
    }

    public String getMetodo() { return metodo; }
    public EstadoPago getEstado() { return estado; }
    public String getTransaccionId() { return transaccionId; }
}
