/** 홈 화면 도시 카드. 코드는 /explore?city= 쿼리와 plan.js의 도시 코드에 맞춘다. */
export const HOME_CITIES = [
    { code: 'TOKYO', name: '도쿄', region: '일본', tip: '더운 낮 이동·공항 보안검색·현지 처방 규정 체크' },
    { code: 'OSAKA', name: '오사카', region: '일본', tip: '간사이 공항 아이스팩 규정과 도심 약국 수령 확인' },
    { code: 'FUKUOKA', name: '후쿠오카', region: '일본', tip: '하카타·공항 근교 이동과 짧은 체류 보냉 유지 확인' },
    { code: 'PARIS', name: '파리', region: '프랑스', tip: '13시간 장거리 비행 보냉 유지와 호텔 냉장 보관 팁' },
    { code: 'BANGKOK', name: '방콕', region: '태국', tip: '한낮 36℃ 더위와 객실 카드키 냉장고 전원 확인' },
    { code: 'BUSAN', name: '부산', region: '대한민국', tip: '국내 여행도 야외 체류와 귀국 공항 마감을 함께 점검' },
]

/** 도시 카드에서 여행 안전 체크(/explore)로 바로 들어가는 주소를 만든다. */
export function startHref(code) {
    return '/explore?city=' + encodeURIComponent(code) + '&start=destination'
}
