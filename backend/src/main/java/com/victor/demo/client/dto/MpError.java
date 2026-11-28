package com.victor.demo.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MpError(String message, String error, Integer status, List<Detail> errors) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Detail(String code, String message, List<String> details) {}
}
