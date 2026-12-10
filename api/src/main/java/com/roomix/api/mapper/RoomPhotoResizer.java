package com.roomix.api.mapper;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;

/**
 * Versión más angosta de una foto subida, para que el celular no baje la foto completa ({@code ?w=480} o {@code ?w=800}
 * en la URL de la foto; el frontend las pide con {@code srcset}). Se calcula al pedirla: la respuesta es inmutable y la
 * guarda el CDN de Vercel, así que cada versión se calcula pocas veces.
 */
public final class RoomPhotoResizer {

    /** Solo estos anchos: cualquier otro valor devuelve la foto original (evita generar tamaños a pedido). */
    public static final Set<Integer> WIDTHS = Set.of(480, 800);
    private static final float JPEG_QUALITY = 0.8f;
    /** Una foto ya angosta solo se recodifica si así pesa al menos un 10 % menos. */
    private static final double MIN_SAVING = 0.9;

    private RoomPhotoResizer() {
    }

    /**
     * La foto con ese ancho como máximo, en JPEG. Si ya es igual o más angosta, la misma foto recodificada solo cuando
     * así pesa al menos un 10 % menos (sirve para subidas guardadas casi sin compresión); si no, o si no se puede leer,
     * la original. Una foto con mucho detalle puede pesar igual o más al recodificarla, y entonces se deja tal cual.
     */
    public static RoomPhotoUrls.DecodedPhoto resize(RoomPhotoUrls.DecodedPhoto photo, int maxWidth) {
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(photo.bytes()));
            if (source == null) {
                return photo;
            }
            if (source.getWidth() <= maxWidth) {
                byte[] recompressed = toJpeg(toRgb(source));
                return recompressed.length < photo.bytes().length * MIN_SAVING
                        ? new RoomPhotoUrls.DecodedPhoto("image/jpeg", recompressed)
                        : photo;
            }
            BufferedImage scaled = scaleDown(source, maxWidth);
            return new RoomPhotoUrls.DecodedPhoto("image/jpeg", toJpeg(scaled));
        } catch (IOException | RuntimeException e) {
            return photo;
        }
    }

    /** Reduce a la mitad por pasos y termina en el ancho pedido: con un solo paso bilineal la foto queda dentada. */
    private static BufferedImage scaleDown(BufferedImage source, int targetWidth) {
        BufferedImage current = toRgb(source);
        int width = current.getWidth();
        int height = current.getHeight();
        while (width > targetWidth) {
            int next = Math.max(targetWidth, width / 2);
            int nextHeight = Math.max(1, Math.round(height * (next / (float) width)));
            BufferedImage step = new BufferedImage(next, nextHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = step.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(current, 0, 0, next, nextHeight, null);
            g.dispose();
            current = step;
            width = next;
            height = nextHeight;
        }
        return current;
    }

    /** JPEG no tiene transparencia: las PNG se ponen sobre blanco (como hace la app al comprimir). */
    private static BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, source.getWidth(), source.getHeight());
        g.drawImage(source, 0, 0, null);
        g.dispose();
        return rgb;
    }

    private static byte[] toJpeg(BufferedImage image) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("Sin codificador JPEG");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
