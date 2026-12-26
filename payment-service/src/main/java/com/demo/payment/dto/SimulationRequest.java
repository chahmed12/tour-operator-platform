package com.demo.payment.dto;

import com.demo.payment.config.SimulationState.Mode;
import jakarta.validation.constraints.NotNull;

public class SimulationRequest {
    @NotNull
    private Mode mode;
    private Long latenceMs;

    public SimulationRequest() {}
    public Mode getMode() { return mode; }
    public Long getLatenceMs() { return latenceMs; }
}
