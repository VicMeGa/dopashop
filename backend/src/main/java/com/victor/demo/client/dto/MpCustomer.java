package com.victor.demo.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MpCustomer(String id, Boolean live_mode) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Search(List<MpCustomer> results) {}
}
