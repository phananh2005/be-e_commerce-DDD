package com.phananh.e_commerce.core.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StringUtilsTest {

    @Test
    @DisplayName("markdownToPlainText: bỏ ảnh, heading, bullet; giữ nội dung chữ")
    void markdownToPlainText() {
        String md = """
                Mascara làm dày mi.

                ## Điểm nổi bật
                - Lâu trôi
                * Không thử nghiệm trên động vật

                ![Mascara](https://cdn.dummyjson.com/product-images/beauty/dior-j'adore/1.webp)
                Giá 1.000.000₫ - ưu đãi""";

        String text = StringUtils.markdownToPlainText(md);

        assertEquals("Mascara làm dày mi. Điểm nổi bật Lâu trôi Không thử nghiệm trên động vật Giá 1.000.000₫ - ưu đãi", text);
        assertFalse(text.contains("http"));
        assertNull(StringUtils.markdownToPlainText(null));
    }
}
