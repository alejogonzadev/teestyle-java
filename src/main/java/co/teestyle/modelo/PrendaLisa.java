package co.teestyle.modelo;

import co.teestyle.util.Json;

import java.util.Map;

/** Camiseta sin estampar que se consume al vender una camiseta personalizada. */
public class PrendaLisa extends ItemInventario {

    public PrendaLisa(String sku, String talla, String color, int stock, int reservado) {
        super(sku, talla, color, stock, reservado);
    }

    public static String skuPara(String color, String talla) {
        String c = color == null ? "" : color.toUpperCase();
        return "LISA-" + (c.length() > 3 ? c.substring(0, 3) : c) + "-" + talla;
    }

    @Override public String nombreParaInventario() { return "Camiseta lisa (para personalizar)"; }
    @Override public String grupo() { return "lisa"; }
    @Override public String tipo() { return "insumo"; }

    public Map<String, Object> vistaTienda() {
        return Json.mapa("sku", sku, "talla", talla, "color", color, "disponible", disponible());
    }

    public static PrendaLisa desdeJson(Map<String, Object> m) {
        return new PrendaLisa(Json.texto(m, "sku"), Json.texto(m, "talla"), Json.texto(m, "color"),
                (int) Json.largo(m, "stock", 0), (int) Json.largo(m, "reservado", 0));
    }
}
