package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;

public enum EstadoCarrito implements ConCodigo {
    ACTIVO("activo"), EN_PAGO("en_pago"), CONFIRMADO("confirmado"), LIBERADO("liberado");

    private final String codigo;
    EstadoCarrito(String codigo) { this.codigo = codigo; }
    @Override public String codigo() { return codigo; }

    /** Un carrito retiene unidades mientras está activo o esperando el pago. */
    public boolean retieneUnidades() { return this == ACTIVO || this == EN_PAGO; }
}
