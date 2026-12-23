# ColdTrip 홈서버 배포

main 반영 시 GitHub Actions가 테스트, 빌드 후 JAR과 정적 파일만 공개 사전 릴리스로 게시합니다.
Actions가 성공하면 Ubuntu SSH 세션에서 다음 명령을 실행합니다.

```sh
python3 ~/coldtrip-prod/update.py
```

Windows PowerShell에서도 직접 실행할 수 있습니다.

```powershell
ssh -i $KeyPath $ColdTripHost "python3 ~/coldtrip-prod/update.py"
```

주기적 조회는 없습니다. 최신 main SHA와 성공한 작업의 SHA-256을 확인하고
ColdTrip frontend와 backend만 교체합니다. 기동 중 잠시 연결이 끊길 수 있습니다.
헬스체크 실패 시 이전 JAR과 dist로 복구합니다. DB 변경, 인프라 파일과 환경 변수는 별도 관리합니다.
운영용 Python 3.12 이상, Docker Compose 및 기존 서버의 초기 구성이 필요합니다.
