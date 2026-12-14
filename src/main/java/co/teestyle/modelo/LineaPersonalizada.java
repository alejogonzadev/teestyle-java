package co.teestyle.modelo;

import co.teestyle.util.Json;

import java.util.Map;

/** Línea de una camiseta personalizada: descuenta una camiseta lisa y lleva el arte del cliente. */
public class LineaPersonalizada extends LineaCarrito {
    public static final long PRECIO = 55_000;

    private final String skuLisa;
    private final ArteCliente arte;

    public LineaPersonalizada(String lineId, PrendaLisa lisa, int cantidad, ArteCliente arte) {
        this(lineId, lisa.getSku(), lisa.getTalla(), lisa.getColor(), cantidad, PRECIO, arte);
    }

    public LineaPersonalizada(String lineId, String skuLisa, String talla, String color, int cantidad, long precio, ArteCliente arte) {
        super(lineId, talla, color, cantidad, precio);
        this.skuLisa = skuLisa;
        this.arte = arte;
    }

    @Override public String skuInventario() { return skuLisa; }
    @Override public String tipo() { return "personalizada"; }
    @Override public String nombre() { return "Camiseta personalizada"; }

    public ArteCliente getArte() { return arte; }

    @Override
    public Map<String, Object> aJson() {
        Map<String, Object> m = base();
        m.put("sku", "PERS-" + skuLisa);
        m.put("skuLisa", skuLisa);
        m.put("arte", arte);
        return m;
    }

    public static LineaPersonalizada desdeJson(Map<String, Object> m) {
        return new LineaPersonalizada(Json.texto(m, "lineId"), Json.texto(m, "skuLisa"), Json.texto(m, "talla"),
                Json.texto(m, "color"), (int) Json.largo(m, "qty", 1), Json.largo(m, "precio", PRECIO),
                ArteCliente.desdeJson(Json.objeto(m, "arte")));
    }
}
