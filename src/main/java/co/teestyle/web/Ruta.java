package co.teestyle.web;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Asocia un método HTTP y un patrón de URL con su controlador. */
public final class Ruta {
    private final String metodo;
    private final Pattern patron;
    private final boolean requiereSesion;
    private final Controlador controlador;

    public Ruta(String metodo, String patron, boolean requiereSesion, Controlador controlador) {
        this.metodo = metodo;
        this.patron = Pattern.compile("^" + patron + "$");
        this.requiereSesion = requiereSesion;
        this.controlador = controlador;
    }

    /** Si la ruta coincide, devuelve los grupos capturados (por ejemplo, la referencia del pedido); si no, null. */
    public String[] coincide(String metodo, String ruta) {
        if (!this.metodo.equals(metodo)) return null;
        Matcher m = patron.matcher(ruta);
        if (!m.matches()) return null;
        String[] grupos = new String[m.groupCount()];
        for (int i = 0; i < grupos.length; i++) grupos[i] = m.group(i + 1);
        return grupos;
    }

    public boolean requiereSesion() { return requiereSesion; }
    public Controlador controlador() { return controlador; }
}
