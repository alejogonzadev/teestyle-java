package co.teestyle.modelo;

import co.teestyle.util.ConCodigo;

public enum Canal implements ConCodigo {
    WEB("web"), WHATSAPP("whatsapp");

    private final String codigo;
    Canal(String codigo) { this.codigo = codigo; }
    @Override public String codigo() { return codigo; }
}
