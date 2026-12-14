package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;

public enum TipoProducto implements ConCodigo {
    CATALOGO("catalogo"), LIMITADA("limitada");

    private final String codigo;
    TipoProducto(String codigo) { this.codigo = codigo; }
    @Override public String codigo() { return codigo; }
}
