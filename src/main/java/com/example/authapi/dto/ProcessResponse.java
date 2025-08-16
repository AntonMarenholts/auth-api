package com.example.authapi.dto;

import lombok.Data;

@Data
public class ProcessResponse {
    private String result;

    public ProcessResponse(String result) {
        this.result = result;
    }
}
