package co.teestyle.servicio;

import co.teestyle.excepciones.NegocioException;
import co.teestyle.modelo.Canal;
import co.teestyle.modelo.Carrito;
import co.teestyle.modelo.Cliente;
import co.teestyle.modelo.EstadoCarrito;
import co.teestyle.modelo.EstadoPedido;
import co.teestyle.modelo.Pago;
import co.teestyle.modelo.Pedido;
import co.teestyle.modelo.RevisionArte;
import co.teestyle.pasarela.FirmaEventos;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.util.Json;

import java.util.Map;

/** Convierte un carrito en pedido (checkout) y permite consultarlo. */
public class PedidoService {
    private final ContextoDatos ctx;
    private final long reservaMs;

    public PedidoService(ContextoDatos ctx, long reservaMs) {
        this.ctx = ctx;
        this.reservaMs = reservaMs;
    }

    public Map<String, Object> checkout(Map<String, Object> solicitud) {
        Cliente cliente = Cliente.desdeFormulario(Json.objeto(solicitud, "cliente"));
        String cartId = Json.texto(solicitud, "cartId", "");
        return ctx.escribir(db -> {
            Carrito c = db.carritos().get(cartId);
            if (c == null) throw NegocioException.noEncontrado("Carrito no encontrado.");
            if (c.getEstado() == EstadoCarrito.LIBERADO)
                throw new NegocioException(410, "Tu reserva venció y las unidades se liberaron. Vuelve a agregarlas al carrito.");
            if (c.getEstado() != EstadoCarrito.ACTIVO)
                throw NegocioException.conflicto("Este carrito ya tiene un pedido en curso.").con("pedidoRef", c.getPedidoRef());
            if (c.getItems().isEmpty()) throw NegocioException.solicitudInvalida("El carrito está vacío.");
            long ahora = ctx.ahora();
            String ref = db.siguienteReferencia();
            Pedido p = new Pedido(ref, Canal.WEB, ahora, EstadoPedido.PENDIENTE_PAGO, c.getItems(), cliente, Pago.pendiente(),
                    c.getItems().stream().anyMatch(l -> "personalizada".equals(l.tipo())) ? RevisionArte.pendiente() : null, c.getId());
            p.anotar(ahora, "Pedido creado. Unidades reservadas por " + (reservaMs / 60000) + " minutos mientras se paga.");
            db.agregarPedido(p);
            c.pasarAPago(ref, ahora + reservaMs);
            String firmaIntegridad = FirmaEventos.sha256(ref + (p.getTotal() * 100) + "COP" + "integridad_demo");
            return Json.mapa("pedido", p, "firmaIntegridad", firmaIntegridad);
        });
    }

    public Pedido obtener(String ref) {
        return ctx.leer(db -> db.pedido(ref).orElseThrow(() -> NegocioException.noEncontrado("Pedido no encontrado.")));
    }
}
