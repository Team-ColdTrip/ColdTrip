package com.ssafy.coldtrip.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.simulation.CustomsService.City;
import com.ssafy.coldtrip.simulation.CustomsService.Purchases;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("일반 휴대품 면세 한도")
class CustomsServiceTest {
    private final ExternalDataPort external = mock(ExternalDataPort.class);
    private final CustomsService service = new CustomsService(external);

    @ParameterizedTest
    @CsvSource({"800.00,true", "800.01,false"})
    @DisplayName("800달러까지 한도 이내이고 1센트라도 초과하면 확인이 필요하다")
    void checksLimit(BigDecimal amount, boolean expected) {
        // given
        var purchases = new Purchases(amount, BigDecimal.ZERO);

        // when
        var result = service.evaluate(City.PARIS, purchases);

        // then
        assertEquals(expected, result.compliant());
        verifyNoInteractions(external);
    }

    @Test
    @DisplayName("기존 799달러에 200엔을 더하면 대체 환율 기준 801달러가 된다")
    void addsYen() {
        // given
        var purchases = new Purchases(new BigDecimal("799"), new BigDecimal("200"));
        when(external.getJpyToUsdRate()).thenReturn(new ExchangeRateInfo(new BigDecimal("0.01"), true));

        // when
        var result = service.evaluate(City.TOKYO, purchases);

        // then
        assertFalse(result.compliant());
        assertTrue(result.degradedMode());
    }

    @Test
    @DisplayName("부산 국내 이동에는 해외 면세 기준을 적용하지 않는다")
    void skipsDomesticTrip() {
        // given
        var purchases = new Purchases(BigDecimal.ZERO, BigDecimal.TEN);

        // when
        var result = service.evaluate(City.BUSAN, purchases);

        // then
        assertFalse(result.applicable());
        verifyNoInteractions(external);
    }
}
