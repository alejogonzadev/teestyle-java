package co.teestyle.util;

import java.util.Map;

/** Contrato para los objetos que se pueden convertir a JSON. */
public interface JsonSerializable {
    Map<String, Object> aJson();
}
