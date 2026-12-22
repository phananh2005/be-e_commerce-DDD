package com.phananh.e_commerce.chat.presentation.dto.request;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerMessageRequest extends StaffMessageRequest {

    /** Product the customer is viewing; optional */
    private String productUuid;
}
