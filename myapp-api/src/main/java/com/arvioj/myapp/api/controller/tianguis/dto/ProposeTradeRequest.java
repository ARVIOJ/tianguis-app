package com.arvioj.myapp.api.controller.tianguis.dto;

import jakarta.validation.constraints.NotNull;

/** Doy `myListingId` y me llevo `theirListingId`. */
public record ProposeTradeRequest(@NotNull Integer myListingId, @NotNull Integer theirListingId) {}
