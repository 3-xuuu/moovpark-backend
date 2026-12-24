package com.moovpark.moovparkbackend.services.master;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.MasterEarning;
import com.moovpark.moovparkbackend.models.MasterFranchise;
import com.moovpark.moovparkbackend.models.MasterLocation;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.MasterEarningRepository;
import com.moovpark.moovparkbackend.repositories.MasterFranchiseRepository;
import com.moovpark.moovparkbackend.repositories.MasterLocationRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Chính sách Master Franchise: độc quyền theo tỉnh, 20% royalty từ điểm 1, 50% phí cấp phép từ điểm 3. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MasterFranchiseServiceTest {

    @Mock MasterFranchiseRepository masters;
    @Mock MasterLocationRepository locations;
    @Mock MasterEarningRepository earnings;
    @Mock PartnerRepository partners;
    @Mock InvestmentRepository investments;
    @Mock RoyaltyPeriodRepository royaltyPeriods;
    @InjectMocks MasterFranchiseService service;

    private final MasterFranchise master = MasterFranchise.builder().id(1L).name("Đà Nẵng").country("VN")
            .province("Đà Nẵng").provinceKey("danang").termStart(LocalDate.of(2027, 1, 1)).termEnd(LocalDate.of(2027, 12, 31)).build();

    private MasterLocation location(long id, int month) {
        return MasterLocation.builder().id(id).masterId(1L).partnerId((int) id * 10)
                .provinceNumber((int) id)
                .openedOn(LocalDate.of(2027, month, 1)).build();
    }

    private void givenThreeLocations() {
        var rows = List.of(location(1, 1), location(2, 2), location(3, 3));
        when(masters.findById(1L)).thenReturn(Optional.of(master));
        when(locations.findAllByMasterIdOrderByProvinceNumberAsc(1L)).thenReturn(rows);
        rows.forEach(l -> {
            when(locations.findById(l.getId())).thenReturn(Optional.of(l));
            when(locations.findAllByPartnerId(l.getPartnerId())).thenReturn(List.of(l));
        });
    }

    @Test
    void secondActiveMasterInTheSameProvinceIsRejected() {
        when(masters.existsByCountryAndProvinceKeyAndStatus("VN", "danang", "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.create(null, "Khác", "vn", " TP. Đà Nẵng ", LocalDate.of(2027, 1, 1)))
                .isInstanceOf(BusinessException.class);

        verify(masters, never()).save(any());
    }

    @Test
    void termIsOneYear() {
        when(masters.save(any())).thenAnswer(i -> i.getArgument(0));

        var view = service.create(null, "Đà Nẵng", "VN", "Đà Nẵng", LocalDate.of(2027, 3, 15));

        assertThat(view.termEnd()).isEqualTo(LocalDate.of(2028, 3, 14));
    }

    @Test
    void firstTwoLocationsGiveNoLicenseFeeShare() {
        givenThreeLocations();

        service.recordLicenseFee(1L, 10_000, "usd", LocalDate.of(2027, 1, 5));
        service.recordLicenseFee(2L, 10_000, "usd", LocalDate.of(2027, 2, 5));

        verify(earnings, never()).save(any());
    }

    @Test
    void thirdLocationSharesHalfOfTheCollectedLicenseFee() {
        givenThreeLocations();

        service.recordLicenseFee(3L, 10_000, "usd", LocalDate.of(2027, 3, 5));

        var saved = ArgumentCaptor.forClass(MasterEarning.class);
        verify(earnings).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualTo(5_000L);
        assertThat(saved.getValue().getCurrency()).isEqualTo("USD");
    }

    @Test
    void collectedRoyaltyGivesTwentyPercentFromTheFirstLocation() {
        givenThreeLocations();

        service.accrueRoyalty(RoyaltyPeriod.builder().id(7L).partnerId(10).period("2027-04").currency("USD")
                .feeAmount(900L).build());

        var saved = ArgumentCaptor.forClass(MasterEarning.class);
        verify(earnings).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualTo(180L);
        assertThat(saved.getValue().getType()).isEqualTo(MasterEarning.ROYALTY);
    }

    @Test
    void royaltyOutsideTheTermOrBeforeOpeningIsNotShared() {
        givenThreeLocations();

        // Trước khi ký, sau khi hết hạn, và trước khi điểm thứ ba khai trương.
        for (var row : List.of(new Object[]{10, "2026-12"}, new Object[]{10, "2028-01"}, new Object[]{30, "2027-02"})) {
            service.accrueRoyalty(RoyaltyPeriod.builder().id(7L).partnerId((Integer) row[0]).period((String) row[1])
                    .currency("USD").feeAmount(900L).build());
        }

        verify(earnings, never()).save(any());
    }

    @Test
    void endingKeepsSharesForMonthsBeforeTheEnd() {
        master.setTermStart(LocalDate.now().minusMonths(6));
        master.setTermEnd(LocalDate.now().plusMonths(6));
        when(masters.findById(1L)).thenReturn(Optional.of(master));
        when(masters.save(any())).thenAnswer(i -> i.getArgument(0));

        service.end(1L);

        assertThat(master.getTermEnd()).isBeforeOrEqualTo(LocalDate.now().plusDays(1));
        assertThat(master.getStatus()).isEqualTo(MasterFranchise.ENDED);
    }

    @Test
    void renewalOpensOnlyNearTheEndAndKeepsTheStart() {
        LocalDate start = LocalDate.now().minusMonths(3);
        master.setTermStart(start);
        master.setTermEnd(start.plusYears(1).minusDays(1));
        when(masters.findById(1L)).thenReturn(Optional.of(master));
        when(masters.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThatThrownBy(() -> service.renew(1L)).isInstanceOf(BusinessException.class);

        master.setTermStart(LocalDate.now().minusMonths(11));
        master.setTermEnd(master.getTermStart().plusYears(1).minusDays(1));
        LocalDate kept = master.getTermStart();
        var view = service.renew(1L);

        assertThat(view.termStart()).isEqualTo(kept);
        assertThat(view.termEnd()).isEqualTo(kept.plusYears(2).minusDays(1));
    }

    @Test
    void provinceSpellingsCountAsOneArea() {
        assertThat(List.of("Hồ Chí Minh", "TP. Hồ Chí Minh", "Ho Chi Minh City", "TP.HCM", "Thành phố Hồ Chí Minh"))
                .extracting(MasterFranchiseService::provinceKey).containsOnly("hochiminh");
    }

    private void currentTerm() {
        master.setTermStart(LocalDate.now().minusMonths(6));
        master.setTermEnd(LocalDate.now().plusMonths(6));
    }

    @Test
    void lapsedAgreementCannotBeRenewedAndNoLongerHoldsTheProvince() {
        master.setTermStart(LocalDate.now().minusYears(2));
        master.setTermEnd(LocalDate.now().minusYears(1));
        when(masters.findById(1L)).thenReturn(Optional.of(master));
        when(masters.findAllByCountryAndProvinceKey("VN", "danang")).thenReturn(List.of(master));
        when(masters.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThatThrownBy(() -> service.renew(1L)).isInstanceOf(BusinessException.class);
        service.create(null, "Mới", "VN", "Đà Nẵng", LocalDate.now());

        assertThat(master.getStatus()).isEqualTo(MasterFranchise.ENDED);
        verify(masters).saveAndFlush(master);
    }

    @Test
    void agreementCancelledBeforeItStartsEarnsNothing() {
        givenThreeLocations();
        master.setTermStart(LocalDate.now().plusDays(10));
        master.setTermEnd(LocalDate.now().plusYears(1));
        when(masters.save(any())).thenAnswer(i -> i.getArgument(0));

        service.end(1L);
        service.accrueRoyalty(RoyaltyPeriod.builder().id(7L).partnerId(10)
                .period(java.time.YearMonth.from(LocalDate.now().plusDays(10)).toString())
                .currency("USD").feeAmount(900L).build());

        verify(earnings, never()).save(any());
    }

    @Test
    void feeCollectedInTheTermIsSharedEvenWhenRecordedAfterTheEnd() {
        givenThreeLocations();
        master.setStatus(MasterFranchise.ENDED);

        service.recordLicenseFee(3L, 10_000, "usd", LocalDate.of(2027, 3, 5));

        verify(earnings).save(any());
    }

    @Test
    void locationWithAPaidShareCannotBeRemoved() {
        givenThreeLocations();
        when(earnings.findAllByLocationId(3L)).thenReturn(List.of(MasterEarning.builder().status("PAID").build()));

        assertThatThrownBy(() -> service.removeLocation(3L)).isInstanceOf(BusinessException.class);

        verify(locations, never()).delete(any());
    }

    @Test
    void attachingALocationSharesRoyaltyAlreadyCollected() {
        currentTerm();
        when(masters.findById(1L)).thenReturn(Optional.of(master));
        when(partners.existsById(50)).thenReturn(true);
        var row = MasterLocation.builder().id(5L).masterId(1L).partnerId(50).provinceNumber(1)
                .openedOn(master.getTermStart()).build();
        // Lần đầu (kiểm tra đã thuộc ai) chưa có, sau khi lưu thì có.
        when(locations.findAllByPartnerId(50)).thenReturn(List.of()).thenReturn(List.of(row));
        when(royaltyPeriods.findAllByPartnerIdOrderByPeriodDesc(50)).thenReturn(List.of(
                RoyaltyPeriod.builder().id(8L).partnerId(50).currency("USD").feeAmount(900L)
                        .period(java.time.YearMonth.now().toString()).status(RoyaltyPeriodStatus.COLLECTED).build()));

        service.addLocation(1L, 50, master.getTermStart(), null);

        verify(earnings).save(any());
    }

    @Test
    void transferredLocationKeepsItsNumberAndOpeningDate() {
        currentTerm();
        var old = MasterFranchise.builder().id(2L).country("VN").province("Đà Nẵng").provinceKey("danang")
                .status(MasterFranchise.ENDED).termStart(LocalDate.of(2020, 1, 1)).termEnd(LocalDate.of(2020, 12, 31)).build();
        when(masters.findById(1L)).thenReturn(Optional.of(master));
        when(masters.findById(2L)).thenReturn(Optional.of(old));
        when(partners.existsById(50)).thenReturn(true);
        when(locations.findAllByPartnerId(50)).thenReturn(List.of(MasterLocation.builder().id(5L).masterId(2L)
                .partnerId(50).provinceNumber(2).openedOn(LocalDate.of(2020, 3, 1)).build()));

        service.addLocation(1L, 50, LocalDate.now(), 9);

        var saved = ArgumentCaptor.forClass(MasterLocation.class);
        verify(locations).save(saved.capture());
        assertThat(saved.getValue().getProvinceNumber()).isEqualTo(2);
        assertThat(saved.getValue().getOpenedOn()).isEqualTo(LocalDate.of(2020, 3, 1));
    }
}
