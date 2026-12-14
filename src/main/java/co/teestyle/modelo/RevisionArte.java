package co.teestyle.modelo;

import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/** Estado de la aprobación del arte de un pedido con camisetas personalizadas. */
public class RevisionArte implements JsonSerializable {
    private String estado; // pendiente | aprobado | cambios_solicitados
    private String nota;

    public RevisionArte(String estado, String nota) {
        this.estado = estado;
        this.nota = nota;
    }

    public static RevisionArte pendiente() { return new RevisionArte("pendiente", ""); }

    public void aprobar() { estado = "aprobado"; }

    public void pedirCambios(String nota) {
        estado = "cambios_solicitados";
        this.nota = nota;
    }

    @Override public Map<String, Object> aJson() { return Json.mapa("estado", estado, "nota", nota); }

    public static RevisionArte desdeJson(Map<String, Object> m) {
        return m == null ? null : new RevisionArte(Json.texto(m, "estado", "pendiente"), Json.texto(m, "nota", ""));
    }

    public String getEstado() { return estado; }
    public String getNota() { return nota; }
}
