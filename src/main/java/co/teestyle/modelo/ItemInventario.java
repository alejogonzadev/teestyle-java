package co.teestyle.modelo;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.Map;

/**
 * Clase base de todo lo que tiene existencias: una variante de producto terminado
 * o una camiseta lisa que se usa para personalizar.
 * Encapsula la regla central del proyecto: nunca se reserva más de lo disponible.
 */
public abstract class ItemInventario implements JsonSerializable {
    public static final int UMBRAL_STOCK_BAJO = 3;

    protected final String sku;
    protected final String talla;
    protected final String color;
    protected int stock;
    protected int reservado;

    protected ItemInventario(String sku, String talla, String color, int stock, int reservado) {
        this.sku = sku;
        this.talla = talla;
        this.color = color;
        this.stock = stock;
        this.reservado = reservado;
    }

    /** Unidades que se pueden ofrecer: físicas menos las apartadas en carritos. */
    public int disponible() { return stock - reservado; }

    /** Aparta unidades si alcanzan. Devuelve false si no hay suficientes. */
    public boolean reservar(int cantidad) {
        if (cantidad <= 0 || disponible() < cantidad) return false;
        reservado += cantidad;
        return true;
    }

    /** Devuelve al disponible unidades que estaban apartadas. */
    public void liberar(int cantidad) { reservado = Math.max(0, reservado - cantidad); }

    /** Convierte una reserva en venta: sale del reservado y del stock físico. */
    public void confirmarVenta(int cantidad) {
        reservado = Math.max(0, reservado - cantidad);
        stock = Math.max(0, stock - cantidad);
    }

    /** Ajuste por conteo físico. No permite dejar el stock por debajo de lo reservado. */
    public int fijarStock(int nuevo) {
        if (nuevo < 0 || nuevo > 999) throw NegocioException.solicitudInvalida("El stock debe ser un número entre 0 y 999.");
        if (nuevo < reservado) throw NegocioException.conflicto("No puedes dejar el stock por debajo de lo reservado en carritos (" + reservado + ").");
        int delta = nuevo - stock;
        stock = nuevo;
        return delta;
    }

    /** Solo para las pruebas automáticas. */
    public void prepararParaPrueba(int nuevoStock) { stock = nuevoStock; reservado = 0; }

    public boolean stockBajo() { return disponible() <= UMBRAL_STOCK_BAJO; }

    /** Nombre que se muestra en el inventario. */
    public abstract String nombreParaInventario();

    /** "terminado" o "lisa". */
    public abstract String grupo();

    /** "catalogo", "limitada" o "insumo". */
    public abstract String tipo();

    public Map<String, Object> filaInventario() {
        return Json.mapa("grupo", grupo(), "sku", sku, "producto", nombreParaInventario(), "tipo", tipo(),
                "talla", talla, "color", color, "stock", stock, "reservado", reservado,
                "disponible", disponible(), "bajo", stockBajo());
    }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("sku", sku, "talla", talla, "color", color, "stock", stock, "reservado", reservado);
    }

    public String getSku() { return sku; }
    public String getTalla() { return talla; }
    public String getColor() { return color; }
    public int getStock() { return stock; }
    public int getReservado() { return reservado; }
}
