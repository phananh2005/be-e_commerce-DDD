package com.phananh.e_commerce.core.infrastructure.aspect;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.infrastructure.annotation.Idempotent;
import com.phananh.e_commerce.core.infrastructure.config.RedisConfig;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Repeated Idempotency-Key")
class IdempotentAspectTest {

    /** Stands in for Redis, storing what the app's real serializer produces. */
    private final Map<String, byte[]> store = new HashMap<>();
    private final Idempotent idempotent = mock(Idempotent.class);
    private final ProceedingJoinPoint call = mock(ProceedingJoinPoint.class);
    private IdempotentAspect aspect;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        RedisSerializer<Object> json = (RedisSerializer<Object>) new RedisConfig()
                .redisTemplate(mock(RedisConnectionFactory.class)).getValueSerializer();
        RedisTemplate<String, Object> redis = mock(RedisTemplate.class);
        ValueOperations<String, Object> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), any(), anyLong(), any()))
                .thenAnswer(i -> store.putIfAbsent(i.getArgument(0), json.serialize(i.getArgument(1))) == null);
        when(values.get(any())).thenAnswer(i -> json.deserialize(store.get(i.<String>getArgument(0))));
        doAnswer(i -> store.put(i.getArgument(0), json.serialize(i.getArgument(1)))).when(values).set(anyString(), any(), anyLong(), any());

        when(idempotent.headerName()).thenReturn("Idempotency-Key");
        when(idempotent.timeout()).thenReturn(60L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Idempotency-Key", "k1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        aspect = new IdempotentAspect(redis);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("replays the first response without running again")
    void replay() throws Throwable {
        when(call.proceed()).thenReturn(ResponseEntity.noContent().build());
        aspect.processIdempotency(call, idempotent);
        ResponseEntity<?> second = (ResponseEntity<?>) aspect.processIdempotency(call, idempotent);
        assertEquals(HttpStatus.NO_CONTENT, second.getStatusCode());
        assertNull(second.getBody());
        verify(call, times(1)).proceed();
    }

    @Test
    @DisplayName("is a conflict while the first request is still running")
    void stillRunning() throws Throwable {
        when(call.proceed()).thenAnswer(i -> {
            AppException e = assertThrows(AppException.class, () -> aspect.processIdempotency(call, idempotent));
            assertEquals(ErrorCode.CONFLICT, e.getErrorCode());
            return ResponseEntity.noContent().build();
        });
        aspect.processIdempotency(call, idempotent);
        verify(call, times(1)).proceed();
    }
}
