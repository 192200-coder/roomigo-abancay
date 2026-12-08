package com.roomix.api.dto.response;

import lombok.*;

import java.time.LocalDateTime;

/** Una opinión en la moderación del administrador. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminReviewDto {
    private Long id;
    private Long roomId;
    private String roomTitle;
    private String authorName;
    private String authorEmail;
    private Integer rating;
    private String comment;
    /** PUBLISHED o REMOVED. */
    private String status;
    private LocalDateTime createdAt;
}
