package co.teestyle.persistencia;

import co.teestyle.modelo.Canal;
import co.teestyle.modelo.Cliente;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.modelo.EstadoPedido;
import co.teestyle.modelo.LineaCarrito;
import co.teestyle.modelo.LineaProducto;
import co.teestyle.modelo.Pago;
import co.teestyle.modelo.Pedido;
import co.teestyle.modelo.PrendaLisa;
import co.teestyle.modelo.Producto;
import co.teestyle.modelo.TipoProducto;
import co.teestyle.modelo.VarianteProducto;

import java.util.ArrayList;
import java.util.List;

/** Datos iniciales de demostración: catálogo, camisetas lisas y algunos pedidos históricos. */
public final class Semilla {
    private static final String[] TALLAS = {"S", "M", "L", "XL"};
    private static final long DIA = 86_400_000L;

    private Semilla() { }

    public static BaseDatos crear(long ahora) {
        BaseDatos db = new BaseDatos();
        db.productos.add(producto("P01", "Montaña Andina", "Raíces", TipoProducto.CATALOGO, 59000, "montana",
                "Cordillera en línea fina. Algodón peinado 180 g.", "MON", new String[]{"Blanco", "Negro"}, new int[][]{{6, 9, 8, 4}, {5, 7, 6, 3}}));
        db.productos.add(producto("P02", "Café de Origen", "Raíces", TipoProducto.CATALOGO, 59000, "cafe",
                "Homenaje a la zona cafetera. Estampado en serigrafía.", "CAF", new String[]{"Arena", "Blanco"}, new int[][]{{4, 6, 6, 2}, {3, 5, 4, 2}}));
        db.productos.add(producto("P03", "Bogotá Lluvia", "Ciudades", TipoProducto.CATALOGO, 62000, "lluvia",
                "Para los días de sombrilla y tinto.", "BOG", new String[]{"Gris"}, new int[][]{{5, 8, 7, 3}}));
        db.productos.add(producto("P04", "Colibrí", "Fauna", TipoProducto.CATALOGO, 62000, "colibri",
                "Ilustración original a tres tintas.", "COL", new String[]{"Blanco", "Verde"}, new int[][]{{4, 6, 5, 2}, {2, 4, 3, 1}}));
        db.productos.add(producto("P05", "Noche de Barranquilla", "Edición limitada", TipoProducto.LIMITADA, 79000, "carnaval",
                "Edición limitada y numerada. Cuando se acaba, no vuelve.", "BAQ", new String[]{"Negro"}, new int[][]{{2, 10, 4, 2}}));
        db.productos.add(producto("P06", "Ciclovía", "Edición limitada", TipoProducto.LIMITADA, 79000, "bici",
                "Edición limitada de domingo. 20 unidades en total.", "CIC", new String[]{"Blanco"}, new int[][]{{4, 7, 6, 3}}));

        int[] stockLisas = {8, 12, 10, 5};
        for (String color : new String[]{"Blanco", "Negro", "Gris"}) {
            for (int i = 0; i < TALLAS.length; i++) {
                db.prendasLisas.add(new PrendaLisa(PrendaLisa.skuPara(color, TALLAS[i]), TALLAS[i], color, stockLisas[i], 0));
            }
        }

        db.pedidos.add(historico("TS-10025", "Sara Vélez", Canal.WHATSAPP, ahora - DIA, EstadoPedido.PAGADO, "TRANSFERENCIA",
                linea("MON-NEG-L", "P01", "Montaña Andina", "L", "Negro", 1, 59000, "montana")));
        db.pedidos.add(historico("TS-10024", "Julián Mora", Canal.WEB, ahora - 2 * DIA, EstadoPedido.PAGADO, "NEQUI",
                linea("CIC-BLA-M", "P06", "Ciclovía", "M", "Blanco", 1, 79000, "bici")));
        db.pedidos.add(historico("TS-10023", "Camila Pérez", Canal.WEB, ahora - 3 * DIA, EstadoPedido.DESPACHADO, "PSE",
                linea("CAF-ARE-S", "P02", "Café de Origen", "S", "Arena", 1, 59000, "cafe"),
                linea("BOG-GRI-M", "P03", "Bogotá Lluvia", "M", "Gris", 1, 62000, "lluvia")));
        db.pedidos.add(historico("TS-10022", "Andrés Ríos", Canal.WHATSAPP, ahora - 5 * DIA, EstadoPedido.DESPACHADO, "TRANSFERENCIA",
                linea("COL-BLA-L", "P04", "Colibrí", "L", "Blanco", 2, 62000, "colibri")));
        db.pedidos.add(historico("TS-10021", "Laura Gómez", Canal.WEB, ahora - 6 * DIA, EstadoPedido.DESPACHADO, "CARD",
                linea("MON-BLA-M", "P01", "Montaña Andina", "M", "Blanco", 1, 59000, "montana")));
        db.consecutivo = 10026;
        return db;
    }

    private static Producto producto(String id, String nombre, String coleccion, TipoProducto tipo, long precio, String diseno,
                                     String descripcion, String prefijo, String[] colores, int[][] stocks) {
        Producto p = new Producto(id, nombre, coleccion, tipo, precio, diseno, descripcion);
        for (int c = 0; c < colores.length; c++) {
            String abrev = colores[c].toUpperCase().substring(0, 3);
            for (int t = 0; t < TALLAS.length; t++) {
                p.agregarVariante(new VarianteProducto(prefijo + "-" + abrev + "-" + TALLAS[t], TALLAS[t], colores[c], stocks[c][t], 0));
            }
        }
        return p;
    }

    private static LineaCarrito linea(String sku, String productoId, String nombre, String talla, String color, int qty, long precio, String diseno) {
        return new LineaProducto("L" + sku, sku, productoId, nombre, talla, color, qty, precio, diseno);
    }

    private static Pedido historico(String ref, String nombre, Canal canal, long fecha, EstadoPedido estado, String metodo, LineaCarrito... lineas) {
        Pedido p = new Pedido(ref, canal, fecha, estado, new ArrayList<>(List.of(lineas)), new Cliente(nombre, "", "", "", "Medellín"),
                new Pago(metodo, EstadoPago.APPROVED, "HIST-" + ref, fecha), null, null);
        p.anotar(fecha, "Pedido registrado (dato de ejemplo)");
        return p;
    }
}
