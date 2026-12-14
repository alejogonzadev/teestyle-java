package co.teestyle.servicio;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.excepciones.SinExistenciasException;
import co.teestyle.modelo.ItemInventario;
import co.teestyle.modelo.MovimientoInventario;
import co.teestyle.persistencia.BaseDatos;

/**
 * Operaciones de inventario. Se llaman siempre dentro de {@code ContextoDatos.escribir},
 * por eso no hacen bloqueo propio.
 */
public class InventarioService {

    public ItemInventario item(BaseDatos db, String sku) {
        return db.itemInventario(sku).orElseThrow(() -> NegocioException.noEncontrado("SKU no encontrado."));
    }

    /** Reserva o lanza {@link SinExistenciasException} con el mensaje que verá el cliente. */
    public void reservar(BaseDatos db, ItemInventario item, int cantidad, String mensajeSiNoHay) {
        if (!item.reservar(cantidad)) throw new SinExistenciasException(mensajeSiNoHay, item.disponible());
    }

    public void liberar(BaseDatos db, String sku, int cantidad) {
        db.itemInventario(sku).ifPresent(i -> i.liberar(cantidad));
    }

    public void confirmarVenta(BaseDatos db, String sku, int cantidad, String ref, String motivo, long ahora) {
        db.itemInventario(sku).ifPresent(i -> {
            i.confirmarVenta(cantidad);
            db.registrarMovimiento(new MovimientoInventario(ahora, sku, -cantidad, motivo, ref));
        });
    }

    public int ajustar(BaseDatos db, String sku, int nuevoStock, String motivo, long ahora) {
        ItemInventario i = item(db, sku);
        int delta = i.fijarStock(nuevoStock);
        db.registrarMovimiento(new MovimientoInventario(ahora, sku, delta, motivo, ""));
        return delta;
    }
}
