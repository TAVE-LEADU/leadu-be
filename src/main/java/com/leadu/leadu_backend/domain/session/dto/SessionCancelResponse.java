package com.leadu.leadu_backend.domain.session.dto;

import java.time.LocalDate;

public record SessionCancelResponse(
        int cancelCount,
        LocalDate shiftFrom,
        LocalDate endDateBefore,
        LocalDate endDateAfter
) {
}
