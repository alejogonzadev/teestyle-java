package co.teestyle.modelo;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.util.ConCodigo;
import co.teestyle.util.Json;
import co.teestyle.util.JsonSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Pedido de un cliente, venga de la tienda web o registrado desde WhatsApp. */
public class Pedido implements JsonSerializable {
    private final String ref;
    private final Canal canal;
    private final long fecha;
    private EstadoPedido estado;
    private final List<LineaCarrito> items;
    private final long total;
    private final Cliente cliente;
    private final Pago pago;
    private final RevisionArte arte;
    private final String cartId;
    private final List<EntradaHistorial> historial = new ArrayList<>();
    private String guia;
    private boolean requiereRevision;

    public Pedido(String ref, Canal canal, long fecha, EstadoPedido estado, List<LineaCarrito> items, Cliente cliente,
                  Pago pago, RevisionArte arte, String cartId) {
        this.ref = ref;
        this.canal = canal;
        this.fecha = fecha;
        this.estado = estado;
        this.items = new ArrayList<>(items);
        this.total = items.stream().mapToLong(LineaCarrito::subtotal).sum();
        this.cliente = cliente;
        this.pago = pago;
        this.arte = arte;
        this.cartId = cartId;
    }

    public void anotar(long cuando, String texto) { historial.add(new EntradaHistorial(cuando, texto)); }

    public boolean tienePersonalizadas() { return items.stream().anyMatch(l -> l instanceof LineaPersonalizada); }

    /** Cambio de estado hecho por el equipo desde el panel. Valida la transición. */
    public void cambiarEstadoManual(EstadoPedido nuevo, String numeroGuia, long cuando) {
        if (!estado.siguientesManuales().contains(nuevo)) {
            throw NegocioException.conflicto("No se puede pasar de \"" + estado.codigo() + "\" a \"" + nuevo.codigo() + "\".");
        }
        estado = nuevo;
        if (numeroGuia != null && !numeroGuia.isBlank()) guia = numeroGuia.trim();
        anotar(cuando, "Estado cambiado a " + nuevo.codigo() + (guia != null && nuevo == EstadoPedido.DESPACHADO ? " (guía " + guia + ")" : "") + ".");
    }

    /** Transición interna (pagos, vencimientos, arte). */
    public void pasarA(EstadoPedido nuevo) { estado = nuevo; }

    public void marcarParaRevision() { requiereRevision = true; }

    @Override
    public Map<String, Object> aJson() {
        Map<String, Object> m = Json.mapa("id", ref, "ref", ref, "canal", canal, "fecha", fecha, "estado", estado,
                "items", items, "total", total, "cliente", cliente, "pago", pago, "arte", arte, "cartId", cartId,
                "historial", historial);
        if (guia != null) m.put("guia", guia);
        if (requiereRevision) m.put("requiereRevision", true);
        return m;
    }

    public static Pedido desdeJson(Map<String, Object> m) {
        List<LineaCarrito> items = new ArrayList<>();
        for (Map<String, Object> l : Json.lista(m, "items")) items.add(LineaCarrito.desdeJson(l));
        Pedido p = new Pedido(Json.texto(m, "ref"), ConCodigo.desdeCodigo(Canal.class, Json.texto(m, "canal")),
                Json.largo(m, "fecha", 0), ConCodigo.desdeCodigo(EstadoPedido.class, Json.texto(m, "estado")), items,
                Cliente.desdeJson(Json.objeto(m, "cliente")), Pago.desdeJson(Json.objeto(m, "pago")),
                RevisionArte.desdeJson(Json.objeto(m, "arte")), Json.texto(m, "cartId"));
        for (Map<String, Object> h : Json.lista(m, "historial")) p.historial.add(EntradaHistorial.desdeJson(h));
        p.guia = Json.texto(m, "guia");
        p.requiereRevision = Json.booleano(m, "requiereRevision");
        return p;
    }

    public String getRef() { return ref; }
    public Canal getCanal() { return canal; }
    public long getFecha() { return fecha; }
    public EstadoPedido getEstado() { return estado; }
    public List<LineaCarrito> getItems() { return Collections.unmodifiableList(items); }
    public long getTotal() { return total; }
    public Cliente getCliente() { return cliente; }
    public Pago getPago() { return pago; }
    public RevisionArte getArte() { return arte; }
    public String getCartId() { return cartId; }
    public boolean isRequiereRevision() { return requiereRevision; }
}
