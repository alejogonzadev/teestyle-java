package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Diseño del catálogo con sus variantes de talla y color. */
public class Producto implements JsonSerializable {
    private final String id;
    private final String nombre;
    private final String coleccion;
    private final TipoProducto tipo;
    private final long precio;
    private final String diseno;
    private final String descripcion;
    private final List<VarianteProducto> variantes = new ArrayList<>();

    public Producto(String id, String nombre, String coleccion, TipoProducto tipo, long precio, String diseno, String descripcion) {
        this.id = id;
        this.nombre = nombre;
        this.coleccion = coleccion;
        this.tipo = tipo;
        this.precio = precio;
        this.diseno = diseno;
        this.descripcion = descripcion;
    }

    public void agregarVariante(VarianteProducto v) {
        v.asignarProducto(this);
        variantes.add(v);
    }

    public Map<String, Object> vistaTienda() {
        return Json.mapa("id", id, "nombre", nombre, "coleccion", coleccion, "tipo", tipo, "precio", precio,
                "diseno", diseno, "descripcion", descripcion,
                "variantes", variantes.stream().map(VarianteProducto::vistaTienda).toList());
    }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("id", id, "nombre", nombre, "coleccion", coleccion, "tipo", tipo, "precio", precio,
                "diseno", diseno, "descripcion", descripcion, "variantes", variantes);
    }

    public static Producto desdeJson(Map<String, Object> m) {
        Producto p = new Producto(Json.texto(m, "id"), Json.texto(m, "nombre"), Json.texto(m, "coleccion"),
                ConCodigo.desdeCodigo(TipoProducto.class, Json.texto(m, "tipo")), Json.largo(m, "precio", 0),
                Json.texto(m, "diseno"), Json.texto(m, "descripcion"));
        for (Map<String, Object> v : Json.lista(m, "variantes")) p.agregarVariante(VarianteProducto.desdeJson(v));
        return p;
    }

    public String getId() { return id; }
    public String getNombre() { return nombre; }
    public TipoProducto getTipo() { return tipo; }
    public long getPrecio() { return precio; }
    public String getDiseno() { return diseno; }
    public List<VarianteProducto> getVariantes() { return Collections.unmodifiableList(variantes); }
}
