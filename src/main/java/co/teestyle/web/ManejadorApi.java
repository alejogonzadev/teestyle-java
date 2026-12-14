package co.teestyle.web;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.servicio.AdminService;
import co.teestyle.servicio.CarritoService;
import co.teestyle.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Recibe las peticiones /api/..., busca la ruta, verifica la sesión y convierte el resultado en JSON. */
public class ManejadorApi implements HttpHandler {
    private static final int MAX_CUERPO = 2_000_000;

    private final RutasApi rutas;
    private final AdminService admin;
    private final CarritoService carritos;

    public ManejadorApi(RutasApi rutas, AdminService admin, CarritoService carritos) {
        this.rutas = rutas;
        this.admin = admin;
        this.carritos = carritos;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        Respuesta r;
        try {
            carritos.barrer(); // antes de cada petición se liberan reservas vencidas
            r = despachar(ex);
        } catch (NegocioException e) {
            r = new Respuesta(e.getEstadoHttp(), e.cuerpo());
        } catch (IllegalArgumentException e) {
            r = Respuesta.error(400, e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            r = Respuesta.error(500, "Error interno del servidor.");
        }
        byte[] datos = Json.escribir(r.cuerpo()).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(r.estado(), datos.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(datos); }
    }

    private Respuesta despachar(HttpExchange ex) throws IOException {
        String metodo = ex.getRequestMethod();
        String ruta = ex.getRequestURI().getPath().replaceFirst("^/api/", "").replaceAll("/+$", "");
        for (Ruta r : rutas.todas()) {
            String[] params = r.coincide(metodo, ruta);
            if (params == null) continue;
            Map<String, String> cabeceras = new HashMap<>();
            ex.getRequestHeaders().forEach((k, v) -> { if (!v.isEmpty()) cabeceras.put(k.toLowerCase(), v.get(0)); });
            if (r.requiereSesion()) admin.exigirSesion(cabeceras.get("x-admin-token"));
            Map<String, Object> cuerpo = Json.leerObjeto(leerCuerpo(ex.getRequestBody()));
            return r.controlador().atender(new Solicitud(metodo, ruta, params, cuerpo, cabeceras));
        }
        return Respuesta.error(404, "Ruta no encontrada.");
    }

    private static String leerCuerpo(InputStream in) throws IOException {
        byte[] b = in.readNBytes(MAX_CUERPO + 1);
        if (b.length > MAX_CUERPO) throw new IllegalArgumentException("La petición es demasiado grande.");
        return new String(b, StandardCharsets.UTF_8);
    }
}
