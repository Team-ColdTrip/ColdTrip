package com.ssafy.coldtrip.report.service;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 보냉 장비 4종의 스펙과 결정론적 추천 규칙. 제품 성능 보증이 아니라 시뮬레이션용 초기값이다. */
@Component
public class GearCatalog {

    public record Gear(String id, String name, String shortName, String description, String badge,
                       String securityRule, String prosCons) { }

    private static final List<Gear> GEARS = List.of(
            new Gear("none", "보냉팩 없이 일반 가방에 휴대", "보냉팩 없음",
                    "단열 가방이나 보냉팩 없이 기내 가방이나 핸드백에 그대로 넣고 다니는 조건입니다.",
                    "단거리 조건", "별도 냉매가 없어 보안검색 준비물이 적지만, 항공사·공항 안내를 확인하세요.",
                    "냉매를 쓰지 않아 외기 온도와 노출 시간에 따라 8℃를 넘길 수 있어요."),
            new Gear("ice", "일반 보냉백 + 흔한 아이스팩", "일반 아이스팩",
                    "보냉 파우치에 냉동실 아이스팩을 함께 넣는 조건입니다.",
                    "과냉각 주의", "액체·젤 아이스팩의 기내 반입 기준은 항공사와 공항 안내를 확인하세요.",
                    "약이 얼음에 직접 닿지 않게 하고, 아이스팩이 녹은 뒤의 온도 변화도 확인하세요."),
            new Gear("medical", "의료용 보냉 파우치 (전용 냉매)", "의료용 보냉백",
                    "전용 냉매를 함께 넣는 보냉 파우치 조건입니다. 실제 온도 유지 시간은 제품 안내와 사용 환경에 따라 달라질 수 있어요.",
                    "기본 추천", "검색대에서 냉장 의약품 파우치라고 알리고 항공사·공항 기준을 확인하세요.",
                    "전용 냉매를 쓰는 조건으로 계산하며, 실제 성능은 제품 안내와 사용 환경에 따라 달라질 수 있어요."),
            new Gear("tumbler", "휴대용 보냉 텀블러 · 미니 냉장통", "보냉 텀블러·냉장통",
                    "진공 텀블러형 케이스나 보조배터리로 온도를 유지하는 휴대용 냉장통 조건입니다.",
                    "장거리 조건", "배터리가 있는 장비는 기내 반입 기준을 항공사에 확인하세요.",
                    "장거리 일정에서 검토할 수 있지만 무게와 기내 배터리 규정 확인이 필요해요."));

    public List<Gear> all() {
        return GEARS;
    }

    public Optional<Gear> find(String id) {
        return GEARS.stream().filter(gear -> gear.id().equals(id)).findFirst();
    }

    /** 12시간 이상 일정은 보냉 텀블러·냉장통, 그 밖에는 의료용 보냉 파우치를 추천한다. */
    public String recommendedId(int totalMinutes) {
        return totalMinutes >= 720 ? "tumbler" : "medical";
    }
}
