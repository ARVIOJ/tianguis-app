package com.arvioj.myapp.api.controller.closet.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RateLookRequest(@Min(1) @Max(5) Integer rating) {}
