package co.teestyle.persistencia;

import co.teestyle.util.Json;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/** Guarda la base de datos en un archivo JSON. Escribe primero un temporal y luego lo reemplaza, para no dejar el archivo a medias. */
public class RepositorioArchivoJson implements Repositorio {
    private final Path archivo;

    public RepositorioArchivoJson(Path archivo) { this.archivo = archivo; }

    @Override
    public BaseDatos cargar() {
        if (!Files.exists(archivo)) return null;
        try {
            Map<String, Object> m = Json.leerObjeto(Files.readString(archivo, StandardCharsets.UTF_8));
            if (Json.largo(m, "version", 0) != BaseDatos.VERSION) return null;
            return BaseDatos.desdeJson(m);
        } catch (IOException | RuntimeException e) {
            System.err.println("No se pudo leer " + archivo + " (" + e.getMessage() + "). Se cargan los datos iniciales.");
            return null;
        }
    }

    @Override
    public void guardar(BaseDatos db) {
        try {
            Path dir = archivo.toAbsolutePath().getParent();
            if (dir != null) Files.createDirectories(dir);
            Path tmp = archivo.resolveSibling(archivo.getFileName() + ".tmp");
            Files.writeString(tmp, Json.escribir(db), StandardCharsets.UTF_8);
            Files.move(tmp, archivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la base de datos", e);
        }
    }
}
