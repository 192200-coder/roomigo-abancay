package com.roomix.api;

import com.roomix.api.entity.*;
import com.roomix.api.entity.enums.*;
import com.roomix.api.payment.MercadoPagoClient;
import com.roomix.api.repository.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Fase 1 del plan de rendimiento: las fotos guardadas en base64 viajan como URL y se sirven aparte,
 * con caché larga; el listado y la ficha públicos no exponen el correo del propietario ni datos de pago.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-photo-urls;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class RoomPhotoUrlsIntegrationTest {

    /** Bytes reconocibles por foto, para comprobar que se sirve la que corresponde. */
    private static final byte[] FACADE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};
    private static final byte[] ROOM = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 2};
    private static final byte[] BATH = {(byte) 0x89, 'P', 'N', 'G'};

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;

    @MockitoBean private MercadoPagoClient mercadoPago;

    private User owner;
    private Property property;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        owner = userRepository.save(User.builder().firstName("Olga").lastName("Test").email("owner-" + suffix + "@roomix.test")
                .password("x").phone("+51 987 654 321")
                .role(roleRepository.findByName(UserRole.ROLE_OWNER).orElseThrow()).build());
        property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa " + suffix).address("Jr. Lima 120").city("Abancay").build());
    }

    @Test
    void listingAndDetailCarryShortPhotoUrlsInsteadOfBase64() throws Exception {
        long id = publishWithInlinePhotos();

        String listing = mockMvc.perform(get("/api/v1/rooms").param("size", "50"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(listing).doesNotContain("data:image");

        String main = JsonPath.<java.util.List<String>>read(listing, "$.data.content[?(@.id == " + id + ")].mainImageUrl").getFirst();
        assertThat(main).contains("/api/v1/rooms/" + id + "/photos/main?v=");

        String detail = mockMvc.perform(get("/api/v1/rooms/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.photos.length()").value(3))
                // La portada es la primera foto: misma URL, el navegador no la baja dos veces.
                .andExpect(jsonPath("$.data.photos[0].url").value(startsWith("/api/v1/rooms/" + id + "/photos/main?v=")))
                .andExpect(jsonPath("$.data.photos[1].url").value(startsWith("/api/v1/rooms/" + id + "/photos/1?v=")))
                .andExpect(jsonPath("$.data.photos[2].category").value("BATHROOM"))
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).doesNotContain("data:image");
    }

    @Test
    void publicReadsAreCachedOnlyOnTheCdnAndNeverInTheBrowser() throws Exception {
        long id = publishWithInlinePhotos();
        for (var request : java.util.List.of(get("/api/v1/rooms/" + id), get("/api/v1/rooms/search").param("city", "Abancay"),
                get("/api/v1/rooms").param("size", "50"))) {
            mockMvc.perform(request)
                    .andExpect(status().isOk())
                    .andExpect(header().string("Vercel-CDN-Cache-Control", "max-age=60, stale-while-revalidate=300"))
                    // El navegador no reutiliza la respuesta (si no, quien edita vería datos viejos).
                    .andExpect(header().string("Cache-Control", allOf(containsString("max-age=0"), containsString("must-revalidate"),
                            not(containsString("no-store")), not(containsString("private")))))
                    .andExpect(header().doesNotExist("Set-Cookie"));
        }
        // Las escrituras y lo privado no llevan la caché del CDN.
        mockMvc.perform(get("/api/v1/rooms/my-rooms").with(user(owner.getEmail()).roles("OWNER")))
                .andExpect(header().doesNotExist("Vercel-CDN-Cache-Control"));
    }

    @Test
    void photoEndpointServesTheImageWithLongCacheOnlyForTheCurrentVersion() throws Exception {
        long id = publishWithInlinePhotos();
        String detail = mockMvc.perform(get("/api/v1/rooms/" + id)).andReturn().getResponse().getContentAsString();
        String mainUrl = JsonPath.read(detail, "$.data.photos[0].url");
        String bathUrl = JsonPath.read(detail, "$.data.photos[2].url");

        mockMvc.perform(get(mainUrl))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(FACADE))
                .andExpect(header().string("Cache-Control", allOf(containsString("max-age=31536000"), containsString("immutable"), containsString("public"))))
                .andExpect(header().exists("ETag"));

        mockMvc.perform(get(bathUrl))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(BATH));

        // Sin versión o con una vieja: la foto actual, pero sin caché larga.
        mockMvc.perform(get("/api/v1/rooms/" + id + "/photos/1").param("v", "abc"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(ROOM))
                .andExpect(header().string("Cache-Control", not(containsString("immutable"))));

        String etag = mockMvc.perform(get(mainUrl)).andReturn().getResponse().getHeader("ETag");
        mockMvc.perform(get(mainUrl).header("If-None-Match", etag))
                .andExpect(status().isNotModified());

        mockMvc.perform(get("/api/v1/rooms/" + id + "/photos/7")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/rooms/" + id + "/photos/abc")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/rooms/999999/photos/main")).andExpect(status().isNotFound());
    }

    @Test
    void svgAndExternalPhotosAreNeverServedFromTheApi() throws Exception {
        String svg = "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString("<svg onload=alert(1)/>".getBytes());
        Room room = roomRepository.save(Room.builder().property(property).title("SVG").pricePerMonth(java.math.BigDecimal.TEN)
                .depositPrice(java.math.BigDecimal.ONE).roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .mainImageUrl(svg).build());
        mockMvc.perform(get("/api/v1/rooms/" + room.getId() + "/photos/main")).andExpect(status().isNotFound());

        Room external = roomRepository.save(Room.builder().property(property).title("Externa").pricePerMonth(java.math.BigDecimal.TEN)
                .depositPrice(java.math.BigDecimal.ONE).roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .mainImageUrl("/images/demo/bano-1.jpg").build());
        mockMvc.perform(get("/api/v1/rooms/" + external.getId()))
                .andExpect(jsonPath("$.data.mainImageUrl").value("/images/demo/bano-1.jpg"));
        mockMvc.perform(get("/api/v1/rooms/" + external.getId() + "/photos/main")).andExpect(status().isNotFound());
    }

    @Test
    void editingWithTheShortUrlsKeepsTheStoredPhotos() throws Exception {
        long id = publishWithInlinePhotos();
        String detail = mockMvc.perform(get("/api/v1/rooms/" + id)).andReturn().getResponse().getContentAsString();
        String facade = JsonPath.read(detail, "$.data.photos[0].url");
        String room = JsonPath.read(detail, "$.data.photos[1].url");
        String bath = JsonPath.read(detail, "$.data.photos[2].url");

        // El propietario pone la foto del cuarto como portada: el formulario devuelve las URLs cortas.
        String body = """
                {"photos":[{"url":"%s","category":"ROOM"},{"url":"%s","category":"FACADE"},{"url":"%s","category":"BATHROOM"}]}"""
                .formatted(room, facade, bath);
        mockMvc.perform(put("/api/v1/rooms/" + id).with(as(owner)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        Room saved = roomRepository.findByIdWithDetails(id).orElseThrow();
        assertThat(saved.getMainImageUrl()).isEqualTo(inline("image/jpeg", ROOM));
        assertThat(saved.getImages()).extracting(RoomImage::getImageUrl)
                .containsExactly(inline("image/jpeg", ROOM), inline("image/jpeg", FACADE), inline("image/png", BATH));

        // La portada nueva se sirve con la URL nueva.
        String after = mockMvc.perform(get("/api/v1/rooms/" + id)).andReturn().getResponse().getContentAsString();
        mockMvc.perform(get(JsonPath.<String>read(after, "$.data.mainImageUrl")))
                .andExpect(content().bytes(ROOM));
    }

    @Test
    void shortUrlsOfAnotherListingAreRejected() throws Exception {
        long first = publishWithInlinePhotos();
        long second = publishWithInlinePhotos();
        String body = """
                {"photos":[{"url":"/api/v1/rooms/%d/photos/main","category":"FACADE"},
                           {"url":"/api/v1/rooms/%d/photos/1","category":"ROOM"},
                           {"url":"/api/v1/rooms/%d/photos/2","category":"BATHROOM"}]}""".formatted(first, first, first);
        mockMvc.perform(put("/api/v1/rooms/" + second).with(as(owner)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Formato de foto no válido")));

        String missing = """
                {"photos":[{"url":"/api/v1/rooms/%d/photos/main","category":"FACADE"},
                           {"url":"/api/v1/rooms/%d/photos/1","category":"ROOM"},
                           {"url":"/api/v1/rooms/%d/photos/6","category":"BATHROOM"}]}""".formatted(second, second, second);
        mockMvc.perform(put("/api/v1/rooms/" + second).with(as(owner)).contentType(MediaType.APPLICATION_JSON).content(missing))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("ya no existe")));
    }

    @Test
    void publicListingAndDetailHideOwnerEmailAndPaymentDataButOwnerPanelKeepsThem() throws Exception {
        long id = publishWithInlinePhotos();
        Room room = roomRepository.findById(id).orElseThrow();
        room.setStatus(RoomStatus.AVAILABLE);
        room.setPaymentMethod("MERCADO_PAGO");
        room.setPaymentReference("OP-123456");
        roomRepository.save(room);

        String listing = mockMvc.perform(get("/api/v1/rooms").param("size", "50"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(listing).doesNotContain(owner.getEmail()).doesNotContain("OP-123456");
        assertThat(JsonPath.<java.util.List<Object>>read(listing, "$.data.content[?(@.id == " + id + ")].publicationFeeAmount"))
                .isNotEmpty(); // la portada destacada del inicio lo usa

        String detail = mockMvc.perform(get("/api/v1/rooms/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ownerName").value("Olga Test"))
                .andReturn().getResponse().getContentAsString();
        assertThat(detail).doesNotContain(owner.getEmail()).doesNotContain("OP-123456");

        mockMvc.perform(get("/api/v1/rooms/my-rooms").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].paymentReference").value("OP-123456"))
                .andExpect(jsonPath("$.data[0].mainImageUrl").value(startsWith("/api/v1/rooms/" + id + "/photos/main?v=")));
    }

    @Test
    void narrowerVersionsAreServedForTheSrcsetAndOtherWidthsGetTheOriginal() throws Exception {
        byte[] big = realJpeg(1200, 800);
        Room room = roomRepository.save(Room.builder().property(property).title("Foto grande").pricePerMonth(java.math.BigDecimal.TEN)
                .depositPrice(java.math.BigDecimal.ONE).roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .mainImageUrl(inline("image/jpeg", big)).build());
        String url = JsonPath.read(mockMvc.perform(get("/api/v1/rooms/" + room.getId())).andReturn().getResponse().getContentAsString(),
                "$.data.mainImageUrl");

        byte[] w480 = mockMvc.perform(get(url + "&w=480"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", containsString("immutable")))
                .andExpect(header().string("ETag", endsWith("-w480\"")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(widthOf(w480)).isEqualTo(480);
        assertThat(w480.length).isLessThan(big.length);

        assertThat(widthOf(mockMvc.perform(get(url + "&w=800")).andReturn().getResponse().getContentAsByteArray())).isEqualTo(800);
        // Un ancho no permitido no genera tamaños a pedido: devuelve la original.
        mockMvc.perform(get(url + "&w=333")).andExpect(content().bytes(big));

        // Una foto ya angosta no se agranda; si no se puede leer, sale tal cual.
        long small = publishWithInlinePhotos();
        String smallUrl = JsonPath.read(mockMvc.perform(get("/api/v1/rooms/" + small)).andReturn().getResponse().getContentAsString(),
                "$.data.photos[0].url");
        mockMvc.perform(get(smallUrl + "&w=480")).andExpect(content().bytes(FACADE));
    }

    @Test
    void narrowButHeavyPhotosAreRecompressedAndLightOnesKeptAsIs() throws Exception {
        // 720 px, ya más angosta que 800, pero guardada casi sin compresión (como una subida real de 158 kB)
        byte[] heavy = jpeg(noisyImage(720, 960), 1.0f);
        String heavyUrl = photoUrlOf(heavy);
        byte[] served = mockMvc.perform(get(heavyUrl + "&w=800"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(widthOf(served)).isEqualTo(720);
        assertThat(served.length).isLessThan((int) (heavy.length * 0.9));

        // Una ya liviana no se recodifica (no se pierde calidad por nada)
        byte[] light = jpeg(noisyImage(720, 960), 0.6f);
        mockMvc.perform(get(photoUrlOf(light) + "&w=800")).andExpect(content().bytes(light));
    }

    // ------------------------------------------------------------------ ayudantes

    private String photoUrlOf(byte[] jpeg) throws Exception {
        Room room = roomRepository.save(Room.builder().property(property).title("Foto").pricePerMonth(java.math.BigDecimal.TEN)
                .depositPrice(java.math.BigDecimal.ONE).roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .mainImageUrl(inline("image/jpeg", jpeg)).build());
        return JsonPath.read(mockMvc.perform(get("/api/v1/rooms/" + room.getId())).andReturn().getResponse().getContentAsString(),
                "$.data.mainImageUrl");
    }

    private static java.awt.image.BufferedImage noisyImage(int width, int height) {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.util.Random random = new java.util.Random(7);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int base = (x / 3 + y / 5) % 200;
                image.setRGB(x, y, new java.awt.Color(base + random.nextInt(40), 120 + random.nextInt(60), 90 + random.nextInt(50)).getRGB());
            }
        }
        return image;
    }

    private static byte[] jpeg(java.awt.image.BufferedImage image, float quality) throws java.io.IOException {
        javax.imageio.ImageWriter writer = javax.imageio.ImageIO.getImageWritersByFormatName("jpeg").next();
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (javax.imageio.stream.ImageOutputStream stream = javax.imageio.ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            javax.imageio.ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(quality);
            writer.write(null, new javax.imageio.IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static byte[] realJpeg(int width, int height) throws java.io.IOException {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        for (int x = 0; x < width; x += 40) {
            g.setColor(new java.awt.Color((x * 7) % 255, (x * 3) % 255, 180));
            g.fillRect(x, 0, 40, height);
        }
        g.dispose();
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "jpeg", out);
        return out.toByteArray();
    }

    private static int widthOf(byte[] jpeg) throws java.io.IOException {
        return javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(jpeg)).getWidth();
    }

    /** Publica con tres fotos en base64 (como las sube la app) y devuelve el id. */
    private long publishWithInlinePhotos() throws Exception {
        String body = """
                {"propertyId":%d,"title":"Con fotos subidas","roomType":"ROOM","pricePerMonth":400,"depositPrice":200,
                 "photos":[{"url":"%s","category":"FACADE"},{"url":"%s","category":"ROOM"},{"url":"%s","category":"BATHROOM"}]}"""
                .formatted(property.getId(), inline("image/jpeg", FACADE), inline("image/jpeg", ROOM), inline("image/png", BATH));
        String created = mockMvc.perform(post("/api/v1/rooms").with(as(owner)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.data.id")).longValue();
        Room room = roomRepository.findById(id).orElseThrow();
        room.setStatus(RoomStatus.AVAILABLE);
        roomRepository.save(room);
        return id;
    }

    private static String inline(String type, byte[] bytes) {
        return "data:" + type + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private static RequestPostProcessor as(User u) {
        return user(u.getEmail()).roles("OWNER");
    }
}
