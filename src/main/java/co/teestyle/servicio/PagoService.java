package co.teestyle.servicio;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.modelo.Carrito;
import co.teestyle.modelo.EstadoPago;
import co.teestyle.modelo.EstadoPedido;
import co.teestyle.modelo.LineaCarrito;
import co.teestyle.modelo.Pedido;
import co.teestyle.pasarela.EventoPago;
import co.teestyle.pasarela.FirmaEventos;
import co.teestyle.pasarela.PasarelaPagos;
import co.teestyle.pasarela.SolicitudPago;
import co.teestyle.persistencia.BaseDatos;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.util.Ids;
import co.teestyle.util.Json;

import java.util.Map;

/** Procesa los pagos: simulación del cobro y recepción de los eventos de la pasarela. */
public class PagoService {
    private final ContextoDatos ctx;
    private final InventarioService inventario;
    private final CarritoService carritos;
    private final PasarelaPagos pasarela;
    private final FirmaEventos firma;

    public PagoService(ContextoDatos ctx, InventarioService inventario, CarritoService carritos, PasarelaPagos pasarela, FirmaEventos firma) {
        this.ctx = ctx;
        this.inventario = inventario;
        this.carritos = carritos;
        this.pasarela = pasarela;
        this.firma = firma;
    }

    /** El cliente paga en el simulador: la pasarela autoriza y luego "notifica" con un evento firmado. */
    public Map<String, Object> simular(Map<String, Object> solicitud) {
        String ref = Json.texto(solicitud, "ref", "");
        Pedido p = ctx.leer(db -> db.pedido(ref).orElseThrow(() -> NegocioException.noEncontrado("Pedido no encontrado.")));
        if (p.getEstado() != EstadoPedido.PENDIENTE_PAGO)
            throw NegocioException.conflicto("Este pedido ya no está esperando pago (estado: " + p.getEstado().codigo() + ").");
        String metodo = Json.texto(solicitud, "metodo", "CARD");
        EstadoPago estado = pasarela.autorizar(new SolicitudPago(ref, p.getTotal() * 100, metodo,
                Json.texto(solicitud, "tarjeta"), Json.texto(solicitud, "resultado")));
        EventoPago evento = construirEvento(ref, metodo, estado, null);
        Map<String, Object> resultado = procesarEvento(evento, firma.firmar(evento));
        return Json.mapa("estado", estado, "resultado", resultado, "pedido", ctx.leer(db -> db.pedido(ref).orElseThrow()));
    }

    public EventoPago construirEvento(String ref, String metodo, EstadoPago estado, String eventId) {
        Pedido p = ctx.leer(db -> db.pedido(ref).orElseThrow(() -> NegocioException.noEncontrado("Pedido no encontrado.")));
        return new EventoPago(eventId != null ? eventId : Ids.nuevo("EV"), ctx.ahora(), Ids.nuevo("TX"), p.getRef(), estado, metodo, p.getTotal() * 100);
    }

    public String firmar(EventoPago e) { return firma.firmar(e); }

    /**
     * Procesa una notificación de la pasarela. Valida la firma, el monto y es idempotente:
     * si el mismo evento llega dos veces, la segunda no hace nada (prueba PC-02).
     */
    public Map<String, Object> procesarEvento(EventoPago ev, String firmaRecibida) {
        if (!firma.esValida(ev, firmaRecibida)) throw NegocioException.noAutorizado("Firma del evento inválida.");
        return ctx.escribir(db -> {
            if (db.eventosProcesados().containsKey(ev.id())) return Json.mapa("procesado", false, "motivo", "Evento duplicado: ya se había procesado.");
            Pedido p = db.pedido(ev.referencia()).orElseThrow(() -> NegocioException.noEncontrado("Pedido no encontrado."));
            if (p.getTotal() * 100 != ev.montoEnCentavos()) throw NegocioException.solicitudInvalida("El monto no coincide con el pedido.");
            long ahora = ctx.ahora();
            db.eventosProcesados().put(ev.id(), ahora);
            p.getPago().registrar(ev.metodo(), ev.estado(), ev.transaccionId(), ahora);
            Carrito c = p.getCartId() == null ? null : db.carritos().get(p.getCartId());
            switch (ev.estado()) {
                case APPROVED -> aprobar(db, p, c, ev, ahora);
                case PENDING -> p.anotar(ahora, "Pago pendiente de confirmación por el banco (" + ev.metodo() + ").");
                default -> rechazar(db, p, c, ev, ahora);
            }
            return Json.mapa("procesado", true, "estadoPedido", p.getEstado());
        });
    }

    private void aprobar(BaseDatos db, Pedido p, Carrito c, EventoPago ev, long ahora) {
        if (p.getEstado() != EstadoPedido.PENDIENTE_PAGO) {
            // la reserva ya había vencido: el dinero entró pero las unidades pudieron venderse a otro
            p.marcarParaRevision();
            p.anotar(ahora, "Pago aprobado después de vencida la reserva. Requiere revisión y reembolso manual.");
            return;
        }
        for (LineaCarrito l : p.getItems()) inventario.confirmarVenta(db, l.skuInventario(), l.getCantidad(), p.getRef(), "Venta web", ahora);
        if (c != null) c.confirmar();
        p.pasarA(p.getArte() != null ? EstadoPedido.ARTE_PENDIENTE : EstadoPedido.PAGADO);
        p.anotar(ahora, "Pago aprobado (" + ev.metodo() + "). Inventario descontado." + (p.getArte() != null ? " Arte pendiente de aprobación." : ""));
    }

    private void rechazar(BaseDatos db, Pedido p, Carrito c, EventoPago ev, long ahora) {
        if (p.getEstado() == EstadoPedido.PENDIENTE_PAGO) {
            if (c != null) carritos.liberarCarrito(db, c, "Pago " + ev.estado().codigo());
            p.pasarA(EstadoPedido.RECHAZADO);
        }
        p.anotar(ahora, "Pago " + (ev.estado() == EstadoPago.DECLINED ? "rechazado" : ev.estado().codigo()) + ". Se liberaron las unidades reservadas.");
    }
}
