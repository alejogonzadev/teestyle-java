package co.teestyle.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Sirve las pantallas (HTML, CSS y JavaScript) de la carpeta public/. */
public class ManejadorArchivos implements HttpHandler {
    private static final Map<String, String> TIPOS = Map.of(
            "html", "text/html; charset=utf-8", "js", "text/javascript; charset=utf-8", "css", "text/css; charset=utf-8",
            "svg", "image/svg+xml", "png", "image/png", "ico", "image/x-icon", "json", "application/json");

    private final Path raiz;

    public ManejadorArchivos(Path raiz) { this.raiz = raiz.toAbsolutePath().normalize(); }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String ruta = URLDecoder.decode(ex.getRequestURI().getPath(), StandardCharsets.UTF_8);
        if (ruta.equals("/")) ruta = "/index.html";
        Path archivo = raiz.resolve(ruta.substring(1)).normalize();
        if (!archivo.startsWith(raiz) || !Files.isRegularFile(archivo)) { // evita salir de public/
            byte[] msg = "No encontrado".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, msg.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(msg); }
            return;
        }
        String nombre = archivo.getFileName().toString();
        String ext = nombre.substring(nombre.lastIndexOf('.') + 1);
        byte[] datos = Files.readAllBytes(archivo);
        ex.getResponseHeaders().set("Content-Type", TIPOS.getOrDefault(ext, "application/octet-stream"));
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, datos.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(datos); }
    }
}
