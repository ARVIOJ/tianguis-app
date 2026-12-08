package com.arvioj.myapp.api.controller.tianguis.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PublishRequest(@NotNull Integer itemId, @Size(max = 280) String note) {}
