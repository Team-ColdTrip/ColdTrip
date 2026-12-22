package com.ssafy.coldtrip.trip;

import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class TripService {
    private final TripMapper mapper;
    private final ObjectMapper json;
    private final TripCalculation calculation;

    public TripService(TripMapper mapper, ObjectMapper json, TripCalculation calculation) {
        this.mapper = mapper;
        this.json = json;
        this.calculation = calculation;
    }

    long owner(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new Failure(401, "ERR_UNAUTHORIZED", "회원 인증이 필요합니다.");
        }
        try {
            long id = Long.parseLong(principal.getName());
            Long memberId = id > 0 ? mapper.findMemberIdById(id) : null;
            if (memberId == null || memberId <= 0) {
                throw unauthorized();
            }
            return memberId;
        } catch (NumberFormatException exception) {
            throw unauthorized();
        }
    }

    private static Failure unauthorized() {
        return new Failure(401, "ERR_UNAUTHORIZED", "회원 인증이 필요합니다.");
    }

    private String validateTitle(String title) {
        if (title == null || title.isBlank() || title.strip().length() > 120) {
            throw new IllegalArgumentException();
        }
        return title.strip();
    }

    // INSERT와 LAST_INSERT_ID는 동일 커넥션에서 실행해야 한다.
    @Transactional
    public TripDto.Detail save(long owner, TripDto.Create body) {
        String title = validateTitle(body.title());
        if (body.request() == null) {
            throw new IllegalArgumentException();
        }
        var result = calculation.calculate(body.request());
        mapper.insert(owner, title, serializeInput(body.request(), body.personalization()), json.writeValueAsString(result));
        var row = requireRow(owner, mapper.lastId());
        return detail(row, body.request(), result, result.compare(result), body.personalization());
    }

    List<TripDto.Summary> list(long owner) {
        return mapper.list(owner);
    }

    TripDto.Detail get(long owner, long id) {
        var row = requireRow(owner, id);
        var input = readInput(row.inputJson());
        var request = input.request();
        var saved = json.readValue(row.resultJson(), TripDto.Result.class);
        TripDto.Status status;
        try {
            status = saved.compare(calculation.calculate(request));
        } catch (RuntimeException unavailable) {
            // 재평가가 실패해도 저장 당시의 결과는 조회할 수 있다.
            status = TripDto.Status.UNKNOWN;
        }
        return detail(row, request, saved, status, input.personalization());
    }

    private TripDto.Detail detail(TripSnapshot row, SimulationRequest request,
                                  TripDto.Result result, TripDto.Status status,
                                  TripDto.Personalization personalization) {
        return new TripDto.Detail(row.id(), row.title(), row.version(), row.createdAt(),
                request, result.report(), status, personalization);
    }

    private String serializeInput(SimulationRequest request, TripDto.Personalization personalization) {
        if (personalization == null) {
            return json.writeValueAsString(request);
        }
        return json.writeValueAsString(new StoredInput(request, personalization));
    }

    private StoredInput readInput(String inputJson) {
        var root = json.readTree(inputJson);
        if (root.has("request")) {
            return new StoredInput(json.treeToValue(root.get("request"), SimulationRequest.class),
                    root.has("personalization")
                            ? json.treeToValue(root.get("personalization"), TripDto.Personalization.class) : null);
        }
        return new StoredInput(json.readValue(inputJson, SimulationRequest.class), null);
    }

    private record StoredInput(SimulationRequest request, TripDto.Personalization personalization) { }

    TripDto.Detail rename(long owner, long id, TripDto.Rename body) {
        validateVersion(body.version());
        int updated = mapper.rename(owner, id, body.version(), validateTitle(body.title()));
        checkUpdate(owner, id, updated);
        return get(owner, id);
    }

    /**
     * 제목만 바꾸는 기존 요청은 저장 결과를 유지하고, 동선 요청이 있으면 서버에서 다시 계산해
     * 입력·결과 스냅샷을 같은 버전으로 함께 저장한다.
     */
    @Transactional
    public TripDto.Detail update(long owner, long id, TripDto.Update body) {
        validateVersion(body.version());
        String title = validateTitle(body.title());
        if (body.request() == null) {
            return rename(owner, id, new TripDto.Rename(title, body.version()));
        }
        var current = requireRow(owner, id);
        if (current.version() != body.version()) {
            throw conflict();
        }
        var result = calculation.calculate(body.request());
        String inputJson = serializeInput(body.request(), body.personalization());
        String resultJson = json.writeValueAsString(result);
        int updated = mapper.update(owner, id, body.version(), title, inputJson, resultJson);
        checkUpdate(owner, id, updated);
        return new TripDto.Detail(id, title, body.version() + 1, current.createdAt(),
                body.request(), result.report(), result.compare(result), body.personalization());
    }

    void delete(long owner, long id, int version) {
        validateVersion(version);
        checkUpdate(owner, id, mapper.delete(owner, id, version));
    }

    private void validateVersion(Integer version) {
        if (version == null || version < 0) {
            throw new IllegalArgumentException();
        }
    }

    private TripSnapshot requireRow(long owner, long id) {
        var row = mapper.find(owner, id);
        if (row == null) {
            throw new Failure(404, "ERR_NOT_FOUND", "해당 일정을 찾을 수 없습니다.");
        }
        return row;
    }

    private void checkUpdate(long owner, long id, int count) {
        if (count == 0) {
            requireRow(owner, id);
            throw conflict();
        }
    }

    private static Failure conflict() {
        return new Failure(409, "ERR_OPTIMISTIC_LOCK_CONFLICT", "일정이 변경되었습니다. 다시 조회해 주세요.");
    }

    static final class Failure extends RuntimeException {
        final int status;
        final String code;

        Failure(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }
}
