package com.hld.typeahead.dto;

import jakarta.validation.constraints.NotBlank;

public record SearchRequest(@NotBlank String query) {}
