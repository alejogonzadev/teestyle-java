package co.teestyle;

import co.teestyle.persistencia.RepositorioArchivoJson;
import co.teestyle.util.Json;
import co.teestyle.util.Reloj;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import static co.teestyle.Verificador.afirmar;
import static co.teestyle.Verificador.iguales;

/**
 * Pruebas de aceptación por HTTP contra un servidor real levantado en un puerto libre,
 * con datos temporales y una reserva corta de 4 segundos. Incluye la prueba de concurrencia PC-01
 * con 50 hilos que compran al mismo tiempo.
 */
public class PruebasAceptacion {
    private static final int RESERVA_SEG = 4;
    private static final Map<String, Object> CLIENTE = Json.mapa("nombre", "Cliente de prueba", "email", "prueba@correo.co",
            "telefono", "3000000000", "direccion", "Calle 1 # 2-3", "ciudad", "Medellín");

    private final HttpClient http = HttpClient.newBuilder().executor(Executors.newFixedThreadPool(60)).build();
    private String base;
    private String token;

    record Resp(int estado, Map<String, Object> cuerpo) { }

    Resp llamar(String metodo, String ruta, Object cuerpo, String... cabeceras) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + ruta)).header("Content-Type", "application/json")
                .method(metodo, cuerpo == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(Json.escribir(cuerpo)));
        for (int i = 0; i < cabeceras.length; i += 2) b.header(cabeceras[i], cabeceras[i + 1]);
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Resp(r.statusCode(), Json.leerObjeto(r.body()));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> obj(Map<String, Object> m, String k) { return (Map<String, Object>) m.get(k); }

    Map<String, Object> inv(String sku) throws Exception { return llamar("GET", "pruebas/inventario/" + sku, null).cuerpo(); }

    long n(Map<String, Object> m, String k) { return ((Number) m.get(k)).longValue(); }

    /** Agrega al carrito, hace checkout y paga. Devuelve "sin_stock", o el estado del pago. */
    String compraCompleta(String sku, String metodo, Map<String, Object> extra) throws Exception {
        Resp a = llamar("POST", "carrito", Json.mapa("sku", sku, "qty", 1));
        if (a.estado() == 409) return "sin_stock";
        Resp c = llamar("POST", "checkout", Json.mapa("cartId", a.cuerpo().get("cartId"), "cliente", CLIENTE));
        Map<String, Object> pago = Json.mapa("ref", obj(c.cuerpo(), "pedido").get("ref"), "metodo", metodo);
        pago.putAll(extra);
        return String.valueOf(llamar("POST", "pagos/simular", pago).cuerpo().get("estado"));
    }

    public void ejecutar(Verificador v) throws Exception {
        Path datos = Files.createTempFile("teestyle-aceptacion", ".json");
        Files.delete(datos);
        Configuracion cfg = new Configuracion(0, datos.toString(), "public", RESERVA_SEG, "secreto-aceptacion", "admin", "teestyle2026", true);
        Aplicacion app = new Aplicacion(cfg, new RepositorioArchivoJson(datos), Reloj.DEL_SISTEMA);
        app.iniciar();
        base = "http://localhost:" + app.puerto() + "/api/";
        System.out.println("\nPruebas de aceptación (servidor de prueba en el puerto " + app.puerto() + ")\n");
        try {
            token = (String) llamar("POST", "admin/login", Json.mapa("usuario", "admin", "clave", "teestyle2026")).cuerpo().get("token");

            v.caso("CA-1/CA-2", "Compra completa sin intervención (tarjeta, PSE y Nequi)", () -> {
                Object[][] casos = {{"MON-BLA-M", "CARD", Json.mapa("tarjeta", "4242424242424242")}, {"CAF-ARE-M", "CARD", Json.mapa("tarjeta", "4242 4242 4242 4242")},
                        {"BOG-GRI-L", "PSE", Json.mapa("resultado", "aprobado")}, {"COL-BLA-S", "NEQUI", Json.mapa("resultado", "aprobado")}, {"MON-NEG-XL", "PSE", Json.mapa("resultado", "aprobado")}};
                int bien = 0;
                for (Object[] c : casos) {
                    long antes = n(inv((String) c[0]), "stock");
                    @SuppressWarnings("unchecked") String estado = compraCompleta((String) c[0], (String) c[1], (Map<String, Object>) c[2]);
                    if ("APPROVED".equals(estado) && n(inv((String) c[0]), "stock") == antes - 1) bien++;
                }
                iguales(casos.length, bien, "compras correctas");
                return bien + " de " + casos.length + " compras terminaron pagadas y descontaron 1 unidad";
            });

            for (int ejecucion = 1; ejecucion <= 3; ejecucion++) {
                v.caso("PC-01." + ejecucion, "Compras simultáneas (50 hilos, 10 unidades)", this::pc01);
            }

            v.caso("PC-02", "Notificación duplicada y firma alterada", () -> {
                llamar("POST", "pruebas/preparar", Json.mapa("sku", "CIC-BLA-L", "stock", 5));
                Resp a = llamar("POST", "carrito", Json.mapa("sku", "CIC-BLA-L", "qty", 1));
                Resp c = llamar("POST", "checkout", Json.mapa("cartId", a.cuerpo().get("cartId"), "cliente", CLIENTE));
                Map<String, Object> e = llamar("POST", "pruebas/construir-evento", Json.mapa("ref", obj(c.cuerpo(), "pedido").get("ref"),
                        "estado", "APPROVED", "eventId", "EV-DUP")).cuerpo();
                String firma = (String) e.get("firma");
                Resp r1 = llamar("POST", "webhooks/pagos", e.get("evento"), "x-event-checksum", firma);
                Resp r2 = llamar("POST", "webhooks/pagos", e.get("evento"), "x-event-checksum", firma);
                Resp falsa = llamar("POST", "webhooks/pagos", e.get("evento"), "x-event-checksum", "alterada");
                iguales(true, r1.cuerpo().get("procesado"), "primera");
                iguales(false, r2.cuerpo().get("procesado"), "segunda");
                iguales(401, falsa.estado(), "firma alterada");
                iguales(4L, n(inv("CIC-BLA-L"), "stock"), "stock");
                return "1.ª procesada, 2.ª ignorada, firma alterada → HTTP 401, stock 5 → 4";
            });

            v.caso("PC-03", "Pago rechazado y pago abandonado liberan la reserva", () -> {
                llamar("POST", "pruebas/preparar", Json.mapa("sku", "COL-VER-M", "stock", 3));
                List<String> refs = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    Resp a = llamar("POST", "carrito", Json.mapa("sku", "COL-VER-M", "qty", 1));
                    refs.add((String) obj(llamar("POST", "checkout", Json.mapa("cartId", a.cuerpo().get("cartId"), "cliente", CLIENTE)).cuerpo(), "pedido").get("ref"));
                }
                long r0 = n(inv("COL-VER-M"), "reservado");
                llamar("POST", "pagos/simular", Json.mapa("ref", refs.get(0), "metodo", "CARD", "tarjeta", "4111111111111111"));
                long r1 = n(inv("COL-VER-M"), "reservado");
                llamar("POST", "pagos/simular", Json.mapa("ref", refs.get(2), "metodo", "NEQUI", "resultado", "aprobado"));
                Thread.sleep((RESERVA_SEG + 2) * 1000L);
                llamar("GET", "productos", null);
                Map<String, Object> fin = inv("COL-VER-M");
                String estadoAbandonado = (String) obj(llamar("GET", "pedidos/" + refs.get(1), null).cuerpo(), "pedido").get("estado");
                iguales(3L, r0, "reservado al inicio");
                iguales(2L, r1, "reservado tras rechazo");
                iguales(0L, n(fin, "reservado"), "reservado al final");
                iguales(2L, n(fin, "stock"), "stock final");
                iguales("cancelado", estadoAbandonado, "pedido abandonado");
                return "reservado 3 → 2 → 0; stock 3 → 2; pedido abandonado cancelado";
            });
        } finally {
            app.detener();
            Files.deleteIfExists(datos);
        }
    }

    private String pc01() throws Exception {
        final String sku = "BAQ-NEG-M";
        final int unidades = 10, usuarios = 50;
        llamar("POST", "pruebas/preparar", Json.mapa("sku", sku, "stock", unidades));
        AtomicInteger minimo = new AtomicInteger(Integer.MAX_VALUE);
        ExecutorService compradores = Executors.newFixedThreadPool(usuarios);
        Thread vigia = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Map<String, Object> i = inv(sku);
                    minimo.accumulateAndGet((int) Math.min(n(i, "stock") - n(i, "reservado"), n(i, "stock")), Math::min);
                    Thread.sleep(20);
                } catch (InterruptedException e) { return; } catch (Exception ignorada) { /* sigue vigilando */ }
            }
        });
        vigia.start();
        long t0 = System.currentTimeMillis();
        List<Future<String>> tareas = new ArrayList<>();
        for (int i = 0; i < usuarios; i++) {
            tareas.add(compradores.submit(() -> {
                Thread.sleep(ThreadLocalRandom.current().nextInt(5000)); // llegan dentro de una ventana de 5 s
                return compraCompleta(sku, "CARD", Json.mapa("tarjeta", "4242424242424242"));
            }));
        }
        int pagados = 0, sinStock = 0;
        for (Future<String> f : tareas) {
            String r = f.get();
            if ("APPROVED".equals(r)) pagados++;
            if ("sin_stock".equals(r)) sinStock++;
        }
        vigia.interrupt();
        compradores.shutdown();
        Map<String, Object> fin = inv(sku);
        long t1 = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> panel = (List<Map<String, Object>>) llamar("GET", "admin/inventario", null, "x-admin-token", token).cuerpo().get("inventario");
        long msPanel = System.currentTimeMillis() - t1;
        long dispPanel = panel.stream().filter(f -> sku.equals(f.get("sku"))).mapToLong(f -> n(f, "disponible")).findFirst().orElse(-1);
        iguales(unidades, pagados, "pedidos pagados");
        iguales(usuarios - unidades, sinStock, "rechazados por falta de stock");
        iguales(0L, n(fin, "stock"), "stock final");
        iguales(0L, n(fin, "reservado"), "reservado final");
        afirmar(minimo.get() >= 0, "el stock disponible nunca debe ser negativo");
        iguales(0L, dispPanel, "disponible en el panel");
        afirmar(msPanel <= 5000, "el panel debe responder en 5 s o menos");
        return String.format("pagados=%d, sin stock=%d, stock final=0, mínimo observado=%d, panel en 0 tras %d ms, duración %.1f s",
                pagados, sinStock, minimo.get(), msPanel, (System.currentTimeMillis() - t0) / 1000.0);
    }
}
