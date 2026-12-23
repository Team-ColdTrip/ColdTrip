// 장비 수치는 제품 성능 보증이 아니라 시뮬레이션의 조정 가능한 초기값이다.
export const coolers = [
    { id: 'none', icon: '▣', name: '보냉팩 없이 일반 가방에 휴대', detail: '단열 가방이나 보냉팩을 사용하지 않는 조건입니다.', minutes: 0, temp: 5, half: 30, terms: /보냉팩 없이|일반 가방/ },
    { id: 'ice', icon: '❄', name: '일반 보냉백 + 흔한 아이스팩', detail: '일반 보냉백과 냉동 아이스팩을 함께 사용하는 조건입니다.', minutes: 240, temp: 0, half: 60, terms: /아이스팩|일반 보냉/ },
    { id: 'medical', icon: '♧', name: '얼지 않는 의료용 보냉 파우치 (전용 냉매)', detail: '전용 냉매와 보냉 파우치를 함께 사용하는 조건입니다.', minutes: 600, temp: 4, half: 90, terms: /의료용|전용 냉매|전용 파우치/ },
    { id: 'tumbler', icon: '▤', name: '휴대용 보냉 텀블러 · 미니 냉장통', detail: '텀블러형 케이스나 휴대용 냉장통을 사용하는 조건입니다.', minutes: 480, temp: 5, half: 120, terms: /텀블러|냉장통/ },
]

export const customCooler = { id: 'custom', name: '직접 설정', detail: '사용할 냉매의 유지 시간과 온도를 입력해요.', half: 60 }

