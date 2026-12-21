# ColdTrip 관광 데이터 품질표

- 생성일: 2026-12-22
- 정상본: `frontend/src/data/tourism-dataset.json`
- 현재 레코드: 12건
- 이전 기준 대비: 12건 → 12건, 변화 없음
- 상태: **정상본 교체 보류**
- 보류 이유: Wikimedia/Wikidata API가 429 요청 한도를 반환했고, 도쿄 숙소 공식 PDF에는 좌표가 없습니다. 시연 도시 숙소와 8곳 목표를 검증하지 못한 상태로 정상본을 덮지 않았습니다.

## 도시별 유형 수

| 도시 | 공항 | 숙소 | 관광·야외 | 의료기관 | 합계 |
| --- | ---: | ---: | ---: | ---: | ---: |
| TOKYO | 1 | 0 | 1 | 0 | 2 |
| OSAKA | 1 | 0 | 1 | 0 | 2 |
| BANGKOK | 1 | 0 | 1 | 0 | 2 |
| PARIS | 1 | 0 | 1 | 0 | 2 |
| BUSAN | 1 | 0 | 1 | 0 | 2 |
| FUKUOKA | 1 | 0 | 1 | 0 | 2 |

- 좌표 누락: 0건
- 중복 안정 ID: 0건
- 사진 권리 확인: 12건
- 사진 권리 미확인 또는 미제공: 0건
- 사진 라이선스: Wikimedia Commons 파일별 라이선스와 저작자 메타데이터를 각 레코드에 기록했습니다.

## 공식 원천 검토

### 부산

- [전국숙박업소표준데이터](https://www.data.go.kr/data/15155657/standard.do)를 내려받아 검토했습니다. 원본은 커밋하지 않고 인계 폴더에만 보관했습니다.
- 원본 4,799건 중 영업/정상 2,340건, 좌표 보유 2,318건, 좌표 누락 22건입니다.
- 원본 좌표는 EPSG:5174입니다. WGS84로 변환한 관광호텔 후보 2건은 `scripts/data/tourism-candidates.json`에 분리했습니다.
- 공식 자료만으로는 도쿄 숙소·의료기관을 함께 맞춘 8곳 표본을 만들 수 없어 정상본에 연결하지 않았습니다.

### 도쿄

- [江東区 관광시설 일부](https://www.opendata.metro.tokyo.lg.jp/koto/131083_011_tourism.csv) 25건을 확인했습니다. 모든 행에 현지명·영문명·주소·위도·경도·공식 URL이 있습니다.
- 실내 명소 2건과 야외 명소 2건을 후보 파일에 분리했습니다.
- [江東区 旅館業許可施設一覧](https://www.city.koto.lg.jp/260403/fukushi/ese/kankyo/documents/202611_ryokan_list.pdf) 13쪽을 확인했습니다. 시설명·주소는 있지만 좌표가 없어 숙소 후보로 확정하지 않았습니다.

## 제외·보류 사유

- 부산 공식 숙박 원본의 좌표 누락 22건: `missing-coordinates`
- 도쿄 고토구 숙박 허가 PDF: `missing-coordinates-in-official-pdf`
- Wikimedia/Wikidata API: `provider-429-rate-limit`
- 후보 파일: `scripts/data/tourism-candidates.json`

## 원본 링크와 재현 명령

- [Wikipedia Geosearch](https://www.mediawiki.org/wiki/Extension:GeoData)
- [Wikidata 라이선스](https://www.wikidata.org/wiki/Wikidata:Licensing)
- [Wikimedia Commons 라이선스](https://commons.wikimedia.org/wiki/Commons:Licensing)
- [공공데이터포털 표준데이터](https://www.data.go.kr/data/15155657/standard.do)
- [도쿄 고토구 관광시설 CSV](https://www.opendata.metro.tokyo.lg.jp/koto/131083_011_tourism.csv)

```powershell
node scripts/build-tourism-dataset.mjs
node --test scripts/build-tourism-dataset.test.mjs
node --test scripts/tourism-selection-example.test.mjs
```

## 앱 연결 전 선택 계약

`scripts/tourism-selection-example.mjs`와 테스트는 배열 순서에 의존하지 않고 안정 ID와 공항 유형으로 출발지·수령지·공항을 고르는 예제입니다. 실제 앱·DB·검색 화면에는 연결하지 않았습니다.
