package com.roomix.api;

import com.roomix.api.entity.Property;
import com.roomix.api.entity.Room;
import com.roomix.api.entity.User;
import com.roomix.api.entity.enums.RoomStatus;
import com.roomix.api.entity.enums.RoomType;
import com.roomix.api.entity.enums.UserRole;
import com.roomix.api.repository.PropertyRepository;
import com.roomix.api.repository.RoleRepository;
import com.roomix.api.repository.RoomRepository;
import com.roomix.api.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Quitar una dirección (Property) desde «Mis inmuebles»: solo si ya no tiene publicaciones, porque
 * Property.rooms está en cascada y se llevaría las publicaciones sin pasar por su baja.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:roomix-property-removal;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class PropertyRemovalIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PropertyRepository propertyRepository;
    @Autowired private RoomRepository roomRepository;

    private User owner;
    private Property property;

    @BeforeEach
    void setUp() {
        owner = saveUser(UserRole.ROLE_OWNER);
        property = propertyRepository.save(Property.builder()
                .owner(owner).title("Casa").address("Jr. Lima 100").city("Abancay").build());
    }

    @Test
    void anAddressWithoutPublicationsCanBeRemovedByItsOwner() throws Exception {
        mockMvc.perform(delete("/api/v1/properties/" + property.getId()).with(as(owner)))
                .andExpect(status().isOk());
        assertThat(propertyRepository.findById(property.getId())).isEmpty();
    }

    @Test
    void anAddressWithPublicationsIsKeptTogetherWithThem() throws Exception {
        Room room = roomRepository.save(Room.builder()
                .property(property).title("Cuarto con vista")
                .pricePerMonth(new BigDecimal("400.00")).depositPrice(new BigDecimal("200.00"))
                .roomType(RoomType.ROOM).status(RoomStatus.AVAILABLE)
                .publicationFeePaid(false).publicationFeeAmount(new BigDecimal("3.00"))
                .build());

        mockMvc.perform(delete("/api/v1/properties/" + property.getId()).with(as(owner)))
                .andExpect(status().isConflict());
        assertThat(propertyRepository.findById(property.getId())).isPresent();
        assertThat(roomRepository.findById(room.getId())).isPresent();
    }

    @Test
    void anotherOwnerCannotRemoveIt() throws Exception {
        User stranger = saveUser(UserRole.ROLE_OWNER);
        mockMvc.perform(delete("/api/v1/properties/" + property.getId()).with(as(stranger)))
                .andExpect(status().is4xxClientError());
        assertThat(propertyRepository.findById(property.getId())).isPresent();
    }

    // ------------------------------------------------------------------- helpers

    private User saveUser(UserRole role) {
        return userRepository.save(User.builder()
                .firstName("Test").lastName(role.name()).email(UUID.randomUUID() + "@roomix.test").password("x")
                .role(roleRepository.findByName(role).orElseThrow()).build());
    }

    private static RequestPostProcessor as(User user) {
        String role = user.getRole().getName().name().replace("ROLE_", "");
        return user(user.getEmail()).roles(role);
    }
}
