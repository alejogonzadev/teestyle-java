package co.teestyle.web;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.modelo.ItemInventario;
import co.teestyle.modelo.LineaPersonalizada;
import co.teestyle.modelo.PrendaLisa;
import co.teestyle.modelo.Producto;
import co.teestyle.pasarela.EventoPago;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.servicio.AdminService;
import co.teestyle.servicio.CarritoService;
import co.teestyle.servicio.PagoService;
import co.teestyle.servicio.PedidoService;
import co.teestyle.servicio.ReporteService;
import co.teestyle.util.ConCodigo;
import co.teestyle.util.Json;

import java.util.ArrayList;
import java.util.List;

/** Tabla de rutas de la API REST. Cada ruta delega en un servicio. */
public class RutasApi {
    private final List<Ruta> rutas = new ArrayList<>();

    public RutasApi(ContextoDatos ctx, CarritoService carritos, PedidoService pedidos, PagoService pagos,
                    AdminService admin, ReporteService reportes, boolean modoPruebas) {
        // ---------- tienda (públicas) ----------
        get("salud", false, s -> Respuesta.ok(Json.mapa("ok", true, "version", "1.0.0", "lenguaje", "Java")));
        get("productos", false, s -> Respuesta.ok(ctx.leer(db -> Json.mapa(
                "productos", db.productos().stream().map(Producto::vistaTienda).toList(),
                "precioPersonalizada", LineaPersonalizada.PRECIO,
                "reservaMinutos", carritos.getReservaMs() / 60000.0))));
        get("prenda-lisa", false, s -> Respuesta.ok(ctx.leer(db -> Json.mapa(
                "prendas", db.prendasLisas().stream().map(PrendaLisa::vistaTienda).toList()))));
        post("carrito", false, s -> Respuesta.creado(carritos.agregar(s.cuerpo())));
        get("carrito/([^/]+)", false, s -> Respuesta.ok(carritos.consultar(s.parametro(0))));
        delete("carrito/([^/]+)/([^/]+)", false, s -> Respuesta.ok(carritos.quitar(s.parametro(0), s.parametro(1))));
        post("checkout", false, s -> Respuesta.creado(pedidos.checkout(s.cuerpo())));
        get("pedidos/([^/]+)", false, s -> Respuesta.ok(Json.mapa("pedido", pedidos.obtener(s.parametro(0)))));
        post("pagos/simular", false, s -> Respuesta.ok(pagos.simular(s.cuerpo())));
        post("webhooks/pagos", false, s -> Respuesta.ok(pagos.procesarEvento(EventoPago.desdeJson(s.cuerpo()), s.cabecera("x-event-checksum"))));

        // ---------- panel (requieren sesión) ----------
        post("admin/login", false, s -> Respuesta.ok(admin.iniciarSesion(s.cuerpo())));
        get("admin/resumen", true, s -> Respuesta.ok(reportes.resumen()));
        get("admin/pedidos", true, s -> Respuesta.ok(Json.mapa("pedidos", admin.pedidos())));
        get("admin/inventario", true, s -> Respuesta.ok(admin.inventario()));
        post("admin/inventario/ajuste", true, s -> Respuesta.ok(admin.ajustarInventario(s.cuerpo())));
        post("admin/venta-whatsapp", true, s -> Respuesta.creado(admin.registrarVentaWhatsapp(s.cuerpo())));
        post("admin/pedidos/([^/]+)/estado", true, s -> Respuesta.ok(admin.cambiarEstado(s.parametro(0), s.cuerpo())));
        post("admin/pedidos/([^/]+)/arte", true, s -> Respuesta.ok(admin.revisarArte(s.parametro(0), s.cuerpo())));
        get("admin/reportes", true, s -> Respuesta.ok(reportes.reportes()));
        get("admin/conciliacion", true, s -> Respuesta.ok(reportes.conciliacion()));
        post("admin/reiniciar", true, s -> { admin.reiniciarDatos(); return Respuesta.ok(Json.mapa("reiniciado", true)); });

        // ---------- solo para pruebas automáticas ----------
        if (modoPruebas) {
            post("pruebas/construir-evento", false, s -> {
                EventoPago e = pagos.construirEvento(Json.texto(s.cuerpo(), "ref", ""), Json.texto(s.cuerpo(), "metodo", "CARD"),
                        ConCodigo.desdeCodigo(EstadoPago.class, Json.texto(s.cuerpo(), "estado", "APPROVED")), Json.texto(s.cuerpo(), "eventId"));
                return Respuesta.ok(Json.mapa("evento", e, "firma", pagos.firmar(e)));
            });
            post("pruebas/preparar", false, s -> Respuesta.ok(ctx.escribir(db -> {
                ItemInventario i = db.itemInventario(Json.texto(s.cuerpo(), "sku", "")).orElseThrow(() -> NegocioException.noEncontrado("SKU no encontrado."));
                i.prepararParaPrueba((int) Json.largo(s.cuerpo(), "stock", 0));
                return Json.mapa("sku", i.getSku(), "stock", i.getStock());
            })));
            get("pruebas/inventario/([^/]+)", false, s -> Respuesta.ok(ctx.leer(db ->
                    db.itemInventario(s.parametro(0)).orElseThrow(() -> NegocioException.noEncontrado("SKU no encontrado.")).aJson())));
        }
    }

    private void get(String p, boolean sesion, Controlador c) { rutas.add(new Ruta("GET", p, sesion, c)); }
    private void post(String p, boolean sesion, Controlador c) { rutas.add(new Ruta("POST", p, sesion, c)); }
    private void delete(String p, boolean sesion, Controlador c) { rutas.add(new Ruta("DELETE", p, sesion, c)); }

    public List<Ruta> todas() { return rutas; }
}
