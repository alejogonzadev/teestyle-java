package co.teestyle.pasarela;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Calcula y verifica la firma SHA-256 de los eventos de la pasarela usando un secreto compartido. */
public class FirmaEventos {
    private final String secreto;

    public FirmaEventos(String secreto) { this.secreto = secreto; }

    public String firmar(EventoPago e) { return sha256(e.cadenaParaFirmar() + secreto); }

    public boolean esValida(EventoPago e, String firmaRecibida) {
        if (firmaRecibida == null) return false;
        return MessageDigest.isEqual(firmar(e).getBytes(StandardCharsets.UTF_8), firmaRecibida.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256(String texto) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
