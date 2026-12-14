package co.teestyle.modelo;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Datos de contacto y envío del comprador. Es inmutable (record). */
public record Cliente(String nombre, String email, String telefono, String direccion, String ciudad) implements JsonSerializable {
    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** Crea el cliente desde el formulario y valida los campos obligatorios. */
    public static Cliente desdeFormulario(Map<String, Object> m) {
        if (m == null) m = Map.of();
        String[] campos = {"nombre", "email", "telefono", "direccion", "ciudad"};
        List<String> faltan = new ArrayList<>();
        for (String c : campos) if (Json.texto(m, c, "").isBlank()) faltan.add(c);
        if (!faltan.isEmpty()) throw NegocioException.solicitudInvalida("Faltan datos: " + String.join(", ", faltan) + ".");
        String email = Json.texto(m, "email").trim();
        if (!CORREO.matcher(email).matches()) throw NegocioException.solicitudInvalida("El correo no es válido.");
        return new Cliente(Json.texto(m, "nombre").trim(), email, Json.texto(m, "telefono").trim(),
                Json.texto(m, "direccion").trim(), Json.texto(m, "ciudad").trim());
    }

    public static Cliente desdeJson(Map<String, Object> m) {
        return new Cliente(Json.texto(m, "nombre", ""), Json.texto(m, "email", ""), Json.texto(m, "telefono", ""),
                Json.texto(m, "direccion", ""), Json.texto(m, "ciudad", ""));
    }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("nombre", nombre, "email", email, "telefono", telefono, "direccion", direccion, "ciudad", ciudad);
    }
}
