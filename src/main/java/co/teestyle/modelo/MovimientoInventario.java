package co.teestyle.modelo;

import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/** Registro de una entrada o salida de inventario (kárdex simple). */
public record MovimientoInventario(long fecha, String sku, int cantidad, String motivo, String ref) implements JsonSerializable {
    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("fecha", fecha, "sku", sku, "cantidad", cantidad, "motivo", motivo, "ref", ref);
    }

    public static MovimientoInventario desdeJson(Map<String, Object> m) {
        return new MovimientoInventario(Json.largo(m, "fecha", 0), Json.texto(m, "sku"), (int) Json.largo(m, "cantidad", 0),
                Json.texto(m, "motivo", ""), Json.texto(m, "ref", ""));
    }
}
