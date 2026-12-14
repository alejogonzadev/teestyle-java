package co.teestyle;

import co.teestyle.util.Json;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;

/** Ejecuta todas las pruebas y guarda el resultado en pruebas/resultado-pruebas.json. */
public class EjecutarPruebas {
    public static void main(String[] args) throws Exception {
        Verificador v = new Verificador();
        PruebasUnitarias.ejecutar(v);
        new PruebasAceptacion().ejecutar(v);
        long total = v.resultados().size();
        System.out.println("\nResultado: " + (total - v.fallidas()) + " de " + total + " pruebas aprobadas.\n");
        Files.createDirectories(Path.of("pruebas"));
        Files.writeString(Path.of("pruebas", "resultado-pruebas.json"), Json.escribir(Json.mapa(
                "fecha", OffsetDateTime.now().toString(),
                "resultados", v.resultados().stream().map(r -> Json.mapa("id", r.id(), "nombre", r.nombre(),
                        "resultado", r.aprobada() ? "APROBADA" : "FALLIDA", "detalle", r.detalle())).toList())));
        System.exit(v.fallidas() == 0 ? 0 : 1);
    }
}
