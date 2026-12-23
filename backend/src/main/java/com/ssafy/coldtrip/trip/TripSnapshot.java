package com.ssafy.coldtrip.trip;

import java.time.LocalDateTime;

/**
 * 저장한 시점의 여정 입력과 판정 결과를 함께 보관한다.
 * 입력값을 JSON으로 보존하므로 이후 날씨나 설정이 바뀌어도 같은 결과를 재현할 수 있다.
 *
 * @param id 저장 일정 번호
 * @param title 사용자가 붙인 일정 제목
 * @param inputJson 판정에 사용한 요청 JSON
 * @param resultJson 서버가 확정한 판정 결과 JSON
 * @param version 동시 수정을 확인하는 버전
 * @param createdAt 저장 시각
 */
public record TripSnapshot(long id, String title, String inputJson, String resultJson, int version,
                           LocalDateTime createdAt) {
}
