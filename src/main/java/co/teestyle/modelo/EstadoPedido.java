package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados del pedido. Cada estado conoce a cuáles puede pasar por acción manual del equipo,
 * así la regla vive en un solo lugar (diagrama de estados del documento).
 */
public enum EstadoPedido implements ConCodigo {
    PENDIENTE_PAGO("pendiente_pago"),
    PAGADO("pagado"),
    ARTE_PENDIENTE("arte_pendiente"),
    EN_PRODUCCION("en_produccion"),
    DESPACHADO("despachado"),
    ENTREGADO("entregado"),
    RECHAZADO("rechazado"),
    CANCELADO("cancelado");

    private final String codigo;
    EstadoPedido(String codigo) { this.codigo = codigo; }
    @Override public String codigo() { return codigo; }

    public Set<EstadoPedido> siguientesManuales() {
        return switch (this) {
            case PAGADO -> EnumSet.of(EN_PRODUCCION, DESPACHADO);
            case EN_PRODUCCION -> EnumSet.of(DESPACHADO);
            case DESPACHADO -> EnumSet.of(ENTREGADO);
            default -> EnumSet.noneOf(EstadoPedido.class);
        };
    }

    /** Estados en los que el dinero ya fue recibido. */
    public boolean cobrado() {
        return this == PAGADO || this == ARTE_PENDIENTE || this == EN_PRODUCCION || this == DESPACHADO || this == ENTREGADO;
    }
}
