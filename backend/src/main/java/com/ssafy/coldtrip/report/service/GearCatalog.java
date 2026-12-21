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
                    "단열 가방이나 보냉팩 없이 기내 가방이나 핸드백에 그대로 넣고 다닙니다.",
                    "단거리만 안전", "보냉팩이 없어 공항 보안검색을 바로 통과해요",
                    "약이 얼 걱정은 없지만, 더운 날 야외로 30~50분만 걸어도 적정 온도(8℃)를 금방 넘겨요."),
            new Gear("ice", "일반 보냉백 + 흔한 아이스팩", "일반 아이스팩",
                    "마트나 온라인에서 흔히 쓰는 보냉 파우치에 냉동실 아이스팩을 함께 넣습니다.",
                    "과냉각 주의", "액체·젤 아이스팩은 공항에서 완전히 꽁꽁 언 상태여야 통과하기 쉬워요",
                    "가장 흔하지만 약이 얼음에 직접 닿아 영하로 얼 수 있고, 아이스팩이 녹으면 온도가 빠르게 올라가요."),
            new Gear("medical", "얼지 않는 의료용 보냉 파우치 (전용 냉매)", "의료용 보냉백",
                    "약이 얼지 않도록 영상 4℃ 안팎으로만 온도를 잡아주는 약국·의료용 전용 파우치입니다.",
                    "가장 추천", "검색대에 \"냉장 의약품 파우치\"라고 말하면 대부분 바로 통과해요",
                    "약이 0℃ 아래로 얼지 않으면서도 오래 2~8℃를 안정적으로 지켜주어 가장 추천해요."),
            new Gear("tumbler", "휴대용 보냉 텀블러 · 미니 냉장통", "보냉 텀블러·냉장통",
                    "진공 텀블러형 케이스나 보조배터리로 온도를 유지하는 휴대용 냉장통입니다.",
                    "장거리·폭염용", "배터리 내장형(37Wh)은 위탁 수하물 금지 · 반드시 기내에 들고 타야 해요",
                    "장거리 비행이나 폭염에서도 버텨주지만, 무게가 있고 기내 배터리 규정을 지켜야 해요."));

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
