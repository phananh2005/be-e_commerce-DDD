package com.phananh.e_commerce.core.infrastructure.annotation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Status code and body are stored separately: a ResponseEntity cannot be read back from JSON. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyCacheData {
    private String status;
    private Integer httpStatus;
    private Object body;
}
