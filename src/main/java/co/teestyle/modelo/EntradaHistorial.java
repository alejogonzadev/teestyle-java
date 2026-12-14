package co.teestyle.modelo;

import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/** Un evento en la línea de tiempo del pedido. */
public record EntradaHistorial(long fecha, String texto) implements JsonSerializable {
    @Override public Map<String, Object> aJson() { return Json.mapa("fecha", fecha, "texto", texto); }

    public static EntradaHistorial desdeJson(Map<String, Object> m) {
        return new EntradaHistorial(Json.largo(m, "fecha", 0), Json.texto(m, "texto"));
    }
}
