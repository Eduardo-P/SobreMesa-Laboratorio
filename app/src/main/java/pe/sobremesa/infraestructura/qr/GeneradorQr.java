package pe.sobremesa.infraestructura.qr;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import pe.sobremesa.infraestructura.config.SobreMesaPropiedades;

/** Imagen PNG del QR de una mesa: codifica {url-base}/m/{token} (RF-04). */
@Component
public class GeneradorQr {

    private final String urlBase;

    public GeneradorQr(SobreMesaPropiedades propiedades) {
        this.urlBase = propiedades.urlBase();
    }

    public String enlaceMesa(String token) {
        return urlBase + "/m/" + token;
    }

    public byte[] png(String token, int tamano) {
        try {
            BitMatrix matriz = new QRCodeWriter().encode(enlaceMesa(token), BarcodeFormat.QR_CODE, tamano, tamano,
                    Map.of(EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("No se pudo generar el QR", e);
        }
    }
}
