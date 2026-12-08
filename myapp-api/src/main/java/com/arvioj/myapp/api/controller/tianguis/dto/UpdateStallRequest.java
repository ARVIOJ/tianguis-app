package com.arvioj.myapp.api.controller.tianguis.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * lat/lng son opcionales y se recortan a dos decimales del lado del
 * servidor aunque el cliente ya los haya recortado: la privacidad de la
 * ubicacion no puede depender de que el cliente se porte bien.
 */
public record UpdateStallRequest(
        @Size(max = 255) String name,
        @Size(max = 255) String zone,
        @Size(max = 255) String contact,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double lat,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double lng,
        Boolean open,
        @Min(1) @Max(3650) Integer autoPublishDays
) {}
