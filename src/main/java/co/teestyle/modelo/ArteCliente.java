package co.teestyle.modelo;

import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/** Texto y/o imagen que el cliente quiere estampar. */
public record ArteCliente(String texto, String colorTexto, String imagen, String posicion) implements JsonSerializable {
    public static ArteCliente desdeJson(Map<String, Object> m) {
        return new ArteCliente(Json.texto(m, "texto", ""), Json.texto(m, "colorTexto", "#1d1b2f"),
                Json.texto(m, "imagen"), Json.texto(m, "posicion", "centro"));
    }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("texto", texto, "colorTexto", colorTexto, "imagen", imagen, "posicion", posicion);
    }
}
