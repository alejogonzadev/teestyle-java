package co.teestyle.modelo;

import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/**
 * Renglón del carrito o del pedido. Es abstracta: cada subclase sabe de qué ítem
 * de inventario descuenta (polimorfismo en {@link #skuInventario()}).
 */
public abstract class LineaCarrito implements JsonSerializable {
    protected final String lineId;
    protected final String talla;
    protected final String color;
    protected final int cantidad;
    protected final long precio;

    protected LineaCarrito(String lineId, String talla, String color, int cantidad, long precio) {
        this.lineId = lineId;
        this.talla = talla;
        this.color = color;
        this.cantidad = cantidad;
        this.precio = precio;
    }

    /** SKU del inventario que se reserva y se descuenta por esta línea. */
    public abstract String skuInventario();

    public abstract String tipo();

    public abstract String nombre();

    public long subtotal() { return cantidad * precio; }

    protected Map<String, Object> base() {
        return Json.mapa("lineId", lineId, "tipo", tipo(), "nombre", nombre(), "talla", talla, "color", color,
                "qty", cantidad, "precio", precio);
    }

    /** Fábrica: reconstruye la subclase correcta según el campo "tipo". */
    public static LineaCarrito desdeJson(Map<String, Object> m) {
        return "personalizada".equals(Json.texto(m, "tipo")) ? LineaPersonalizada.desdeJson(m) : LineaProducto.desdeJson(m);
    }

    public String getLineId() { return lineId; }
    public int getCantidad() { return cantidad; }
    public String getTalla() { return talla; }
    public String getColor() { return color; }
    public long getPrecio() { return precio; }
}
