package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.AccountActivation;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ActivationChannel;
import com.moovpark.moovparkbackend.repositories.AccountActivationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AccountActivationService.Issued;
import com.moovpark.moovparkbackend.services.ParentActivationIssuedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Kich hoat tai khoan tao ho (dot A — thay mat khau mac dinh chung). Repository mock
 * bang danh sach trong bo nho de mo phong "ma da dung / het han / phat lai".
 */
class AccountActivationServiceImplTest {

    private AccountActivationRepository activationRepository;
    private UserRepository userRepository;
    private ParentRepository parentRepository;
    private PasswordEncoder passwordEncoder;
    private ApplicationEventPublisher eventPublisher;
    private AccountActivationServiceImpl service;

    private final List<AccountActivation> store = new ArrayList<>();
    private User user;

    @BeforeEach
    void setUp() {
        activationRepository = mock(AccountActivationRepository.class);
        userRepository = mock(UserRepository.class);
        parentRepository = mock(ParentRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        eventPublisher = mock(ApplicationEventPublisher.class);

        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "HASH(" + inv.getArgument(0) + ")");

        // Repository in-memory.
        when(activationRepository.save(any(AccountActivation.class))).thenAnswer(inv -> {
            AccountActivation a = inv.getArgument(0);
            store.add(a);
            return a;
        });
        when(activationRepository.invalidateAllForUser(any(), any())).thenAnswer(inv -> {
            Integer uid = inv.getArgument(0);
            LocalDateTime now = inv.getArgument(1);
            int n = 0;
            for (AccountActivation a : store) {
                if (a.getUserId().equals(uid) && a.getUsedAt() == null) { a.setUsedAt(now); n++; }
            }
            return n;
        });
        when(activationRepository.findFirstByCodeHashAndUsedAtIsNullOrderByCreatedAtDesc(anyString()))
                .thenAnswer(inv -> store.stream()
                        .filter(a -> a.getCodeHash().equals(inv.getArgument(0)) && a.getUsedAt() == null)
                        .findFirst());

        user = User.builder().username("84901234567").password("old").fullName("Chị Hoa").isActive(false).build();
        user.setId(9);
        when(userRepository.findById(9)).thenReturn(Optional.of(user));
        when(userRepository.findByUsername("84901234567")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service = new AccountActivationServiceImpl(activationRepository, userRepository, parentRepository,
                passwordEncoder, eventPublisher);
    }

    @Test
    void issue_withoutEmail_usesCodeChannelAndSendsNoEmail() {
        Issued issued = service.issue(user, 1);

        assertThat(issued.channel()).isEqualTo(ActivationChannel.CODE);
        assertThat(issued.rawCode()).hasSize(8).doesNotContain("0", "O", "1", "I", "L");
        assertThat(store).hasSize(1);
        assertThat(store.get(0).getCodeHash()).isNotEqualTo(issued.rawCode()); // chi luu hash
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void issue_withEmail_usesEmailChannelAndPublishesEvent() {
        user.setEmail("hoa@example.com");

        Issued issued = service.issue(user, null);

        assertThat(issued.channel()).isEqualTo(ActivationChannel.EMAIL);
        assertThat(issued.rawCode()).hasSize(32);
        verify(eventPublisher).publishEvent(any(ParentActivationIssuedEvent.class));
    }

    @Test
    void redeem_withPhoneAndCode_setsPasswordAndActivates() {
        Issued issued = service.issue(user, 1);

        service.redeem("0901234567", issued.rawCode().toLowerCase(), "newpass123", "1.1.1.1");

        assertThat(user.getIsActive()).isTrue();
        assertThat(user.getPassword()).isEqualTo("HASH(newpass123)");
        assertThat(store.get(0).getUsedAt()).isNotNull();
    }

    @Test
    void redeem_codeChannelWithoutIdentifier_isRejected() {
        Issued issued = service.issue(user, 1);

        assertThatThrownBy(() -> service.redeem("", issued.rawCode(), "newpass123", "1.1.1.1"))
                .isInstanceOf(BusinessException.class);
        assertThat(user.getIsActive()).isFalse();
    }

    @Test
    void redeem_identifierOfAnotherAccount_isRejected() {
        Issued issued = service.issue(user, 1);

        assertThatThrownBy(() -> service.redeem("0909999999", issued.rawCode(), "newpass123", "1.1.1.1"))
                .isInstanceOf(BusinessException.class);
        assertThat(user.getIsActive()).isFalse();
    }

    @Test
    void redeem_twice_failsSecondTime() {
        Issued issued = service.issue(user, 1);
        service.redeem("0901234567", issued.rawCode(), "newpass123", "1.1.1.1");

        assertThatThrownBy(() -> service.redeem("0901234567", issued.rawCode(), "another123", "1.1.1.1"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void reissue_invalidatesPreviousCode() {
        Issued first = service.issue(user, 1);
        Issued second = service.reissueCode(9, 1);

        assertThatThrownBy(() -> service.redeem("0901234567", first.rawCode(), "newpass123", "1.1.1.1"))
                .isInstanceOf(BusinessException.class);
        service.redeem("0901234567", second.rawCode(), "newpass123", "1.1.1.1");
        assertThat(user.getIsActive()).isTrue();
    }

    @Test
    void reissue_forActiveAccount_isRejected() {
        user.setIsActive(true);
        assertThatThrownBy(() -> service.reissueCode(9, 1)).isInstanceOf(BusinessException.class);
    }

    @Test
    void redeem_shortPassword_isRejected() {
        Issued issued = service.issue(user, 1);
        assertThatThrownBy(() -> service.redeem("0901234567", issued.rawCode(), "short", "1.1.1.1"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void redeem_expiredCode_isRejected() {
        Issued issued = service.issue(user, 1);
        store.get(0).setExpiresAt(LocalDateTime.now().minusMinutes(1));

        assertThatThrownBy(() -> service.redeem("0901234567", issued.rawCode(), "newpass123", "1.1.1.1"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void tooManyAttemptsFromOneIp_areRateLimited() {
        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(() -> service.redeem("0901234567", "WRONGCOD", "newpass123", "9.9.9.9"))
                    .isInstanceOf(BusinessException.class);
        }
        assertThatThrownBy(() -> service.redeem("0901234567", "WRONGCOD", "newpass123", "9.9.9.9"))
                .isInstanceOf(RateLimitedException.class);
    }

    @Test
    void resendEmail_isSilentForUnknownOrActiveOrPhoneOnlyAccounts() {
        // Khong ton tai → im lang.
        service.resendEmail("nobody@example.com", "1.1.1.1");
        // Chi co SDT, khong email → im lang (khong the gui).
        service.resendEmail("0901234567", "1.1.1.1");
        verify(eventPublisher, never()).publishEvent(any());

        // Co email + chua kich hoat → phat lai + gui.
        user.setEmail("hoa@example.com");
        service.resendEmail("0901234567", "1.1.1.1");
        verify(eventPublisher, times(1)).publishEvent(any(ParentActivationIssuedEvent.class));
    }
}
