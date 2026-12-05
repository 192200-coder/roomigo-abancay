package com.roomix.api.mapper;

import com.roomix.api.dto.common.RoomPhotoDto;
import com.roomix.api.dto.response.RoomResponseDto;
import com.roomix.api.entity.Property;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.RoomImage;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.IntStream;

@Component
public class RoomMapper {

    public RoomResponseDto toDto(Room room) {
        if (room == null) return null;

        Property property = room.getProperty();
        return RoomResponseDto.builder()
                .id(room.getId())
                .propertyId(room.getProperty() != null ? room.getProperty().getId() : null)
                .propertyCity(room.getProperty() != null ? room.getProperty().getCity() : null)
                .propertyAddress(room.getProperty() != null ? room.getProperty().getAddress() : null)
                .latitude(property != null && property.getLatitude() != null ? property.getLatitude().doubleValue() : null)
                .longitude(property != null && property.getLongitude() != null ? property.getLongitude().doubleValue() : null)
                .title(room.getTitle())
                .description(room.getDescription())
                .operation(room.getOperation())
                .pricePerMonth(room.getPricePerMonth())
                .depositPrice(room.getDepositPrice())
                .salePrice(room.getSalePrice())
                .roomType(room.getRoomType())
                .status(room.getStatus())
                .privateBathroom(room.isPrivateBathroom())
                .capacity(room.getCapacity())
                .sizeSqm(room.getSizeSqm())
                .landAreaSqm(room.getLandAreaSqm())
                .bedrooms(room.getBedrooms())
                .bathrooms(room.getBathrooms())
                .offersWifi(room.isOffersWifi())
                .acceptsPets(room.isAcceptsPets())
                .mainImageUrl(RoomPhotoUrls.publicUrl(room.getId(), RoomPhotoUrls.MAIN, room.getMainImageUrl()))
                .averageRating(room.getAverageRating())
                .totalReviews(room.getTotalReviews())
                .publicationFeePaid(room.isPublicationFeePaid())
                .paymentMethod(room.getPaymentMethod())
                .paymentReference(room.getPaymentReference())
                .publicationFeeAmount(room.getPublicationFeeAmount())
                .ownerName(room.getProperty() != null && room.getProperty().getOwner() != null ? room.getProperty().getOwner().getFirstName() + " " + room.getProperty().getOwner().getLastName() : null)
                .ownerEmail(room.getProperty() != null && room.getProperty().getOwner() != null ? room.getProperty().getOwner().getEmail() : null)
                .ownerPhone(room.getProperty() != null && room.getProperty().getOwner() != null ? room.getProperty().getOwner().getPhone() : null)
                .createdAt(room.getCreatedAt())
                .build();
    }

    /**
     * Para el listado público: sin el correo del propietario ni los datos del pago de la publicación.
     * El panel del propietario, el del administrador y las reservas siguen usando {@link #toDto}.
     */
    public RoomResponseDto toPublicDto(Room room) {
        RoomResponseDto dto = toDto(room);
        if (dto != null) {
            dto.setOwnerEmail(null);
            dto.setPaymentMethod(null);
            dto.setPaymentReference(null);
        }
        return dto;
    }

    /** Como {@link #toPublicDto} pero con la galería completa (para la ficha de detalle). */
    public RoomResponseDto toPublicDetailDto(Room room) {
        RoomResponseDto dto = toPublicDto(room);
        if (dto != null) {
            dto.setPhotos(galleryOf(room));
        }
        return dto;
    }

    /**
     * Cada foto con su URL. La que coincide con la portada reutiliza la URL de la portada: así el navegador
     * no la descarga dos veces (ya la tiene de la tarjeta del listado).
     */
    private static List<RoomPhotoDto> galleryOf(Room room) {
        List<RoomImage> images = room.getImages();
        String main = room.getMainImageUrl();
        return IntStream.range(0, images.size())
                .mapToObj(i -> {
                    RoomImage image = images.get(i);
                    String slot = image.getImageUrl() != null && image.getImageUrl().equals(main)
                            ? RoomPhotoUrls.MAIN : String.valueOf(i);
                    return new RoomPhotoDto(RoomPhotoUrls.publicUrl(room.getId(), slot, image.getImageUrl()), image.getCategory());
                })
                .toList();
    }
}
