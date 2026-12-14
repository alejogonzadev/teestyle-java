package co.teestyle.modelo;

import co.teestyle.util.Json;

import java.util.Map;

/** Línea de una camiseta del catálogo. */
public class LineaProducto extends LineaCarrito {
    private final String sku;
    private final String productoId;
    private final String nombre;
    private final String diseno;

    public LineaProducto(String lineId, VarianteProducto v, int cantidad) {
        this(lineId, v.getSku(), v.getProducto().getId(), v.getProducto().getNombre(), v.getTalla(), v.getColor(),
                cantidad, v.getProducto().getPrecio(), v.getProducto().getDiseno());
    }

    public LineaProducto(String lineId, String sku, String productoId, String nombre, String talla, String color,
                         int cantidad, long precio, String diseno) {
        super(lineId, talla, color, cantidad, precio);
        this.sku = sku;
        this.productoId = productoId;
        this.nombre = nombre;
        this.diseno = diseno;
    }

    @Override public String skuInventario() { return sku; }
    @Override public String tipo() { return "producto"; }
    @Override public String nombre() { return nombre; }

    @Override
    public Map<String, Object> aJson() {
        Map<String, Object> m = base();
        m.put("sku", sku);
        m.put("productoId", productoId);
        m.put("diseno", diseno);
        return m;
    }

    public static LineaProducto desdeJson(Map<String, Object> m) {
        return new LineaProducto(Json.texto(m, "lineId"), Json.texto(m, "sku"), Json.texto(m, "productoId"),
                Json.texto(m, "nombre"), Json.texto(m, "talla"), Json.texto(m, "color"),
                (int) Json.largo(m, "qty", 1), Json.largo(m, "precio", 0), Json.texto(m, "diseno"));
    }
}
