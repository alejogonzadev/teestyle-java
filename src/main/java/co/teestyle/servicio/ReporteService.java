package co.teestyle.servicio;

import co.teestyle.modelo.Canal;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.modelo.ItemInventario;
import co.teestyle.modelo.LineaCarrito;
import co.teestyle.modelo.Pedido;
import co.teestyle.persistencia.BaseDatos;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.util.Json;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Indicadores del panel: resumen, reportes de ventas y conciliación de pagos. */
public class ReporteService {
    private static final ZoneId ZONA = ZoneId.of("America/Bogota");
    private final ContextoDatos ctx;

    public ReporteService(ContextoDatos ctx) { this.ctx = ctx; }

    private static List<Pedido> pagados(BaseDatos db) {
        return db.pedidos().stream().filter(p -> p.getPago().getEstado() == EstadoPago.APPROVED && !p.isRequiereRevision()).toList();
    }

    public Map<String, Object> resumen() {
        return ctx.leer(db -> {
            long ahora = ctx.ahora();
            long inicioHoy = LocalDate.now(ZONA).atStartOfDay(ZONA).toInstant().toEpochMilli();
            List<Pedido> pagados = pagados(db);
            List<Pedido> hoy = pagados.stream().filter(p -> p.getFecha() >= inicioHoy).toList();
            List<ItemInventario> inv = db.todoElInventario();
            return Json.mapa(
                    "ventasHoy", hoy.stream().mapToLong(Pedido::getTotal).sum(),
                    "pedidosHoy", hoy.size(),
                    "ventas7d", pagados.stream().filter(p -> p.getFecha() >= ahora - 7 * 86_400_000L).mapToLong(Pedido::getTotal).sum(),
                    "porDespachar", db.pedidos().stream().filter(p -> switch (p.getEstado()) { case PAGADO, EN_PRODUCCION -> true; default -> false; }).count(),
                    "artesPendientes", db.pedidos().stream().filter(p -> p.getEstado().codigo().equals("arte_pendiente")).count(),
                    "reservasActivas", db.carritos().values().stream().filter(c -> c.getEstado().retieneUnidades()).count(),
                    "unidadesReservadas", inv.stream().mapToInt(ItemInventario::getReservado).sum(),
                    "stockBajo", inv.stream().filter(ItemInventario::stockBajo).map(ItemInventario::filaInventario).toList(),
                    "movimientos", db.movimientos().stream().limit(8).toList());
        });
    }

    public Map<String, Object> reportes() {
        return ctx.leer(db -> {
            List<Pedido> pagados = pagados(db);
            Map<String, Map<String, Object>> porProducto = new LinkedHashMap<>();
            Map<String, Long> porCanal = new LinkedHashMap<>();
            porCanal.put(Canal.WEB.codigo(), 0L);
            porCanal.put(Canal.WHATSAPP.codigo(), 0L);
            Map<String, Long> porMetodo = new LinkedHashMap<>();
            for (Pedido p : pagados) {
                porCanal.merge(p.getCanal().codigo(), p.getTotal(), Long::sum);
                porMetodo.merge(String.valueOf(p.getPago().getMetodo()), p.getTotal(), Long::sum);
                for (LineaCarrito l : p.getItems()) {
                    Map<String, Object> fila = porProducto.computeIfAbsent(l.nombre(), k -> Json.mapa("producto", k, "unidades", 0L, "valor", 0L));
                    fila.put("unidades", (Long) fila.get("unidades") + l.getCantidad());
                    fila.put("valor", (Long) fila.get("valor") + l.subtotal());
                }
            }
            List<Map<String, Object>> filas = new ArrayList<>(porProducto.values());
            filas.sort(Comparator.comparingLong((Map<String, Object> f) -> (Long) f.get("valor")).reversed());
            return Json.mapa("totalVentas", pagados.stream().mapToLong(Pedido::getTotal).sum(), "pedidos", pagados.size(),
                    "porProducto", filas, "porCanal", porCanal, "porMetodo", porMetodo);
        });
    }

    public Map<String, Object> conciliacion() {
        return ctx.leer(db -> Json.mapa("filas", db.pedidos().stream().filter(p -> p.getCanal() == Canal.WEB).map(p -> {
            boolean cuadra = (p.getPago().getEstado() == EstadoPago.APPROVED) == p.getEstado().cobrado() && !p.isRequiereRevision();
            return Json.mapa("ref", p.getRef(), "fecha", p.getFecha(), "total", p.getTotal(), "estadoPedido", p.getEstado(),
                    "estadoPago", p.getPago().getEstado(), "metodo", p.getPago().getMetodo(), "transaccion", p.getPago().getTransaccionId(),
                    "cuadra", cuadra);
        }).toList()));
    }
}
