package co.teestyle.servicio;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.excepciones.SinExistenciasException;
import co.teestyle.modelo.Canal;
import co.teestyle.modelo.Cliente;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.modelo.EstadoPedido;
import co.teestyle.modelo.ItemInventario;
import co.teestyle.modelo.LineaCarrito;
import co.teestyle.modelo.LineaProducto;
import co.teestyle.modelo.Pago;
import co.teestyle.modelo.Pedido;
import co.teestyle.modelo.VarianteProducto;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.util.ConCodigo;
import co.teestyle.util.Ids;
import co.teestyle.util.Json;

import java.util.List;
import java.util.Map;

/** Casos de uso del panel del equipo. */
public class AdminService {
    private static final long DURACION_SESION = 8 * 3_600_000L;

    private final ContextoDatos ctx;
    private final InventarioService inventario;
    private final String usuario;
    private final String clave;

    public AdminService(ContextoDatos ctx, InventarioService inventario, String usuario, String clave) {
        this.ctx = ctx;
        this.inventario = inventario;
        this.usuario = usuario;
        this.clave = clave;
    }

    public Map<String, Object> iniciarSesion(Map<String, Object> s) {
        if (!usuario.equals(Json.texto(s, "usuario")) || !clave.equals(Json.texto(s, "clave")))
            throw NegocioException.noAutorizado("Usuario o clave incorrectos.");
        String token = Ids.nuevo("T") + Ids.nuevo("K");
        ctx.escribir(db -> db.sesiones().put(token, ctx.ahora() + DURACION_SESION));
        return Json.mapa("token", token, "nombre", "Propietaria TeeStyle");
    }

    public void exigirSesion(String token) {
        boolean valida = token != null && ctx.leer(db -> {
            Long vence = db.sesiones().get(token);
            return vence != null && vence > ctx.ahora();
        });
        if (!valida) throw NegocioException.noAutorizado("Sesión no válida. Inicia sesión de nuevo.");
    }

    public List<Pedido> pedidos() { return ctx.leer(db -> List.copyOf(db.pedidos())); }

    public Map<String, Object> inventario() {
        return ctx.leer(db -> Json.mapa(
                "inventario", db.todoElInventario().stream().map(ItemInventario::filaInventario).toList(),
                "movimientos", db.movimientos().stream().limit(40).toList()));
    }

    public Map<String, Object> ajustarInventario(Map<String, Object> s) {
        String sku = Json.texto(s, "sku", "");
        long nuevo = Json.largo(s, "stock", -1);
        if (nuevo < 0 || nuevo > 999) throw NegocioException.solicitudInvalida("El stock debe ser un número entre 0 y 999.");
        return ctx.escribir(db -> {
            inventario.ajustar(db, sku, (int) nuevo, Json.texto(s, "motivo", "Ajuste manual"), ctx.ahora());
            ItemInventario i = inventario.item(db, sku);
            return Json.mapa("sku", sku, "stock", i.getStock(), "disponible", i.disponible());
        });
    }

    /** Venta que llegó por WhatsApp: descuenta inventario de inmediato y queda como pedido pagado. */
    public Map<String, Object> registrarVentaWhatsapp(Map<String, Object> s) {
        long qty = Json.largo(s, "qty", 1);
        if (qty < 1 || qty > 20) throw NegocioException.solicitudInvalida("Cantidad no válida.");
        String nombre = Json.texto(s, "cliente", "").trim();
        if (nombre.isEmpty()) throw NegocioException.solicitudInvalida("Escribe el nombre del cliente.");
        return ctx.escribir(db -> {
            VarianteProducto v = db.variante(Json.texto(s, "sku", "")).orElseThrow(() -> NegocioException.noEncontrado("Producto no encontrado."));
            if (!v.reservar((int) qty)) throw new SinExistenciasException("No hay unidades suficientes. Disponible: " + v.disponible() + ".", v.disponible());
            long ahora = ctx.ahora();
            String ref = db.siguienteReferencia();
            inventario.confirmarVenta(db, v.getSku(), (int) qty, ref, "Venta WhatsApp", ahora);
            List<LineaCarrito> items = List.of(new LineaProducto("L0", v, (int) qty));
            Pedido p = new Pedido(ref, Canal.WHATSAPP, ahora, EstadoPedido.PAGADO, items,
                    new Cliente(nombre, "", Json.texto(s, "telefono", ""), "", ""),
                    new Pago(Json.texto(s, "metodo", "TRANSFERENCIA"), EstadoPago.APPROVED, "MANUAL-" + ref, ahora), null, null);
            p.anotar(ahora, "Venta registrada desde WhatsApp por el equipo. Inventario descontado.");
            db.agregarPedido(p);
            return Json.mapa("pedido", p);
        });
    }

    public Map<String, Object> cambiarEstado(String ref, Map<String, Object> s) {
        EstadoPedido nuevo;
        try {
            nuevo = ConCodigo.desdeCodigo(EstadoPedido.class, Json.texto(s, "estado", ""));
        } catch (IllegalArgumentException e) {
            throw NegocioException.solicitudInvalida("Estado desconocido.");
        }
        return ctx.escribir(db -> {
            Pedido p = db.pedido(ref).orElseThrow(() -> NegocioException.noEncontrado("Pedido no encontrado."));
            p.cambiarEstadoManual(nuevo, Json.texto(s, "guia"), ctx.ahora());
            return Json.mapa("pedido", p);
        });
    }

    public Map<String, Object> revisarArte(String ref, Map<String, Object> s) {
        return ctx.escribir(db -> {
            Pedido p = db.pedido(ref).filter(x -> x.getArte() != null)
                    .orElseThrow(() -> NegocioException.noEncontrado("Pedido sin arte para revisar."));
            if (p.getEstado() != EstadoPedido.ARTE_PENDIENTE)
                throw NegocioException.conflicto("El arte solo se revisa cuando el pedido está pagado y pendiente de aprobación.");
            long ahora = ctx.ahora();
            if (Json.booleano(s, "aprobar")) {
                p.getArte().aprobar();
                p.pasarA(EstadoPedido.EN_PRODUCCION);
                p.anotar(ahora, "Arte aprobado. Pedido enviado a estampado.");
            } else {
                String nota = Json.texto(s, "nota", "").trim();
                if (nota.isEmpty()) throw NegocioException.solicitudInvalida("Escribe qué debe corregir el cliente.");
                p.getArte().pedirCambios(nota);
                p.anotar(ahora, "Se pidieron cambios al cliente: " + nota);
            }
            return Json.mapa("pedido", p);
        });
    }

    public void reiniciarDatos() { ctx.reiniciar(); }
}
