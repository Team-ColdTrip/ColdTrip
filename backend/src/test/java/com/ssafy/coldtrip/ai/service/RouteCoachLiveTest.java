package com.ssafy.coldtrip.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;

import com.ssafy.coldtrip.ai.dto.BriefingDto;
import com.ssafy.coldtrip.ai.tool.AlternativePlaceMapper;
import com.ssafy.coldtrip.ai.tool.SpotCandidate;
import com.ssafy.coldtrip.news.service.StoredNewsIndexStartup;
import com.ssafy.coldtrip.trip.TripMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ActiveProfiles("ai-live")
@EnabledIfEnvironmentVariable(named = "COLDTRIP_LIVE_AI_CHECK", matches = "true")
@SpringBootTest(properties = "coldtrip.security.jwt.secret=live-check-placeholder-secret-32-bytes")
class RouteCoachLiveTest {
    @Autowired
    private RouteCoachService coach;
    @MockitoBean
    private AlternativePlaceMapper places;
    @MockitoBean
    private TripMapper trips;
    @MockitoBean
    private StoredNewsIndexStartup startup;

    @Test
    void validatesLiveBriefingWithRetrievedBusanSource() {
        // 장소만 고정하고 색인, 검색, 모델 호출과 응답 검증은 실제 서비스 경로로 실행한다.
        var candidate = new SpotCandidate(8, "부산시립미술관", 35.1666, 129.1372);
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(candidate));
        var request = new BriefingDto.Request("부산 출발 국제선 액체 의약품 기내 반입과 야외 체류 대안을 알려 주세요", 1, 0);

        var result = coach.brief(1, 9001, request);

        assertThat(result.sources()).extracting(RegulationSource::id).contains("kr-cabin-medicine")
                .isSubsetOf("kr-cabin-medicine", "nhs-sps-medicine-transport");
        assertThat(result.status()).isEqualTo(BriefingDto.Status.OK);
        assertThat(result.candidates()).extracting(BriefingDto.Candidate::placeId).containsExactly(8L);
        assertThat(result.comparison().before()).isNotNull();
        assertThat(result.reason()).containsPattern("[가-힣]")
                .matches(reason -> reason.codePoints().noneMatch(Character::isDigit));
    }
}
