package com.roomix.api.controller;

import com.roomix.api.dto.common.ApiResponseDto;
import com.roomix.api.dto.common.PageResponseDto;
import com.roomix.api.dto.request.RoomFilterDto;
import com.roomix.api.dto.request.RoomRequestDto;
import com.roomix.api.dto.response.RoomResponseDto;
import com.roomix.api.mapper.RoomPhotoResizer;
import com.roomix.api.mapper.RoomPhotoUrls;
import com.roomix.api.service.RoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/rooms")
@RequiredArgsConstructor
@Tag(name = "Habitaciones", description = "Búsqueda y gestión de habitaciones para alquiler")
public class RoomController {

    /**
     * Caché de las lecturas públicas (búsqueda, listado y ficha) solo en el CDN de Vercel, que reenvía /api/v1 a este
     * backend: 60 s fresca y hasta 5 min servida mientras se actualiza en segundo plano. Así la mayoría de las visitas
     * no esperan a Render (0,6–1 s por llamada). Vercel no reenvía esta cabecera al navegador.
     * Estas respuestas son iguales para todos (no usan la sesión ni traen datos privados) y no llevan Set-Cookie.
     * Quien acaba de publicar o editar no ve datos viejos: el frontend agrega {@code _v} a sus lecturas tras un
     * cambio (core/cdn-cache.interceptor.ts), y esa URL no está en caché.
     */
    static final String CDN_CACHE_HEADER = "Vercel-CDN-Cache-Control";
    static final String CDN_CACHE_PUBLIC_READS = "max-age=60, stale-while-revalidate=300";
    /** El navegador no guarda copia: siempre vuelve a pedir (al CDN). */
    private static final CacheControl BROWSER_NO_REUSE = CacheControl.maxAge(Duration.ZERO).mustRevalidate().cachePublic();

    private static <T> ResponseEntity<T> publicRead(T body) {
        return ResponseEntity.ok()
                .cacheControl(BROWSER_NO_REUSE)
                .header(CDN_CACHE_HEADER, CDN_CACHE_PUBLIC_READS)
                .body(body);
    }

    private final RoomService roomService;

    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @Operation(summary = "Crear habitación", description = "Publica una nueva habitación asociada a una propiedad.")
    public ResponseEntity<ApiResponseDto<RoomResponseDto>> createRoom(
            @Valid @RequestBody RoomRequestDto request,
            Authentication authentication) {
        RoomResponseDto response = roomService.createRoom(request, authentication.getName());
        return new ResponseEntity<>(ApiResponseDto.success("Habitación publicada exitosamente", response), HttpStatus.CREATED);
    }

    // Ruta literal: Spring la prioriza sobre /{id}. Antes no existía y el panel del propietario
    // recibía 400 ("my-rooms" no es un Long), mostrando "No se pudieron cargar tus habitaciones".
    @GetMapping("/my-rooms")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @Operation(summary = "Habitaciones del propietario autenticado", description = "Incluye todos los estados (en revisión, disponibles, alquiladas...).")
    public ResponseEntity<ApiResponseDto<List<RoomResponseDto>>> getMyRooms(Authentication authentication) {
        return ResponseEntity.ok(ApiResponseDto.success("Habitaciones del propietario", roomService.getRoomsByOwner(authentication.getName())));
    }

    /** Sin caché de CDN: depende de quién pregunta y sirve también fichas ocultas o en revisión. */
    @GetMapping("/{id}/manage")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Detalle para el propietario o el administrador",
            description = "Incluye publicaciones ocultas, en revisión o rechazadas, que el detalle público no muestra.")
    public ResponseEntity<ApiResponseDto<RoomResponseDto>> getRoomForManagement(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(ApiResponseDto.success("Detalle de habitación",
                roomService.getRoomForManagement(id, authentication.getName())));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de habitación por ID", description = "Solo publicaciones visibles; las ocultas o en revisión responden 404.")
    public ResponseEntity<ApiResponseDto<RoomResponseDto>> getRoomById(@PathVariable Long id) {
        return publicRead(ApiResponseDto.success("Detalle de habitación", roomService.getRoomById(id)));
    }

    /**
     * Una foto de la publicación como imagen. Las respuestas JSON traen esta URL en vez de la foto en base64.
     * Con la versión correcta ({@code ?v=}) la URL no cambia nunca de contenido y se guarda en caché un año;
     * sin ella (o con una vieja) se responde la foto actual sin guardarla. Con {@code ?w=480} o {@code ?w=800} se
     * entrega una versión más angosta (para el {@code srcset} del celular); otro ancho devuelve la original.
     */
    @GetMapping("/{id}/photos/{slot}")
    @Operation(summary = "Foto de la habitación", description = "slot = main (portada) o la posición en la galería (0, 1, 2...).")
    public ResponseEntity<byte[]> getRoomPhoto(
            @PathVariable Long id,
            @PathVariable String slot,
            @RequestParam(name = "v", required = false) String version,
            @RequestParam(name = "w", required = false) Integer width,
            WebRequest webRequest) {
        String stored = roomService.getStoredPhoto(id, slot).orElse(null);
        RoomPhotoUrls.DecodedPhoto photo = RoomPhotoUrls.decode(stored).orElse(null);
        if (photo == null) {
            return ResponseEntity.notFound().build();
        }
        boolean resized = width != null && RoomPhotoResizer.WIDTHS.contains(width);
        String current = RoomPhotoUrls.version(stored);
        String etag = resized ? current + "-w" + width : current;
        CacheControl cache = current.equals(version)
                ? CacheControl.maxAge(Duration.ofDays(365)).sMaxAge(Duration.ofDays(365)).cachePublic().immutable()
                : CacheControl.noCache().cachePublic();
        if (webRequest.checkNotModified('"' + etag + '"')) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).cacheControl(cache).build();
        }
        if (resized) {
            photo = RoomPhotoResizer.resize(photo, width);
        }
        return ResponseEntity.ok()
                .cacheControl(cache)
                .eTag(etag)
                .contentType(MediaType.parseMediaType(photo.mediaType()))
                .body(photo.bytes());
    }

    @GetMapping
    @Operation(summary = "Listar habitaciones disponibles con filtros y paginación")
    public ResponseEntity<ApiResponseDto<PageResponseDto<RoomResponseDto>>> getAllAvailableRooms(
            RoomFilterDto filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        return searchRooms(filter, page, size, sortBy, sortDir);
    }

    @GetMapping("/search")
    @Operation(summary = "Búsqueda filtrada y paginada de habitaciones disponibles")
    public ResponseEntity<ApiResponseDto<PageResponseDto<RoomResponseDto>>> searchRooms(
            RoomFilterDto filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("ASC") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        PageResponseDto<RoomResponseDto> result = roomService.searchRooms(filter, PageRequest.of(page, size, sort));

        return publicRead(ApiResponseDto.success("Resultados de búsqueda", result));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @Operation(summary = "Cambiar estado de la habitación")
    public ResponseEntity<ApiResponseDto<RoomResponseDto>> updateStatus(
            @PathVariable Long id,
            @RequestParam String status,
            Authentication authentication) {
        RoomResponseDto response = roomService.updateRoomStatus(id, status, authentication.getName());
        return ResponseEntity.ok(ApiResponseDto.success("Estado actualizado", response));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @Operation(summary = "Actualizar habitación", description = "Permite al propietario o administrador editar los datos de su habitación.")
    public ResponseEntity<ApiResponseDto<RoomResponseDto>> updateRoom(
            @PathVariable Long id,
            @RequestBody RoomRequestDto request,
            Authentication authentication) {
        RoomResponseDto response = roomService.updateRoom(id, request, authentication.getName());
        return ResponseEntity.ok(ApiResponseDto.success("Habitación actualizada exitosamente", response));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    @Operation(summary = "Eliminar habitación", description = "Permite al propietario o administrador quitar una publicación de habitación.")
    public ResponseEntity<ApiResponseDto<Void>> deleteRoom(@PathVariable Long id, Authentication authentication) {
        roomService.deleteRoom(id, authentication.getName());
        return ResponseEntity.ok(ApiResponseDto.success("Habitación eliminada exitosamente", null));
    }
}
