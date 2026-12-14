package co.teestyle.modelo;

import co.teestyle.util.Json;

import java.util.Map;

/** Una combinación talla + color de un producto del catálogo. */
public class VarianteProducto extends ItemInventario {
    private Producto producto;

    public VarianteProducto(String sku, String talla, String color, int stock, int reservado) {
        super(sku, talla, color, stock, reservado);
    }

    void asignarProducto(Producto p) { this.producto = p; }

    public Producto getProducto() { return producto; }

    @Override public String nombreParaInventario() { return producto.getNombre(); }
    @Override public String grupo() { return "terminado"; }
    @Override public String tipo() { return producto.getTipo().codigo(); }

    /** Vista pública para la tienda: no revela el stock físico ni lo reservado. */
    public Map<String, Object> vistaTienda() {
        return Json.mapa("sku", sku, "talla", talla, "color", color, "disponible", disponible());
    }

    public static VarianteProducto desdeJson(Map<String, Object> m) {
        return new VarianteProducto(Json.texto(m, "sku"), Json.texto(m, "talla"), Json.texto(m, "color"),
                (int) Json.largo(m, "stock", 0), (int) Json.largo(m, "reservado", 0));
    }
}
