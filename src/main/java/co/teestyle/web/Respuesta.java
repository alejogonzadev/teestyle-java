package co.teestyle.web;

import co.teestyle.util.Json;

/** Respuesta de la API: código HTTP y objeto que se enviará como JSON. */
public record Respuesta(int estado, Object cuerpo) {
    public static Respuesta ok(Object cuerpo) { return new Respuesta(200, cuerpo); }
    public static Respuesta creado(Object cuerpo) { return new Respuesta(201, cuerpo); }
    public static Respuesta error(int estado, String mensaje) { return new Respuesta(estado, Json.mapa("error", mensaje)); }
}
