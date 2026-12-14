package co.teestyle.servicio;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.modelo.ArteCliente;
import co.teestyle.modelo.Carrito;
import co.teestyle.modelo.EstadoCarrito;
import co.teestyle.modelo.EstadoPedido;
import co.teestyle.modelo.LineaCarrito;
import co.teestyle.modelo.LineaPersonalizada;
import co.teestyle.modelo.LineaProducto;
import co.teestyle.modelo.PrendaLisa;
import co.teestyle.modelo.VarianteProducto;
import co.teestyle.persistencia.BaseDatos;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.util.Ids;
import co.teestyle.util.Json;

import java.util.Iterator;
import java.util.Map;

/** Casos de uso del carrito: agregar con reserva, quitar, consultar y liberar reservas vencidas. */
public class CarritoService {
    private static final int MAX_POR_LINEA = 5;
    private static final int MAX_BYTES_IMAGEN = 700_000;

    private final ContextoDatos ctx;
    private final InventarioService inventario;
    private final long reservaMs;

    public CarritoService(ContextoDatos ctx, InventarioService inventario, long reservaMs) {
        this.ctx = ctx;
        this.inventario = inventario;
        this.reservaMs = reservaMs;
    }

    public long getReservaMs() { return reservaMs; }

    public Map<String, Object> agregar(Map<String, Object> solicitud) {
        long qtyLarga = Json.largo(solicitud, "qty", 1);
        if (qtyLarga < 1 || qtyLarga > MAX_POR_LINEA) throw NegocioException.solicitudInvalida("La cantidad debe estar entre 1 y 5.");
        int qty = (int) qtyLarga;
        return ctx.escribir(db -> {
            long ahora = ctx.ahora();
            Carrito c = carritoActivoOCrear(db, Json.texto(solicitud, "cartId"), ahora);
            LineaCarrito linea = Json.booleano(solicitud, "personalizada")
                    ? lineaPersonalizada(db, Json.objeto(solicitud, "arte"), qty)
                    : lineaProducto(db, Json.texto(solicitud, "sku"), qty);
            c.agregar(linea, ahora + reservaMs);
            return Json.mapa("cartId", c.getId(), "carrito", c.vista(ahora));
        });
    }

    private Carrito carritoActivoOCrear(BaseDatos db, String cartId, long ahora) {
        Carrito c = cartId == null ? null : db.carritos().get(cartId);
        if (c != null && c.getEstado() == EstadoCarrito.ACTIVO) return c;
        Carrito nuevo = new Carrito(Ids.nuevo("C"), ahora, ahora + reservaMs);
        db.carritos().put(nuevo.getId(), nuevo);
        return nuevo;
    }

    private LineaCarrito lineaProducto(BaseDatos db, String sku, int qty) {
        VarianteProducto v = db.variante(sku == null ? "" : sku).orElseThrow(() -> NegocioException.noEncontrado("Producto no encontrado."));
        inventario.reservar(db, v, qty, "Lo sentimos: ya no quedan unidades de " + v.getProducto().getNombre() + " talla " + v.getTalla() + ".");
        return new LineaProducto(Ids.nuevo("L"), v, qty);
    }

    private LineaCarrito lineaPersonalizada(BaseDatos db, Map<String, Object> arteJson, int qty) {
        Map<String, Object> a = arteJson == null ? Map.of() : arteJson;
        String talla = Json.texto(a, "talla", ""), color = Json.texto(a, "color", "");
        PrendaLisa lisa = db.prendaLisa(PrendaLisa.skuPara(color, talla))
                .orElseThrow(() -> NegocioException.solicitudInvalida("Combinación de talla y color no disponible para personalizar."));
        String texto = Json.texto(a, "texto", "").trim();
        String imagen = Json.texto(a, "imagen");
        if (texto.isEmpty() && imagen == null) throw NegocioException.solicitudInvalida("Escribe un texto o sube una imagen para personalizar.");
        if (imagen != null && imagen.length() > MAX_BYTES_IMAGEN) throw NegocioException.solicitudInvalida("La imagen es muy pesada. Usa una de menos de 500 KB.");
        inventario.reservar(db, lisa, qty, "Ya no quedan camisetas lisas " + color + " talla " + talla + " para personalizar.");
        String colorTexto = Json.texto(a, "colorTexto", "");
        ArteCliente arte = new ArteCliente(texto.length() > 40 ? texto.substring(0, 40) : texto,
                colorTexto.isBlank() ? "#1d1b2f" : colorTexto, imagen, Json.texto(a, "posicion", "centro"));
        return new LineaPersonalizada(Ids.nuevo("L"), lisa, qty, arte);
    }

    public Map<String, Object> quitar(String cartId, String lineId) {
        return ctx.escribir(db -> {
            Carrito c = db.carritos().get(cartId);
            if (c == null || c.getEstado() != EstadoCarrito.ACTIVO) throw NegocioException.noEncontrado("El carrito ya no está activo.");
            LineaCarrito l = c.quitar(lineId).orElseThrow(() -> NegocioException.noEncontrado("Línea no encontrada."));
            inventario.liberar(db, l.skuInventario(), l.getCantidad());
            return Json.mapa("carrito", c.vista(ctx.ahora()));
        });
    }

    public Map<String, Object> consultar(String cartId) {
        return ctx.leer(db -> {
            Carrito c = db.carritos().get(cartId);
            if (c == null) throw NegocioException.noEncontrado("Carrito no encontrado.");
            return Json.mapa("carrito", c.vista(ctx.ahora()));
        });
    }

    /** Devuelve al inventario las unidades de un carrito. Requiere estar dentro de una escritura. */
    public void liberarCarrito(BaseDatos db, Carrito c, String motivo) {
        if (c == null || !c.getEstado().retieneUnidades()) return;
        for (LineaCarrito l : c.getItems()) inventario.liberar(db, l.skuInventario(), l.getCantidad());
        c.marcarLiberado(motivo);
    }

    /**
     * Libera las reservas vencidas, cancela los pedidos que no se pagaron a tiempo,
     * borra carritos viejos y sesiones vencidas. Devuelve true si cambió algo.
     */
    public boolean barrer() {
        long ahora = ctx.ahora();
        boolean hayTrabajo = ctx.leer(db -> db.carritos().values().stream().anyMatch(c -> c.vencido(ahora) || (!c.getEstado().retieneUnidades() && ahora - c.getExpira() > 86_400_000L))
                || db.sesiones().values().stream().anyMatch(v -> v < ahora));
        if (!hayTrabajo) return false;
        return ctx.escribirSiCambia(db -> {
            boolean cambio = false;
            Iterator<Carrito> it = db.carritos().values().iterator();
            while (it.hasNext()) {
                Carrito c = it.next();
                if (c.vencido(ahora)) {
                    liberarCarrito(db, c, "Reserva vencida (" + (reservaMs / 60000) + " min)");
                    if (c.getPedidoRef() != null) {
                        db.pedido(c.getPedidoRef()).filter(p -> p.getEstado() == EstadoPedido.PENDIENTE_PAGO).ifPresent(p -> {
                            p.pasarA(EstadoPedido.CANCELADO);
                            p.anotar(ahora, "Cancelado: el pago no se completó a tiempo. Se liberaron las unidades.");
                        });
                    }
                    cambio = true;
                } else if (!c.getEstado().retieneUnidades() && ahora - c.getExpira() > 86_400_000L) {
                    it.remove();
                    cambio = true;
                }
            }
            if (db.sesiones().values().removeIf(v -> v < ahora)) cambio = true;
            return cambio;
        });
    }
}
