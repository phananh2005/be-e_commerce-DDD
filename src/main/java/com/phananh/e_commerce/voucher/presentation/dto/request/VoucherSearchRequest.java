package com.phananh.e_commerce.voucher.presentation.dto.request;

import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class VoucherSearchRequest {
    private String code;
    private Boolean enabled;

    @Min(value = 0, message = "Page must be >= 0")
    private Integer page;

    @Min(value = 1, message = "Size must be >= 1")
    private Integer size;

    private String sortBy;
    private String sortType;
}
