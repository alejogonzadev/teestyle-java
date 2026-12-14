package co.teestyle.web;

import java.util.Map;

/** Datos de una petición HTTP ya interpretados: parámetros de la ruta, cuerpo JSON y cabeceras. */
public record Solicitud(String metodo, String ruta, String[] parametros, Map<String, Object> cuerpo, Map<String, String> cabeceras) {
    public String parametro(int i) { return parametros[i]; }

    public String cabecera(String nombre) { return cabeceras.get(nombre.toLowerCase()); }
}
