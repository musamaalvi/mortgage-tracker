package com.mortgagetracker.entry;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class EntryDtos {

    private EntryDtos() {}

    public record EntryRequest(
            @NotNull LocalDate date,
            @NotNull @DecimalMin("0") BigDecimal totalPayment,
            @NotNull @DecimalMin("0") BigDecimal rent,
            @NotNull @DecimalMin("0") BigDecimal equity,
            @NotNull EntryType type,
            @Size(max = 500) String note) {}

    public record EntryResponse(
            long id,
            LocalDate date,
            BigDecimal totalPayment,
            BigDecimal rent,
            BigDecimal equity,
            EntryType type,
            boolean mismatch,
            String note,
            String createdBy) {

        /** {@code includeNote} is false for users without notes:read, who get {@code note: null}. */
        static EntryResponse of(Entry e, boolean includeNote) {
            return new EntryResponse(e.getId(), e.getDate(), e.getTotalPayment(), e.getRent(), e.getEquity(),
                    e.getType(), e.isMismatch(), includeNote ? e.getNote() : null, e.getCreatedBy());
        }
    }

    public record RowError(int row, String message) {}

    public record ImportResult(int imported, List<RowError> errors, List<Integer> mismatchedRows) {}
}
