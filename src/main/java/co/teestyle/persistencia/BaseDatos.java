package co.teestyle.persistencia;

import co.teestyle.modelo.Carrito;
import co.teestyle.modelo.ItemInventario;
import co.teestyle.modelo.MovimientoInventario;
import co.teestyle.modelo.Pedido;
import co.teestyle.modelo.PrendaLisa;
import co.teestyle.modelo.Producto;
import co.teestyle.modelo.VarianteProducto;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Estado completo de la tienda en memoria. Se guarda y se carga como un documento JSON. */
public class BaseDatos implements JsonSerializable {
    public static final int VERSION = 2;
    private static final int MAX_MOVIMIENTOS = 300;

    final List<Producto> productos = new ArrayList<>();
    final List<PrendaLisa> prendasLisas = new ArrayList<>();
    final Map<String, Carrito> carritos = new LinkedHashMap<>();
    final List<Pedido> pedidos = new ArrayList<>(); // el más reciente primero
    final Map<String, Long> eventosProcesados = new LinkedHashMap<>();
    final List<MovimientoInventario> movimientos = new ArrayList<>(); // el más reciente primero
    final Map<String, Long> sesiones = new LinkedHashMap<>();
    long consecutivo = 10026;

    // ---------- consultas ----------
    public List<Producto> productos() { return productos; }
    public List<PrendaLisa> prendasLisas() { return prendasLisas; }
    public Map<String, Carrito> carritos() { return carritos; }
    public List<Pedido> pedidos() { return pedidos; }
    public Map<String, Long> eventosProcesados() { return eventosProcesados; }
    public List<MovimientoInventario> movimientos() { return movimientos; }
    public Map<String, Long> sesiones() { return sesiones; }

    public Optional<VarianteProducto> variante(String sku) {
        for (Producto p : productos) for (VarianteProducto v : p.getVariantes()) if (v.getSku().equals(sku)) return Optional.of(v);
        return Optional.empty();
    }

    public Optional<PrendaLisa> prendaLisa(String sku) {
        return prendasLisas.stream().filter(p -> p.getSku().equals(sku)).findFirst();
    }

    /** Busca un ítem de inventario sin importar si es variante o camiseta lisa. */
    public Optional<ItemInventario> itemInventario(String sku) {
        Optional<VarianteProducto> v = variante(sku);
        if (v.isPresent()) return Optional.of(v.get());
        return prendaLisa(sku).map(p -> p);
    }

    public List<ItemInventario> todoElInventario() {
        List<ItemInventario> l = new ArrayList<>();
        productos.forEach(p -> l.addAll(p.getVariantes()));
        l.addAll(prendasLisas);
        return l;
    }

    public Optional<Pedido> pedido(String ref) {
        return pedidos.stream().filter(p -> p.getRef().equals(ref)).findFirst();
    }

    // ---------- cambios ----------
    public String siguienteReferencia() { return "TS-" + (consecutivo++); }

    public void agregarPedido(Pedido p) { pedidos.add(0, p); }

    public void registrarMovimiento(MovimientoInventario m) {
        movimientos.add(0, m);
        while (movimientos.size() > MAX_MOVIMIENTOS) movimientos.remove(movimientos.size() - 1);
    }

    // ---------- JSON ----------
    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("version", VERSION, "productos", productos, "prendaLisa", prendasLisas, "carritos", carritos,
                "pedidos", pedidos, "eventosProcesados", eventosProcesados, "movimientos", movimientos,
                "consecutivo", consecutivo, "sesiones", sesiones);
    }

    public static BaseDatos desdeJson(Map<String, Object> m) {
        BaseDatos db = new BaseDatos();
        for (Map<String, Object> p : Json.lista(m, "productos")) db.productos.add(Producto.desdeJson(p));
        for (Map<String, Object> p : Json.lista(m, "prendaLisa")) db.prendasLisas.add(PrendaLisa.desdeJson(p));
        Map<String, Object> cs = Json.objeto(m, "carritos");
        if (cs != null) for (String k : cs.keySet()) db.carritos.put(k, Carrito.desdeJson(Json.objeto(cs, k)));
        for (Map<String, Object> p : Json.lista(m, "pedidos")) db.pedidos.add(Pedido.desdeJson(p));
        copiarLargos(Json.objeto(m, "eventosProcesados"), db.eventosProcesados);
        copiarLargos(Json.objeto(m, "sesiones"), db.sesiones);
        for (Map<String, Object> mv : Json.lista(m, "movimientos")) db.movimientos.add(MovimientoInventario.desdeJson(mv));
        db.consecutivo = Json.largo(m, "consecutivo", 10026);
        return db;
    }

    private static void copiarLargos(Map<String, Object> origen, Map<String, Long> destino) {
        if (origen == null) return;
        origen.forEach((k, v) -> destino.put(k, ((Number) v).longValue()));
    }
}
