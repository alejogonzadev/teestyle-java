package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;

/** Estados que reporta la pasarela de pagos (se conservan sus nombres en inglés). */
public enum EstadoPago implements ConCodigo {
    PENDING, APPROVED, DECLINED, VOIDED, ERROR;

    @Override public String codigo() { return name(); }

    public boolean fallido() { return this == DECLINED || this == VOIDED || this == ERROR; }
}
