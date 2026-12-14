package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Carrito de compras: agrupa líneas cuyas unidades quedan reservadas hasta {@code expira}. */
public class Carrito implements JsonSerializable {
    private final String id;
    private EstadoCarrito estado;
    private final List<LineaCarrito> items = new ArrayList<>();
    private final long creado;
    private long expira;
    private String pedidoRef;
    private String motivoLiberacion;

    public Carrito(String id, long creado, long expira) {
        this.id = id;
        this.creado = creado;
        this.expira = expira;
        this.estado = EstadoCarrito.ACTIVO;
    }

    public void agregar(LineaCarrito linea, long nuevaExpiracion) {
        items.add(linea);
        expira = nuevaExpiracion; // cada acción del cliente renueva la reserva
    }

    public Optional<LineaCarrito> quitar(String lineId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getLineId().equals(lineId)) return Optional.of(items.remove(i));
        }
        return Optional.empty();
    }

    public long total() { return items.stream().mapToLong(LineaCarrito::subtotal).sum(); }

    public boolean vencido(long ahora) { return estado.retieneUnidades() && expira <= ahora; }

    public void pasarAPago(String ref, long nuevaExpiracion) {
        estado = EstadoCarrito.EN_PAGO;
        pedidoRef = ref;
        expira = nuevaExpiracion;
    }

    public void confirmar() { estado = EstadoCarrito.CONFIRMADO; }

    public void marcarLiberado(String motivo) {
        estado = EstadoCarrito.LIBERADO;
        motivoLiberacion = motivo;
    }

    /** Lo que ve el cliente: incluye los segundos que le quedan a la reserva. */
    public Map<String, Object> vista(long ahora) {
        return Json.mapa("id", id, "estado", estado, "expira", expira,
                "segundosRestantes", Math.max(0, Math.round((expira - ahora) / 1000.0)),
                "items", items, "total", total(), "motivoLiberacion", motivoLiberacion, "pedidoRef", pedidoRef);
    }

    @Override
    public Map<String, Object> aJson() {
        return Json.mapa("id", id, "estado", estado, "items", items, "creado", creado, "expira", expira,
                "pedidoRef", pedidoRef, "motivoLiberacion", motivoLiberacion);
    }

    public static Carrito desdeJson(Map<String, Object> m) {
        Carrito c = new Carrito(Json.texto(m, "id"), Json.largo(m, "creado", 0), Json.largo(m, "expira", 0));
        c.estado = ConCodigo.desdeCodigo(EstadoCarrito.class, Json.texto(m, "estado"));
        for (Map<String, Object> l : Json.lista(m, "items")) c.items.add(LineaCarrito.desdeJson(l));
        c.pedidoRef = Json.texto(m, "pedidoRef");
        c.motivoLiberacion = Json.texto(m, "motivoLiberacion");
        return c;
    }

    public String getId() { return id; }
    public EstadoCarrito getEstado() { return estado; }
    public List<LineaCarrito> getItems() { return Collections.unmodifiableList(items); }
    public long getExpira() { return expira; }
    public String getPedidoRef() { return pedidoRef; }
}
