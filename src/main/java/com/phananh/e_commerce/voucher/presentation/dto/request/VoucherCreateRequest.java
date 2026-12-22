package com.phananh.e_commerce.voucher.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class VoucherCreateRequest extends VoucherRequest {
    @NotBlank(message = "Code is required")
    @Pattern(regexp = "\\s*[A-Za-z0-9_-]{3,50}\\s*", message = "Code must be 3-50 letters, digits, '-' or '_'")
    private String code;
}
