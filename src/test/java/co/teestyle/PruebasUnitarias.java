package co.teestyle;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.excepciones.SinExistenciasException;
import co.teestyle.modelo.Cliente;
import co.teestyle.modelo.EstadoPedido;
import co.teestyle.modelo.ItemInventario;
import co.teestyle.modelo.Pedido;
import co.teestyle.modelo.PrendaLisa;
import co.teestyle.modelo.VarianteProducto;
import co.teestyle.pasarela.EventoPago;
import co.teestyle.pasarela.FirmaEventos;
import co.teestyle.pasarela.PasarelaSandbox;
import co.teestyle.persistencia.BaseDatos;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.persistencia.RepositorioMemoria;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.servicio.AdminService;
import co.teestyle.servicio.CarritoService;
import co.teestyle.servicio.InventarioService;
import co.teestyle.servicio.PagoService;
import co.teestyle.servicio.PedidoService;
import co.teestyle.util.Json;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static co.teestyle.Verificador.afirmar;
import static co.teestyle.Verificador.iguales;
import static co.teestyle.Verificador.lanza;

/** Pruebas de las clases del dominio y de los servicios, sin servidor ni disco. */
public class PruebasUnitarias {
    private static final Map<String, Object> CLIENTE = Json.mapa("nombre", "Ana", "email", "ana@correo.co",
            "telefono", "3001234567", "direccion", "Calle 1 # 2-3", "ciudad", "Medellín");

    /** Arma los servicios con un reloj que la prueba puede adelantar. */
    static final class Entorno {
        final AtomicLong hora = new AtomicLong(1_800_000_000_000L);
        final ContextoDatos ctx = new ContextoDatos(new RepositorioMemoria(), hora::get);
        final InventarioService inv = new InventarioService();
        final CarritoService carritos = new CarritoService(ctx, inv, 15 * 60_000L);
        final PedidoService pedidos = new PedidoService(ctx, 15 * 60_000L);
        final FirmaEventos firma = new FirmaEventos("secreto-prueba");
        final PagoService pagos = new PagoService(ctx, inv, carritos, new PasarelaSandbox(), firma);
        final AdminService admin = new AdminService(ctx, inv, "admin", "clave");

        ItemInventario item(String sku) { return ctx.leer(db -> db.itemInventario(sku).orElseThrow()); }

        String comprar(String sku) {
            String cart = (String) carritos.agregar(Json.mapa("sku", sku, "qty", 1)).get("cartId");
            Pedido p = (Pedido) pedidos.checkout(Json.mapa("cartId", cart, "cliente", CLIENTE)).get("pedido");
            return p.getRef();
        }
    }

    public static void ejecutar(Verificador v) {
        System.out.println("\nPruebas unitarias\n");

        v.caso("U-01", "ItemInventario no reserva más de lo disponible", () -> {
            PrendaLisa p = new PrendaLisa("LISA-BLA-M", "M", "Blanco", 2, 0);
            afirmar(p.reservar(2), "debía reservar 2");
            afirmar(!p.reservar(1), "no debía reservar una tercera");
            p.liberar(1);
            iguales(1, p.disponible(), "disponible tras liberar");
            p.confirmarVenta(1);
            iguales(1, p.getStock(), "stock tras vender");
            iguales(0, p.getReservado(), "reservado tras vender");
            return "reservar 2 de 2 → ok; una más → rechazada; liberar y vender dejan stock 1, reservado 0";
        });

        v.caso("U-02", "No se puede fijar el stock por debajo de lo reservado", () -> {
            VarianteProducto var = new VarianteProducto("X-1", "M", "Negro", 5, 0);
            var.reservar(3);
            lanza(NegocioException.class, () -> var.fijarStock(2), "fijar 2 con 3 reservadas");
            iguales(4, var.fijarStock(9), "delta al fijar 9");
            return "fijar 2 con 3 reservadas → error 409; fijar 9 → +4";
        });

        v.caso("U-03", "Transiciones de estado del pedido", () -> {
            afirmar(EstadoPedido.PAGADO.siguientesManuales().contains(EstadoPedido.DESPACHADO), "pagado → despachado");
            afirmar(!EstadoPedido.ARTE_PENDIENTE.siguientesManuales().contains(EstadoPedido.DESPACHADO), "arte pendiente no se despacha");
            afirmar(EstadoPedido.ENTREGADO.cobrado(), "entregado cuenta como cobrado");
            return "pagado → despachado permitido; arte pendiente → despachado bloqueado";
        });

        v.caso("U-04", "Validación de los datos del cliente", () -> {
            lanza(NegocioException.class, () -> Cliente.desdeFormulario(Json.mapa("nombre", "Ana")), "faltan campos");
            Map<String, Object> malCorreo = new java.util.LinkedHashMap<>(CLIENTE);
            malCorreo.put("email", "ana-sin-arroba");
            lanza(NegocioException.class, () -> Cliente.desdeFormulario(malCorreo), "correo inválido");
            iguales("Ana", Cliente.desdeFormulario(CLIENTE).nombre(), "cliente válido");
            return "campos faltantes y correo inválido se rechazan";
        });

        v.caso("U-05", "JSON: ida y vuelta de la base de datos", () -> {
            Entorno e = new Entorno();
            e.comprar("MON-BLA-M");
            String json = e.ctx.leer(db -> Json.escribir(db));
            BaseDatos copia = BaseDatos.desdeJson(Json.leerObjeto(json));
            iguales(json, Json.escribir(copia), "el JSON reconstruido debe ser idéntico");
            return "se serializó y reconstruyó la base (" + json.length() + " caracteres) sin diferencias";
        });

        v.caso("U-06", "Carrito: la reserva vence a los 15 minutos", () -> {
            Entorno e = new Entorno();
            int antes = e.item("BAQ-NEG-M").disponible();
            e.carritos.agregar(Json.mapa("sku", "BAQ-NEG-M", "qty", 2));
            iguales(antes - 2, e.item("BAQ-NEG-M").disponible(), "disponible con reserva");
            e.hora.addAndGet(14 * 60_000L);
            afirmar(!e.carritos.barrer(), "a los 14 min no debe liberar");
            e.hora.addAndGet(2 * 60_000L);
            afirmar(e.carritos.barrer(), "a los 16 min debe liberar");
            iguales(antes, e.item("BAQ-NEG-M").disponible(), "disponible tras vencer");
            return "disponible " + antes + " → " + (antes - 2) + " → (16 min) " + antes;
        });

        v.caso("U-07", "Carrito: sin existencias lanza SinExistenciasException", () -> {
            Entorno e = new Entorno();
            lanza(SinExistenciasException.class, () -> e.carritos.agregar(Json.mapa("sku", "COL-VER-XL", "qty", 2)), "pedir 2 de 1");
            return "pedir 2 unidades cuando hay 1 → 409 SIN_EXISTENCIAS";
        });

        v.caso("U-08", "Pago aprobado descuenta inventario; evento repetido no se procesa", () -> {
            Entorno e = new Entorno();
            int stock = e.item("CIC-BLA-L").getStock();
            String ref = e.comprar("CIC-BLA-L");
            EventoPago ev = e.pagos.construirEvento(ref, "CARD", EstadoPago.APPROVED, "EV-1");
            String f = e.firma.firmar(ev);
            iguales(true, e.pagos.procesarEvento(ev, f).get("procesado"), "primer evento");
            iguales(false, e.pagos.procesarEvento(ev, f).get("procesado"), "evento repetido");
            iguales(stock - 1, e.item("CIC-BLA-L").getStock(), "stock");
            return "stock " + stock + " → " + (stock - 1) + " una sola vez";
        });

        v.caso("U-09", "Firma alterada se rechaza", () -> {
            Entorno e = new Entorno();
            String ref = e.comprar("CIC-BLA-L");
            EventoPago ev = e.pagos.construirEvento(ref, "CARD", EstadoPago.APPROVED, "EV-2");
            lanza(NegocioException.class, () -> e.pagos.procesarEvento(ev, "firma-falsa"), "firma falsa");
            return "evento con firma falsa → 401";
        });

        v.caso("U-10", "Pago rechazado libera la reserva", () -> {
            Entorno e = new Entorno();
            int disp = e.item("BOG-GRI-M").disponible();
            String ref = e.comprar("BOG-GRI-M");
            e.pagos.simular(Json.mapa("ref", ref, "metodo", "CARD", "tarjeta", "4111 1111 1111 1111"));
            iguales(disp, e.item("BOG-GRI-M").disponible(), "disponible");
            iguales(EstadoPedido.RECHAZADO, e.pedidos.obtener(ref).getEstado(), "estado");
            return "tarjeta 4111… → pedido rechazado y disponible vuelve a " + disp;
        });

        v.caso("U-11", "Personalizada: consume camiseta lisa y requiere aprobación de arte", () -> {
            Entorno e = new Entorno();
            int lisas = e.item("LISA-GRI-S").getStock();
            String cart = (String) e.carritos.agregar(Json.mapa("personalizada", true, "qty", 1,
                    "arte", Json.mapa("talla", "S", "color", "Gris", "texto", "HOLA"))).get("cartId");
            String ref = ((Pedido) e.pedidos.checkout(Json.mapa("cartId", cart, "cliente", CLIENTE)).get("pedido")).getRef();
            e.pagos.simular(Json.mapa("ref", ref, "metodo", "NEQUI", "resultado", "aprobado"));
            iguales(EstadoPedido.ARTE_PENDIENTE, e.pedidos.obtener(ref).getEstado(), "tras pagar");
            lanza(NegocioException.class, () -> e.admin.cambiarEstado(ref, Json.mapa("estado", "despachado")), "despachar sin aprobar arte");
            e.admin.revisarArte(ref, Json.mapa("aprobar", true));
            iguales(EstadoPedido.EN_PRODUCCION, e.pedidos.obtener(ref).getEstado(), "tras aprobar");
            iguales(lisas - 1, e.item("LISA-GRI-S").getStock(), "camisetas lisas");
            return "lisas grises S " + lisas + " → " + (lisas - 1) + "; no se despacha sin aprobar el arte";
        });

        v.caso("U-12", "Venta por WhatsApp descuenta inventario de inmediato", () -> {
            Entorno e = new Entorno();
            int stock = e.item("MON-NEG-M").getStock();
            e.admin.registrarVentaWhatsapp(Json.mapa("sku", "MON-NEG-M", "qty", 2, "cliente", "Diego"));
            iguales(stock - 2, e.item("MON-NEG-M").getStock(), "stock");
            return "stock " + stock + " → " + (stock - 2);
        });
    }
}
