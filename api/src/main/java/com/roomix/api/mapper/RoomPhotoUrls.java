package com.roomix.api.mapper;

import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Las fotos subidas desde la app se guardan como {@code data:image/...;base64,...}. Enviarlas dentro del JSON
 * hacía que la búsqueda pesara ~450 kB y que el navegador no pudiera guardarlas en caché. Ahora las respuestas
 * llevan una URL corta ({@code /api/v1/rooms/{id}/photos/{slot}?v=...}) y la foto se sirve aparte.
 *
 * <ul>
 *   <li>{@code slot} es {@code main} (portada) o la posición de la foto en la galería (0, 1, 2...).</li>
 *   <li>{@code v} cambia cuando cambia la foto, así la URL puede guardarse en caché para siempre.</li>
 *   <li>Las fotos que ya son URL ({@code https://...} o {@code /images/...}) no cambian.</li>
 * </ul>
 */
public final class RoomPhotoUrls {

    public static final String MAIN = "main";

    /** Una URL generada por {@link #publicUrl}. La versión se ignora: siempre vale la foto actual. */
    private static final Pattern OWN_URL =
            Pattern.compile("^/api/v1/rooms/(\\d+)/photos/(main|\\d{1,2})(?:\\?v=[0-9a-f]{1,16})?$");

    /** Solo formatos de mapa de bits: un SVG servido desde el propio dominio podría ejecutar código. */
    private static final Set<String> SERVABLE_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");

    private RoomPhotoUrls() {
    }

    /** La URL que va en el JSON para una foto guardada. */
    public static String publicUrl(Long roomId, String slot, String stored) {
        if (stored == null || roomId == null || !isInline(stored)) {
            return stored;
        }
        return "/api/v1/rooms/" + roomId + "/photos/" + slot + "?v=" + version(stored);
    }

    public static boolean isInline(String stored) {
        return stored != null && stored.startsWith("data:");
    }

    /** Huella corta del contenido. {@link String#hashCode()} está definido igual en toda JVM. */
    public static String version(String stored) {
        return Integer.toHexString(stored.hashCode());
    }

    /** Si {@code url} es una URL de foto de esta misma publicación, devuelve su posición ({@code main} o el número). */
    public static Optional<String> ownSlot(Long roomId, String url) {
        if (url == null || roomId == null) {
            return Optional.empty();
        }
        Matcher m = OWN_URL.matcher(url.trim());
        if (!m.matches() || !m.group(1).equals(String.valueOf(roomId))) {
            return Optional.empty();
        }
        return Optional.of(m.group(2));
    }

    /** Imagen lista para enviar: tipo y bytes. Vacío si no es una foto en línea que se pueda servir. */
    public static Optional<DecodedPhoto> decode(String stored) {
        if (!isInline(stored)) {
            return Optional.empty();
        }
        int comma = stored.indexOf(',');
        if (comma < 0) {
            return Optional.empty();
        }
        String header = stored.substring("data:".length(), comma).toLowerCase();
        if (!header.endsWith(";base64")) {
            return Optional.empty();
        }
        String mediaType = header.substring(0, header.length() - ";base64".length()).split(";")[0].trim();
        if (!SERVABLE_TYPES.contains(mediaType)) {
            return Optional.empty();
        }
        try {
            byte[] bytes = Base64.getMimeDecoder().decode(stored.substring(comma + 1));
            return Optional.of(new DecodedPhoto(mediaType, bytes));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public record DecodedPhoto(String mediaType, byte[] bytes) {
    }
}
