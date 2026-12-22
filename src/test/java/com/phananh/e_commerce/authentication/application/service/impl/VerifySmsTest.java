package com.phananh.e_commerce.authentication.application.service.impl;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.phananh.e_commerce.authentication.infrastructure.persistence.repository.springdata.SpringDataRefreshTokenRepository;
import com.phananh.e_commerce.authentication.presentation.dto.request.RegisterRequest;
import com.phananh.e_commerce.authentication.presentation.dto.request.VerifySmsRequest;
import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.usermanagement.domain.model.Role;
import com.phananh.e_commerce.usermanagement.domain.model.User;
import com.phananh.e_commerce.usermanagement.infrastructure.persistence.repository.springdata.SpringDataRoleRepository;
import com.phananh.e_commerce.usermanagement.infrastructure.persistence.repository.springdata.SpringDataUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("verifySms: the verified number must be the registered number")
class VerifySmsTest {

    private static final String REGISTERED = "+84900000001";

    private final SpringDataUserRepository users = mock();
    private final SpringDataRoleRepository roles = mock();
    private final RedisTemplate<String, Object> redis = mock(RETURNS_DEEP_STUBS);
    private final PasswordEncoder encoder = mock();
    private final AuthenticationServiceImpl service = new AuthenticationServiceImpl(users, roles,
            mock(SpringDataRefreshTokenRepository.class), redis, mock(AuthenticationManager.class), encoder, "c2VjcmV0", 60, 60);

    /** Registers REGISTERED, then verifies with a valid OTP for the given number. */
    private void verifyWith(String verifiedPhone) throws Exception {
        RegisterRequest pending = new RegisterRequest();
        pending.setUsername("newuser");
        pending.setPassword("secret");
        pending.setFullName("New User");
        pending.setPhoneNumber(REGISTERED);
        when(redis.opsForValue().get("register:user:t")).thenReturn(pending);
        when(roles.findByName(any())).thenReturn(Optional.of(Role.builder().build()));
        when(encoder.encode(any())).thenReturn("hash");

        VerifySmsRequest request = new VerifySmsRequest();
        request.setIdToken("id");
        request.setRegistrationToken("t");
        request.setPhoneNumber(verifiedPhone);
        FirebaseAuth firebase = mock();
        FirebaseToken token = mock();
        when(firebase.verifyIdToken("id")).thenReturn(token);
        when(token.getClaims()).thenReturn(Map.of("phone_number", verifiedPhone));
        try (MockedStatic<FirebaseAuth> mocked = mockStatic(FirebaseAuth.class)) {
            mocked.when(FirebaseAuth::getInstance).thenReturn(firebase);
            service.verifySms(request);
        }
    }

    @Test
    @DisplayName("an OTP for another number is rejected and no account is created")
    void otherNumber() {
        AppException e = assertThrows(AppException.class, () -> verifyWith("+84900000002"));
        assertEquals(ErrorCode.PHONE_NUMBER_MISMATCH, e.getErrorCode());
        verify(users, never()).save(any());
    }

    @Test
    @DisplayName("an OTP for the registered number creates a verified account")
    void sameNumber() throws Exception {
        verifyWith(REGISTERED);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals(REGISTERED, saved.getValue().getInfo().phoneNumber());
        assertTrue(saved.getValue().getInfo().isPhoneVerified());
    }
}
